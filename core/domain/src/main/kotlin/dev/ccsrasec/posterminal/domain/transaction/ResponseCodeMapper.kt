package dev.ccsrasec.posterminal.domain.transaction

/**
 * Códigos de resposta no padrão ISO 8583 (campo 39), que as adquirentes repassam do emissor.
 * Qualquer código desconhecido vira [DeclineReason.UNKNOWN]: nunca tratamos como aprovado.
 */
object ResponseCodeMapper {
    const val APPROVED = "00"

    private val reasons =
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

    fun isApproved(code: String): Boolean = code == APPROVED

    fun declineReasonFor(code: String): DeclineReason = reasons[code] ?: DeclineReason.UNKNOWN
}
