package dev.ccsrasec.posterminal.data.sync

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import dev.ccsrasec.posterminal.domain.sync.AcquirerGateway
import dev.ccsrasec.posterminal.domain.sync.BatchSubmission
import dev.ccsrasec.posterminal.domain.sync.ItemResult
import dev.ccsrasec.posterminal.domain.sync.SettlementBatch
import dev.ccsrasec.posterminal.domain.terminal.TerminalIdentity
import dev.ccsrasec.posterminal.domain.testing.FakeSyncScheduler
import dev.ccsrasec.posterminal.domain.testing.FakeTransactionRepository
import dev.ccsrasec.posterminal.domain.testing.Fixtures
import dev.ccsrasec.posterminal.domain.transaction.SyncStatus
import dev.ccsrasec.posterminal.domain.usecase.SyncPendingTransactionsUseCase
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SyncWorkerTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val repository = FakeTransactionRepository(listOf(Fixtures.approved(id = "a")))
    private val scheduler = FakeSyncScheduler()

    private fun worker(
        response: BatchSubmission?,
        runAttemptCount: Int = 0,
    ): SyncWorker {
        val gateway =
            object : AcquirerGateway {
                override suspend fun submitBatch(batch: SettlementBatch): BatchSubmission =
                    response
                        ?: BatchSubmission.Processed(batch.items.associate { it.idempotencyKey to ItemResult.ACCEPTED })
            }
        val useCase = SyncPendingTransactionsUseCase(repository, gateway, TerminalIdentity("POS00001", "Loja Exemplo"))
        val factory =
            object : WorkerFactory() {
                override fun createWorker(
                    appContext: Context,
                    workerClassName: String,
                    workerParameters: WorkerParameters,
                ): ListenableWorker = SyncWorker(appContext, workerParameters, useCase, scheduler)
            }
        return TestListenableWorkerBuilder<SyncWorker>(context)
            .setWorkerFactory(factory)
            .setRunAttemptCount(runAttemptCount)
            .build()
    }

    @Test
    fun `envia o pendente e termina com sucesso`() =
        runTest {
            assertEquals(ListenableWorker.Result.success(), worker(response = null).doWork())
            assertEquals(SyncStatus.SENT, repository.get("a")!!.syncStatus)
        }

    @Test
    fun `429 agenda nova execucao no tempo do Retry-After`() =
        runTest {
            val result = worker(BatchSubmission.RateLimited(Duration.ofSeconds(25))).doWork()
            assertEquals(ListenableWorker.Result.success(), result)
            assertEquals(listOf(Duration.ofSeconds(25)), scheduler.requests)
        }

    @Test
    fun `indisponivel pede retry ao WorkManager e desiste no limite`() =
        runTest {
            val unavailable = BatchSubmission.Unavailable(null)
            assertEquals(ListenableWorker.Result.retry(), worker(unavailable).doWork())
            assertEquals(
                ListenableWorker.Result.failure(),
                worker(unavailable, runAttemptCount = SyncWorkPolicy.MAX_ATTEMPTS - 1).doWork(),
            )
            assertTrue(scheduler.requests.isEmpty())
            assertEquals(SyncStatus.PENDING, repository.get("a")!!.syncStatus)
        }
}
