package dev.ccsrasec.posterminal.acquirer.sandbox

import dev.ccsrasec.posterminal.domain.money.Money
import dev.ccsrasec.posterminal.domain.payment.PaymentMethod
import dev.ccsrasec.posterminal.domain.terminal.AuthorizationRequest
import dev.ccsrasec.posterminal.domain.terminal.AuthorizationResult
import dev.ccsrasec.posterminal.domain.terminal.RefundRequest
import dev.ccsrasec.posterminal.domain.terminal.RefundResult
import dev.ccsrasec.posterminal.domain.terminal.TerminalEvent
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SandboxTerminalTest {
    @Test
    fun `aprova qualquer valor, inclusive os centavos que negam na Acme Pay`() =
        runTest {
            val terminal = SandboxTerminal()
            val events = terminal.authorize(AuthorizationRequest("o", Money(1_051), PaymentMethod.Debit)).toList()
            assertEquals(TerminalEvent.WaitingCard, events.first())
            val result = (events.last() as TerminalEvent.Completed).result
            assertTrue(result is AuthorizationResult.Approved)
            assertEquals(RefundResult.Approved, terminal.refund(RefundRequest("o", Money(1_051), "000001", "000001")))
        }
}
