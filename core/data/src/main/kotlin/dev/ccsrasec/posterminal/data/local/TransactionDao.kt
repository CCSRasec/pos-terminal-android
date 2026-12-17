package dev.ccsrasec.posterminal.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {
    @Upsert
    suspend fun upsert(entity: TransactionEntity)

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun findById(id: String): TransactionEntity?

    @Query("SELECT * FROM transactions WHERE created_at BETWEEN :startMillis AND :endMillis ORDER BY created_at DESC")
    fun observeCreatedBetween(
        startMillis: Long,
        endMillis: Long,
    ): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE sync_status = 'PENDING' ORDER BY updated_at ASC LIMIT :limit")
    suspend fun pendingSync(limit: Int): List<TransactionEntity>

    @Query("UPDATE transactions SET sync_status = :syncStatus WHERE id = :id AND status = :status")
    suspend fun markSync(
        id: String,
        status: String,
        syncStatus: String,
    ): Int

    @Query("UPDATE transactions SET sync_status = 'PENDING' WHERE sync_status = 'FAILED'")
    suspend fun resetFailedSync(): Int
}
