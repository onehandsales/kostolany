package com.kostolany.server.notification.application

import com.fasterxml.jackson.databind.json.JsonMapper
import com.kostolany.server.account.application.AccountAccess
import com.kostolany.server.notification.infrastructure.DeviceChallengeOutbox
import com.kostolany.server.notification.infrastructure.DeviceRegistrationRepository
import com.kostolany.server.notification.infrastructure.DeviceSecrets
import com.kostolany.server.notification.infrastructure.NotificationCommand
import com.kostolany.server.notification.infrastructure.NotificationReceipt
import com.kostolany.server.notification.infrastructure.NotificationRepository
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.application.VerifiedIdentity
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import java.security.MessageDigest
import java.time.Instant
import java.util.HexFormat
import java.util.UUID

/** 기기 결속을 판정하는 현재 앱 계정과 검증된 Auth 세션이다. */
internal class DeviceActor(val user: UUID, val session: UUID)

/** 계정·설치·도전·최소 작업 표식을 같은 거래에서 전이한다. */
@Service
internal class DeviceRegistrations(
    private val accounts: AccountAccess,
    private val requests: NotificationRequests,
    private val repository: DeviceRegistrationRepository,
    private val receipts: NotificationRepository,
    private val outbox: DeviceChallengeOutbox,
    private val secrets: DeviceSecrets,
) {
    private val mapper = JsonMapper.builder().build()

    /** 본인 세션에서 복구할 수 있는 참조만 동일 읽기 스냅샷으로 제공한다. */
    fun get(identity: VerifiedIdentity, id: UUID, proof: ByteArray): DeviceRegistration = requests.read(identity, "기기 연결을 확인할 수 없어요.") { actor ->
        val row = repository.find(id) ?: missing()
        verify(row, proof)
        view(row, DeviceActor(actor, identity.sessionId), receipts.time())
    }

    /** 최초 또는 더 높은 세대의 OS 관찰을 접수하고 신규 토큰은 확인 대기에 둔다. */
    fun register(identity: VerifiedIdentity, id: UUID, proof: ByteArray, input: RegisterDevice): DeviceWrite = requests.deviceWrite(identity, registration = true) { actor ->
        val owner = DeviceActor(actor, identity.sessionId)
        val command = NotificationCommand.DEVICE_SET
        val digest = input.providerToken?.let { secrets.tokenDigest(input.environment, it) }
        val fingerprint = fingerprint(
            command,
            id,
            owner,
            mapOf(
                "registrationGeneration" to input.registrationGeneration,
                "platform" to input.platform,
                "environment" to input.environment,
                "permission" to input.permission,
                "tokenDigest" to digest?.let { HexFormat.of().formatHex(it) },
            ),
        )
        replay(owner, id, proof, command, input.operationId, fingerprint)?.let { return@deviceWrite it }
        lockActor(identity, owner)
        replay(owner, id, proof, command, input.operationId, fingerprint)?.let { return@deviceWrite it }
        val before = repository.lock(id)[id]
        if (before != null) {
            verify(before, proof)
            if (input.registrationGeneration <= before.generation) registrationStale()
        }
        if (input.environment != secrets.environment()) registrationStale()
        val dbNow = receipts.time()
        val now = time(dbNow, before)
        val verified = before?.state == "active" && before.environment == input.environment && digest != null && MessageDigest.isEqual(before.tokenDigest, digest)
        val state = when {
            digest == null -> "unbound"
            verified -> "active"
            else -> "pending"
        }
        val digestOfProof = secrets.proof(id, proof)
        val row = DeviceInstallation(
            id, digestOfProof.digest, digestOfProof.version, input.registrationGeneration, owner.user.takeUnless { state == "unbound" },
            owner.session.takeUnless { state == "unbound" }, input.platform, input.environment, digest.takeIf { verified },
            before?.tokenCiphertext?.takeIf { verified }, before?.tokenKeyVersion?.takeIf { verified }, input.permission, state,
            before?.let { nextDeviceVersion(it.version) } ?: 1L, now, now,
        )
        if (before == null) {
            repository.insert(row)
        } else {
            repository.save(before, row)
            supersede(row.id, now)
        }
        val challenge = if (state == "pending") createChallenge(row, owner, checkNotNull(digest), checkNotNull(input.providerToken), dbNow) else null
        val kind = if (challenge != null) NotificationCommand.DEVICE_PENDING else command
        receipts.recordReceipt(owner.user, kind, input.operationId, row.id, fingerprint, row.version, now, result = challenge ?: row.id)
        DeviceWrite(input.operationId, row.version, false, view(row, owner, dbNow))
    }

    /** 유효한 도전 응답과 원본 결속을 잠금 아래 다시 검사해 토큰의 활성 소유자를 변경한다. */
    fun confirm(identity: VerifiedIdentity, id: UUID, proof: ByteArray, input: ConfirmDevice): DeviceWrite = requests.deviceWrite(identity, registration = true) { actor ->
        val owner = DeviceActor(actor, identity.sessionId)
        val command = NotificationCommand.DEVICE_CONFIRM
        val nonceDigest = secrets.nonceDigest(input.nonce)
        val fingerprint = fingerprint(
            command,
            id,
            owner,
            mapOf("registrationGeneration" to input.registrationGeneration, "challengeId" to input.challengeId, "nonceDigest" to HexFormat.of().formatHex(nonceDigest)),
        )
        replay(owner, id, proof, command, input.operationId, fingerprint)?.let { return@deviceWrite it }
        lockActor(identity, owner)
        replay(owner, id, proof, command, input.operationId, fingerprint)?.let { return@deviceWrite it }
        val observed = repository.find(id) ?: missing()
        verify(observed, proof)
        if (observed.generation != input.registrationGeneration) registrationStale()
        val candidate = repository.challenge(input.challengeId)?.takeIf { it.installation == id } ?: invalidDeviceChallenge()
        validateChallenge(candidate, owner, input, nonceDigest)
        val previous = repository.tokenOwner(observed.environment, candidate.tokenDigest)
        val locked = repository.lock(id, previous)
        val row = locked[id] ?: missing()
        verify(row, proof)
        if (row.generation != input.registrationGeneration || row.user != owner.user || row.session != owner.session || row.environment != secrets.environment()) registrationStale()
        val challenge = repository.challenge(input.challengeId, lock = true) ?: invalidDeviceChallenge()
        validateChallenge(challenge, owner, input, nonceDigest)
        val dbNow = receipts.time()
        val now = time(dbNow, row, previous?.let(locked::get))
        val next = when {
            challenge.state == "confirmed" && row.state == "active" && MessageDigest.isEqual(row.tokenDigest, challenge.tokenDigest) -> row
            challenge.state == "pending" && row.state == "pending" && dbNow < challenge.expiresAt ->
                activate(row, owner, challenge, locked, now)
            else -> invalidDeviceChallenge()
        }
        receipts.recordReceipt(owner.user, command, input.operationId, row.id, fingerprint, next.version, now)
        DeviceWrite(input.operationId, next.version, false, view(next, owner, dbNow))
    }

    /** 현재 소유 계정과 세션의 세대에만 명시 해제를 적용한다. */
    fun remove(identity: VerifiedIdentity, id: UUID, proof: ByteArray, input: RemoveDevice): DeviceWrite = requests.deviceWrite(identity, registration = false) { actor ->
        val owner = DeviceActor(actor, identity.sessionId)
        val command = NotificationCommand.DEVICE_REMOVE
        val fingerprint = fingerprint(command, id, owner, mapOf("expectedRegistrationGeneration" to input.expectedGeneration, "registrationGeneration" to input.generation))
        replay(owner, id, proof, command, input.operationId, fingerprint)?.let { return@deviceWrite it }
        lockActor(identity, owner)
        replay(owner, id, proof, command, input.operationId, fingerprint)?.let { return@deviceWrite it }
        val before = repository.lock(id)[id] ?: missing()
        verify(before, proof)
        if (before.user != owner.user || before.session != owner.session || before.generation != input.expectedGeneration || input.generation <= before.generation || before.environment != secrets.environment()) registrationStale()
        val now = time(receipts.time(), before)
        val next = cleared(before, "unbound", input.generation, now)
        repository.save(before, next)
        supersede(id, now)
        receipts.recordReceipt(owner.user, command, input.operationId, id, fingerprint, next.version, now)
        DeviceWrite(input.operationId, next.version, false, view(next, owner, now))
    }

    /** 새 활성 소유자와 이전 토큰 연결의 무효화를 하나의 거래에서 처리한다. */
    private fun activate(row: DeviceInstallation, owner: DeviceActor, challenge: DeviceChallengeRecord, locked: Map<UUID, DeviceInstallation>, now: Instant): DeviceInstallation {
        val incumbent = repository.tokenOwner(row.environment, challenge.tokenDigest)
        if (incumbent != null && incumbent != row.id && incumbent !in locked) throw DeviceStateChanged()
        val token = secrets.open(challenge.id, "pending-token", checkNotNull(challenge.tokenCiphertext))
        check(MessageDigest.isEqual(challenge.tokenDigest, secrets.tokenDigest(row.environment, token)))
        val stored = secrets.seal(row.id, "active-token", token)
        val next = row.copy(
            user = owner.user,
            session = owner.session,
            tokenDigest = challenge.tokenDigest,
            tokenCiphertext = stored.bytes,
            tokenKeyVersion = stored.version,
            state = "active",
            version = nextDeviceVersion(row.version),
            updatedAt = now,
        )
        if (incumbent != null && incumbent != row.id) {
            val old = locked.getValue(incumbent)
            repository.save(old, cleared(old, "invalid", nextDeviceVersion(old.generation), now))
            supersede(old.id, now)
        }
        repository.save(row, next)
        check(repository.finishChallenge(challenge.id, "confirmed"))
        outbox.suppress(challenge.id, now)
        return next
    }

    /** 세대와 proof 보호는 유지하고 새 연결에 사용될 수신 목적지만 제거한다. */
    private fun cleared(row: DeviceInstallation, state: String, generation: Long, now: Instant): DeviceInstallation = row.copy(
        generation = generation, user = null, session = null, tokenDigest = null,
        tokenCiphertext = null, tokenKeyVersion = null, state = state, version = nextDeviceVersion(row.version), updatedAt = now,
    )

    /** 암호화한 대기 자료와 검증 전송 참조를 동시에 적재한다. */
    private fun createChallenge(row: DeviceInstallation, owner: DeviceActor, digest: ByteArray, token: String, time: Instant): UUID {
        val id = UUID.randomUUID()
        val nonce = secrets.nonce()
        val challenge = DeviceChallengeRecord(
            id, row.id, owner.user, owner.session, row.generation, digest, secrets.seal(id, "pending-token", token).bytes,
            secrets.nonceDigest(nonce), secrets.seal(id, "challenge-nonce", nonce).bytes, time.plusSeconds(600), "pending", time,
        )
        repository.insertChallenge(challenge)
        outbox.enqueue(challenge, row.version)
        return id
    }

    /** 현재의 계정·세션·세대와 실제로 수신한 난수를 결속한다. */
    private fun validateChallenge(challenge: DeviceChallengeRecord, owner: DeviceActor, input: ConfirmDevice, nonce: ByteArray) {
        if (challenge.user != owner.user || challenge.session != owner.session || challenge.generation != input.registrationGeneration ||
            !MessageDigest.isEqual(challenge.nonceDigest, nonce)
        ) {
            invalidDeviceChallenge()
        }
    }

    /** 확정 명령은 증거와 현재 설치를 대조한 뒤 쓰기 잠금 없이 복구한다. */
    private fun replay(owner: DeviceActor, id: UUID, proof: ByteArray, command: NotificationCommand, operation: UUID, fingerprint: ByteArray): DeviceWrite? {
        val row = repository.find(id)
        if (row == null && command != NotificationCommand.DEVICE_SET) missing()
        row?.let { verify(it, proof) }
        val recorded = receipts.receipt(owner.user, command, operation) ?: return null
        if (row == null) operationConflict()
        return replay(owner, row, operation, fingerprint, recorded)
    }

    /** 동일 명령의 적용시점 버전과 현재 수신 상태를 분리한다. */
    private fun replay(owner: DeviceActor, row: DeviceInstallation, operation: UUID, fingerprint: ByteArray, recorded: NotificationReceipt): DeviceWrite {
        if (recorded.target != row.id || !MessageDigest.isEqual(recorded.fingerprint, fingerprint)) operationConflict()
        // 최초 receipt 조회와 설치 조회 사이에 기존 명령이 커밋될 수 있으므로 최신 커밋값을 다시 읽는다.
        val current = checkNotNull(repository.find(row.id))
        check(current.version >= recorded.version)
        return DeviceWrite(operation, recorded.version, true, view(current, owner, receipts.time()))
    }

    /** 설치/proof를 최초 확인한 계정만 현재 상태의 쓰기 잠금을 획득한다. */
    private fun lockActor(identity: VerifiedIdentity, owner: DeviceActor) {
        check(accounts.require(identity.authSubject, lock = true).id == owner.user)
    }

    /** 한 번 결속된 설치 ID는 등록으로 proof를 우회할 수 없다. */
    private fun verify(row: DeviceInstallation, proof: ByteArray) {
        if (!secrets.verifiesProof(row.id, row.proofKeyVersion, proof, row.proofDigest)) invalidInstallationProof()
    }

    /** 대기 도전과 관련 작업을 함께 취소해 지연 전송을 차단한다. */
    private fun supersede(id: UUID, time: Instant) {
        repository.supersede(id)?.let { outbox.suppress(it, time) }
    }

    /** 잠금 뒤 읽은 DB 시각이 두 설치의 과거 승인 시각보다 역행하지 않게 한다. */
    private fun time(dbNow: Instant, before: DeviceInstallation?, previous: DeviceInstallation? = null): Instant = maxOf(dbNow, before?.updatedAt ?: Instant.MIN, previous?.updatedAt ?: Instant.MIN)

    /** 타인 자료와 이전 세션의 challenge를 가리고 현재 유효한 발송 자격만 계산한다. */
    private fun view(row: DeviceInstallation, owner: DeviceActor, now: Instant): DeviceRegistration {
        val belongs = row.user == owner.user && row.state in setOf("pending", "active")
        val sessionMatches = belongs && row.session == owner.session && row.environment == secrets.environment()
        val challenge = if (sessionMatches && row.state == "pending") repository.visibleChallenge(row.id, row.generation, owner.user, owner.session, now) else null
        return DeviceRegistration(
            row.id,
            row.generation,
            row.version,
            row.state,
            belongs,
            sessionMatches && row.state == "active" && row.permission == "granted",
            row.permission,
            challenge?.let { DeviceChallengeView(it.first, it.second) },
        )
    }

    /** 정규 입력과 세션의 차이를 같은 명령 ID의 충돌 판정에 사용한다. */
    private fun fingerprint(command: NotificationCommand, installation: UUID, owner: DeviceActor, values: Map<String, Any?>): ByteArray {
        val normalized = (values + mapOf("commandKind" to command.key, "targetId" to installation, "session" to owner.session)).toSortedMap()
        return MessageDigest.getInstance("SHA-256").digest(mapper.writeValueAsBytes(normalized))
    }

    /** 다른 명령의 식별자를 새 연결에 쓰지 않는다. */
    private fun operationConflict(): Nothing = throw ApiFailure(HttpStatus.CONFLICT, "OPERATION_CONFLICT", "이미 다른 기기 연결 요청에 사용한 식별자예요.")

    /** 등록되지 않은 설치는 비밀 검증이나 소유 정황을 포함하지 않는다. */
    private fun missing(): Nothing = throw ApiFailure(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", "기기 연결을 찾을 수 없어요.")
}
