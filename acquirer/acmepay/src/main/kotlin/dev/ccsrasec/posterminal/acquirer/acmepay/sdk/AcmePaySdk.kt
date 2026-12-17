package dev.ccsrasec.posterminal.acquirer.acmepay.sdk

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

enum class AcmePaymentType { DEBIT, CREDIT, CREDIT_INSTALLMENT }

data class AcmePaymentParams(
    val orderId: String,
    val amountInCents: Long,
    val type: AcmePaymentType,
    val installments: Int,
)

data class AcmeRefundParams(
    val orderId: String,
    val amountInCents: Long,
    val authorizationCode: String,
    val nsu: String,
)

interface AcmePaymentListener {
    fun onWaitingCard()

    fun onCardRead(
        brand: String,
        panLastDigits: String,
    )

    fun onProcessing()

    fun onApproved(
        authorizationCode: String,
        nsu: String,
    )

    fun onDeclined(responseCode: String)

    fun onError(
        errorCode: Int,
        message: String,
    )
}

interface AcmeRefundListener {
    fun onRefundApproved()

    fun onRefundDeclined(responseCode: String)
}

fun interface AcmeOperation {
    fun abort()
}

data class AcmePayConfig(
    val cardReadDelayMillis: Long = 1_500,
    val authorizationDelayMillis: Long = 1_200,
    val declineRate: Double = 0.1,
    val communicationErrorRate: Double = 0.02,
)

/**
 * Simula o SDK fechado (.aar) que a adquirente fornece para o SmartPOS: API por callbacks,
 * sem coroutines, sem tipos do app. O adaptador [dev.ccsrasec.posterminal.acquirer.acmepay.AcmePayTerminal]
 * é quem traduz isso para o contrato do domínio.
 *
 * Valores terminados em centavos de teste forçam negação com o código correspondente
 * (ex.: R$ 10,51 nega com 51, saldo insuficiente), como os ambientes de homologação costumam fazer.
 */
class AcmePaySdk(
    private val config: AcmePayConfig,
    private val scope: CoroutineScope,
    private val random: Random = Random.Default,
) {
    private var nsuSequence = 0

    fun startPayment(
        params: AcmePaymentParams,
        listener: AcmePaymentListener,
    ): AcmeOperation {
        val job: Job =
            scope.launch {
                listener.onWaitingCard()
                delay(config.cardReadDelayMillis)
                listener.onCardRead(BRANDS[random.nextInt(BRANDS.size)], randomDigits(4))
                listener.onProcessing()
                delay(config.authorizationDelayMillis)

                val forcedCode = TEST_DECLINE_CENTS[(params.amountInCents % 100).toInt()]
                when {
                    forcedCode != null -> listener.onDeclined(forcedCode)
                    random.nextDouble() < config.communicationErrorRate ->
                        listener.onError(ERROR_COMMUNICATION, "Host did not respond")
                    random.nextDouble() < config.declineRate ->
                        listener.onDeclined(RANDOM_DECLINES[random.nextInt(RANDOM_DECLINES.size)])
                    else -> listener.onApproved(randomDigits(6), nextNsu())
                }
            }
        return AcmeOperation { job.cancel() }
    }

    fun refund(
        params: AcmeRefundParams,
        listener: AcmeRefundListener,
    ): AcmeOperation {
        val job =
            scope.launch {
                delay(config.authorizationDelayMillis)
                if (params.authorizationCode.length == 6 && params.nsu.isNotBlank()) {
                    listener.onRefundApproved()
                } else {
                    listener.onRefundDeclined("12")
                }
            }
        return AcmeOperation { job.cancel() }
    }

    private fun nextNsu(): String = synchronized(this) { (++nsuSequence).toString().padStart(6, '0') }

    private fun randomDigits(count: Int): String = buildString { repeat(count) { append(random.nextInt(10)) } }

    companion object {
        const val ERROR_COMMUNICATION = 1001
        val BRANDS = listOf("VISA", "MASTERCARD", "ELO", "AMEX", "HIPERCARD")
        val TEST_DECLINE_CENTS = mapOf(5 to "05", 51 to "51", 54 to "54", 55 to "55", 57 to "57", 91 to "91")
        private val RANDOM_DECLINES = listOf("05", "51", "54")
    }
}
