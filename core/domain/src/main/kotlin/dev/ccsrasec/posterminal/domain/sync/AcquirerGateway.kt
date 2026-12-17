package dev.ccsrasec.posterminal.domain.sync

import dev.ccsrasec.posterminal.domain.money.Money
import dev.ccsrasec.posterminal.domain.payment.PaymentMethod
import dev.ccsrasec.posterminal.domain.transaction.TransactionStatus
import java.time.Duration
import java.time.Instant

/** Backend de liquidação (settlement): recebe os lotes de transações fechadas pelo terminal. */
interface AcquirerGateway {
    suspend fun submitBatch(batch: SettlementBatch): BatchSubmission
}

data class SettlementBatch(
    val terminalId: String,
    val items: List<SettlementItem>,
)

data class SettlementItem(
    val idempotencyKey: String,
    val transactionId: String,
    val status: TransactionStatus,
    val amount: Money,
    val method: PaymentMethod,
    val authorizationCode: String?,
    val nsu: String?,
    val occurredAt: Instant,
)

enum class ItemResult { ACCEPTED, DUPLICATE, REJECTED }

sealed interface BatchSubmission {
    data class Processed(
        val results: Map<String, ItemResult>,
    ) : BatchSubmission

    data class RateLimited(
        val retryAfter: Duration?,
    ) : BatchSubmission

    data class Unavailable(
        val cause: Throwable?,
    ) : BatchSubmission
}
