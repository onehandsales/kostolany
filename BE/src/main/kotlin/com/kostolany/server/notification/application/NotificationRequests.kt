package com.kostolany.server.notification.application

import com.kostolany.server.account.application.AccountAccess
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.RetryHint
import com.kostolany.server.shared.application.AccountMinuteQuota
import com.kostolany.server.shared.application.VerifiedIdentity
import com.kostolany.server.shared.application.database
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Component
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.TransactionDefinition
import org.springframework.transaction.support.TransactionTemplate
import java.time.Clock
import java.util.UUID

/** 알림 API가 동일한 계정별 호출 예산과 읽기·쓰기 거래 경계를 사용하게 한다. */
@Component
internal class NotificationRequests(private val accounts: AccountAccess, clock: Clock, manager: PlatformTransactionManager) {
    private val snapshot = TransactionTemplate(manager).apply {
        isReadOnly = true
        isolationLevel = TransactionDefinition.ISOLATION_REPEATABLE_READ
    }
    private val write = TransactionTemplate(manager).apply {
        isolationLevel = TransactionDefinition.ISOLATION_READ_COMMITTED
        timeout = 5
    }
    private val reads = AccountMinuteQuota(clock, 120, "잠시 후 알림을 다시 확인해 주세요.")
    private val writes = AccountMinuteQuota(clock, 60, "잠시 후 알림 변경 결과를 다시 확인해 주세요.")

    private val registrationWrites = AccountMinuteQuota(clock, 10, "잠시 후 기기 연결을 다시 확인해 주세요.")

    /** 재시도마다 권한과 읽기 스냅샷을 다시 얻고 같은 계정의 요청 예산은 한 번 차감한다. */
    fun <T : Any> read(identity: VerifiedIdentity, unavailable: String, action: (UUID) -> T): T {
        var admittedActor: UUID? = null
        return try {
            database(false) {
                checkNotNull(
                    snapshot.execute {
                        val actor = accounts.require(identity.authSubject).id
                        if (actor != admittedActor) {
                            reads.acquire(actor)
                            admittedActor = actor
                        }
                        action(actor)
                    },
                )
            }
        } catch (failure: ApiFailure) {
            if (failure.code !in setOf("WRITE_RETRY_REQUIRED", "FILTER_UNAVAILABLE")) throw failure
            throw ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, "READ_UNAVAILABLE", unavailable, RetryHint.LATER, cause = failure)
        }
    }

    /** 호출을 한 번 승인한 뒤 명령 전체를 새 거래에서 제한적으로 재시도한다. */
    fun <T : Any> write(identity: VerifiedIdentity, action: (UUID) -> T): T = executeWrite(identity, false, { false }, action)

    /** 설치의 유일 키 경합도 같은 전체 거래 재시도 예산을 사용한다. */
    fun <T : Any> deviceWrite(identity: VerifiedIdentity, registration: Boolean, action: (UUID) -> T): T = executeWrite(identity, registration, { it is DeviceStateChanged }, action)

    /** HTTP 요청에만 예산을 차감하고 각 DB 시도에서 새 거래를 연다. */
    private fun <T : Any> executeWrite(identity: VerifiedIdentity, registration: Boolean, retryContention: (Exception) -> Boolean, action: (UUID) -> T): T {
        val actor = database(true) { accounts.require(identity.authSubject).id }
        writes.acquire(actor)
        if (registration) registrationWrites.acquire(actor)
        return database(RetryHint.SAME_OPERATION, retryContention) { checkNotNull(write.execute { action(actor) }) }
    }
}
