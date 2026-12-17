package dev.ccsrasec.posterminal.domain.usecase

import dev.ccsrasec.posterminal.domain.sync.SyncScheduler
import dev.ccsrasec.posterminal.domain.terminal.PaymentTerminal
import dev.ccsrasec.posterminal.domain.terminal.RefundRequest
import dev.ccsrasec.posterminal.domain.terminal.RefundResult
import dev.ccsrasec.posterminal.domain.transaction.DeclineReason
import dev.ccsrasec.posterminal.domain.transaction.RefundEligibility
import dev.ccsrasec.posterminal.domain.transaction.RefundPolicy
import dev.ccsrasec.posterminal.domain.transaction.ResponseCodeMapper
import dev.ccsrasec.posterminal.domain.transaction.Transaction
import dev.ccsrasec.posterminal.domain.transaction.TransactionRepository
import kotlinx.coroutines.CancellationException
import java.time.Clock
import javax.inject.Inject

sealed interface RefundOutcome {
    data class Refunded(
        val transaction: Transaction,
    ) : RefundOutcome

    data class NotEligible(
        val eligibility: RefundEligibility,
    ) : RefundOutcome

    data class Declined(
        val reason: DeclineReason,
    ) : RefundOutcome

    data object NotFound : RefundOutcome
}

class RefundTransactionUseCase
    @Inject
    constructor(
        private val repository: TransactionRepository,
        private val terminal: PaymentTerminal,
        private val refundPolicy: RefundPolicy,
        private val syncScheduler: SyncScheduler,
        private val clock: Clock,
    ) {
        suspend operator fun invoke(transactionId: String): RefundOutcome {
            val transaction = repository.findById(transactionId) ?: return RefundOutcome.NotFound
            val eligibility = refundPolicy.eligibility(transaction, clock.instant())
            if (eligibility != RefundEligibility.Eligible) return RefundOutcome.NotEligible(eligibility)

            val request =
                RefundRequest(
                    transactionId = transaction.id,
                    amount = transaction.amount,
                    authorizationCode = requireNotNull(transaction.authorizationCode),
                    nsu = requireNotNull(transaction.nsu),
                )
            val result =
                try {
                    terminal.refund(request)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    return RefundOutcome.Declined(DeclineReason.TERMINAL_ERROR)
                }

            return when (result) {
                RefundResult.Approved -> {
                    val refunded = transaction.refund(clock.instant())
                    repository.save(refunded)
                    syncScheduler.requestSync()
                    RefundOutcome.Refunded(refunded)
                }
                is RefundResult.Declined ->
                    RefundOutcome.Declined(ResponseCodeMapper.declineReasonFor(result.responseCode))
            }
        }
    }
