package dev.ccsrasec.posterminal.feature.amount

import androidx.lifecycle.SavedStateHandle
import dev.ccsrasec.posterminal.domain.money.Money
import dev.ccsrasec.posterminal.domain.payment.AmountValidation
import dev.ccsrasec.posterminal.testing.MainDispatcherRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AmountViewModelTest {
    @get:Rule val mainRule = MainDispatcherRule()

    private val viewModel by lazy { AmountViewModel(SavedStateHandle()) }

    private fun type(vararg digits: Int) = digits.forEach(viewModel::onDigit)

    @Test
    fun `digitos entram pela direita como centavos`() {
        type(1, 2, 5)
        assertEquals(Money(125), viewModel.uiState.value.amount)
        type(0)
        assertEquals(Money(1_250), viewModel.uiState.value.amount)
    }

    @Test
    fun `zero a esquerda nao muda o valor`() {
        type(0, 0, 7)
        assertEquals(Money(7), viewModel.uiState.value.amount)
    }

    @Test
    fun `apagar remove o ultimo digito e limpar zera`() {
        type(1, 2, 3, 4)
        viewModel.onBackspace()
        assertEquals(Money(123), viewModel.uiState.value.amount)
        viewModel.onClear()
        assertEquals(Money.ZERO, viewModel.uiState.value.amount)
    }

    @Test
    fun `ignora digitos depois do limite do visor`() {
        repeat(AmountViewModel.MAX_DIGITS + 3) { viewModel.onDigit(9) }
        assertEquals(Money(999_999_999), viewModel.uiState.value.amount)
    }

    @Test
    fun `so libera continuar dentro dos limites e sem erro no estado inicial`() {
        assertFalse(viewModel.uiState.value.canContinue)
        assertFalse(viewModel.uiState.value.showValidationError)

        type(9, 9)
        assertFalse(viewModel.uiState.value.canContinue)
        assertTrue(viewModel.uiState.value.showValidationError)

        type(0)
        assertTrue(viewModel.uiState.value.canContinue)

        viewModel.onClear()
        type(5, 0, 0, 0, 0, 0, 1)
        assertEquals(AmountValidation.AboveMaximum(Money(5_000_000)), viewModel.uiState.value.validation)
        assertFalse(viewModel.uiState.value.canContinue)
    }

    @Test
    fun `sobrevive a recriacao do processo pelo SavedStateHandle`() {
        val handle = SavedStateHandle()
        AmountViewModel(handle).apply {
            onDigit(4)
            onDigit(2)
        }
        assertEquals(Money(42), AmountViewModel(handle).uiState.value.amount)
    }

    @Test
    fun `recusa o que nao e digito`() {
        assertThrows(IllegalArgumentException::class.java) { viewModel.onDigit(10) }
    }
}
