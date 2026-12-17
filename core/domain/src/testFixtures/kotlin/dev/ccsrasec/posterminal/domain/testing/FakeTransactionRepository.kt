package dev.ccsrasec.posterminal.domain.testing

import dev.ccsrasec.posterminal.domain.transaction.SyncMark
import dev.ccsrasec.posterminal.domain.transaction.SyncStatus
import dev.ccsrasec.posterminal.domain.transaction.Transaction
import dev.ccsrasec.posterminal.domain.transaction.TransactionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import java.time.Instant

/** Mesmo contrato do repositório Room, em memória, incluindo a atualização condicional do markSync. */
class FakeTransactionRepository(
    initial: List<Transaction> = emptyList(),
) : TransactionRepository {
    private val state = MutableStateFlow(initial.associateBy { it.id })
    val saved = mutableListOf<Transaction>()

    val all: List<Transaction> get() = state.value.values.toList()

    fun get(id: String): Transaction? = state.value[id]

    override suspend fun save(transaction: Transaction) {
        saved += transaction
        state.value = state.value + (transaction.id to transaction)
    }

    override suspend fun findById(id: String): Transaction? = state.value[id]

    override fun observeCreatedBetween(range: ClosedRange<Instant>): Flow<List<Transaction>> =
        state.map { map -> map.values.filter { it.createdAt in range }.sortedByDescending { it.createdAt } }

    override suspend fun pendingSync(limit: Int): List<Transaction> =
        state.value.values
            .filter { it.syncStatus == SyncStatus.PENDING }
            .sortedBy { it.updatedAt }
            .take(limit)

    override suspend fun markSync(marks: List<SyncMark>) {
        var current = state.value
        marks.forEach { mark ->
            val tx = current[mark.transactionId]
            if (tx != null && tx.status == mark.status) {
                current = current + (tx.id to tx.copy(syncStatus = mark.syncStatus))
            }
        }
        state.value = current
    }

    override suspend fun resetFailedSync(): Int {
        val failed = state.value.values.filter { it.syncStatus == SyncStatus.FAILED }
        state.value = state.value + failed.associate { it.id to it.copy(syncStatus = SyncStatus.PENDING) }
        return failed.size
    }
}
