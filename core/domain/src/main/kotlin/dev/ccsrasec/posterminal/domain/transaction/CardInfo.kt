package dev.ccsrasec.posterminal.domain.transaction

enum class CardBrand(
    val label: String,
) {
    VISA("VISA"),
    MASTERCARD("MASTERCARD"),
    ELO("ELO"),
    AMEX("AMEX"),
    HIPERCARD("HIPERCARD"),
    OTHER("CARTAO"),
}

/**
 * Único dado de cartão que o app conhece. O SDK da adquirente entrega só a bandeira e os
 * últimos 4 dígitos; PAN, trilha e PIN nunca saem do kernel do terminal.
 */
data class CardInfo(
    val brand: CardBrand,
    val lastFourDigits: String,
) {
    init {
        require(lastFourDigits.length == 4 && lastFourDigits.all(Char::isDigit)) {
            "lastFourDigits must have exactly 4 digits"
        }
    }

    val maskedPan: String get() = "**** **** **** $lastFourDigits"

    override fun toString(): String = "CardInfo(brand=$brand, pan=$maskedPan)"
}
