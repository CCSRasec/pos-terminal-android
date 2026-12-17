package dev.ccsrasec.posterminal.domain.transaction

import dev.ccsrasec.posterminal.domain.money.Money
import dev.ccsrasec.posterminal.domain.payment.PaymentMethod
import java.time.Instant

data class Transaction(
    val id: String,
    val amount: Money,
    val method: PaymentMethod,
    val status: TransactionStatus,
    val createdAt: Instant,
    val updatedAt: Instant,
    val card: CardInfo? = null,
    val authorizationCode: String? = null,
    val nsu: String? = null,
    val declineReason: DeclineReason? = null,
    val refundedAt: Instant? = null,
    val syncStatus: SyncStatus = SyncStatus.NOT_READY,
) {
    /** Muda a cada estado final, então o backend recebe o estorno como um evento novo. */
    val idempotencyKey: String get() = "$id:${status.name}"

    fun startAuthorization(now: Instant): Transaction = moveTo(TransactionStatus.AUTHORIZING, now)

    fun approve(
        now: Instant,
        card: CardInfo,
        authorizationCode: String,
        nsu: String,
    ): Transaction =
        moveTo(TransactionStatus.APPROVED, now).copy(
            card = card,
            authorizationCode = authorizationCode,
            nsu = nsu,
        )

    fun decline(
        now: Instant,
        reason: DeclineReason,
        card: CardInfo?,
    ): Transaction = moveTo(TransactionStatus.DECLINED, now).copy(card = card, declineReason = reason)

    fun refund(now: Instant): Transaction = moveTo(TransactionStatus.REFUNDED, now).copy(refundedAt = now)

    private fun moveTo(
        target: TransactionStatus,
        now: Instant,
    ): Transaction {
        if (!status.canTransitionTo(target)) throw IllegalTransitionException(status, target)
        return copy(
            status = target,
            updatedAt = now,
            syncStatus = if (target.isFinal) SyncStatus.PENDING else syncStatus,
        )
    }

    companion object {
        fun create(
            id: String,
            amount: Money,
            method: PaymentMethod,
            now: Instant,
        ): Transaction =
            Transaction(
                id = id,
                amount = amount,
                method = method,
                status = TransactionStatus.CREATED,
                createdAt = now,
                updatedAt = now,
            )
    }
}
