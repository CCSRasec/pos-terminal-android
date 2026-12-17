package dev.ccsrasec.posterminal.data.local

import dev.ccsrasec.posterminal.domain.money.Money
import dev.ccsrasec.posterminal.domain.payment.PaymentMethod
import dev.ccsrasec.posterminal.domain.transaction.CardBrand
import dev.ccsrasec.posterminal.domain.transaction.CardInfo
import dev.ccsrasec.posterminal.domain.transaction.DeclineReason
import dev.ccsrasec.posterminal.domain.transaction.SyncStatus
import dev.ccsrasec.posterminal.domain.transaction.Transaction
import dev.ccsrasec.posterminal.domain.transaction.TransactionStatus
import java.time.Instant

internal object PaymentMethodCodec {
    const val DEBIT = "DEBIT"
    const val CREDIT_FULL = "CREDIT_FULL"
    const val CREDIT_INSTALLMENTS = "CREDIT_INSTALLMENTS"

    fun encode(method: PaymentMethod): String =
        when (method) {
            PaymentMethod.Debit -> DEBIT
            PaymentMethod.CreditFull -> CREDIT_FULL
            is PaymentMethod.CreditInstallments -> CREDIT_INSTALLMENTS
        }

    fun decode(
        code: String,
        installments: Int,
    ): PaymentMethod =
        when (code) {
            DEBIT -> PaymentMethod.Debit
            CREDIT_FULL -> PaymentMethod.CreditFull
            CREDIT_INSTALLMENTS -> PaymentMethod.CreditInstallments(installments)
            else -> error("Unknown payment method: $code")
        }
}

internal fun Transaction.toEntity(): TransactionEntity =
    TransactionEntity(
        id = id,
        amountCents = amount.cents,
        method = PaymentMethodCodec.encode(method),
        installments = method.installments,
        status = status.name,
        createdAtMillis = createdAt.toEpochMilli(),
        updatedAtMillis = updatedAt.toEpochMilli(),
        cardBrand = card?.brand?.name,
        cardLastFour = card?.lastFourDigits,
        authorizationCode = authorizationCode,
        nsu = nsu,
        declineReason = declineReason?.name,
        refundedAtMillis = refundedAt?.toEpochMilli(),
        syncStatus = syncStatus.name,
    )

internal fun TransactionEntity.toDomain(): Transaction =
    Transaction(
        id = id,
        amount = Money(amountCents),
        method = PaymentMethodCodec.decode(method, installments),
        status = TransactionStatus.valueOf(status),
        createdAt = Instant.ofEpochMilli(createdAtMillis),
        updatedAt = Instant.ofEpochMilli(updatedAtMillis),
        card =
            if (cardBrand != null && cardLastFour != null) {
                CardInfo(CardBrand.valueOf(cardBrand), cardLastFour)
            } else {
                null
            },
        authorizationCode = authorizationCode,
        nsu = nsu,
        declineReason = declineReason?.let(DeclineReason::valueOf),
        refundedAt = refundedAtMillis?.let(Instant::ofEpochMilli),
        syncStatus = SyncStatus.valueOf(syncStatus),
    )
