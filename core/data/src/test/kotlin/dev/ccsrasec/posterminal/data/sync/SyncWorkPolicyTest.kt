package dev.ccsrasec.posterminal.data.sync

import dev.ccsrasec.posterminal.domain.usecase.SyncOutcome
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Duration

class SyncWorkPolicyTest {
    @Test
    fun `concluido e sucesso mesmo com itens rejeitados`() {
        assertEquals(SyncDecision.Success, SyncWorkPolicy.decide(SyncOutcome.Completed(3, 1), runAttemptCount = 0))
    }

    @Test
    fun `429 reagenda com o tempo pedido pelo servidor`() {
        assertEquals(
            SyncDecision.RescheduleAfter(Duration.ofSeconds(42)),
            SyncWorkPolicy.decide(SyncOutcome.RateLimited(Duration.ofSeconds(42), 0), runAttemptCount = 0),
        )
    }

    @Test
    fun `429 sem Retry-After usa o padrao e nunca passa do teto`() {
        assertEquals(
            SyncDecision.RescheduleAfter(SyncWorkPolicy.DEFAULT_RETRY_AFTER),
            SyncWorkPolicy.decide(SyncOutcome.RateLimited(null, 0), 0),
        )
        assertEquals(
            SyncDecision.RescheduleAfter(SyncWorkPolicy.MAX_RETRY_AFTER),
            SyncWorkPolicy.decide(SyncOutcome.RateLimited(Duration.ofHours(3), 0), 0),
        )
    }

    @Test
    fun `indisponivel tenta de novo ate o limite de tentativas`() {
        val outcome = SyncOutcome.Unavailable(0)
        assertEquals(SyncDecision.Retry, SyncWorkPolicy.decide(outcome, runAttemptCount = 0))
        assertEquals(
            SyncDecision.Retry,
            SyncWorkPolicy.decide(
                outcome,
                runAttemptCount =
                    SyncWorkPolicy.MAX_ATTEMPTS - 2,
            ),
        )
        assertEquals(
            SyncDecision.GiveUp,
            SyncWorkPolicy.decide(
                outcome,
                runAttemptCount =
                    SyncWorkPolicy.MAX_ATTEMPTS - 1,
            ),
        )
    }
}
