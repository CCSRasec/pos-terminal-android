package dev.ccsrasec.posterminal.domain.money

/**
 * Formata em reais (pt-BR) sem passar por Double nem depender do Locale do aparelho,
 * para o comprovante sair igual em qualquer terminal.
 */
object MoneyFormatter {
    fun format(money: Money): String {
        val reais = money.cents / 100
        val cents = money.cents % 100
        val groupedReais =
            reais
                .toString()
                .reversed()
                .chunked(3)
                .joinToString(".")
                .reversed()
        return "R$ $groupedReais,${cents.toString().padStart(2, '0')}"
    }
}
