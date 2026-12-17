package dev.ccsrasec.posterminal.feature.amount

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.ccsrasec.posterminal.domain.money.Money
import dev.ccsrasec.posterminal.domain.payment.AmountPolicy
import dev.ccsrasec.posterminal.domain.payment.AmountValidation
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class AmountUiState(
    val amount: Money = Money.ZERO,
    val validation: AmountValidation = AmountPolicy.validate(Money.ZERO),
) {
    val canContinue: Boolean get() = validation == AmountValidation.Valid

    /** Valor zerado não é erro, é só o estado inicial: a mensagem aparece depois do primeiro dígito. */
    val showValidationError: Boolean get() = amount != Money.ZERO && !canContinue
}

/**
 * Entrada estilo maquininha: cada dígito empurra os anteriores para a esquerda,
 * então "1", "2", "5" vira R$ 1,25. O valor nunca passa por texto com vírgula nem por Double.
 */
@HiltViewModel
class AmountViewModel
    @Inject
    constructor(
        private val savedStateHandle: SavedStateHandle,
    ) : ViewModel() {
        private val cents = savedStateHandle.getStateFlow(KEY_CENTS, 0L)

        val uiState: StateFlow<AmountUiState> =
            cents
                .map(::stateFor)
                .stateIn(viewModelScope, SharingStarted.Eagerly, stateFor(cents.value))

        fun onDigit(digit: Int) {
            require(digit in 0..9) { "Not a digit: $digit" }
            val current = cents.value
            if (current.toString().length >= MAX_DIGITS) return
            savedStateHandle[KEY_CENTS] = current * 10 + digit
        }

        fun onBackspace() {
            savedStateHandle[KEY_CENTS] = cents.value / 10
        }

        fun onClear() {
            savedStateHandle[KEY_CENTS] = 0L
        }

        private fun stateFor(value: Long): AmountUiState {
            val money = Money(value)
            return AmountUiState(money, AmountPolicy.validate(money))
        }

        companion object {
            const val MAX_DIGITS = 9
            private const val KEY_CENTS = "amount_cents"
        }
    }
