package dev.ccsrasec.posterminal.domain.usecase

import dev.ccsrasec.posterminal.domain.time.BusinessCalendar
import dev.ccsrasec.posterminal.domain.transaction.Transaction
import dev.ccsrasec.posterminal.domain.transaction.TransactionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Clock
import javax.inject.Inject

class ObserveTodayTransactionsUseCase
    @Inject
    constructor(
        private val repository: TransactionRepository,
        private val calendar: BusinessCalendar,
        private val clock: Clock,
    ) {
        operator fun invoke(): Flow<List<Transaction>> =
            repository
                .observeCreatedBetween(calendar.dayBounds(clock.instant()))
                .map { list -> list.sortedByDescending { it.createdAt } }
    }
