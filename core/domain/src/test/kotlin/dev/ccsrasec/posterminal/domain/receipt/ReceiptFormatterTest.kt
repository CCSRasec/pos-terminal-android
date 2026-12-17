package dev.ccsrasec.posterminal.domain.receipt

import dev.ccsrasec.posterminal.domain.money.Money
import dev.ccsrasec.posterminal.domain.payment.PaymentMethod
import dev.ccsrasec.posterminal.domain.terminal.TerminalIdentity
import dev.ccsrasec.posterminal.domain.testing.Fixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ReceiptFormatterTest {
    private val formatter =
        ReceiptFormatter(TerminalIdentity("POS00001", "Loja Exemplo"), "Acme Pay", Fixtures.SAO_PAULO)

    @Test
    fun `via do cliente de credito a vista`() {
        val receipt = formatter.customerCopy(Fixtures.approved(amount = Money(12_550)))
        val expected =
            """
            |            ACME PAY
            |         VIA DO CLIENTE
            |--------------------------------
            |LOJA EXEMPLO
            |TERMINAL                POS00001
            |16/12/2026              12:00:00
            |--------------------------------
            |CREDITO A VISTA
            |VISA         **** **** **** 4242
            |VALOR                  R$ 125,50
            |AUT 654321            NSU 000042
            |--------------------------------
            |       TRANSACAO APROVADA
            """.trimMargin()
        assertEquals(expected, receipt)
    }

    @Test
    fun `nenhuma linha passa de 32 colunas`() {
        val receipt =
            formatter.customerCopy(
                Fixtures.approved(amount = Money(5_000_000), method = PaymentMethod.CreditInstallments(12)),
            )
        receipt.lines().forEach { assertTrue("'$it'", it.length <= ReceiptFormatter.WIDTH) }
    }

    @Test
    fun `parcelado com resto mostra a primeira parcela separada`() {
        val receipt =
            formatter.customerCopy(
                Fixtures.approved(amount = Money(10_000), method = PaymentMethod.CreditInstallments(3)),
            )
        assertTrue(receipt.contains("CREDITO PARCELADO 3x"))
        assertTrue(receipt.contains("1x DE                   R$ 33,34"))
        assertTrue(receipt.contains("2x DE                   R$ 33,33"))
    }

    @Test
    fun `parcelado exato mostra uma linha so`() {
        val receipt =
            formatter.customerCopy(
                Fixtures.approved(amount = Money(30_000), method = PaymentMethod.CreditInstallments(3)),
            )
        assertTrue(receipt.contains("3x DE                  R$ 100,00"))
        assertFalse(receipt.contains("1x DE"))
    }

    @Test
    fun `estorno sai com titulo e rodape de estorno`() {
        val refunded = Fixtures.approved().refund(Fixtures.NOON.plusSeconds(60))
        val receipt = formatter.customerCopy(refunded)
        assertTrue(receipt.contains("ESTORNO"))
        assertTrue(receipt.endsWith("TRANSACAO ESTORNADA"))
    }

    @Test
    fun `negada nao tem comprovante`() {
        assertThrows(IllegalArgumentException::class.java) { formatter.customerCopy(Fixtures.declined()) }
    }
}
