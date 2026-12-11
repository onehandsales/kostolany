package com.kostolany.server.shared.application
/** 마지막 페이지와 미집계 total을 명시적으로 구분하는 목록 응답이다. */
data class PageResult<T>(val items: List<T>, val nextCursor: String?, val snapshot: String, val total: Long?, val showTotal: Boolean)

/** 페이지 전송값은 조회 의미와 분리하고 limit은 경계에서 검증한다. */
data class PageInput(val limit: Int = 20, val cursor: String? = null)

/** 서명한 마지막 키와 같은 snapshot에서 다음 페이지를 선택하는 최소 후보이다. */
data class PageCandidate<out T>(val key: String, val value: T, val evidence: Any)
