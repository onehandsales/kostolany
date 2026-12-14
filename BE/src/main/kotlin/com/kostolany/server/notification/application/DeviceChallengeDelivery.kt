package com.kostolany.server.notification.application

import com.kostolany.server.account.application.AccountTransactions
import com.kostolany.server.notification.infrastructure.DeviceChallengeClaim
import com.kostolany.server.notification.infrastructure.DeviceChallengeOutbox
import com.kostolany.server.notification.infrastructure.DeviceRegistrationRepository
import com.kostolany.server.notification.infrastructure.DeviceSecrets
import com.kostolany.server.notification.infrastructure.NotificationRepository
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.application.database
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.ObjectProvider
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.context.annotation.Profile
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate
import java.time.Instant
import java.util.UUID

/** 만료와 함께 보낼 합성 검증 요청의 비밀을 진단 문자열에 넣지 않는다. */
internal class DeviceChallengeMessage(
    val token: String,
    val installationId: UUID,
    val challengeId: UUID,
    val generation: Long,
    val nonce: String,
    val platform: String,
    val expiresAt: Instant,
    val ttl: Long,
)

/** 공급자의 접수 결과에서 서버가 사용하는 제한된 결과만 남긴다. */
internal class DeviceChallengeSendResult(val accepted: Boolean, val retry: Boolean, val failure: String? = null, val retryAt: Instant? = null)

/** DB 거래 밖에서 설치 확인 요청을 보내는 공급자 경계다. */
internal interface DeviceChallengeTransport {
    /** 이 결과는 전송 접수이며 설치 활성화를 처리하지 않는다. */
    fun send(message: DeviceChallengeMessage): DeviceChallengeSendResult
}

/** 격리 전송에 사용하는 challenge 작업만 처리하고 실제 알림 작업을 소비하지 않는다. */
@Component
internal class DeviceChallengeDelivery(
    private val repository: DeviceRegistrationRepository,
    private val receipts: NotificationRepository,
    private val accounts: AccountTransactions,
    private val outbox: DeviceChallengeOutbox,
    private val secrets: DeviceSecrets,
    private val transport: ObjectProvider<DeviceChallengeTransport>,
    manager: PlatformTransactionManager,
) {
    private val log = LoggerFactory.getLogger(javaClass)
    private val transaction = TransactionTemplate(manager).apply { timeout = 5 }

    /** 전송 대역이 연결된 경우에만 due 작업을 확보하고 외부 호출은 커밋 이후에 실행한다. */
    fun dispatchNext(): Boolean {
        val sender = transport.ifAvailable ?: return false
        try {
            expireOne()
        } catch (failure: ApiFailure) {
            log.warn("Device challenge expiry deferred: {}", failure.code)
        }
        val claim = work {
            val now = receipts.time()
            outbox.finishExhausted(now)
            outbox.claim(now)
        } ?: return false
        if (!outbox.matches(claim)) {
            work { outbox.finish(claim, "quarantined", receipts.time(), null, "CHALLENGE_PAYLOAD_INVALID") }
            return true
        }
        val message = try {
            work { prepare(claim) }
        } catch (_: ApiFailure) {
            retry(claim, "CHALLENGE_PREPARE_UNAVAILABLE")
            return true
        }
        if (message == null) {
            work { outbox.finish(claim, "suppressed", receipts.time(), null, null) }
            return true
        }

        val result = sender.send(message)
        work {
            val time = receipts.time()
            val next = maxOf(time.plusSeconds(backoff(claim)), result.retryAt ?: time)
            when {
                result.accepted -> outbox.finish(claim, "done", time, null, null)
                result.retry && claim.attempts < 8 && next < message.expiresAt -> outbox.finish(claim, "pending", time, next, result.failure)
                else -> outbox.finish(claim, "quarantined", time, null, result.failure)
            }
        }
        return true
    }

    /** 현재 설치의 동일 세대·수신자·세션과 도전 기한을 커밋 직전에 검사한다. */
    private fun prepare(claim: DeviceChallengeClaim): DeviceChallengeMessage? {
        val observed = repository.challenge(claim.challenge) ?: return null
        if (!accounts.lockActor(observed.user)) return null
        val row = repository.lock(claim.installation)[claim.installation] ?: return null
        val challenge = repository.challenge(claim.challenge, lock = true) ?: return null
        val now = receipts.time()
        if (challenge.state != "pending" || row.state != "pending" || row.permission != "granted" || challenge.installation != row.id ||
            row.version != claim.sourceVersion || row.generation != challenge.generation || row.environment != secrets.environment() ||
            row.user != challenge.user || row.session != challenge.session || now >= challenge.expiresAt || !outbox.owns(claim, now)
        ) {
            return null
        }
        val ttl = java.time.Duration.between(now, challenge.expiresAt).seconds
        if (ttl < 1) return null
        val token = secrets.open(challenge.id, "pending-token", checkNotNull(challenge.tokenCiphertext))
        val nonce = secrets.open(challenge.id, "challenge-nonce", checkNotNull(challenge.nonceCiphertext))
        return DeviceChallengeMessage(token, row.id, challenge.id, row.generation, nonce, row.platform, challenge.expiresAt, ttl)
    }

    /** 만료된 확인 자료는 현재 상태를 다시 확인한 뒤 암호문을 제거한다. */
    private fun expireOne() {
        work {
            val id = repository.expiring(receipts.time()) ?: return@work
            val observed = repository.challenge(id) ?: return@work
            if (!accounts.lockActor(observed.user)) return@work
            if (repository.lock(observed.installation)[observed.installation] == null) return@work
            val challenge = repository.challenge(id, lock = true) ?: return@work
            val now = receipts.time()
            if (challenge.expiresAt <= now && repository.finishChallenge(id, "expired")) outbox.suppress(id, now)
        }
    }

    /** 접수 이전의 준비 실패도 같은 작업에서 제한적으로 복구한다. */
    private fun retry(claim: DeviceChallengeClaim, failure: String) {
        work {
            val now = receipts.time()
            val next = now.plusSeconds(backoff(claim))
            val expires = repository.challenge(claim.challenge)?.expiresAt
            if (claim.attempts < 8 && expires != null && next < expires) {
                outbox.finish(claim, "pending", now, next, failure)
            } else {
                outbox.finish(claim, "quarantined", now, null, failure)
            }
        }
    }

    /** 대기 시간을 제한하여 동일 challenge의 기술 기한을 나누어 사용한다. */
    private fun backoff(claim: DeviceChallengeClaim): Long = (1L shl claim.attempts.coerceAtMost(6)).coerceAtMost(60)

    /** JDBC 소유 상태만 짧은 거래에서 확정한다. */
    private fun <T> work(action: () -> T): T? = database(true) { transaction.execute { action() } }
}

/** 명시적으로 켠 로컬 검증 설정에서만 스케줄러를 실행한다. */
@Component
@Profile("local", "test")
@ConditionalOnProperty(prefix = "app.notification-device", name = ["run-local-challenge-worker"], havingValue = "true")
internal class LocalDeviceChallengeScheduler(private val delivery: DeviceChallengeDelivery) {
    /** 한 tick에서 푸시 소유 확인 작업 한 건을 처리한다. */
    @Scheduled(fixedDelay = 1000)
    fun tick() {
        delivery.dispatchNext()
    }
}
