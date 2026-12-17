package dev.ccsrasec.posterminal.domain.usecase

import dev.ccsrasec.posterminal.domain.sync.AcquirerGateway
import dev.ccsrasec.posterminal.domain.sync.BatchSubmission
import dev.ccsrasec.posterminal.domain.sync.ItemResult
import dev.ccsrasec.posterminal.domain.sync.SettlementBatch
import dev.ccsrasec.posterminal.domain.sync.SettlementItem
import dev.ccsrasec.posterminal.domain.terminal.TerminalIdentity
import dev.ccsrasec.posterminal.domain.transaction.SyncMark
import dev.ccsrasec.posterminal.domain.transaction.SyncStatus
import dev.ccsrasec.posterminal.domain.transaction.Transaction
import dev.ccsrasec.posterminal.domain.transaction.TransactionRepository
import java.time.Duration
import javax.inject.Inject

sealed interface SyncOutcome {
    data class Completed(
        val sent: Int,
        val rejected: Int,
    ) : SyncOutcome

    data class RateLimited(
        val retryAfter: Duration?,
        val sentSoFar: Int,
    ) : SyncOutcome

    data class Unavailable(
        val sentSoFar: Int,
    ) : SyncOutcome
}

class SyncPendingTransactionsUseCase
    @Inject
    constructor(
        private val repository: TransactionRepository,
        private val gateway: AcquirerGateway,
        private val identity: TerminalIdentity,
    ) {
        suspend operator fun invoke(
            batchSize: Int = DEFAULT_BATCH_SIZE,
            maxBatches: Int = DEFAULT_MAX_BATCHES,
        ): SyncOutcome {
            var sent = 0
            var rejected = 0
            repeat(maxBatches) {
                val pending = repository.pendingSync(batchSize)
                if (pending.isEmpty()) return SyncOutcome.Completed(sent, rejected)

                val batch = SettlementBatch(identity.terminalId, pending.map(::toItem))
                when (val submission = gateway.submitBatch(batch)) {
                    is BatchSubmission.RateLimited -> return SyncOutcome.RateLimited(submission.retryAfter, sent)
                    is BatchSubmission.Unavailable -> return SyncOutcome.Unavailable(sent)
                    is BatchSubmission.Processed -> {
                        val marks = pending.map { tx -> markFor(tx, submission.results[tx.idempotencyKey]) }
                        repository.markSync(marks)
                        sent += marks.count { it.syncStatus == SyncStatus.SENT }
                        rejected += marks.count { it.syncStatus == SyncStatus.FAILED }
                    }
                }
            }
            return SyncOutcome.Completed(sent, rejected)
        }

        private fun markFor(
            transaction: Transaction,
            result: ItemResult?,
        ): SyncMark {
            val syncStatus =
                when (result) {
                    ItemResult.ACCEPTED, ItemResult.DUPLICATE -> SyncStatus.SENT
                    ItemResult.REJECTED -> SyncStatus.FAILED
                    null -> SyncStatus.PENDING
                }
            return SyncMark(transaction.id, transaction.status, syncStatus)
        }

        private fun toItem(transaction: Transaction) =
            SettlementItem(
                idempotencyKey = transaction.idempotencyKey,
                transactionId = transaction.id,
                status = transaction.status,
                amount = transaction.amount,
                method = transaction.method,
                authorizationCode = transaction.authorizationCode,
                nsu = transaction.nsu,
                occurredAt = transaction.updatedAt,
            )

        companion object {
            const val DEFAULT_BATCH_SIZE = 20
            const val DEFAULT_MAX_BATCHES = 10
        }
    }
