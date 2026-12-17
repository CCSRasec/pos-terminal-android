package dev.ccsrasec.posterminal.data.remote

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST

interface SettlementApi {
    @POST("v1/settlement/batches")
    suspend fun submitBatch(
        @Body request: SettlementBatchRequest,
    ): Response<SettlementBatchResponse>
}
