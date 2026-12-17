package dev.ccsrasec.posterminal.domain.transaction

enum class SyncStatus {
    /** Transação ainda em andamento: ainda não há o que enviar ao backend. */
    NOT_READY,
    PENDING,
    SENT,
    FAILED,
}
