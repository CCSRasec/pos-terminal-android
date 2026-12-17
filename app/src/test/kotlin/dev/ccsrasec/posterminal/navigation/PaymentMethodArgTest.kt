package dev.ccsrasec.posterminal.navigation

import dev.ccsrasec.posterminal.domain.payment.PaymentMethod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class PaymentMethodArgTest {
    @Test
    fun `ida e volta de todas as formas de pagamento`() {
        listOf(
            PaymentMethod.Debit,
            PaymentMethod.CreditFull,
            PaymentMethod.CreditInstallments(2),
            PaymentMethod.CreditInstallments(12),
        ).forEach { method ->
            val (code, installments) = PaymentMethodArg.encode(method)
            assertEquals(method, PaymentMethodArg.decode(code, installments))
        }
    }

    @Test
    fun `codigo desconhecido falha`() {
        assertThrows(IllegalArgumentException::class.java) { PaymentMethodArg.decode("pix", 1) }
    }
}
