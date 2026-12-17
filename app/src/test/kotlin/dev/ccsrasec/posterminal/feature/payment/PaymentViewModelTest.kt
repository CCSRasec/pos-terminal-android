package dev.ccsrasec.posterminal.feature.payment

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import dev.ccsrasec.posterminal.domain.money.Money
import dev.ccsrasec.posterminal.domain.payment.PaymentMethod
import dev.ccsrasec.posterminal.domain.receipt.ReceiptFormatter
import dev.ccsrasec.posterminal.domain.terminal.AuthorizationResult
import dev.ccsrasec.posterminal.domain.terminal.TerminalIdentity
import dev.ccsrasec.posterminal.domain.testing.FakePaymentTerminal
import dev.ccsrasec.posterminal.domain.testing.FakePaymentTerminal.Companion.TEST_CARD
import dev.ccsrasec.posterminal.domain.testing.FakeSyncScheduler
import dev.ccsrasec.posterminal.domain.testing.FakeTransactionRepository
import dev.ccsrasec.posterminal.domain.testing.Fixtures
import dev.ccsrasec.posterminal.domain.time.IdGenerator
import dev.ccsrasec.posterminal.domain.transaction.DeclineReason
import dev.ccsrasec.posterminal.domain.usecase.ProcessPaymentUseCase
import dev.ccsrasec.posterminal.navigation.PaymentMethodArg
import dev.ccsrasec.posterminal.testing.MainDispatcherRule
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PaymentViewModelTest {
    @get:Rule val mainRule = MainDispatcherRule(StandardTestDispatcher())

    private val terminal = FakePaymentTerminal()
    private val repository = FakeTransactionRepository()
    private val formatter =
        ReceiptFormatter(TerminalIdentity("POS00001", "Loja Exemplo"), "Acme Pay", Fixtures.SAO_PAULO)
    private val useCase =
        ProcessPaymentUseCase(
            repository,
            terminal,
            FakeSyncScheduler(),
            Fixtures.clockAt(Fixtures.NOON),
            IdGenerator {
                "tx-1"
            },
        )

    private fun handle(
        cents: Long,
        method: PaymentMethod,
    ): SavedStateHandle {
        val (code, installments) = PaymentMethodArg.encode(method)
        return SavedStateHandle(
            mapOf(
                PaymentViewModel.ARG_AMOUNT to cents,
                PaymentViewModel.ARG_METHOD to code,
                PaymentViewModel.ARG_INSTALLMENTS to installments,
            ),
        )
    }

    @Test
    fun `percorre aguardando cartao, processando e aprovado com comprovante`() =
        runTest(mainRule.dispatcher) {
            val viewModel = PaymentViewModel(handle(15_000, PaymentMethod.CreditInstallments(3)), useCase, formatter)
            viewModel.uiState.test {
                assertEquals(PaymentUiState.WaitingCard(Money(15_000)), awaitItem())
                assertEquals(PaymentUiState.Processing(Money(15_000), TEST_CARD), awaitItem())
                val approved = awaitItem() as PaymentUiState.Approved
                assertEquals("tx-1", approved.transactionId)
                assertTrue(approved.receipt.contains("CREDITO PARCELADO 3x"))
                assertTrue(approved.receipt.contains("3x DE                   R$ 50,00"))
                assertEquals(false, approved.isInProgress)
            }
            assertEquals(PaymentMethod.CreditInstallments(3), terminal.authorizations.single().method)
        }

    @Test
    fun `negada mostra o motivo e tentar de novo dispara nova autorizacao`() =
        runTest(mainRule.dispatcher) {
            terminal.authorizationResult = AuthorizationResult.Declined("55", TEST_CARD)
            val viewModel = PaymentViewModel(handle(2_000, PaymentMethod.Debit), useCase, formatter)
            viewModel.uiState.test {
                skipItems(2)
                assertEquals(PaymentUiState.Declined(Money(2_000), DeclineReason.INVALID_PIN), awaitItem())

                terminal.authorizationResult = AuthorizationResult.Approved(TEST_CARD, "111111", "000002")
                viewModel.onRetry()
                assertEquals(PaymentUiState.WaitingCard(Money(2_000)), awaitItem())
                skipItems(1)
                assertTrue(awaitItem() is PaymentUiState.Approved)
            }
            assertEquals(2, terminal.authorizations.size)
        }

    @Test
    fun `tentar de novo durante o processamento e ignorado`() =
        runTest(mainRule.dispatcher) {
            val viewModel = PaymentViewModel(handle(2_000, PaymentMethod.Debit), useCase, formatter)
            viewModel.onRetry()
            testScheduler.advanceUntilIdle()
            assertEquals(1, terminal.authorizations.size)
        }

    @Test
    fun `erro inesperado no caso de uso vira estado de falha`() =
        runTest(mainRule.dispatcher) {
            val failing = mockk<ProcessPaymentUseCase>()
            every { failing(Money(2_000), PaymentMethod.CreditFull) } returns
                flow { throw IllegalStateException("boom") }

            val viewModel = PaymentViewModel(handle(2_000, PaymentMethod.CreditFull), failing, formatter)
            testScheduler.advanceUntilIdle()

            assertEquals(PaymentUiState.Failed(Money(2_000)), viewModel.uiState.value)
            verify(exactly = 1) { failing(Money(2_000), PaymentMethod.CreditFull) }
        }
}
