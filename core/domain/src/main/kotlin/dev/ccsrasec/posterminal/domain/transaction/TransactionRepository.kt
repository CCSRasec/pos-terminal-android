package dev.ccsrasec.posterminal.domain.transaction

import kotlinx.coroutines.flow.Flow
import java.time.Instant

interface TransactionRepository {
    suspend fun save(transaction: Transaction)

    suspend fun findById(id: String): Transaction?

    fun observeCreatedBetween(range: ClosedRange<Instant>): Flow<List<Transaction>>

    /** Transações em estado final aguardando envio, das mais antigas para as mais novas. */
    suspend fun pendingSync(limit: Int): List<Transaction>

    /**
     * Atualiza só se a transação ainda estiver no [SyncMark.status] enviado. Se ela foi estornada
     * enquanto o lote estava no ar, o estorno continua pendente em vez de virar "enviado".
     */
    suspend fun markSync(marks: List<SyncMark>)

    suspend fun resetFailedSync(): Int
}

data class SyncMark(
    val transactionId: String,
    val status: TransactionStatus,
    val syncStatus: SyncStatus,
)
