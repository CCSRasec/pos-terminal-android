package dev.ccsrasec.posterminal.data.local

import dev.ccsrasec.posterminal.domain.money.Money
import dev.ccsrasec.posterminal.domain.payment.PaymentMethod
import dev.ccsrasec.posterminal.domain.testing.Fixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TransactionMapperTest {
    @Test
    fun `ida e volta preserva todos os campos`() {
        val cases =
            listOf(
                Fixtures.approved(method = PaymentMethod.Debit),
                Fixtures.approved(method = PaymentMethod.CreditFull),
                Fixtures.approved(amount = Money(12_345), method = PaymentMethod.CreditInstallments(7)),
                Fixtures.approved().refund(Fixtures.NOON.plusSeconds(10)),
                Fixtures.declined(),
            )
        cases.forEach { assertEquals(it, it.toEntity().toDomain()) }
    }

    @Test
    fun `entidade guarda so bandeira e ultimos digitos do cartao`() {
        val entity = Fixtures.approved().toEntity()
        assertEquals("VISA", entity.cardBrand)
        assertEquals("4242", entity.cardLastFour)
        assertEquals(10_000L, entity.amountCents)
        assertEquals("CREDIT_FULL", entity.method)
    }

    @Test
    fun `negada sem cartao lido fica sem cartao`() {
        val entity = Fixtures.declined().toEntity()
        assertNull(entity.cardBrand)
        assertNull(entity.toDomain().card)
    }
}
