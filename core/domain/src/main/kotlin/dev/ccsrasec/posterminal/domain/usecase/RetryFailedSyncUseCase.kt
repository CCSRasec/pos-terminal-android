package dev.ccsrasec.posterminal.domain.usecase

import dev.ccsrasec.posterminal.domain.sync.SyncScheduler
import dev.ccsrasec.posterminal.domain.transaction.TransactionRepository
import javax.inject.Inject

class RetryFailedSyncUseCase
    @Inject
    constructor(
        private val repository: TransactionRepository,
        private val syncScheduler: SyncScheduler,
    ) {
        suspend operator fun invoke() {
            repository.resetFailedSync()
            syncScheduler.requestSync()
        }
    }
