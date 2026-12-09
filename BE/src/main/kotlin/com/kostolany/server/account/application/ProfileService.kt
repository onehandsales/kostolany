package com.kostolany.server.account.application
import com.kostolany.server.account.domain.ProfileSnapshot
import com.kostolany.server.account.domain.ProfileText
import com.kostolany.server.shared.application.database
import org.springframework.stereotype.Service
import java.util.UUID

/** 프로필의 정적 입력 검증을 잠금과 가변 사진 상태 검증보다 먼저 수행한다. */
@Service
class ProfileService(private val accounts: AccountTransactions, private val mutations: AccountMutations) {
    /** 초기화된 본인의 프로필만 읽고 실패를 기본값으로 치환하지 않는다. */
    fun read(subject: UUID): ProfileSnapshot = database(false) { accounts.profile(subject) }

    /** FE와 같은 정규화·대명사 순서를 지문과 저장에 함께 사용한다. */
    fun save(subject: UUID, operation: UUID, expected: Long, name: String, bio: String, pronouns: List<String>, photo: UUID?): AccountWriteResult<ProfileSnapshot> {
        if (expected !in 1..9007199254740991L) invalid("/expectedVersion")
        val normalizedName = ProfileText.name(name)
        val normalizedBio = ProfileText.bio(bio)
        if (!ProfileText.valid(normalizedName, 1, 50)) invalid("/name", if (normalizedName.isEmpty()) "REQUIRED" else "INVALID_VALUE")
        if (!ProfileText.valid(normalizedBio, 0, 160)) invalid("/bio")
        if (pronouns.size > 4 || pronouns.any { it !in ProfileText.pronounValues }) invalid("/pronouns")
        if (pronouns.distinct().size != pronouns.size) invalid("/pronouns", "DUPLICATE")
        return database(true) { mutations.profile(subject, operation, expected, normalizedName, normalizedBio, pronouns, photo) }
    }
}
