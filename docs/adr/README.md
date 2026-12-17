# Decisões de arquitetura (ADRs)

| ADR | Decisão |
|---|---|
| [0001](0001-multimodulo-e-direcao-de-dependencia.md) | Multimódulo com domínio puro no centro |
| [0002](0002-adquirente-plugavel-por-flavor.md) | Adquirente plugável: contrato no domínio, módulo por adquirente, escolha por flavor |
| [0003](0003-dinheiro-em-centavos-e-parcelamento.md) | Dinheiro em centavos e parcelamento sem perder centavo |
| [0004](0004-maquina-de-estados-da-transacao.md) | Máquina de estados explícita para a transação |
| [0005](0005-room-como-fonte-unica.md) | Room como fonte única de verdade, offline-first, datas em UTC |
| [0006](0006-sincronizacao-em-lotes-idempotente.md) | Envio em lotes idempotente com WorkManager, retry com backoff e Retry-After |
| [0007](0007-backend-simulado-no-okhttp.md) | Backend de liquidação simulado dentro do OkHttp |
| [0008](0008-injecao-de-dependencia-com-hilt.md) | Injeção de dependência com Hilt |
| [0009](0009-estrategia-de-testes.md) | Estratégia de testes |
| [0010](0010-seguranca-de-dados-de-cartao.md) | Segurança: nenhum dado sensível de cartão no app |

Formato: título, **Status**, Contexto, Decisão, Alternativas consideradas e Consequências.
