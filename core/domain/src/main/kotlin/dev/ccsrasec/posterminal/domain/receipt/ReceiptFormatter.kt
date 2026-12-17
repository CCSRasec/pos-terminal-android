package dev.ccsrasec.posterminal.domain.receipt

import dev.ccsrasec.posterminal.domain.money.MoneyFormatter
import dev.ccsrasec.posterminal.domain.payment.InstallmentPolicy
import dev.ccsrasec.posterminal.domain.payment.PaymentMethod
import dev.ccsrasec.posterminal.domain.terminal.TerminalIdentity
import dev.ccsrasec.posterminal.domain.transaction.Transaction
import dev.ccsrasec.posterminal.domain.transaction.TransactionStatus
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Via do cliente em texto monoespaçado de 32 colunas, a largura da bobina de 58 mm
 * usada nos SmartPOS. O mesmo texto serve para a tela e para a impressora térmica.
 */
class ReceiptFormatter(
    private val identity: TerminalIdentity,
    private val acquirerName: String,
    private val zone: ZoneId,
) {
    fun customerCopy(transaction: Transaction): String {
        require(transaction.status == TransactionStatus.APPROVED || transaction.status == TransactionStatus.REFUNDED) {
            "Receipt is only available for approved or refunded transactions"
        }
        val card = requireNotNull(transaction.card) { "Approved transaction without card info" }
        val local = transaction.updatedAt.atZone(zone)
        val lines =
            buildList {
                add(center(acquirerName.uppercase()))
                add(center("VIA DO CLIENTE"))
                add(SEPARATOR)
                add(identity.merchantName.uppercase().take(WIDTH))
                add(columns("TERMINAL", identity.terminalId))
                add(columns(DATE.format(local), TIME.format(local)))
                add(SEPARATOR)
                if (transaction.status == TransactionStatus.REFUNDED) add(center("ESTORNO"))
                add(methodLabel(transaction.method))
                add(columns(card.brand.label, card.maskedPan))
                add(columns("VALOR", MoneyFormatter.format(transaction.amount)))
                if (transaction.method is PaymentMethod.CreditInstallments) {
                    addAll(installmentLines(transaction))
                }
                add(columns("AUT ${transaction.authorizationCode}", "NSU ${transaction.nsu}"))
                add(SEPARATOR)
                add(
                    center(
                        if (transaction.status ==
                            TransactionStatus.REFUNDED
                        ) {
                            "TRANSACAO ESTORNADA"
                        } else {
                            "TRANSACAO APROVADA"
                        },
                    ),
                )
            }
        return lines.joinToString("\n")
    }

    private fun installmentLines(transaction: Transaction): List<String> {
        val plan = InstallmentPolicy.split(transaction.amount, transaction.method.installments)
        val first = plan.installments.first()
        val others = plan.installments.drop(1)
        return if (others.all { it == first }) {
            listOf(columns("${plan.count}x DE", MoneyFormatter.format(first)))
        } else {
            listOf(
                columns("1x DE", MoneyFormatter.format(first)),
                columns("${others.size}x DE", MoneyFormatter.format(others.first())),
            )
        }
    }

    private fun methodLabel(method: PaymentMethod): String =
        when (method) {
            PaymentMethod.Debit -> "DEBITO"
            PaymentMethod.CreditFull -> "CREDITO A VISTA"
            is PaymentMethod.CreditInstallments -> "CREDITO PARCELADO ${method.installments}x"
        }

    private fun center(text: String): String {
        val trimmed = text.take(WIDTH)
        val padding = (WIDTH - trimmed.length) / 2
        return " ".repeat(padding) + trimmed
    }

    private fun columns(
        left: String,
        right: String,
    ): String {
        val space = WIDTH - left.length - right.length
        return if (space >= 1) left + " ".repeat(space) + right else "$left $right"
    }

    companion object {
        const val WIDTH = 32
        private val SEPARATOR = "-".repeat(WIDTH)
        private val DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy")
        private val TIME = DateTimeFormatter.ofPattern("HH:mm:ss")
    }
}
