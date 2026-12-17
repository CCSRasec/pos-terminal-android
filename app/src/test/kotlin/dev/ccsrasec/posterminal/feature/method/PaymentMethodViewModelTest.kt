package dev.ccsrasec.posterminal.feature.method

import androidx.lifecycle.SavedStateHandle
import dev.ccsrasec.posterminal.domain.money.Money
import dev.ccsrasec.posterminal.domain.payment.PaymentMethod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PaymentMethodViewModelTest {
    private fun viewModel(cents: Long) =
        PaymentMethodViewModel(
            SavedStateHandle(
                mapOf(
                    PaymentMethodViewModel.ARG_AMOUNT to cents,
                ),
            ),
        )

    @Test
    fun `lista de 2 a 12 parcelas com valores calculados`() {
        val state = viewModel(10_000).uiState.value
        assertEquals((2..12).toList(), state.installmentOptions.map { it.count })
        val three = state.installmentOptions.first { it.count == 3 }
        assertEquals(Money(3_334), three.first)
        assertEquals(Money(3_333), three.others)
        assertFalse(three.isEven)
        assertEquals(PaymentMethod.CreditInstallments(3), three.method)
        assertTrue(state.installmentOptions.first { it.count == 2 }.isEven)
    }

    @Test
    fun `limita as parcelas pela parcela minima`() {
        assertEquals(
            listOf(2, 3),
            viewModel(1_500)
                .uiState.value.installmentOptions
                .map { it.count },
        )
    }

    @Test
    fun `abaixo de 10 reais nao oferece parcelamento`() {
        val state = viewModel(999).uiState.value
        assertFalse(state.installmentsAvailable)
        assertEquals(Money(1_000), state.minimumForInstallments)
    }
}
