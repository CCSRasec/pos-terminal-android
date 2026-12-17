package dev.ccsrasec.posterminal.domain.payment

import dev.ccsrasec.posterminal.domain.money.Money

data class InstallmentPlan(
    val total: Money,
    val installments: List<Money>,
) {
    val count: Int get() = installments.size
}

object InstallmentPolicy {
    const val MIN_INSTALLMENTS = 2
    const val MAX_INSTALLMENTS = 12
    val MINIMUM_INSTALLMENT = Money(500)

    /**
     * Divide em parcelas inteiras de centavos; o resto da divisão vai para a primeira parcela,
     * assim a soma bate sempre com o total e as demais parcelas ficam iguais.
     */
    fun split(
        total: Money,
        count: Int,
    ): InstallmentPlan {
        require(count >= 1) { "Installment count must be positive: $count" }
        val base = total.cents / count
        val remainder = total.cents % count
        val parcels = List(count) { index -> Money(if (index == 0) base + remainder else base) }
        return InstallmentPlan(total, parcels)
    }

    fun maxInstallmentsFor(total: Money): Int {
        val byMinimum = (total.cents / MINIMUM_INSTALLMENT.cents).toInt()
        return byMinimum.coerceAtMost(MAX_INSTALLMENTS)
    }

    fun availableInstallments(total: Money): List<Int> {
        val max = maxInstallmentsFor(total)
        return if (max < MIN_INSTALLMENTS) emptyList() else (MIN_INSTALLMENTS..max).toList()
    }

    fun isAllowed(
        total: Money,
        count: Int,
    ): Boolean = count in MIN_INSTALLMENTS..maxInstallmentsFor(total)
}
