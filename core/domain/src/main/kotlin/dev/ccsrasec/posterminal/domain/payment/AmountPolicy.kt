package dev.ccsrasec.posterminal.domain.payment

import dev.ccsrasec.posterminal.domain.money.Money

sealed interface AmountValidation {
    data object Valid : AmountValidation

    data class BelowMinimum(
        val minimum: Money,
    ) : AmountValidation

    data class AboveMaximum(
        val maximum: Money,
    ) : AmountValidation
}

object AmountPolicy {
    val MINIMUM = Money(100)
    val MAXIMUM = Money(5_000_000)

    fun validate(amount: Money): AmountValidation =
        when {
            amount < MINIMUM -> AmountValidation.BelowMinimum(MINIMUM)
            amount > MAXIMUM -> AmountValidation.AboveMaximum(MAXIMUM)
            else -> AmountValidation.Valid
        }
}
