package dev.ccsrasec.posterminal.domain.payment

sealed interface PaymentMethod {
    val installments: Int

    data object Debit : PaymentMethod {
        override val installments: Int = 1
    }

    data object CreditFull : PaymentMethod {
        override val installments: Int = 1
    }

    data class CreditInstallments(
        override val installments: Int,
    ) : PaymentMethod {
        init {
            require(installments in InstallmentPolicy.MIN_INSTALLMENTS..InstallmentPolicy.MAX_INSTALLMENTS) {
                "Installments must be between ${InstallmentPolicy.MIN_INSTALLMENTS} and " +
                    "${InstallmentPolicy.MAX_INSTALLMENTS}: $installments"
            }
        }
    }
}
