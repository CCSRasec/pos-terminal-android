package dev.ccsrasec.posterminal.domain.usecase

import dev.ccsrasec.posterminal.domain.sync.AcquirerGateway
import dev.ccsrasec.posterminal.domain.sync.BatchSubmission
import dev.ccsrasec.posterminal.domain.sync.ItemResult
import dev.ccsrasec.posterminal.domain.sync.SettlementBatch
import dev.ccsrasec.posterminal.domain.terminal.TerminalIdentity
import dev.ccsrasec.posterminal.domain.testing.FakeTransactionRepository
import dev.ccsrasec.posterminal.domain.testing.Fixtures
import dev.ccsrasec.posterminal.domain.transaction.SyncStatus
import dev.ccsrasec.posterminal.domain.transaction.Transaction
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration

class SyncPendingTransactionsUseCaseTest {
    private val identity = TerminalIdentity("POS00001", "Loja Exemplo")

    private class ScriptedGateway(
        private val responses: ArrayDeque<(SettlementBatch) -> BatchSubmission>,
    ) : AcquirerGateway {
        val batches = mutableListOf<SettlementBatch>()

        override suspend fun submitBatch(batch: SettlementBatch): BatchSubmission {
            batches += batch
            return responses.removeFirst()(batch)
        }
    }

    private fun acceptAll(batch: SettlementBatch) =
        BatchSubmission.Processed(
            batch.items.associate {
                it.idempotencyKey to
                    ItemResult.ACCEPTED
            },
        )

    private fun sales(count: Int): List<Transaction> =
        (1..count).map { Fixtures.approved(id = "tx-$it", at = Fixtures.NOON.plusSeconds(it.toLong())) }

    @Test
    fun `envia em lotes ate esvaziar a fila`() =
        runTest {
            val repository = FakeTransactionRepository(sales(5))
            val gateway = ScriptedGateway(ArrayDeque(List(3) { ::acceptAll }))

            val outcome = SyncPendingTransactionsUseCase(repository, gateway, identity)(batchSize = 2)

            assertEquals(SyncOutcome.Completed(sent = 5, rejected = 0), outcome)
            assertEquals(listOf(2, 2, 1), gateway.batches.map { it.items.size })
            assertEquals("POS00001", gateway.batches.first().terminalId)
            assertTrue(repository.all.all { it.syncStatus == SyncStatus.SENT })
        }

    @Test
    fun `mais antigas vao primeiro e cada item leva sua chave de idempotencia`() =
        runTest {
            val repository = FakeTransactionRepository(sales(3).reversed())
            val gateway = ScriptedGateway(ArrayDeque(listOf(::acceptAll)))

            SyncPendingTransactionsUseCase(repository, gateway, identity)()

            val keys =
                gateway.batches
                    .single()
                    .items
                    .map { it.idempotencyKey }
            assertEquals(listOf("tx-1:APPROVED", "tx-2:APPROVED", "tx-3:APPROVED"), keys)
        }

    @Test
    fun `duplicado conta como enviado e rejeitado vira falha`() =
        runTest {
            val repository = FakeTransactionRepository(sales(3))
            val gateway =
                ScriptedGateway(
                    ArrayDeque(
                        listOf { _ ->
                            BatchSubmission.Processed(
                                mapOf(
                                    "tx-1:APPROVED" to ItemResult.ACCEPTED,
                                    "tx-2:APPROVED" to ItemResult.DUPLICATE,
                                    "tx-3:APPROVED" to ItemResult.REJECTED,
                                ),
                            )
                        },
                    ),
                )

            val outcome = SyncPendingTransactionsUseCase(repository, gateway, identity)()

            assertEquals(SyncOutcome.Completed(sent = 2, rejected = 1), outcome)
            assertEquals(SyncStatus.SENT, repository.get("tx-2")!!.syncStatus)
            assertEquals(SyncStatus.FAILED, repository.get("tx-3")!!.syncStatus)
        }

    @Test
    fun `item sem resposta do servidor continua pendente`() =
        runTest {
            val repository = FakeTransactionRepository(sales(2))
            val gateway =
                ScriptedGateway(
                    ArrayDeque(
                        listOf { _ ->
                            BatchSubmission.Processed(
                                mapOf(
                                    "tx-1:APPROVED" to ItemResult.ACCEPTED,
                                ),
                            )
                        },
                    ),
                )

            SyncPendingTransactionsUseCase(repository, gateway, identity)(maxBatches = 1)

            assertEquals(SyncStatus.PENDING, repository.get("tx-2")!!.syncStatus)
        }

    @Test
    fun `429 interrompe e devolve o Retry-After`() =
        runTest {
            val repository = FakeTransactionRepository(sales(3))
            val gateway =
                ScriptedGateway(
                    ArrayDeque(listOf(::acceptAll, { _ -> BatchSubmission.RateLimited(Duration.ofSeconds(42)) })),
                )

            val outcome = SyncPendingTransactionsUseCase(repository, gateway, identity)(batchSize = 2)

            assertEquals(SyncOutcome.RateLimited(Duration.ofSeconds(42), sentSoFar = 2), outcome)
            assertEquals(SyncStatus.PENDING, repository.get("tx-3")!!.syncStatus)
        }

    @Test
    fun `servidor fora do ar mantem tudo pendente`() =
        runTest {
            val repository = FakeTransactionRepository(sales(2))
            val gateway = ScriptedGateway(ArrayDeque(listOf { _ -> BatchSubmission.Unavailable(null) }))

            assertEquals(
                SyncOutcome.Unavailable(sentSoFar = 0),
                SyncPendingTransactionsUseCase(repository, gateway, identity)(),
            )
            assertTrue(repository.all.all { it.syncStatus == SyncStatus.PENDING })
        }

    @Test
    fun `estorno feito durante o envio nao e marcado como enviado`() =
        runTest {
            val repository = FakeTransactionRepository(sales(1))
            val gateway =
                ScriptedGateway(
                    ArrayDeque(
                        listOf(
                            { batch ->
                                val sale = repository.get("tx-1")!!
                                runBlocking { repository.save(sale.refund(Fixtures.NOON.plusSeconds(30))) }
                                acceptAll(batch)
                            },
                            ::acceptAll,
                        ),
                    ),
                )

            SyncPendingTransactionsUseCase(repository, gateway, identity)(maxBatches = 1)

            assertEquals(SyncStatus.PENDING, repository.get("tx-1")!!.syncStatus)
        }

    @Test
    fun `sem nada pendente nem chama o servidor`() =
        runTest {
            val gateway = ScriptedGateway(ArrayDeque())
            val outcome = SyncPendingTransactionsUseCase(FakeTransactionRepository(), gateway, identity)()
            assertEquals(SyncOutcome.Completed(0, 0), outcome)
            assertTrue(gateway.batches.isEmpty())
        }
}
