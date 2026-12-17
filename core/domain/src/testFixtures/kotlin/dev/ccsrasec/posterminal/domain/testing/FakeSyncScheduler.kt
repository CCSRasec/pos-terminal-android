package dev.ccsrasec.posterminal.domain.testing

import dev.ccsrasec.posterminal.domain.sync.SyncScheduler
import java.time.Duration

class FakeSyncScheduler : SyncScheduler {
    val requests = mutableListOf<Duration>()

    override fun requestSync(delay: Duration) {
        requests += delay
    }
}
