package dev.ccsrasec.posterminal.acquirer.acmepay

import dev.ccsrasec.posterminal.acquirer.acmepay.sdk.AcmePaySdk
import dev.ccsrasec.posterminal.acquirer.acmepay.sdk.AcmePaymentListener
import dev.ccsrasec.posterminal.acquirer.acmepay.sdk.AcmePaymentParams
import dev.ccsrasec.posterminal.acquirer.acmepay.sdk.AcmePaymentType
import dev.ccsrasec.posterminal.acquirer.acmepay.sdk.AcmeRefundListener
import dev.ccsrasec.posterminal.acquirer.acmepay.sdk.AcmeRefundParams
import dev.ccsrasec.posterminal.domain.payment.PaymentMethod
import dev.ccsrasec.posterminal.domain.terminal.AuthorizationRequest
import dev.ccsrasec.posterminal.domain.terminal.AuthorizationResult
import dev.ccsrasec.posterminal.domain.terminal.PaymentTerminal
import dev.ccsrasec.posterminal.domain.terminal.RefundRequest
import dev.ccsrasec.posterminal.domain.terminal.RefundResult
import dev.ccsrasec.posterminal.domain.terminal.TerminalEvent
import dev.ccsrasec.posterminal.domain.transaction.CardBrand
import dev.ccsrasec.posterminal.domain.transaction.CardInfo
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.IOException
import javax.inject.Inject
import kotlin.coroutines.resume

class TerminalCommunicationException(
    message: String,
) : IOException(message)

class AcmePayTerminal
    @Inject
    constructor(
        private val sdk: AcmePaySdk,
    ) : PaymentTerminal {
        override val acquirerName: String = "Acme Pay"

        override fun authorize(request: AuthorizationRequest): Flow<TerminalEvent> =
            callbackFlow {
                var card: CardInfo? = null
                val listener =
                    object : AcmePaymentListener {
                        override fun onWaitingCard() {
                            trySend(TerminalEvent.WaitingCard)
                        }

                        override fun onCardRead(
                            brand: String,
                            panLastDigits: String,
                        ) {
                            val info = CardInfo(brandOf(brand), panLastDigits)
                            card = info
                            trySend(TerminalEvent.CardDetected(info))
                        }

                        override fun onProcessing() {
                            trySend(TerminalEvent.Processing)
                        }

                        override fun onApproved(
                            authorizationCode: String,
                            nsu: String,
                        ) {
                            val info = checkNotNull(card) { "SDK approved without reading a card" }
                            trySend(TerminalEvent.Completed(AuthorizationResult.Approved(info, authorizationCode, nsu)))
                            close()
                        }

                        override fun onDeclined(responseCode: String) {
                            trySend(TerminalEvent.Completed(AuthorizationResult.Declined(responseCode, card)))
                            close()
                        }

                        override fun onError(
                            errorCode: Int,
                            message: String,
                        ) {
                            close(TerminalCommunicationException("Acme Pay error $errorCode: $message"))
                        }
                    }
                val operation = sdk.startPayment(request.toParams(), listener)
                awaitClose { operation.abort() }
            }

        override suspend fun refund(request: RefundRequest): RefundResult =
            suspendCancellableCoroutine { continuation ->
                val operation =
                    sdk.refund(
                        AcmeRefundParams(
                            request.transactionId,
                            request.amount.cents,
                            request.authorizationCode,
                            request.nsu,
                        ),
                        object : AcmeRefundListener {
                            override fun onRefundApproved() {
                                continuation.resume(RefundResult.Approved)
                            }

                            override fun onRefundDeclined(responseCode: String) {
                                continuation.resume(RefundResult.Declined(responseCode))
                            }
                        },
                    )
                continuation.invokeOnCancellation { operation.abort() }
            }

        private fun AuthorizationRequest.toParams(): AcmePaymentParams {
            val type =
                when (method) {
                    PaymentMethod.Debit -> AcmePaymentType.DEBIT
                    PaymentMethod.CreditFull -> AcmePaymentType.CREDIT
                    is PaymentMethod.CreditInstallments -> AcmePaymentType.CREDIT_INSTALLMENT
                }
            return AcmePaymentParams(transactionId, amount.cents, type, method.installments)
        }

        private fun brandOf(raw: String): CardBrand =
            CardBrand.entries.firstOrNull { it.name == raw } ?: CardBrand.OTHER
    }
