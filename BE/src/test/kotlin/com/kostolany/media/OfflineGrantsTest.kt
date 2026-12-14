package com.kostolany.media

import com.kostolany.server.media.infrastructure.OfflineGrantProperties
import com.kostolany.server.media.infrastructure.OfflineGrants
import com.nimbusds.jose.jwk.Curve
import com.nimbusds.jose.jwk.ECKey
import com.nimbusds.jose.jwk.gen.ECKeyGenerator
import org.junit.jupiter.api.Assertions.assertDoesNotThrow
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

/** 오프라인 발급 키의 공개 부분과 비공개 부분을 배포 시 함께 검사한다. */
class OfflineGrantsTest {
    /** 정상 키와 회전 전 공개 키는 허용하고 실제 서명이 맞지 않는 설정은 거절한다. */
    @Test
    fun signingConfigurationRequiresMatchingPublicKey() {
        val issuer = "https://offline.example.test"
        val current = ECKeyGenerator(Curve.P_256).keyID("current").generate()
        val previous = ECKeyGenerator(Curve.P_256).keyID("previous").generate()
        assertDoesNotThrow {
            OfflineGrants(OfflineGrantProperties(issuer, current.toJSONString(), listOf(previous.toPublicJWK().toJSONString())))
        }
        val mismatched = ECKey.Builder(Curve.P_256, current.x, current.y).d(previous.d).keyID(current.keyID).build()
        val failure = assertThrows(IllegalArgumentException::class.java) {
            OfflineGrants(OfflineGrantProperties(issuer, mismatched.toJSONString()))
        }
        assertEquals("app.offline-grants key invalid", failure.message)
    }
}
