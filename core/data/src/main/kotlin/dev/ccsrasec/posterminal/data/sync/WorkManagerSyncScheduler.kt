package dev.ccsrasec.posterminal.data.sync

import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import dev.ccsrasec.posterminal.domain.sync.SyncScheduler
import java.time.Duration
import javax.inject.Inject

internal class WorkManagerSyncScheduler
    @Inject
    constructor(
        private val workManager: WorkManager,
    ) : SyncScheduler {
        override fun requestSync(delay: Duration) {
            val request =
                OneTimeWorkRequestBuilder<SyncWorker>()
                    .setConstraints(Constraints(requiredNetworkType = NetworkType.CONNECTED))
                    .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF)
                    .setInitialDelay(delay)
                    .addTag(UNIQUE_WORK)
                    .build()
            // APPEND_OR_REPLACE: uma venda fechada durante uma sincronização em andamento entra
            // numa execução seguinte, em vez de ser descartada (KEEP) ou cancelar a atual (REPLACE).
            workManager.enqueueUniqueWork(UNIQUE_WORK, ExistingWorkPolicy.APPEND_OR_REPLACE, request)
        }

        companion object {
            const val UNIQUE_WORK = "settlement-sync"
            private val BACKOFF = Duration.ofSeconds(10)
        }
    }
