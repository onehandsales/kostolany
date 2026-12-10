package com.kostolany.server.library.application
import com.kostolany.server.library.domain.ListNames
import com.kostolany.server.library.infrastructure.ListMutationRepository
import com.kostolany.server.shared.api.queryInvalid
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID
/** 생성 입력의 표시 문자열과 비교 키를 하나의 정규 결과로 전달한다. */
data class NewListName(val name: String, val key: String, val description: String)

/** 성공 표식은 원문 대신 결과 참조와 승인 버전만 보존한다. */
data class ListReceipt(val fingerprint: ByteArray, val version: Long, val target: UUID, val result: UUID?, val resultKind: String?)

/** 목록 원본의 변경은 library가 소유하고 조율 서비스의 동일 거래에만 참여한다. */
@Service
@Transactional(propagation = Propagation.MANDATORY)
class ListMutations(private val repository: ListMutationRepository) {
    /** 본인의 저장 관계만 조회하고 명령에서는 목록 다음 순서로 잠근다. */
    fun savedRelation(actor: UUID, list: UUID, lock: Boolean = false): SavedListRecord? = repository.savedRelation(actor, list, lock)

    /** 목록 공개 세대와 관계 기대 버전 확인 후 같은 거래에서 저장 표식을 갱신한다. */
    fun saveRelation(actor: UUID, list: UUID, before: SavedListRecord?, active: Boolean, epoch: Long?, at: Instant): SavedListRecord = repository.saveRelation(actor, list, before, active, epoch, at)

    /** 정규 메모는 바이트 한도 검사 후 공백만 비우고 나머지 공백과 줄바꿈을 보존한다. */
    fun normalizeNote(rawText: String): String? {
        if (!ListNames.validText(rawText)) queryInvalid("/text")
        val text = ListNames.description(rawText)
        if (text.toByteArray(Charsets.UTF_8).size > 32768) queryInvalid("/text")
        return text.takeUnless { ListNames.blank(it) }
    }

    /** 항목 메모와 독립 버전을 갱신하며 구성과 수명은 유지한다. */
    fun note(list: UUID, story: UUID, incarnation: UUID, expected: Long, text: String?, changed: Boolean, at: Instant) = repository.note(list, story, incarnation, expected, text, changed, at)

    /** 목록 이름의 예약어와 길이를 검사하고 정규 입력을 공개 계약으로 제공한다. */
    fun normalize(rawName: String, rawDescription: String): NewListName {
        val name = normalizeName(rawName)
        return NewListName(name, ListNames.key(name), normalizeDescription(rawDescription))
    }

    /** 부분 수정에서도 이름의 정규화와 예약어 기준은 생성과 동일하다. */
    fun normalizeName(rawName: String): String {
        if (!ListNames.validText(rawName)) queryInvalid("/name")
        val name = ListNames.name(rawName)
        val key = ListNames.key(name)
        if (ListNames.length(name) !in 1..60 || key in setOf("읽기 목록", "reading list")) queryInvalid("/name")
        return name
    }

    /** 설명의 공백과 줄바꿈을 보존하고 정규화 이후 코드 포인트 한도를 검사한다. */
    fun normalizeDescription(rawDescription: String): String {
        if (!ListNames.validText(rawDescription)) queryInvalid("/description")
        val description = ListNames.description(rawDescription)
        if (ListNames.length(description) > 280) queryInvalid("/description")
        return description
    }

    /** 잠근 목록의 메타데이터만 바꾸며 동일 소유자 이름 충돌은 명시적으로 반환한다. */
    fun edit(list: UUID, name: String, description: String, changed: Boolean, at: Instant): Boolean = repository.edit(list, name, ListNames.key(name), description, changed, at)

    /** 공개 철회는 saver 원문 대신 목록의 공개 세대를 증가시킨다. */
    fun visibility(list: UUID, visibility: String, revoke: Boolean, changed: Boolean, at: Instant) = repository.visibility(list, visibility, revoke, changed, at)

    /** 삭제는 최소 목록 표식과 과거 결과를 남기고 항목·복구 원문만 정리한다. */
    fun delete(list: UUID, at: Instant) = repository.delete(list, at)

    /** actor와 명령 종류에 결속된 최소 성공 표식을 읽는다. */
    fun receipt(actor: UUID, kind: String, operation: UUID): ListReceipt? = repository.receipt(actor, kind, operation)

    /** 쓰기 원본과 결과 참조를 같은 거래의 성공 표식에 결속한다. */
    fun receipt(actor: UUID, kind: String, operation: UUID, target: UUID, fingerprint: ByteArray, version: Long, result: UUID?, resultKind: String?, at: Instant) = repository.receipt(actor, kind, operation, target, fingerprint, version, result, resultKind, at)

    /** 소유자 이름 unique를 실제 DB에서 확인하며 충돌 후 실패한 거래를 계속 쓰지 않는다. */
    fun create(actor: UUID, id: UUID, name: String, key: String, description: String, visibility: String, at: Instant): Boolean = repository.create(actor, id, name, key, description, visibility, at)

    /** 필요한 잠금을 얻은 후 밀리초 시각을 기존 원본보다 과거로 내리지 않는다. */
    fun time(floor: Instant = Instant.EPOCH): Instant = repository.time(floor)

    /** 항목 추가는 새 incarnation과 최초 메모 상태를 원본에 기록한다. */
    fun add(list: UUID, story: UUID, incarnation: UUID, position: Int, note: String?, at: Instant) = repository.add(list, story, incarnation, position, note, at)

    /** 제거는 현재 incarnation을 조건으로 하고 실패하면 부분 성공으로 숨기지 않는다. */
    fun remove(list: UUID, story: UUID, incarnation: UUID) = repository.remove(list, story, incarnation)

    /** 같은 단계의 항목 순서를 목록 잠금 아래 연속 위치로 맞춘다. */
    fun positions(list: UUID, ids: List<UUID>) = repository.positions(list, ids)

    /** 메타 버전과 공개 세대는 항목 변경으로 갱신하지 않는다. */
    fun advance(list: UUID, composition: Boolean, at: Instant, changed: Boolean = composition) = repository.advance(list, composition, at, changed)

    /** 새 소속 명령은 이전 제거의 원문을 지우되 복구 완료 표식은 보존한다. */
    fun invalidate(list: UUID, story: UUID) = repository.invalidate(list, story)

    /** 제거 직전의 신뢰 원문을 작업 수명과 함께 기록한다. */
    fun removal(actor: UUID, operation: UUID, fingerprint: ByteArray, scope: UUID, item: ItemRecord, previous: UUID?, next: UUID?, version: Long, at: Instant): UUID = repository.removal(actor, operation, fingerprint, scope, item, previous, next, version, at)

    /** 복구할 제거의 불변 소유권과 현재 소비 상태를 잠금 아래 읽는다. */
    fun removal(id: UUID, lock: Boolean = false): RemovalRecord? = repository.removal(id, lock)

    /** 성공한 복구의 원문은 즉시 정리하고 새 incarnation의 최소 표식만 남긴다. */
    fun restored(id: UUID, incarnation: UUID) = repository.restored(id, incarnation)

    /** 다른 operation의 반복 복구는 최초 복구 승인 버전을 확인하고 재삽입하지 않는다. */
    fun restoredVersion(actor: UUID, list: UUID, incarnation: UUID): Long = repository.restoredVersion(actor, list, incarnation)
}
