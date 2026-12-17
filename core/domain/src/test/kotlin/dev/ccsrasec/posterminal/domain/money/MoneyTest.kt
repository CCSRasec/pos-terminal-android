package dev.ccsrasec.posterminal.domain.money

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class MoneyTest {
    @Test
    fun `soma e subtrai em centavos`() {
        assertEquals(Money(1_050), Money(1_000) + Money(50))
        assertEquals(Money(950), Money(1_000) - Money(50))
    }

    @Test
    fun `nao aceita valor negativo`() {
        assertThrows(IllegalArgumentException::class.java) { Money(-1) }
        assertThrows(IllegalArgumentException::class.java) { Money(10) - Money(11) }
    }

    @Test
    fun `soma que estoura Long falha em vez de dar a volta`() {
        assertThrows(ArithmeticException::class.java) { Money(Long.MAX_VALUE) + Money(1) }
    }

    @Test
    fun `compara pelo valor em centavos`() {
        assertTrue(Money(101) > Money(100))
    }

    @Test
    fun `formata em reais com separador de milhar`() {
        assertEquals("R$ 0,00", MoneyFormatter.format(Money.ZERO))
        assertEquals("R$ 0,05", MoneyFormatter.format(Money(5)))
        assertEquals("R$ 1,50", MoneyFormatter.format(Money(150)))
        assertEquals("R$ 999,99", MoneyFormatter.format(Money(99_999)))
        assertEquals("R$ 1.000,00", MoneyFormatter.format(Money(100_000)))
        assertEquals("R$ 50.000,00", MoneyFormatter.format(Money(5_000_000)))
        assertEquals("R$ 1.234.567,89", MoneyFormatter.format(Money(123_456_789)))
    }
}
