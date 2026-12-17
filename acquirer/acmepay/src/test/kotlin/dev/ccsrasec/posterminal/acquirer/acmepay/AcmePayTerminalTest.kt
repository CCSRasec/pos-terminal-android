package dev.ccsrasec.posterminal.acquirer.acmepay

import app.cash.turbine.test
import dev.ccsrasec.posterminal.acquirer.acmepay.sdk.AcmePayConfig
import dev.ccsrasec.posterminal.acquirer.acmepay.sdk.AcmePaySdk
import dev.ccsrasec.posterminal.domain.money.Money
import dev.ccsrasec.posterminal.domain.payment.PaymentMethod
import dev.ccsrasec.posterminal.domain.terminal.AuthorizationRequest
import dev.ccsrasec.posterminal.domain.terminal.AuthorizationResult
import dev.ccsrasec.posterminal.domain.terminal.RefundRequest
import dev.ccsrasec.posterminal.domain.terminal.RefundResult
import dev.ccsrasec.posterminal.domain.terminal.TerminalEvent
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

@OptIn(ExperimentalCoroutinesApi::class)
class AcmePayTerminalTest {
    private val noFailures =
        AcmePayConfig(
            cardReadDelayMillis = 1_000,
            authorizationDelayMillis = 500,
            declineRate = 0.0,
            communicationErrorRate = 0.0,
        )

    private fun TestScope.terminal(config: AcmePayConfig = noFailures) =
        AcmePayTerminal(
            AcmePaySdk(config, backgroundScope, Random(7)),
        )

    private fun request(cents: Long) =
        AuthorizationRequest(
            "order-1",
            Money(cents),
            PaymentMethod.CreditInstallments(3),
        )

    @Test
    fun `traduz os callbacks do SDK em eventos, respeitando a latencia`() =
        runTest {
            terminal().authorize(request(10_000)).test {
                assertEquals(TerminalEvent.WaitingCard, awaitItem())
                val card = (awaitItem() as TerminalEvent.CardDetected).card
                assertEquals(1_000, currentTime)
                assertEquals(TerminalEvent.Processing, awaitItem())
                val result = (awaitItem() as TerminalEvent.Completed).result as AuthorizationResult.Approved
                assertEquals(1_500, currentTime)
                assertEquals(card, result.card)
                assertEquals(6, result.authorizationCode.length)
                assertEquals("000001", result.nsu)
                awaitComplete()
            }
        }

    @Test
    fun `centavos de teste forcam a negacao correspondente`() =
        runTest {
            val completed =
                terminal()
                    .authorize(
                        request(1_051),
                    ).first { it is TerminalEvent.Completed } as TerminalEvent.Completed
            val declined = completed.result as AuthorizationResult.Declined
            assertEquals("51", declined.responseCode)
            assertTrue(declined.card != null)
        }

    @Test
    fun `taxa de negacao 100 por cento sempre nega`() =
        runTest {
            val terminal = terminal(noFailures.copy(declineRate = 1.0))
            repeat(5) {
                val completed =
                    terminal
                        .authorize(
                            request(10_000),
                        ).first { it is TerminalEvent.Completed } as TerminalEvent.Completed
                assertTrue(completed.result is AuthorizationResult.Declined)
            }
        }

    @Test
    fun `erro de comunicacao do SDK encerra o fluxo com excecao`() =
        runTest {
            terminal(noFailures.copy(communicationErrorRate = 1.0)).authorize(request(10_000)).test {
                skipItems(3)
                assertTrue(awaitError() is TerminalCommunicationException)
            }
        }

    @Test
    fun `cancelar a coleta aborta a operacao no SDK`() =
        runTest {
            val events = mutableListOf<TerminalEvent>()
            val job = launch { terminal().authorize(request(10_000)).collect { events += it } }
            runCurrent()
            job.cancel()
            advanceTimeBy(10_000)
            assertEquals(listOf<TerminalEvent>(TerminalEvent.WaitingCard), events)
        }

    @Test
    fun `estorno com dados da autorizacao e aprovado`() =
        runTest {
            val result = terminal().refund(RefundRequest("order-1", Money(10_000), "123456", "000001"))
            assertEquals(RefundResult.Approved, result)
        }

    @Test
    fun `estorno sem codigo de autorizacao valido e negado`() =
        runTest {
            val result = terminal().refund(RefundRequest("order-1", Money(10_000), "12", "000001"))
            assertEquals(RefundResult.Declined("12"), result)
        }
}
