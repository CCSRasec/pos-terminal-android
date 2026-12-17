package dev.ccsrasec.posterminal.domain.payment

import dev.ccsrasec.posterminal.domain.money.Money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class InstallmentPolicyTest {
    @Test
    fun `divisao exata gera parcelas iguais`() {
        val plan = InstallmentPolicy.split(Money(30_000), 3)
        assertEquals(List(3) { Money(10_000) }, plan.installments)
    }

    @Test
    fun `resto da divisao vai para a primeira parcela`() {
        val plan = InstallmentPolicy.split(Money(10_000), 3)
        assertEquals(listOf(Money(3_334), Money(3_333), Money(3_333)), plan.installments)
    }

    @Test
    fun `soma das parcelas sempre bate com o total`() {
        for (total in listOf(1_001L, 9_999L, 12_345L, 100_007L, 5_000_000L)) {
            for (count in 1..12) {
                val plan = InstallmentPolicy.split(Money(total), count)
                assertEquals("total=$total count=$count", total, plan.installments.sumOf { it.cents })
                assertEquals(count, plan.count)
                val distinct = plan.installments.drop(1).toSet()
                assertTrue("parcelas depois da primeira devem ser iguais", distinct.size <= 1)
                assertTrue(plan.installments.first() >= plan.installments.last())
            }
        }
    }

    @Test
    fun `numero maximo de parcelas respeita a parcela minima de 5 reais`() {
        assertEquals(1, InstallmentPolicy.maxInstallmentsFor(Money(999)))
        assertEquals(2, InstallmentPolicy.maxInstallmentsFor(Money(1_000)))
        assertEquals(2, InstallmentPolicy.maxInstallmentsFor(Money(1_499)))
        assertEquals(3, InstallmentPolicy.maxInstallmentsFor(Money(1_500)))
        assertEquals(12, InstallmentPolicy.maxInstallmentsFor(Money(6_000)))
        assertEquals(12, InstallmentPolicy.maxInstallmentsFor(Money(1_000_000)))
    }

    @Test
    fun `opcoes de parcelamento vao de 2 ate o maximo permitido`() {
        assertEquals(emptyList<Int>(), InstallmentPolicy.availableInstallments(Money(999)))
        assertEquals(listOf(2), InstallmentPolicy.availableInstallments(Money(1_000)))
        assertEquals((2..12).toList(), InstallmentPolicy.availableInstallments(Money(100_000)))
    }

    @Test
    fun `isAllowed recusa parcela abaixo do minimo e fora de 2 a 12`() {
        assertTrue(InstallmentPolicy.isAllowed(Money(1_500), 3))
        assertFalse(InstallmentPolicy.isAllowed(Money(1_499), 3))
        assertFalse(InstallmentPolicy.isAllowed(Money(100_000), 1))
        assertFalse(InstallmentPolicy.isAllowed(Money(100_000), 13))
    }

    @Test
    fun `parcelado so aceita de 2 a 12 vezes`() {
        assertThrows(IllegalArgumentException::class.java) { PaymentMethod.CreditInstallments(1) }
        assertThrows(IllegalArgumentException::class.java) { PaymentMethod.CreditInstallments(13) }
        assertEquals(12, PaymentMethod.CreditInstallments(12).installments)
    }
}
