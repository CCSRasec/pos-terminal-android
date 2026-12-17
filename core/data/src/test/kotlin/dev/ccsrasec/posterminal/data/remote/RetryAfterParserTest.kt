package dev.ccsrasec.posterminal.data.remote

import dev.ccsrasec.posterminal.domain.testing.Fixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Duration
import java.time.Instant

class RetryAfterParserTest {
    private val parser = RetryAfterParser(Fixtures.clockAt(Instant.parse("2026-12-16T15:00:00Z")))

    @Test
    fun `segundos`() {
        assertEquals(Duration.ofSeconds(120), parser.parse("120"))
        assertEquals(Duration.ZERO, parser.parse("0"))
        assertEquals(Duration.ofSeconds(5), parser.parse(" 5 "))
    }

    @Test
    fun `data HTTP no futuro vira a diferenca para agora`() {
        assertEquals(Duration.ofSeconds(90), parser.parse("Wed, 16 Dec 2026 15:01:30 GMT"))
    }

    @Test
    fun `ausente, invalido, negativo ou no passado vira null`() {
        assertNull(parser.parse(null))
        assertNull(parser.parse(""))
        assertNull(parser.parse("soon"))
        assertNull(parser.parse("-3"))
        assertNull(parser.parse("Wed, 16 Dec 2026 14:59:00 GMT"))
    }
}
