package dev.ccsrasec.posterminal.data.remote

import dev.ccsrasec.posterminal.data.local.PaymentMethodCodec
import dev.ccsrasec.posterminal.domain.sync.AcquirerGateway
import dev.ccsrasec.posterminal.domain.sync.BatchSubmission
import dev.ccsrasec.posterminal.domain.sync.ItemResult
import dev.ccsrasec.posterminal.domain.sync.SettlementBatch
import dev.ccsrasec.posterminal.domain.sync.SettlementItem
import kotlinx.coroutines.CancellationException
import java.io.IOException
import java.time.Clock
import javax.inject.Inject

internal class RetrofitAcquirerGateway
    @Inject
    constructor(
        private val api: SettlementApi,
        clock: Clock,
    ) : AcquirerGateway {
        private val retryAfterParser = RetryAfterParser(clock)

        override suspend fun submitBatch(batch: SettlementBatch): BatchSubmission =
            try {
                val response = api.submitBatch(batch.toRequest())
                val body = response.body()
                when {
                    response.isSuccessful && body != null ->
                        BatchSubmission.Processed(body.results.associate { it.idempotencyKey to it.toItemResult() })
                    response.code() == HTTP_TOO_MANY_REQUESTS ->
                        BatchSubmission.RateLimited(retryAfterParser.parse(response.headers()["Retry-After"]))
                    else -> BatchSubmission.Unavailable(IOException("HTTP ${response.code()}"))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                BatchSubmission.Unavailable(e)
            } catch (e: RuntimeException) {
                BatchSubmission.Unavailable(e)
            }

        private fun SettlementBatch.toRequest() = SettlementBatchRequest(terminalId, items.map { it.toDto() })

        private fun SettlementItem.toDto() =
            SettlementItemDto(
                idempotencyKey = idempotencyKey,
                transactionId = transactionId,
                status = status.name,
                amountCents = amount.cents,
                method = PaymentMethodCodec.encode(method),
                installments = method.installments,
                authorizationCode = authorizationCode,
                nsu = nsu,
                occurredAt = occurredAt.toString(),
            )

        private fun SettlementItemResultDto.toItemResult(): ItemResult =
            when (result) {
                "ACCEPTED" -> ItemResult.ACCEPTED
                "DUPLICATE" -> ItemResult.DUPLICATE
                else -> ItemResult.REJECTED
            }

        private companion object {
            const val HTTP_TOO_MANY_REQUESTS = 429
        }
    }
