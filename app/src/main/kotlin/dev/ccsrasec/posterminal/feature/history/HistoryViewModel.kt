package dev.ccsrasec.posterminal.feature.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.ccsrasec.posterminal.domain.money.Money
import dev.ccsrasec.posterminal.domain.receipt.ReceiptFormatter
import dev.ccsrasec.posterminal.domain.transaction.DeclineReason
import dev.ccsrasec.posterminal.domain.transaction.RefundEligibility
import dev.ccsrasec.posterminal.domain.transaction.RefundPolicy
import dev.ccsrasec.posterminal.domain.transaction.SyncStatus
import dev.ccsrasec.posterminal.domain.transaction.Transaction
import dev.ccsrasec.posterminal.domain.transaction.TransactionStatus
import dev.ccsrasec.posterminal.domain.usecase.ObserveTodayTransactionsUseCase
import dev.ccsrasec.posterminal.domain.usecase.RefundOutcome
import dev.ccsrasec.posterminal.domain.usecase.RefundTransactionUseCase
import dev.ccsrasec.posterminal.domain.usecase.RetryFailedSyncUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import javax.inject.Inject

data class HistoryItem(
    val transaction: Transaction,
    val canRefund: Boolean,
    val hasReceipt: Boolean,
)

sealed interface HistoryMessage {
    data object RefundApproved : HistoryMessage

    data class RefundDeclined(
        val reason: DeclineReason,
    ) : HistoryMessage

    data class RefundNotAllowed(
        val eligibility: RefundEligibility,
    ) : HistoryMessage

    data object NotFound : HistoryMessage
}

data class HistoryUiState(
    val items: List<HistoryItem> = emptyList(),
    val refundingId: String? = null,
    val receipt: String? = null,
    val message: HistoryMessage? = null,
) {
    val totalApproved: Money
        get() =
            items
                .filter { it.transaction.status == TransactionStatus.APPROVED }
                .fold(Money.ZERO) { acc, item -> acc + item.transaction.amount }

    val pendingSyncCount: Int
        get() =
            items.count {
                it.transaction.syncStatus == SyncStatus.PENDING ||
                    it.transaction.syncStatus == SyncStatus.FAILED
            }

    val hasFailedSync: Boolean get() = items.any { it.transaction.syncStatus == SyncStatus.FAILED }
}

private data class Transient(
    val refundingId: String? = null,
    val receipt: String? = null,
    val message: HistoryMessage? = null,
)

@HiltViewModel
class HistoryViewModel
    @Inject
    constructor(
        observeToday: ObserveTodayTransactionsUseCase,
        private val refundTransaction: RefundTransactionUseCase,
        private val retryFailedSync: RetryFailedSyncUseCase,
        private val refundPolicy: RefundPolicy,
        private val receiptFormatter: ReceiptFormatter,
        private val clock: Clock,
    ) : ViewModel() {
        private val transient = MutableStateFlow(Transient())

        val uiState: StateFlow<HistoryUiState> =
            combine(observeToday(), transient) { transactions, extra ->
                HistoryUiState(
                    items = transactions.map(::toItem),
                    refundingId = extra.refundingId,
                    receipt = extra.receipt,
                    message = extra.message,
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), HistoryUiState())

        fun onRefund(transactionId: String) {
            if (transient.value.refundingId != null) return
            transient.update { it.copy(refundingId = transactionId, message = null) }
            viewModelScope.launch {
                val message =
                    when (val outcome = refundTransaction(transactionId)) {
                        is RefundOutcome.Refunded -> HistoryMessage.RefundApproved
                        is RefundOutcome.Declined -> HistoryMessage.RefundDeclined(outcome.reason)
                        is RefundOutcome.NotEligible -> HistoryMessage.RefundNotAllowed(outcome.eligibility)
                        RefundOutcome.NotFound -> HistoryMessage.NotFound
                    }
                transient.update { it.copy(refundingId = null, message = message) }
            }
        }

        fun onShowReceipt(transactionId: String) {
            val item = uiState.value.items.firstOrNull { it.transaction.id == transactionId } ?: return
            if (!item.hasReceipt) return
            transient.update { it.copy(receipt = receiptFormatter.customerCopy(item.transaction)) }
        }

        fun onDismissReceipt() = transient.update { it.copy(receipt = null) }

        fun onMessageShown() = transient.update { it.copy(message = null) }

        fun onRetrySync() {
            viewModelScope.launch { retryFailedSync() }
        }

        private fun toItem(transaction: Transaction) =
            HistoryItem(
                transaction = transaction,
                canRefund = refundPolicy.eligibility(transaction, clock.instant()) == RefundEligibility.Eligible,
                hasReceipt = transaction.status in RECEIPT_STATUSES,
            )

        private companion object {
            const val STOP_TIMEOUT_MILLIS = 5_000L
            val RECEIPT_STATUSES = setOf(TransactionStatus.APPROVED, TransactionStatus.REFUNDED)
        }
    }
