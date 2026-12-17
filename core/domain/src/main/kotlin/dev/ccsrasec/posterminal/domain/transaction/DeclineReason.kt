package dev.ccsrasec.posterminal.domain.transaction

enum class DeclineReason {
    INSUFFICIENT_FUNDS,
    EXPIRED_CARD,
    INVALID_PIN,
    NOT_PERMITTED,
    DO_NOT_HONOR,
    SUSPECTED_FRAUD,
    ISSUER_UNAVAILABLE,
    TERMINAL_ERROR,
    UNKNOWN,
}
