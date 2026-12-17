package dev.ccsrasec.posterminal.feature.payment

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.ccsrasec.posterminal.domain.money.Money
import dev.ccsrasec.posterminal.domain.payment.PaymentMethod
import dev.ccsrasec.posterminal.domain.receipt.ReceiptFormatter
import dev.ccsrasec.posterminal.domain.transaction.CardInfo
import dev.ccsrasec.posterminal.domain.transaction.DeclineReason
import dev.ccsrasec.posterminal.domain.transaction.TransactionStatus
import dev.ccsrasec.posterminal.domain.usecase.PaymentProgress
import dev.ccsrasec.posterminal.domain.usecase.ProcessPaymentUseCase
import dev.ccsrasec.posterminal.navigation.PaymentMethodArg
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import javax.inject.Inject

sealed interface PaymentUiState {
    val amount: Money

    /** Enquanto o terminal está com o cartão, sair da tela deixaria a venda sem desfecho. */
    val isInProgress: Boolean get() = this is WaitingCard || this is Processing

    data class WaitingCard(
        override val amount: Money,
    ) : PaymentUiState

    data class Processing(
        override val amount: Money,
        val card: CardInfo?,
    ) : PaymentUiState

    data class Approved(
        override val amount: Money,
        val transactionId: String,
        val receipt: String,
    ) : PaymentUiState

    data class Declined(
        override val amount: Money,
        val reason: DeclineReason,
    ) : PaymentUiState

    data class Failed(
        override val amount: Money,
    ) : PaymentUiState
}

@HiltViewModel
class PaymentViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val processPayment: ProcessPaymentUseCase,
        private val receiptFormatter: ReceiptFormatter,
    ) : ViewModel() {
        private val amount = Money(checkNotNull(savedStateHandle.get<Long>(ARG_AMOUNT)))
        private val method: PaymentMethod =
            PaymentMethodArg.decode(
                checkNotNull(savedStateHandle.get<String>(ARG_METHOD)),
                savedStateHandle.get<Int>(ARG_INSTALLMENTS) ?: 1,
            )

        private val _uiState = MutableStateFlow<PaymentUiState>(PaymentUiState.WaitingCard(amount))
        val uiState: StateFlow<PaymentUiState> = _uiState.asStateFlow()

        private var job: Job? = null

        init {
            start()
        }

        fun onRetry() {
            if (_uiState.value.isInProgress) return
            start()
        }

        private fun start() {
            job?.cancel()
            _uiState.value = PaymentUiState.WaitingCard(amount)
            job =
                processPayment(amount, method)
                    .onEach { progress -> _uiState.value = reduce(progress) }
                    .catch { _uiState.value = PaymentUiState.Failed(amount) }
                    .launchIn(viewModelScope)
        }

        private fun reduce(progress: PaymentProgress): PaymentUiState =
            when (progress) {
                PaymentProgress.WaitingCard -> PaymentUiState.WaitingCard(amount)
                is PaymentProgress.CardDetected -> PaymentUiState.Processing(amount, progress.card)
                PaymentProgress.Processing ->
                    PaymentUiState.Processing(amount, (_uiState.value as? PaymentUiState.Processing)?.card)
                is PaymentProgress.Finished -> {
                    val transaction = progress.transaction
                    if (transaction.status == TransactionStatus.APPROVED) {
                        PaymentUiState.Approved(amount, transaction.id, receiptFormatter.customerCopy(transaction))
                    } else {
                        PaymentUiState.Declined(amount, transaction.declineReason ?: DeclineReason.UNKNOWN)
                    }
                }
            }

        companion object {
            const val ARG_AMOUNT = "amountCents"
            const val ARG_METHOD = "method"
            const val ARG_INSTALLMENTS = "installments"
        }
    }
