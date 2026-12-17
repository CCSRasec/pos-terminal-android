package dev.ccsrasec.posterminal.data.sync

import dev.ccsrasec.posterminal.domain.usecase.SyncOutcome
import java.time.Duration

sealed interface SyncDecision {
    data object Success : SyncDecision

    /** Deixa o WorkManager reagendar com o backoff exponencial configurado. */
    data object Retry : SyncDecision

    /** O servidor disse quando voltar (429 + Retry-After): agenda uma nova execução com esse atraso. */
    data class RescheduleAfter(
        val delay: Duration,
    ) : SyncDecision

    data object GiveUp : SyncDecision
}

object SyncWorkPolicy {
    const val MAX_ATTEMPTS = 5
    val DEFAULT_RETRY_AFTER: Duration = Duration.ofSeconds(30)
    val MAX_RETRY_AFTER: Duration = Duration.ofMinutes(15)

    fun decide(
        outcome: SyncOutcome,
        runAttemptCount: Int,
    ): SyncDecision =
        when (outcome) {
            is SyncOutcome.Completed -> SyncDecision.Success
            is SyncOutcome.RateLimited -> {
                val delay = (outcome.retryAfter ?: DEFAULT_RETRY_AFTER).coerceAtMost(MAX_RETRY_AFTER)
                SyncDecision.RescheduleAfter(delay)
            }
            is SyncOutcome.Unavailable ->
                if (runAttemptCount + 1 < MAX_ATTEMPTS) SyncDecision.Retry else SyncDecision.GiveUp
        }

    private fun Duration.coerceAtMost(max: Duration): Duration = if (this > max) max else this
}
