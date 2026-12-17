package dev.ccsrasec.posterminal.acquirer.sandbox

import dev.ccsrasec.posterminal.domain.terminal.AuthorizationRequest
import dev.ccsrasec.posterminal.domain.terminal.AuthorizationResult
import dev.ccsrasec.posterminal.domain.terminal.PaymentTerminal
import dev.ccsrasec.posterminal.domain.terminal.RefundRequest
import dev.ccsrasec.posterminal.domain.terminal.RefundResult
import dev.ccsrasec.posterminal.domain.terminal.TerminalEvent
import dev.ccsrasec.posterminal.domain.transaction.CardBrand
import dev.ccsrasec.posterminal.domain.transaction.CardInfo
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject

/** Terminal de demonstração: aprova tudo, rápido e sem cartão físico. Útil para vitrine e testes de UI. */
class SandboxTerminal
    @Inject
    constructor() : PaymentTerminal {
        private val sequence = AtomicInteger()

        override val acquirerName: String = "Sandbox"

        override fun authorize(request: AuthorizationRequest): Flow<TerminalEvent> =
            flow {
                emit(TerminalEvent.WaitingCard)
                delay(STEP_MILLIS)
                emit(TerminalEvent.CardDetected(CARD))
                emit(TerminalEvent.Processing)
                delay(STEP_MILLIS)
                val number = sequence.incrementAndGet().toString().padStart(6, '0')
                emit(TerminalEvent.Completed(AuthorizationResult.Approved(CARD, number, number)))
            }

        override suspend fun refund(request: RefundRequest): RefundResult {
            delay(STEP_MILLIS)
            return RefundResult.Approved
        }

        private companion object {
            const val STEP_MILLIS = 400L
            val CARD = CardInfo(CardBrand.ELO, "0001")
        }
    }
