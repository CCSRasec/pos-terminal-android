package dev.ccsrasec.posterminal.domain.transaction

enum class TransactionStatus {
    CREATED,
    AUTHORIZING,
    APPROVED,
    DECLINED,
    REFUNDED,
    ;

    val isFinal: Boolean get() = this == APPROVED || this == DECLINED || this == REFUNDED

    fun canTransitionTo(target: TransactionStatus): Boolean = target in allowedTargets()

    private fun allowedTargets(): Set<TransactionStatus> =
        when (this) {
            CREATED -> setOf(AUTHORIZING)
            AUTHORIZING -> setOf(APPROVED, DECLINED)
            APPROVED -> setOf(REFUNDED)
            DECLINED, REFUNDED -> emptySet()
        }
}

class IllegalTransitionException(
    from: TransactionStatus,
    to: TransactionStatus,
) : IllegalStateException("Transition $from -> $to is not allowed")
