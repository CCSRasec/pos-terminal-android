package dev.ccsrasec.posterminal.domain.transaction

import dev.ccsrasec.posterminal.domain.testing.Fixtures
import dev.ccsrasec.posterminal.domain.time.BusinessCalendar
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

class RefundPolicyTest {
    private val policy = RefundPolicy(BusinessCalendar(Fixtures.SAO_PAULO))

    @Test
    fun `aprovada no mesmo dia pode ser estornada`() {
        val sale = Fixtures.approved(at = Fixtures.NOON)
        assertEquals(RefundEligibility.Eligible, policy.eligibility(sale, Fixtures.NOON.plusSeconds(3_600)))
    }

    @Test
    fun `negada nao pode ser estornada`() {
        assertEquals(RefundEligibility.NotApproved, policy.eligibility(Fixtures.declined(), Fixtures.NOON))
    }

    @Test
    fun `estornada informa que ja foi estornada`() {
        val refunded = Fixtures.approved().refund(Fixtures.NOON)
        assertEquals(RefundEligibility.AlreadyRefunded, policy.eligibility(refunded, Fixtures.NOON))
    }

    @Test
    fun `dia e o do fuso da loja, nao o UTC`() {
        // 23:30 em São Paulo já é 02:30 do dia seguinte em UTC.
        val lateSale = Fixtures.approved(at = Instant.parse("2026-12-17T02:30:00Z"))
        val fewMinutesLater = Instant.parse("2026-12-17T02:55:00Z")
        val afterMidnightLocal = Instant.parse("2026-12-17T03:05:00Z")

        assertEquals(RefundEligibility.Eligible, policy.eligibility(lateSale, fewMinutesLater))
        assertEquals(RefundEligibility.DifferentDay, policy.eligibility(lateSale, afterMidnightLocal))
    }

    @Test
    fun `limites do dia sao inclusivos no inicio e exclusivos no fim`() {
        val calendar = BusinessCalendar(Fixtures.SAO_PAULO)
        val bounds = calendar.dayBounds(Fixtures.NOON)
        assertEquals(Instant.parse("2026-12-16T03:00:00Z"), bounds.start)
        assertEquals(Instant.parse("2026-12-17T02:59:59.999999999Z"), bounds.endInclusive)
    }
}
