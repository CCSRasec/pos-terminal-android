package dev.ccsrasec.posterminal.domain.usecase

import dev.ccsrasec.posterminal.domain.testing.FakeSyncScheduler
import dev.ccsrasec.posterminal.domain.testing.FakeTransactionRepository
import dev.ccsrasec.posterminal.domain.testing.Fixtures
import dev.ccsrasec.posterminal.domain.transaction.SyncStatus
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class RetryFailedSyncUseCaseTest {
    @Test
    fun `volta falhas para pendente e agenda envio`() =
        runTest {
            val failed = Fixtures.approved(id = "a").copy(syncStatus = SyncStatus.FAILED)
            val sent = Fixtures.approved(id = "b").copy(syncStatus = SyncStatus.SENT)
            val repository = FakeTransactionRepository(listOf(failed, sent))
            val scheduler = FakeSyncScheduler()

            RetryFailedSyncUseCase(repository, scheduler)()

            assertEquals(SyncStatus.PENDING, repository.get("a")!!.syncStatus)
            assertEquals(SyncStatus.SENT, repository.get("b")!!.syncStatus)
            assertEquals(1, scheduler.requests.size)
        }
}
