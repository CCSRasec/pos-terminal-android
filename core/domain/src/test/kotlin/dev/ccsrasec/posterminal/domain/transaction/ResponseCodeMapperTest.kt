package dev.ccsrasec.posterminal.domain.transaction

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ResponseCodeMapperTest {
    @Test
    fun `so 00 e aprovado`() {
        assertTrue(ResponseCodeMapper.isApproved("00"))
        assertFalse(ResponseCodeMapper.isApproved("0"))
        assertFalse(ResponseCodeMapper.isApproved("51"))
    }

    @Test
    fun `mapeia codigos conhecidos`() {
        val expected =
            mapOf(
                "05" to DeclineReason.DO_NOT_HONOR,
                "51" to DeclineReason.INSUFFICIENT_FUNDS,
                "54" to DeclineReason.EXPIRED_CARD,
                "55" to DeclineReason.INVALID_PIN,
                "57" to DeclineReason.NOT_PERMITTED,
                "58" to DeclineReason.NOT_PERMITTED,
                "59" to DeclineReason.SUSPECTED_FRAUD,
                "91" to DeclineReason.ISSUER_UNAVAILABLE,
                "96" to DeclineReason.ISSUER_UNAVAILABLE,
            )
        expected.forEach { (code, reason) -> assertEquals(code, reason, ResponseCodeMapper.declineReasonFor(code)) }
    }

    @Test
    fun `codigo desconhecido vira negacao generica, inclusive 00`() {
        assertEquals(DeclineReason.UNKNOWN, ResponseCodeMapper.declineReasonFor("ZZ"))
        assertEquals(DeclineReason.UNKNOWN, ResponseCodeMapper.declineReasonFor(""))
        assertEquals(DeclineReason.UNKNOWN, ResponseCodeMapper.declineReasonFor("00"))
    }
}
