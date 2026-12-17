package dev.ccsrasec.posterminal.data.remote

import java.time.Clock
import java.time.Duration
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

/** `Retry-After` aceita segundos ou uma data HTTP (RFC 9110); valor inválido ou no passado vira null. */
internal class RetryAfterParser(
    private val clock: Clock,
) {
    fun parse(header: String?): Duration? {
        val value = header?.trim().orEmpty()
        if (value.isEmpty()) return null
        value.toLongOrNull()?.let { seconds -> return if (seconds >= 0) Duration.ofSeconds(seconds) else null }
        return try {
            val date = ZonedDateTime.parse(value, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant()
            Duration.between(clock.instant(), date).takeIf { !it.isNegative }
        } catch (_: DateTimeParseException) {
            null
        }
    }
}
