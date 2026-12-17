# 0005 — Room como fonte única de verdade, offline-first, datas em UTC

**Status:** aceita

## Contexto

O terminal autoriza a venda direto com a adquirente pelo SDK, mas o envio para o backend de liquidação pode falhar (rede móvel instável, servidor fora do ar). A venda aprovada não pode se perder nem depender do backend para aparecer no histórico.

## Decisão

- **Room é a fonte única.** Toda mudança de estado da transação é gravada antes de qualquer outra coisa. O histórico observa o banco (`Flow` do DAO) e se atualiza sozinho quando uma venda é aprovada, estornada ou enviada.
- **Rede só como destino.** O envio lê do banco o que está `PENDING` e marca o resultado de volta ([ADR 0006](0006-sincronizacao-em-lotes-idempotente.md)). A UI nunca espera a rede.
- **Esquema explícito.** Colunas primitivas (`amount_cents`, `method`, `status` como texto), mapeadas por `TransactionMapper`. O domínio não carrega anotações do Room. `exportSchema = true` gera o JSON do esquema em `core/data/schemas/`, versionado, para revisar migrações.
- **Índices** em `created_at` (histórico do dia) e `sync_status` (fila de envio).
- **Atualização condicional do envio.** `markSync` só altera a linha se o `status` ainda for o que foi enviado (`WHERE id = :id AND status = :status`). Se a venda foi estornada enquanto o lote estava no ar, o estorno continua pendente em vez de ser marcado como enviado por engano.
- **Datas.** Instantes são gravados em UTC (epoch millis). O "dia" (histórico, prazo de estorno, data no comprovante) é calculado por `BusinessCalendar` no fuso do estabelecimento. O `Clock` e o fuso são injetados; os testes usam relógio fixo e `America/Sao_Paulo`, incluindo o caso de uma venda às 23h30 locais, que já é o dia seguinte em UTC.

## Alternativas consideradas

- **DataStore/arquivo JSON.** Sem consultas por período nem atualização condicional atômica.
- **Rede primeiro, cache depois.** Inverte a prioridade: a venda aprovada ficaria refém do backend.
- **`TypeConverter` para `Money`/`Instant` direto na entidade.** Funciona, mas acopla o modelo de domínio ao Room. O mapper explícito deixa a entidade trivial e o teste de ida e volta cobre a conversão.

## Consequências

- O app funciona sem rede do ponto de vista do lojista: vende, estorna e consulta o dia.
- Migração de esquema é responsabilidade explícita (versão 1 hoje, sem migrações).
- O banco não é cifrado: não há dado sensível de cartão nele ([ADR 0010](0010-seguranca-de-dados-de-cartao.md)). Cifrar com SQLCipher ficaria a cargo da política do estabelecimento.
