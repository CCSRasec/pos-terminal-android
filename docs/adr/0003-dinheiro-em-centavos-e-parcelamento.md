# 0003 — Dinheiro em centavos e parcelamento sem perder centavo

**Status:** aceita

## Contexto

Valor de venda, parcela e total do dia não podem ter erro de arredondamento: um centavo de diferença entre o que o terminal autorizou e o que o backend recebe vira divergência no fechamento. `Double` não representa 0,10 com exatidão, e dividir R$ 100,00 em 3 parcelas não dá conta exata.

## Decisão

- **`Money` é um `value class` sobre `Long` de centavos**, sem custo de alocação. Não aceita negativo (estorno é um estado da transação, não um valor negativo) e soma/subtrai com `Math.addExact`/`subtractExact`, que estouram em vez de dar a volta.
- **Entrada estilo maquininha**: cada dígito empurra os anteriores (`1`, `2`, `5` → R$ 1,25). O valor nunca passa por texto com vírgula nem por ponto flutuante.
- **Formatação própria** (`MoneyFormatter`), sem `NumberFormat`/`Locale`, para o comprovante sair idêntico em qualquer aparelho.
- **Parcelamento** (`InstallmentPolicy.split`): divisão inteira; **o resto vai para a primeira parcela**. R$ 100,00 em 3x = R$ 33,34 + 2 × R$ 33,33. A soma bate sempre com o total e as demais parcelas ficam iguais, o que simplifica a exibição ("1x de 33,34 + 2x de 33,33").
- **Limites** (`AmountPolicy` e `InstallmentPolicy`):

  | Regra | Valor |
  |---|---|
  | Valor mínimo da venda | R$ 1,00 |
  | Valor máximo da venda | R$ 50.000,00 |
  | Parcelas | 2 a 12 |
  | Parcela mínima | R$ 5,00 (logo, parcelado a partir de R$ 10,00) |

  O máximo de parcelas é `min(12, total / 5,00)`. A tela só oferece opções válidas e o caso de uso valida de novo antes de chamar o terminal.

## Alternativas consideradas

- **Resto na última parcela.** Também fecha a conta. Preferimos a primeira por ser o padrão mais comum em comprovantes de cartão e porque a parcela que o cliente paga primeiro é a que ele confere no ato.
- **Distribuir o resto, um centavo por parcela.** Dá parcelas "mais justas" (33,34 + 33,33 + 33,33 é o mesmo aqui, mas com resto 2 seriam duas parcelas diferentes), porém gera mais de dois valores distintos e complica comprovante e conferência.
- **`BigDecimal`.** Correto, mas mais verboso e com escala para gerenciar. Centavos inteiros resolvem tudo que o domínio precisa.

## Consequências

- Nenhum cálculo de dinheiro usa ponto flutuante; os testes verificam que a soma das parcelas bate com o total para várias combinações de valor e número de parcelas.
- Os limites são constantes do domínio. Em produção viriam da configuração do estabelecimento (MCC, plano contratado); o contrato já permite isso trocando os `object` por classes injetadas.
- Juros de parcelamento (parcelado emissor) não estão no escopo: o app modela só o parcelado lojista, sem juros.
