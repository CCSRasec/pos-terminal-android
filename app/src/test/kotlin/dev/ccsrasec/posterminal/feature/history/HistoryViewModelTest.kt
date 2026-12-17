package dev.ccsrasec.posterminal.feature.history

import app.cash.turbine.test
import dev.ccsrasec.posterminal.domain.money.Money
import dev.ccsrasec.posterminal.domain.receipt.ReceiptFormatter
import dev.ccsrasec.posterminal.domain.terminal.TerminalIdentity
import dev.ccsrasec.posterminal.domain.testing.FakeSyncScheduler
import dev.ccsrasec.posterminal.domain.testing.FakeTransactionRepository
import dev.ccsrasec.posterminal.domain.testing.Fixtures
import dev.ccsrasec.posterminal.domain.time.BusinessCalendar
import dev.ccsrasec.posterminal.domain.transaction.DeclineReason
import dev.ccsrasec.posterminal.domain.transaction.RefundEligibility
import dev.ccsrasec.posterminal.domain.transaction.RefundPolicy
import dev.ccsrasec.posterminal.domain.transaction.SyncStatus
import dev.ccsrasec.posterminal.domain.usecase.ObserveTodayTransactionsUseCase
import dev.ccsrasec.posterminal.domain.usecase.RefundOutcome
import dev.ccsrasec.posterminal.domain.usecase.RefundTransactionUseCase
import dev.ccsrasec.posterminal.domain.usecase.RetryFailedSyncUseCase
import dev.ccsrasec.posterminal.testing.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class HistoryViewModelTest {
    @get:Rule val mainRule = MainDispatcherRule()

    private val calendar = BusinessCalendar(Fixtures.SAO_PAULO)
    private val clock = Fixtures.clockAt(Fixtures.NOON.plusSeconds(3_600))
    private val scheduler = FakeSyncScheduler()
    private val refund = mockk<RefundTransactionUseCase>()

    private val approved = Fixtures.approved(id = "a", amount = Money(10_000))
    private val approved2 = Fixtures.approved(id = "b", amount = Money(2_550), at = Fixtures.NOON.plusSeconds(60))
    private val declined = Fixtures.declined(id = "c").copy(syncStatus = SyncStatus.FAILED)
    private val repository = FakeTransactionRepository(listOf(approved, approved2, declined))

    private fun viewModel() =
        HistoryViewModel(
            ObserveTodayTransactionsUseCase(repository, calendar, clock),
            refund,
            RetryFailedSyncUseCase(repository, scheduler),
            RefundPolicy(calendar),
            ReceiptFormatter(TerminalIdentity("POS00001", "Loja Exemplo"), "Acme Pay", Fixtures.SAO_PAULO),
            clock,
        )

    @Test
    fun `resume o dia e marca o que pode ser estornado`() =
        runTest {
            viewModel().uiState.test {
                val state = expectMostRecentItem()
                assertEquals(listOf("b", "a", "c"), state.items.map { it.transaction.id })
                assertEquals(Money(12_550), state.totalApproved)
                assertEquals(3, state.pendingSyncCount)
                assertTrue(state.hasFailedSync)
                assertEquals(listOf(true, true, false), state.items.map { it.canRefund })
                assertEquals(listOf(true, true, false), state.items.map { it.hasReceipt })
            }
        }

    @Test
    fun `estorno aprovado mostra mensagem e atualiza a lista`() =
        runTest {
            coEvery { refund("a") } coAnswers {
                val refunded = approved.refund(clock.instant())
                repository.save(refunded)
                RefundOutcome.Refunded(refunded)
            }
            val viewModel = viewModel()
            viewModel.uiState.test {
                skipItems(1)
                viewModel.onRefund("a")
                val state = expectMostRecentItem()
                assertEquals(HistoryMessage.RefundApproved, state.message)
                assertNull(state.refundingId)
                assertEquals(Money(2_550), state.totalApproved)
                assertFalse(state.items.first { it.transaction.id == "a" }.canRefund)

                viewModel.onMessageShown()
                assertNull(awaitItem().message)
            }
        }

    @Test
    fun `estorno negado e nao elegivel viram mensagens`() =
        runTest {
            coEvery { refund("a") } returns RefundOutcome.Declined(DeclineReason.NOT_PERMITTED)
            coEvery { refund("c") } returns RefundOutcome.NotEligible(RefundEligibility.NotApproved)
            val viewModel = viewModel()
            viewModel.uiState.test {
                skipItems(1)
                viewModel.onRefund("a")
                assertEquals(HistoryMessage.RefundDeclined(DeclineReason.NOT_PERMITTED), expectMostRecentItem().message)
                viewModel.onRefund("c")
                assertEquals(
                    HistoryMessage.RefundNotAllowed(RefundEligibility.NotApproved),
                    expectMostRecentItem().message,
                )
            }
        }

    @Test
    fun `nao dispara dois estornos ao mesmo tempo`() =
        runTest {
            val gate = CompletableDeferred<RefundOutcome>()
            coEvery { refund(any()) } coAnswers { gate.await() }
            val viewModel = viewModel()
            viewModel.uiState.test {
                skipItems(1)
                viewModel.onRefund("a")
                assertEquals("a", expectMostRecentItem().refundingId)
                viewModel.onRefund("b")
                gate.complete(RefundOutcome.NotFound)
                assertEquals(HistoryMessage.NotFound, expectMostRecentItem().message)
            }
            coVerify(exactly = 1) { refund(any()) }
        }

    @Test
    fun `comprovante so para venda aprovada`() =
        runTest {
            val viewModel = viewModel()
            viewModel.uiState.test {
                skipItems(1)
                viewModel.onShowReceipt("c")
                viewModel.onShowReceipt("a")
                val receipt = expectMostRecentItem().receipt
                assertNotNull(receipt)
                assertTrue(receipt!!.contains("VIA DO CLIENTE"))
                viewModel.onDismissReceipt()
                assertNull(awaitItem().receipt)
            }
        }

    @Test
    fun `reenviar volta as falhas para pendente e agenda envio`() =
        runTest {
            val viewModel = viewModel()
            viewModel.uiState.test {
                skipItems(1)
                viewModel.onRetrySync()
                assertFalse(expectMostRecentItem().hasFailedSync)
            }
            assertEquals(1, scheduler.requests.size)
        }
}
