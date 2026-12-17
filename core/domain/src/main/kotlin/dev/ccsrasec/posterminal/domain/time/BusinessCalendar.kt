package dev.ccsrasec.posterminal.domain.time

import java.time.Instant
import java.time.ZoneId

/**
 * Tudo é gravado em UTC; o "dia" de negócio (histórico, prazo de estorno, comprovante)
 * segue o fuso do estabelecimento, que é injetado.
 */
class BusinessCalendar(
    val zone: ZoneId,
) {
    fun dayBounds(instant: Instant): ClosedRange<Instant> {
        val date = instant.atZone(zone).toLocalDate()
        val start = date.atStartOfDay(zone).toInstant()
        val endExclusive = date.plusDays(1).atStartOfDay(zone).toInstant()
        return start..endExclusive.minusNanos(1)
    }

    fun isSameDay(
        a: Instant,
        b: Instant,
    ): Boolean = a.atZone(zone).toLocalDate() == b.atZone(zone).toLocalDate()
}
