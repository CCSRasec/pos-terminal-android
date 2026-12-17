package dev.ccsrasec.posterminal.navigation

import dev.ccsrasec.posterminal.domain.payment.PaymentMethod
import kotlinx.serialization.Serializable

@Serializable
data object AmountRoute

@Serializable
data class PaymentMethodRoute(
    val amountCents: Long,
)

@Serializable
data class PaymentRoute(
    val amountCents: Long,
    val method: String,
    val installments: Int,
)

@Serializable
data object HistoryRoute

/** Rotas carregam só tipos primitivos; a forma de pagamento vai codificada e volta aqui. */
object PaymentMethodArg {
    private const val DEBIT = "debit"
    private const val CREDIT_FULL = "credit"
    private const val CREDIT_INSTALLMENTS = "installments"

    fun encode(method: PaymentMethod): Pair<String, Int> =
        when (method) {
            PaymentMethod.Debit -> DEBIT to 1
            PaymentMethod.CreditFull -> CREDIT_FULL to 1
            is PaymentMethod.CreditInstallments -> CREDIT_INSTALLMENTS to method.installments
        }

    fun decode(
        code: String,
        installments: Int,
    ): PaymentMethod =
        when (code) {
            DEBIT -> PaymentMethod.Debit
            CREDIT_FULL -> PaymentMethod.CreditFull
            CREDIT_INSTALLMENTS -> PaymentMethod.CreditInstallments(installments)
            else -> throw IllegalArgumentException("Unknown payment method: $code")
        }
}
