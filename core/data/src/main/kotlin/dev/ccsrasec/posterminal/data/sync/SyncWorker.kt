package dev.ccsrasec.posterminal.data.sync

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dev.ccsrasec.posterminal.domain.sync.SyncScheduler
import dev.ccsrasec.posterminal.domain.usecase.SyncPendingTransactionsUseCase

@HiltWorker
class SyncWorker
    @AssistedInject
    constructor(
        @Assisted context: Context,
        @Assisted params: WorkerParameters,
        private val syncPending: SyncPendingTransactionsUseCase,
        private val scheduler: SyncScheduler,
    ) : CoroutineWorker(context, params) {
        override suspend fun doWork(): Result =
            when (val decision = SyncWorkPolicy.decide(syncPending(), runAttemptCount)) {
                SyncDecision.Success -> Result.success()
                SyncDecision.Retry -> Result.retry()
                SyncDecision.GiveUp -> Result.failure()
                is SyncDecision.RescheduleAfter -> {
                    scheduler.requestSync(decision.delay)
                    Result.success()
                }
            }
    }
