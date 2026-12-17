package dev.ccsrasec.posterminal.domain.payment

import dev.ccsrasec.posterminal.domain.money.Money
import org.junit.Assert.assertEquals
import org.junit.Test

class AmountPolicyTest {
    @Test
    fun `abaixo de 1 real e invalido`() {
        assertEquals(AmountValidation.BelowMinimum(Money(100)), AmountPolicy.validate(Money(99)))
        assertEquals(AmountValidation.BelowMinimum(Money(100)), AmountPolicy.validate(Money.ZERO))
    }

    @Test
    fun `limites sao inclusivos`() {
        assertEquals(AmountValidation.Valid, AmountPolicy.validate(Money(100)))
        assertEquals(AmountValidation.Valid, AmountPolicy.validate(Money(5_000_000)))
    }

    @Test
    fun `acima de 50 mil reais e invalido`() {
        assertEquals(AmountValidation.AboveMaximum(Money(5_000_000)), AmountPolicy.validate(Money(5_000_001)))
    }
}
