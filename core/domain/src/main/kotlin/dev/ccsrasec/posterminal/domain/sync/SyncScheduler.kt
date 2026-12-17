package dev.ccsrasec.posterminal.domain.sync

import java.time.Duration

interface SyncScheduler {
    fun requestSync(delay: Duration = Duration.ZERO)
}
