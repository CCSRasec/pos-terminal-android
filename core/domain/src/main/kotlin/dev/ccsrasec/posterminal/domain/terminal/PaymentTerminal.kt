package dev.ccsrasec.posterminal.domain.terminal

import dev.ccsrasec.posterminal.domain.money.Money
import dev.ccsrasec.posterminal.domain.payment.PaymentMethod
import dev.ccsrasec.posterminal.domain.transaction.CardInfo
import kotlinx.coroutines.flow.Flow

/**
 * Porta para o SDK da adquirente instalado no SmartPOS. Cada adquirente tem o seu módulo
 * (`:acquirer:*`) com um adaptador que implementa este contrato.
 */
interface PaymentTerminal {
    val acquirerName: String

    /** Fluxo frio de uma autorização; termina depois de emitir [TerminalEvent.Completed]. */
    fun authorize(request: AuthorizationRequest): Flow<TerminalEvent>

    suspend fun refund(request: RefundRequest): RefundResult
}

data class AuthorizationRequest(
    val transactionId: String,
    val amount: Money,
    val method: PaymentMethod,
)

data class RefundRequest(
    val transactionId: String,
    val amount: Money,
    val authorizationCode: String,
    val nsu: String,
)

sealed interface TerminalEvent {
    data object WaitingCard : TerminalEvent

    data class CardDetected(
        val card: CardInfo,
    ) : TerminalEvent

    data object Processing : TerminalEvent

    data class Completed(
        val result: AuthorizationResult,
    ) : TerminalEvent
}

sealed interface AuthorizationResult {
    data class Approved(
        val card: CardInfo,
        val authorizationCode: String,
        val nsu: String,
    ) : AuthorizationResult

    data class Declined(
        val responseCode: String,
        val card: CardInfo?,
    ) : AuthorizationResult
}

sealed interface RefundResult {
    data object Approved : RefundResult

    data class Declined(
        val responseCode: String,
    ) : RefundResult
}
