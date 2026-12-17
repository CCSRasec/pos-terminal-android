package dev.ccsrasec.posterminal.domain.transaction

import dev.ccsrasec.posterminal.domain.money.Money
import dev.ccsrasec.posterminal.domain.payment.PaymentMethod
import dev.ccsrasec.posterminal.domain.testing.FakePaymentTerminal.Companion.TEST_CARD
import dev.ccsrasec.posterminal.domain.testing.Fixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class TransactionTest {
    private val t0 = Instant.parse("2026-12-16T15:00:00Z")
    private val t1 = t0.plusSeconds(5)
    private val created = Transaction.create("tx", Money(1_000), PaymentMethod.Debit, t0)

    @Test
    fun `tabela de transicoes permitidas`() {
        val allowed =
            mapOf(
                TransactionStatus.CREATED to setOf(TransactionStatus.AUTHORIZING),
                TransactionStatus.AUTHORIZING to setOf(TransactionStatus.APPROVED, TransactionStatus.DECLINED),
                TransactionStatus.APPROVED to setOf(TransactionStatus.REFUNDED),
                TransactionStatus.DECLINED to emptySet(),
                TransactionStatus.REFUNDED to emptySet(),
            )
        for (from in TransactionStatus.entries) {
            for (to in TransactionStatus.entries) {
                assertEquals("$from -> $to", to in allowed.getValue(from), from.canTransitionTo(to))
            }
        }
    }

    @Test
    fun `caminho feliz ate o estorno`() {
        val authorizing = created.startAuthorization(t0)
        val approved = authorizing.approve(t1, TEST_CARD, "123456", "000001")
        val refunded = approved.refund(t1.plusSeconds(60))

        assertEquals(TransactionStatus.AUTHORIZING, authorizing.status)
        assertEquals(TransactionStatus.APPROVED, approved.status)
        assertEquals("123456", approved.authorizationCode)
        assertEquals(t1, approved.updatedAt)
        assertEquals(TransactionStatus.REFUNDED, refunded.status)
        assertEquals(t1.plusSeconds(60), refunded.refundedAt)
    }

    @Test
    fun `nao aprova sem passar por autorizacao`() {
        assertThrows(IllegalTransitionException::class.java) { created.approve(t1, TEST_CARD, "1", "1") }
    }

    @Test
    fun `nao estorna negada nem estorna duas vezes`() {
        assertThrows(IllegalTransitionException::class.java) { Fixtures.declined().refund(t1) }
        val refunded = Fixtures.approved().refund(t1)
        assertThrows(IllegalTransitionException::class.java) { refunded.refund(t1) }
    }

    @Test
    fun `so estado final fica pendente de sincronizacao`() {
        assertEquals(SyncStatus.NOT_READY, created.syncStatus)
        val authorizing = created.startAuthorization(t0)
        assertEquals(SyncStatus.NOT_READY, authorizing.syncStatus)
        assertEquals(SyncStatus.PENDING, authorizing.decline(t1, DeclineReason.DO_NOT_HONOR, null).syncStatus)

        val sentApproved = Fixtures.approved().copy(syncStatus = SyncStatus.SENT)
        assertEquals(SyncStatus.PENDING, sentApproved.refund(t1).syncStatus)
    }

    @Test
    fun `chave de idempotencia muda com o estado final`() {
        val approved = Fixtures.approved(id = "abc")
        val refunded = approved.refund(t1)
        assertEquals("abc:APPROVED", approved.idempotencyKey)
        assertEquals("abc:REFUNDED", refunded.idempotencyKey)
        assertNotEquals(approved.idempotencyKey, refunded.idempotencyKey)
    }

    @Test
    fun `isFinal so para aprovada, negada e estornada`() {
        assertFalse(TransactionStatus.CREATED.isFinal)
        assertFalse(TransactionStatus.AUTHORIZING.isFinal)
        assertTrue(TransactionStatus.APPROVED.isFinal)
        assertTrue(TransactionStatus.DECLINED.isFinal)
        assertTrue(TransactionStatus.REFUNDED.isFinal)
    }
}
