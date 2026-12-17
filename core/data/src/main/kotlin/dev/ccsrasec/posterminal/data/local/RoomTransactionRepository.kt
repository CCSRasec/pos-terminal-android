package dev.ccsrasec.posterminal.data.local

import androidx.room.withTransaction
import dev.ccsrasec.posterminal.domain.transaction.SyncMark
import dev.ccsrasec.posterminal.domain.transaction.Transaction
import dev.ccsrasec.posterminal.domain.transaction.TransactionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import javax.inject.Inject

internal class RoomTransactionRepository
    @Inject
    constructor(
        private val database: PosDatabase,
    ) : TransactionRepository {
        private val dao = database.transactionDao()

        override suspend fun save(transaction: Transaction) = dao.upsert(transaction.toEntity())

        override suspend fun findById(id: String): Transaction? = dao.findById(id)?.toDomain()

        override fun observeCreatedBetween(range: ClosedRange<Instant>): Flow<List<Transaction>> =
            dao
                .observeCreatedBetween(range.start.toEpochMilli(), range.endInclusive.toEpochMilli())
                .map { entities -> entities.map { it.toDomain() } }

        override suspend fun pendingSync(limit: Int): List<Transaction> = dao.pendingSync(limit).map { it.toDomain() }

        override suspend fun markSync(marks: List<SyncMark>) {
            database.withTransaction {
                marks.forEach { dao.markSync(it.transactionId, it.status.name, it.syncStatus.name) }
            }
        }

        override suspend fun resetFailedSync(): Int = dao.resetFailedSync()
    }
