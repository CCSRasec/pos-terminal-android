package dev.ccsrasec.posterminal.domain.transaction

import dev.ccsrasec.posterminal.domain.time.BusinessCalendar
import java.time.Instant

sealed interface RefundEligibility {
    data object Eligible : RefundEligibility

    data object NotApproved : RefundEligibility

    data object AlreadyRefunded : RefundEligibility

    data object DifferentDay : RefundEligibility
}

/** Estorno no terminal só vale no mesmo dia da venda; depois disso é cancelamento via portal. */
class RefundPolicy(
    private val calendar: BusinessCalendar,
) {
    fun eligibility(
        transaction: Transaction,
        now: Instant,
    ): RefundEligibility =
        when {
            transaction.status == TransactionStatus.REFUNDED -> RefundEligibility.AlreadyRefunded
            transaction.status != TransactionStatus.APPROVED -> RefundEligibility.NotApproved
            !calendar.isSameDay(transaction.createdAt, now) -> RefundEligibility.DifferentDay
            else -> RefundEligibility.Eligible
        }
}
