package dev.ccsrasec.posterminal.domain.usecase

import app.cash.turbine.test
import dev.ccsrasec.posterminal.domain.money.Money
import dev.ccsrasec.posterminal.domain.payment.PaymentMethod
import dev.ccsrasec.posterminal.domain.terminal.AuthorizationResult
import dev.ccsrasec.posterminal.domain.testing.FakePaymentTerminal
import dev.ccsrasec.posterminal.domain.testing.FakePaymentTerminal.Companion.TEST_CARD
import dev.ccsrasec.posterminal.domain.testing.FakeSyncScheduler
import dev.ccsrasec.posterminal.domain.testing.FakeTransactionRepository
import dev.ccsrasec.posterminal.domain.testing.Fixtures
import dev.ccsrasec.posterminal.domain.time.IdGenerator
import dev.ccsrasec.posterminal.domain.transaction.DeclineReason
import dev.ccsrasec.posterminal.domain.transaction.SyncStatus
import dev.ccsrasec.posterminal.domain.transaction.TransactionStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class ProcessPaymentUseCaseTest {
    private val repository = FakeTransactionRepository()
    private val terminal = FakePaymentTerminal()
    private val scheduler = FakeSyncScheduler()
    private val useCase =
        ProcessPaymentUseCase(repository, terminal, scheduler, Fixtures.clockAt(Fixtures.NOON), IdGenerator { "tx-42" })

    @Test
    fun `aprovada emite o progresso do terminal e grava a transacao`() =
        runTest {
            useCase(Money(2_500), PaymentMethod.Debit).test {
                assertEquals(PaymentProgress.WaitingCard, awaitItem())
                assertEquals(PaymentProgress.CardDetected(TEST_CARD), awaitItem())
                assertEquals(PaymentProgress.Processing, awaitItem())
                val finished = awaitItem() as PaymentProgress.Finished
                assertEquals(TransactionStatus.APPROVED, finished.transaction.status)
                assertEquals("123456", finished.transaction.authorizationCode)
                awaitComplete()
            }
            val stored = repository.get("tx-42")!!
            assertEquals(TransactionStatus.APPROVED, stored.status)
            assertEquals(SyncStatus.PENDING, stored.syncStatus)
            assertEquals(
                listOf(TransactionStatus.CREATED, TransactionStatus.AUTHORIZING, TransactionStatus.APPROVED),
                repository.saved.map { it.status },
            )
            assertEquals(1, scheduler.requests.size)
            assertEquals(Money(2_500), terminal.authorizations.single().amount)
        }

    @Test
    fun `negada traduz o codigo da adquirente e mantem o cartao lido`() =
        runTest {
            terminal.authorizationResult = AuthorizationResult.Declined("51", card = null)
            val finished = useCase(Money(2_500), PaymentMethod.CreditFull).awaitFinished()
            assertEquals(TransactionStatus.DECLINED, finished.status)
            assertEquals(DeclineReason.INSUFFICIENT_FUNDS, finished.declineReason)
            assertEquals(TEST_CARD, finished.card)
            assertEquals(1, scheduler.requests.size)
        }

    @Test
    fun `erro do SDK vira negacao por falha de terminal, sem deixar a venda pendurada`() =
        runTest {
            terminal.authorizationError = IOException("timeout")
            val finished = useCase(Money(2_500), PaymentMethod.Debit).awaitFinished()
            assertEquals(TransactionStatus.DECLINED, finished.status)
            assertEquals(DeclineReason.TERMINAL_ERROR, finished.declineReason)
            assertEquals(TransactionStatus.DECLINED, repository.get("tx-42")!!.status)
        }

    @Test
    fun `fluxo do terminal que termina sem resultado tambem e falha de terminal`() =
        runTest {
            terminal.authorizationResult = null
            val finished = useCase(Money(2_500), PaymentMethod.Debit).awaitFinished()
            assertEquals(DeclineReason.TERMINAL_ERROR, finished.declineReason)
        }

    @Test
    fun `valor fora dos limites nao chega ao terminal`() =
        runTest {
            useCase(Money(99), PaymentMethod.Debit).test {
                assertTrue(awaitError() is IllegalArgumentException)
            }
            assertTrue(terminal.authorizations.isEmpty())
            assertTrue(repository.all.isEmpty())
        }

    @Test
    fun `parcelamento com parcela abaixo do minimo nao chega ao terminal`() =
        runTest {
            useCase(Money(1_499), PaymentMethod.CreditInstallments(3)).test {
                assertTrue(awaitError() is IllegalArgumentException)
            }
            assertTrue(terminal.authorizations.isEmpty())
        }

    private suspend fun Flow<PaymentProgress>.awaitFinished() =
        (toList().last() as PaymentProgress.Finished)
            .transaction
}
