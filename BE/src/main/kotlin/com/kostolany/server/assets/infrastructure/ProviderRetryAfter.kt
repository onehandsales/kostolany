package com.kostolany.server.assets.infrastructure

import java.net.http.HttpHeaders
import java.time.Duration
import java.time.Instant
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

/** 공급자의 유효한 초 또는 HTTP-date를 지연 하한을 보존하는 정수 초로 변환한다. */
internal fun providerRetryAfter(headers: HttpHeaders, now: Instant): Long? {
    val value = headers.allValues("Retry-After").singleOrNull()?.trim() ?: return null
    if (value.isNotEmpty() && value.all { it in '0'..'9' }) return value.toLongOrNull()?.coerceAtLeast(1)
    return try {
        val time = ZonedDateTime.parse(value, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant()
        val wait = Duration.between(now, time)
        (wait.seconds + if (wait.nano > 0) 1 else 0).coerceAtLeast(1)
    } catch (_: DateTimeParseException) {
        null
    }
}
