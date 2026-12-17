package dev.ccsrasec.posterminal.domain.testing

import dev.ccsrasec.posterminal.domain.money.Money
import dev.ccsrasec.posterminal.domain.payment.PaymentMethod
import dev.ccsrasec.posterminal.domain.transaction.DeclineReason
import dev.ccsrasec.posterminal.domain.transaction.Transaction
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

object Fixtures {
    val SAO_PAULO: ZoneId = ZoneId.of("America/Sao_Paulo")

    /** 16/12/2026 12:00 em São Paulo. */
    val NOON: Instant = Instant.parse("2026-12-16T15:00:00Z")

    fun clockAt(instant: Instant): Clock = Clock.fixed(instant, ZoneOffset.UTC)

    fun approved(
        id: String = "tx-1",
        amount: Money = Money(10_000),
        method: PaymentMethod = PaymentMethod.CreditFull,
        at: Instant = NOON,
    ): Transaction =
        Transaction
            .create(id, amount, method, at)
            .startAuthorization(at)
            .approve(at, FakePaymentTerminal.TEST_CARD, "654321", "000042")

    fun declined(
        id: String = "tx-2",
        at: Instant = NOON,
    ): Transaction =
        Transaction
            .create(id, Money(5_000), PaymentMethod.Debit, at)
            .startAuthorization(at)
            .decline(at, DeclineReason.INSUFFICIENT_FUNDS, null)
}
