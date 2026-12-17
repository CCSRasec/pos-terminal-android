package dev.ccsrasec.posterminal.domain.usecase

import app.cash.turbine.test
import dev.ccsrasec.posterminal.domain.testing.FakeTransactionRepository
import dev.ccsrasec.posterminal.domain.testing.Fixtures
import dev.ccsrasec.posterminal.domain.time.BusinessCalendar
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class ObserveTodayTransactionsUseCaseTest {
    @Test
    fun `so vendas do dia local, mais recentes primeiro`() =
        runTest {
            val yesterday = Fixtures.approved(id = "old", at = Fixtures.NOON.minusSeconds(86_400))
            val morning = Fixtures.approved(id = "morning", at = Fixtures.NOON.minusSeconds(3 * 3_600))
            val afternoon = Fixtures.declined(id = "afternoon", at = Fixtures.NOON.plusSeconds(3 * 3_600))
            val repository = FakeTransactionRepository(listOf(yesterday, morning, afternoon))
            val useCase =
                ObserveTodayTransactionsUseCase(
                    repository,
                    BusinessCalendar(Fixtures.SAO_PAULO),
                    Fixtures.clockAt(Fixtures.NOON),
                )

            useCase().test {
                assertEquals(listOf("afternoon", "morning"), awaitItem().map { it.id })
                cancelAndIgnoreRemainingEvents()
            }
        }
}
