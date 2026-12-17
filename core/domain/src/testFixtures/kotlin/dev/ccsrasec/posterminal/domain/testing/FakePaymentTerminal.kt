package dev.ccsrasec.posterminal.domain.testing

import dev.ccsrasec.posterminal.domain.terminal.AuthorizationRequest
import dev.ccsrasec.posterminal.domain.terminal.AuthorizationResult
import dev.ccsrasec.posterminal.domain.terminal.PaymentTerminal
import dev.ccsrasec.posterminal.domain.terminal.RefundRequest
import dev.ccsrasec.posterminal.domain.terminal.RefundResult
import dev.ccsrasec.posterminal.domain.terminal.TerminalEvent
import dev.ccsrasec.posterminal.domain.transaction.CardBrand
import dev.ccsrasec.posterminal.domain.transaction.CardInfo
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class FakePaymentTerminal(
    var authorizationResult: AuthorizationResult? = AuthorizationResult.Approved(TEST_CARD, "123456", "000001"),
    var authorizationError: Throwable? = null,
    var refundResult: RefundResult = RefundResult.Approved,
    var refundError: Throwable? = null,
) : PaymentTerminal {
    val authorizations = mutableListOf<AuthorizationRequest>()
    val refunds = mutableListOf<RefundRequest>()

    override val acquirerName: String = "Fake Acquirer"

    override fun authorize(request: AuthorizationRequest): Flow<TerminalEvent> =
        flow {
            authorizations += request
            emit(TerminalEvent.WaitingCard)
            emit(TerminalEvent.CardDetected(TEST_CARD))
            emit(TerminalEvent.Processing)
            authorizationError?.let { throw it }
            authorizationResult?.let { emit(TerminalEvent.Completed(it)) }
        }

    override suspend fun refund(request: RefundRequest): RefundResult {
        refunds += request
        refundError?.let { throw it }
        return refundResult
    }

    companion object {
        val TEST_CARD = CardInfo(CardBrand.VISA, "4242")
    }
}
