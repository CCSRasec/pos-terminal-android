package dev.ccsrasec.posterminal.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.test
import dev.ccsrasec.posterminal.domain.testing.Fixtures
import dev.ccsrasec.posterminal.domain.transaction.SyncMark
import dev.ccsrasec.posterminal.domain.transaction.SyncStatus
import dev.ccsrasec.posterminal.domain.transaction.TransactionStatus
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RoomTransactionRepositoryTest {
    private lateinit var database: PosDatabase
    private lateinit var repository: RoomTransactionRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, PosDatabase::class.java).allowMainThreadQueries().build()
        repository = RoomTransactionRepository(database)
    }

    @After
    fun tearDown() = database.close()

    @Test
    fun `salva, atualiza e le de volta`() =
        runTest {
            val sale = Fixtures.approved(id = "a")
            repository.save(sale)
            assertEquals(sale, repository.findById("a"))

            val refunded = sale.refund(Fixtures.NOON.plusSeconds(60))
            repository.save(refunded)
            assertEquals(refunded, repository.findById("a"))
            assertNull(repository.findById("x"))
        }

    @Test
    fun `fila de envio traz so pendentes, das mais antigas para as mais novas, com limite`() =
        runTest {
            repository.save(Fixtures.approved(id = "late", at = Fixtures.NOON.plusSeconds(20)))
            repository.save(Fixtures.approved(id = "early", at = Fixtures.NOON))
            repository.save(
                Fixtures.approved(id = "sent", at = Fixtures.NOON.plusSeconds(5)).copy(syncStatus = SyncStatus.SENT),
            )

            assertEquals(listOf("early", "late"), repository.pendingSync(10).map { it.id })
            assertEquals(listOf("early"), repository.pendingSync(1).map { it.id })
        }

    @Test
    fun `markSync ignora transacao que mudou de estado enquanto o lote estava no ar`() =
        runTest {
            val sale = Fixtures.approved(id = "a")
            repository.save(sale.refund(Fixtures.NOON.plusSeconds(10)))

            repository.markSync(listOf(SyncMark("a", TransactionStatus.APPROVED, SyncStatus.SENT)))
            assertEquals(SyncStatus.PENDING, repository.findById("a")!!.syncStatus)

            repository.markSync(listOf(SyncMark("a", TransactionStatus.REFUNDED, SyncStatus.SENT)))
            assertEquals(SyncStatus.SENT, repository.findById("a")!!.syncStatus)
        }

    @Test
    fun `resetFailedSync devolve so as falhas para a fila`() =
        runTest {
            repository.save(Fixtures.approved(id = "f").copy(syncStatus = SyncStatus.FAILED))
            repository.save(Fixtures.approved(id = "s").copy(syncStatus = SyncStatus.SENT))
            assertEquals(1, repository.resetFailedSync())
            assertEquals(SyncStatus.PENDING, repository.findById("f")!!.syncStatus)
            assertEquals(SyncStatus.SENT, repository.findById("s")!!.syncStatus)
        }

    @Test
    fun `observa so o intervalo pedido e emite de novo a cada gravacao`() =
        runTest {
            val range = Instant.parse("2026-12-16T03:00:00Z")..Instant.parse("2026-12-17T02:59:59Z")
            repository.save(Fixtures.approved(id = "yesterday", at = Instant.parse("2026-12-16T02:00:00Z")))
            repository.observeCreatedBetween(range).test {
                assertEquals(emptyList<String>(), awaitItem().map { it.id })
                repository.save(Fixtures.approved(id = "today"))
                assertEquals(listOf("today"), awaitItem().map { it.id })
                cancelAndIgnoreRemainingEvents()
            }
        }
}
