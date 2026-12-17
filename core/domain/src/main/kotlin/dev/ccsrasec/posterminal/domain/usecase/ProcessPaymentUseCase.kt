package dev.ccsrasec.posterminal.domain.usecase

import dev.ccsrasec.posterminal.domain.money.Money
import dev.ccsrasec.posterminal.domain.payment.AmountPolicy
import dev.ccsrasec.posterminal.domain.payment.AmountValidation
import dev.ccsrasec.posterminal.domain.payment.InstallmentPolicy
import dev.ccsrasec.posterminal.domain.payment.PaymentMethod
import dev.ccsrasec.posterminal.domain.sync.SyncScheduler
import dev.ccsrasec.posterminal.domain.terminal.AuthorizationRequest
import dev.ccsrasec.posterminal.domain.terminal.AuthorizationResult
import dev.ccsrasec.posterminal.domain.terminal.PaymentTerminal
import dev.ccsrasec.posterminal.domain.terminal.TerminalEvent
import dev.ccsrasec.posterminal.domain.time.IdGenerator
import dev.ccsrasec.posterminal.domain.transaction.CardInfo
import dev.ccsrasec.posterminal.domain.transaction.DeclineReason
import dev.ccsrasec.posterminal.domain.transaction.ResponseCodeMapper
import dev.ccsrasec.posterminal.domain.transaction.Transaction
import dev.ccsrasec.posterminal.domain.transaction.TransactionRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.time.Clock
import javax.inject.Inject

sealed interface PaymentProgress {
    data object WaitingCard : PaymentProgress

    data class CardDetected(
        val card: CardInfo,
    ) : PaymentProgress

    data object Processing : PaymentProgress

    data class Finished(
        val transaction: Transaction,
    ) : PaymentProgress
}

class ProcessPaymentUseCase
    @Inject
    constructor(
        private val repository: TransactionRepository,
        private val terminal: PaymentTerminal,
        private val syncScheduler: SyncScheduler,
        private val clock: Clock,
        private val idGenerator: IdGenerator,
    ) {
        operator fun invoke(
            amount: Money,
            method: PaymentMethod,
        ): Flow<PaymentProgress> =
            flow {
                require(AmountPolicy.validate(amount) == AmountValidation.Valid) { "Invalid amount: ${amount.cents}" }
                if (method is PaymentMethod.CreditInstallments) {
                    require(InstallmentPolicy.isAllowed(amount, method.installments)) {
                        "${method.installments} installments not allowed for ${amount.cents}"
                    }
                }

                var transaction = Transaction.create(idGenerator.newId(), amount, method, clock.instant())
                repository.save(transaction)
                transaction = transaction.startAuthorization(clock.instant())
                repository.save(transaction)

                var card: CardInfo? = null
                var result: AuthorizationResult? = null
                try {
                    terminal.authorize(AuthorizationRequest(transaction.id, amount, method)).collect { event ->
                        when (event) {
                            TerminalEvent.WaitingCard -> emit(PaymentProgress.WaitingCard)
                            is TerminalEvent.CardDetected -> {
                                card = event.card
                                emit(PaymentProgress.CardDetected(event.card))
                            }
                            TerminalEvent.Processing -> emit(PaymentProgress.Processing)
                            is TerminalEvent.Completed -> result = event.result
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    result = null
                }

                val now = clock.instant()
                transaction =
                    when (val outcome = result) {
                        is AuthorizationResult.Approved ->
                            transaction.approve(now, outcome.card, outcome.authorizationCode, outcome.nsu)
                        is AuthorizationResult.Declined ->
                            transaction.decline(
                                now,
                                ResponseCodeMapper.declineReasonFor(outcome.responseCode),
                                outcome.card ?: card,
                            )
                        null -> transaction.decline(now, DeclineReason.TERMINAL_ERROR, card)
                    }
                repository.save(transaction)
                syncScheduler.requestSync()
                emit(PaymentProgress.Finished(transaction))
            }
    }
