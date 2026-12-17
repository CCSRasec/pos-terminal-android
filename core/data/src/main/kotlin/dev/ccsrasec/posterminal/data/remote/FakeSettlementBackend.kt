package dev.ccsrasec.posterminal.data.remote

import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import java.io.IOException
import kotlin.random.Random

data class FakeBackendConfig(
    val networkFailureRate: Double = 0.0,
    val rateLimitRate: Double = 0.0,
    val serverErrorRate: Double = 0.0,
    val retryAfterSeconds: Long = 30,
)

/**
 * Backend de liquidação simulado dentro do OkHttp: a requisição passa por Retrofit,
 * serialização e interceptors de verdade, mas é respondida aqui sem sair do aparelho.
 * Guarda as chaves de idempotência já vistas, como faria o servidor real.
 */
class FakeSettlementBackend(
    private val config: FakeBackendConfig = FakeBackendConfig(),
    private val random: Random = Random.Default,
    private val json: Json = Json { ignoreUnknownKeys = true },
) : Interceptor {
    private val processedKeys = mutableSetOf<String>()

    val processedCount: Int get() = synchronized(processedKeys) { processedKeys.size }

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (random.nextDouble() < config.networkFailureRate) throw IOException("Simulated network failure")
        if (random.nextDouble() < config.rateLimitRate) {
            return respond(
                chain,
                429,
                """{"error":"rate_limited"}""",
                "Retry-After" to config.retryAfterSeconds.toString(),
            )
        }
        if (random.nextDouble() < config.serverErrorRate) {
            return respond(chain, 503, """{"error":"unavailable"}""")
        }

        val buffer = Buffer().also { request.body?.writeTo(it) }
        val batch = json.decodeFromString(SettlementBatchRequest.serializer(), buffer.readUtf8())
        val results =
            synchronized(processedKeys) {
                batch.items.map { item ->
                    when {
                        !item.isConsistent() ->
                            SettlementItemResultDto(item.idempotencyKey, "REJECTED", "missing_authorization")
                        !processedKeys.add(item.idempotencyKey) ->
                            SettlementItemResultDto(item.idempotencyKey, "DUPLICATE")
                        else -> SettlementItemResultDto(item.idempotencyKey, "ACCEPTED")
                    }
                }
            }
        val body = json.encodeToString(SettlementBatchResponse.serializer(), SettlementBatchResponse(results))
        return respond(chain, 200, body)
    }

    private fun SettlementItemDto.isConsistent(): Boolean =
        amountCents > 0 && (status == "DECLINED" || (authorizationCode != null && nsu != null))

    private fun respond(
        chain: Interceptor.Chain,
        code: Int,
        body: String,
        vararg headers: Pair<String, String>,
    ): Response {
        val builder =
            Response
                .Builder()
                .request(chain.request())
                .protocol(Protocol.HTTP_1_1)
                .code(code)
                .message(if (code == 200) "OK" else "Error")
                .body(body.toResponseBody(JSON))
        headers.forEach { (name, value) -> builder.header(name, value) }
        return builder.build()
    }

    private companion object {
        val JSON = "application/json".toMediaType()
    }
}
