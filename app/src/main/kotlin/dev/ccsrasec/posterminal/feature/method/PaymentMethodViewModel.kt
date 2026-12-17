package dev.ccsrasec.posterminal.feature.method

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.ccsrasec.posterminal.domain.money.Money
import dev.ccsrasec.posterminal.domain.payment.InstallmentPolicy
import dev.ccsrasec.posterminal.domain.payment.PaymentMethod
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

data class InstallmentOption(
    val count: Int,
    val first: Money,
    val others: Money,
) {
    val isEven: Boolean get() = first == others
    val method: PaymentMethod get() = PaymentMethod.CreditInstallments(count)
}

data class PaymentMethodUiState(
    val amount: Money,
    val installmentOptions: List<InstallmentOption>,
) {
    val installmentsAvailable: Boolean get() = installmentOptions.isNotEmpty()

    /** Menor valor que permite parcelar em 2x respeitando a parcela mínima. */
    val minimumForInstallments: Money
        get() = Money(InstallmentPolicy.MINIMUM_INSTALLMENT.cents * InstallmentPolicy.MIN_INSTALLMENTS)
}

@HiltViewModel
class PaymentMethodViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
    ) : ViewModel() {
        private val amount = Money(checkNotNull(savedStateHandle.get<Long>(ARG_AMOUNT)) { "Missing $ARG_AMOUNT" })

        private val _uiState = MutableStateFlow(PaymentMethodUiState(amount, optionsFor(amount)))
        val uiState: StateFlow<PaymentMethodUiState> = _uiState.asStateFlow()

        private fun optionsFor(amount: Money): List<InstallmentOption> =
            InstallmentPolicy.availableInstallments(amount).map { count ->
                val plan = InstallmentPolicy.split(amount, count)
                InstallmentOption(count, plan.installments.first(), plan.installments.last())
            }

        companion object {
            const val ARG_AMOUNT = "amountCents"
        }
    }
