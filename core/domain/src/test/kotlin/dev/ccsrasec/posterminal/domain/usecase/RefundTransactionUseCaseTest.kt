package dev.ccsrasec.posterminal.domain.usecase

import dev.ccsrasec.posterminal.domain.terminal.RefundResult
import dev.ccsrasec.posterminal.domain.testing.FakePaymentTerminal
import dev.ccsrasec.posterminal.domain.testing.FakeSyncScheduler
import dev.ccsrasec.posterminal.domain.testing.FakeTransactionRepository
import dev.ccsrasec.posterminal.domain.testing.Fixtures
import dev.ccsrasec.posterminal.domain.time.BusinessCalendar
import dev.ccsrasec.posterminal.domain.transaction.DeclineReason
import dev.ccsrasec.posterminal.domain.transaction.RefundEligibility
import dev.ccsrasec.posterminal.domain.transaction.RefundPolicy
import dev.ccsrasec.posterminal.domain.transaction.SyncStatus
import dev.ccsrasec.posterminal.domain.transaction.TransactionStatus
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.time.Instant

class RefundTransactionUseCaseTest {
    private val terminal = FakePaymentTerminal()
    private val scheduler = FakeSyncScheduler()
    private val refundAt = Fixtures.NOON.plusSeconds(600)

    private fun useCase(
        repository: FakeTransactionRepository,
        now: Instant = refundAt,
    ) = RefundTransactionUseCase(
        repository,
        terminal,
        RefundPolicy(BusinessCalendar(Fixtures.SAO_PAULO)),
        scheduler,
        Fixtures.clockAt(now),
    )

    @Test
    fun `estorna aprovada do dia, grava e agenda envio`() =
        runTest {
            val sale = Fixtures.approved(id = "tx-1").copy(syncStatus = SyncStatus.SENT)
            val repository = FakeTransactionRepository(listOf(sale))

            val outcome = useCase(repository)("tx-1")

            val refunded = (outcome as RefundOutcome.Refunded).transaction
            assertEquals(TransactionStatus.REFUNDED, refunded.status)
            assertEquals(refundAt, refunded.refundedAt)
            assertEquals(SyncStatus.PENDING, repository.get("tx-1")!!.syncStatus)
            assertEquals("654321", terminal.refunds.single().authorizationCode)
            assertEquals("000042", terminal.refunds.single().nsu)
            assertEquals(1, scheduler.requests.size)
        }

    @Test
    fun `venda de ontem nao chega ao terminal`() =
        runTest {
            val repository = FakeTransactionRepository(listOf(Fixtures.approved(id = "tx-1")))
            val outcome = useCase(repository, now = Fixtures.NOON.plusSeconds(86_400))("tx-1")
            assertEquals(RefundOutcome.NotEligible(RefundEligibility.DifferentDay), outcome)
            assertTrue(terminal.refunds.isEmpty())
        }

    @Test
    fun `negada nao pode ser estornada`() =
        runTest {
            val repository = FakeTransactionRepository(listOf(Fixtures.declined(id = "tx-2")))
            assertEquals(RefundOutcome.NotEligible(RefundEligibility.NotApproved), useCase(repository)("tx-2"))
        }

    @Test
    fun `transacao inexistente`() =
        runTest {
            assertEquals(RefundOutcome.NotFound, useCase(FakeTransactionRepository())("nope"))
        }

    @Test
    fun `adquirente nega o estorno e a venda continua aprovada`() =
        runTest {
            terminal.refundResult = RefundResult.Declined("57")
            val repository = FakeTransactionRepository(listOf(Fixtures.approved(id = "tx-1")))
            assertEquals(RefundOutcome.Declined(DeclineReason.NOT_PERMITTED), useCase(repository)("tx-1"))
            assertEquals(TransactionStatus.APPROVED, repository.get("tx-1")!!.status)
            assertTrue(scheduler.requests.isEmpty())
        }

    @Test
    fun `falha do SDK no estorno nao altera a venda`() =
        runTest {
            terminal.refundError = IOException("offline")
            val repository = FakeTransactionRepository(listOf(Fixtures.approved(id = "tx-1")))
            assertEquals(RefundOutcome.Declined(DeclineReason.TERMINAL_ERROR), useCase(repository)("tx-1"))
            assertEquals(TransactionStatus.APPROVED, repository.get("tx-1")!!.status)
        }
}
