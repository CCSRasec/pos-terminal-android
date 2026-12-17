package dev.ccsrasec.posterminal.ui.text

import androidx.annotation.StringRes
import dev.ccsrasec.posterminal.R
import dev.ccsrasec.posterminal.domain.transaction.DeclineReason
import dev.ccsrasec.posterminal.domain.transaction.RefundEligibility
import dev.ccsrasec.posterminal.domain.transaction.SyncStatus
import dev.ccsrasec.posterminal.domain.transaction.TransactionStatus

@StringRes
fun DeclineReason.messageRes(): Int =
    when (this) {
        DeclineReason.INSUFFICIENT_FUNDS -> R.string.decline_insufficient_funds
        DeclineReason.EXPIRED_CARD -> R.string.decline_expired_card
        DeclineReason.INVALID_PIN -> R.string.decline_invalid_pin
        DeclineReason.NOT_PERMITTED -> R.string.decline_not_permitted
        DeclineReason.DO_NOT_HONOR -> R.string.decline_do_not_honor
        DeclineReason.SUSPECTED_FRAUD -> R.string.decline_suspected_fraud
        DeclineReason.ISSUER_UNAVAILABLE -> R.string.decline_issuer_unavailable
        DeclineReason.TERMINAL_ERROR -> R.string.decline_terminal_error
        DeclineReason.UNKNOWN -> R.string.decline_unknown
    }

@StringRes
fun RefundEligibility.messageRes(): Int =
    when (this) {
        RefundEligibility.Eligible -> R.string.history_refund
        RefundEligibility.NotApproved -> R.string.history_refund_not_approved
        RefundEligibility.AlreadyRefunded -> R.string.history_refund_already_refunded
        RefundEligibility.DifferentDay -> R.string.history_refund_different_day
    }

@StringRes
fun TransactionStatus.labelRes(): Int =
    when (this) {
        TransactionStatus.APPROVED -> R.string.status_approved
        TransactionStatus.DECLINED -> R.string.status_declined
        TransactionStatus.REFUNDED -> R.string.status_refunded
        TransactionStatus.CREATED, TransactionStatus.AUTHORIZING -> R.string.status_in_progress
    }

@StringRes
fun SyncStatus.labelRes(): Int =
    when (this) {
        SyncStatus.PENDING -> R.string.sync_pending
        SyncStatus.SENT -> R.string.sync_sent
        SyncStatus.FAILED -> R.string.sync_failed
        SyncStatus.NOT_READY -> R.string.sync_not_ready
    }
