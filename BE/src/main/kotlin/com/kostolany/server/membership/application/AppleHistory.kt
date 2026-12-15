package com.kostolany.server.membership.application

import java.time.Instant

/** 한 페이지의 서명 통지는 현재 자격과 별개인 수신 증거로만 사용한다. */
internal class AppleNotificationPage(val signals: List<ProviderSignal>, val cursor: String?, val more: Boolean)

/** 과거 거래의 서명 사실은 현재 구독을 덮지 않는 원본 보충에 사용한다. */
internal class AppleHistoricalTransaction(val key: String, val buyer: String?, val item: VerifiedStoreItem, val signedAt: Instant)

/** 마지막 revision도 보존하여 같은 조회 조건의 다음 변경분을 이어서 읽는다. */
internal class AppleTransactionPage(val transactions: List<AppleHistoricalTransaction>, val cursor: String, val more: Boolean)
