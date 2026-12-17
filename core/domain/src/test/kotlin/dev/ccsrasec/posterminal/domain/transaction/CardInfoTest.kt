package dev.ccsrasec.posterminal.domain.transaction

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test

class CardInfoTest {
    @Test
    fun `mascara o PAN mostrando so os 4 ultimos digitos`() {
        assertEquals("**** **** **** 1234", CardInfo(CardBrand.ELO, "1234").maskedPan)
    }

    @Test
    fun `recusa qualquer coisa que nao seja exatamente 4 digitos`() {
        listOf("123", "12345", "12a4", "4111111111111111").forEach { value ->
            assertThrows(IllegalArgumentException::class.java) { CardInfo(CardBrand.VISA, value) }
        }
    }

    @Test
    fun `toString nao expoe nada alem do mascarado`() {
        val text = CardInfo(CardBrand.VISA, "9876").toString()
        assertEquals("CardInfo(brand=VISA, pan=**** **** **** 9876)", text)
        assertFalse(text.contains("lastFourDigits"))
    }
}
