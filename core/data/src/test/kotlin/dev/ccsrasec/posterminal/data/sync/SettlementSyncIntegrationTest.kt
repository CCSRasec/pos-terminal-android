package dev.ccsrasec.posterminal.data.sync

import dev.ccsrasec.posterminal.data.remote.FakeSettlementBackend
import dev.ccsrasec.posterminal.data.remote.RetrofitAcquirerGateway
import dev.ccsrasec.posterminal.data.remote.SettlementApi
import dev.ccsrasec.posterminal.domain.terminal.TerminalIdentity
import dev.ccsrasec.posterminal.domain.testing.FakeTransactionRepository
import dev.ccsrasec.posterminal.domain.testing.Fixtures
import dev.ccsrasec.posterminal.domain.transaction.SyncStatus
import dev.ccsrasec.posterminal.domain.usecase.SyncOutcome
import dev.ccsrasec.posterminal.domain.usecase.SyncPendingTransactionsUseCase
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

/** Caso de uso + Retrofit + OkHttp + backend simulado, sem mocks no caminho. */
class SettlementSyncIntegrationTest {
    private val backend = FakeSettlementBackend()
    private val gateway =
        RetrofitAcquirerGateway(
            Retrofit
                .Builder()
                .baseUrl("https://settlement.test.invalid/")
                .client(OkHttpClient.Builder().addInterceptor(backend).build())
                .addConverterFactory(Json.asConverterFactory("application/json".toMediaType()))
                .build()
                .create(SettlementApi::class.java),
            Fixtures.clockAt(Fixtures.NOON),
        )

    @Test
    fun `reenviar o mesmo lote nao duplica no backend`() =
        runTest {
            val repository =
                FakeTransactionRepository(
                    (1..25).map { Fixtures.approved(id = "tx-$it", at = Fixtures.NOON.plusSeconds(it.toLong())) },
                )
            val sync = SyncPendingTransactionsUseCase(repository, gateway, TerminalIdentity("POS00001", "Loja Exemplo"))

            assertEquals(SyncOutcome.Completed(sent = 25, rejected = 0), sync())
            assertEquals(25, backend.processedCount)

            // Simula a resposta perdida: o app não gravou o "enviado" e manda tudo de novo.
            repository.all.forEach { repository.save(it.copy(syncStatus = SyncStatus.PENDING)) }
            assertEquals(SyncOutcome.Completed(sent = 25, rejected = 0), sync())
            assertEquals(25, backend.processedCount)
        }
}
