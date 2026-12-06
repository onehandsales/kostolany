package com.kostolany.server.shared.application

import java.util.UUID

/** 서명 검증을 통과한 Auth 신원과 세션만 표현하며 AppUser·소유권·혜택을 뜻하지 않는다. */
data class VerifiedIdentity(val authSubject: UUID, val sessionId: UUID)
