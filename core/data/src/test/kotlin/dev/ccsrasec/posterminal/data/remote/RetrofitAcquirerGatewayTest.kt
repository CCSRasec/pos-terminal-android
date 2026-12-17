package dev.ccsrasec.posterminal.data.remote

import dev.ccsrasec.posterminal.domain.money.Money
import dev.ccsrasec.posterminal.domain.payment.PaymentMethod
import dev.ccsrasec.posterminal.domain.sync.BatchSubmission
import dev.ccsrasec.posterminal.domain.sync.ItemResult
import dev.ccsrasec.posterminal.domain.sync.SettlementBatch
import dev.ccsrasec.posterminal.domain.sync.SettlementItem
import dev.ccsrasec.posterminal.domain.testing.Fixtures
import dev.ccsrasec.posterminal.domain.transaction.TransactionStatus
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.time.Duration
import kotlin.random.Random

class RetrofitAcquirerGatewayTest {
    private val json = Json { ignoreUnknownKeys = true }

    private fun gateway(backend: FakeSettlementBackend): RetrofitAcquirerGateway {
        val api =
            Retrofit
                .Builder()
                .baseUrl("https://settlement.test.invalid/")
                .client(OkHttpClient.Builder().addInterceptor(backend).build())
                .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
                .build()
                .create(SettlementApi::class.java)
        return RetrofitAcquirerGateway(api, Fixtures.clockAt(Fixtures.NOON))
    }

    private fun item(
        key: String,
        status: TransactionStatus = TransactionStatus.APPROVED,
        authorizationCode: String? = "123456",
    ) = SettlementItem(
        idempotencyKey = key,
        transactionId = key.substringBefore(':'),
        status = status,
        amount = Money(1_000),
        method = PaymentMethod.CreditInstallments(3),
        authorizationCode = authorizationCode,
        nsu = authorizationCode?.let { "000001" },
        occurredAt = Fixtures.NOON,
    )

    @Test
    fun `aceita itens novos e marca repetidos como duplicados`() =
        runTest {
            val backend = FakeSettlementBackend()
            val gateway = gateway(backend)
            val batch = SettlementBatch("POS00001", listOf(item("a:APPROVED"), item("b:APPROVED")))

            val first = gateway.submitBatch(batch)
            val second = gateway.submitBatch(batch)

            assertEquals(
                BatchSubmission.Processed(
                    mapOf("a:APPROVED" to ItemResult.ACCEPTED, "b:APPROVED" to ItemResult.ACCEPTED),
                ),
                first,
            )
            assertEquals(
                BatchSubmission.Processed(
                    mapOf(
                        "a:APPROVED" to ItemResult.DUPLICATE,
                        "b:APPROVED" to ItemResult.DUPLICATE,
                    ),
                ),
                second,
            )
            assertEquals(2, backend.processedCount)
        }

    @Test
    fun `estorno da mesma venda e um evento novo`() =
        runTest {
            val gateway = gateway(FakeSettlementBackend())
            gateway.submitBatch(SettlementBatch("POS00001", listOf(item("a:APPROVED"))))
            val refund =
                gateway.submitBatch(
                    SettlementBatch("POS00001", listOf(item("a:REFUNDED", TransactionStatus.REFUNDED))),
                )
            assertEquals(BatchSubmission.Processed(mapOf("a:REFUNDED" to ItemResult.ACCEPTED)), refund)
        }

    @Test
    fun `aprovada sem autorizacao e rejeitada pelo backend`() =
        runTest {
            val result =
                gateway(
                    FakeSettlementBackend(),
                ).submitBatch(SettlementBatch("POS00001", listOf(item("a:APPROVED", authorizationCode = null))))
            assertEquals(BatchSubmission.Processed(mapOf("a:APPROVED" to ItemResult.REJECTED)), result)
        }

    @Test
    fun `429 vira RateLimited com o Retry-After lido do header`() =
        runTest {
            val backend =
                FakeSettlementBackend(FakeBackendConfig(rateLimitRate = 1.0, retryAfterSeconds = 17), Random(1))
            val result = gateway(backend).submitBatch(SettlementBatch("POS00001", listOf(item("a:APPROVED"))))
            assertEquals(BatchSubmission.RateLimited(Duration.ofSeconds(17)), result)
            assertEquals(0, backend.processedCount)
        }

    @Test
    fun `503 e falha de rede viram Unavailable`() =
        runTest {
            val serverError = FakeSettlementBackend(FakeBackendConfig(serverErrorRate = 1.0))
            val network = FakeSettlementBackend(FakeBackendConfig(networkFailureRate = 1.0))
            val batch = SettlementBatch("POS00001", listOf(item("a:APPROVED")))

            assertTrue(gateway(serverError).submitBatch(batch) is BatchSubmission.Unavailable)
            assertTrue(gateway(network).submitBatch(batch) is BatchSubmission.Unavailable)
        }
}
