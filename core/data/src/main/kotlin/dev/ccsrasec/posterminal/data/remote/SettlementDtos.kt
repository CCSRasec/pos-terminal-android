package dev.ccsrasec.posterminal.data.remote

import kotlinx.serialization.Serializable

@Serializable
data class SettlementBatchRequest(
    val terminalId: String,
    val items: List<SettlementItemDto>,
)

@Serializable
data class SettlementItemDto(
    val idempotencyKey: String,
    val transactionId: String,
    val status: String,
    val amountCents: Long,
    val method: String,
    val installments: Int,
    val authorizationCode: String? = null,
    val nsu: String? = null,
    val occurredAt: String,
)

@Serializable
data class SettlementBatchResponse(
    val results: List<SettlementItemResultDto>,
)

@Serializable
data class SettlementItemResultDto(
    val idempotencyKey: String,
    val result: String,
    val reason: String? = null,
)
