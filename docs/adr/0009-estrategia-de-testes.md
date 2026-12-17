# 0009 — Estratégia de testes

**Status:** aceita

## Contexto

Em pagamento, o erro caro está nas regras: parcela que não fecha, estorno de venda de ontem, item marcado como enviado sem ter sido, código de resposta desconhecido tratado como aprovado. A UI muda com frequência e é verificada visualmente; as regras precisam de testes que falhem quando estão erradas.

## Decisão

Pirâmide concentrada na JVM, sem emulador:

| Camada | Ferramentas | O que cobre |
|---|---|---|
| Domínio (`:core:domain`) | JUnit 4, kotlinx-coroutines-test, Turbine | `Money`, formatação, limites, parcelamento, máquina de estados, prazo de estorno com fuso, códigos de resposta, comprovante, todos os casos de uso |
| Dados (`:core:data`) | JUnit, Robolectric, work-testing | Mapper Room, repositório Room real em memória (inclusive o `markSync` condicional), Retrofit + OkHttp contra o backend simulado (idempotência, 429/Retry-After, 503, rede), `RetryAfterParser`, política e execução do `SyncWorker` |
| Adquirentes | JUnit, Turbine, tempo virtual | Tradução de callbacks em `Flow`, latência, negação forçada por centavos, erro de comunicação, cancelamento abortando o SDK, estorno |
| Apresentação (`:app`) | JUnit, MockK, Turbine, `Dispatchers.setMain` | ViewModels de valor, forma de pagamento, pagamento e histórico; codificação dos argumentos de navegação |

Princípios:

- **Fakes de verdade em vez de mocks onde há contrato.** `FakeTransactionRepository`, `FakePaymentTerminal` e `FakeSyncScheduler` ficam em `testFixtures` do domínio e são usados por todos os módulos. O fake do repositório reproduz a atualização condicional do Room, e o teste Room confirma que o real se comporta igual.
- **MockK onde o colaborador é só um ponto de controle**, como o caso de uso de estorno no `HistoryViewModelTest` (para simular estorno lento ou negado) ou o fluxo que lança exceção no `PaymentViewModelTest`.
- **Dados que distinguem alternativas.** Ex.: parcelas com resto (10.000 / 3) para diferenciar "resto na primeira" de "resto na última"; venda às 23h30 locais para diferenciar dia local de dia UTC.
- **Mutação manual** nas regras, registrada em [docs/testes.md](../testes.md).

## Alternativas consideradas

- **Testes instrumentados e de UI (Compose test, Maestro).** Valiosos, mas exigem aparelho. Ficaram fora deste escopo; o README explica como seriam adicionados.
- **Pitest para mutação automática.** Útil, mas lento em projeto Android multimódulo; a mutação manual dirigida às regras dá o mesmo sinal com custo menor.
- **Cobertura mínima no CI.** Cobertura diz que a linha rodou, não que o teste pega o erro. Preferimos a mutação manual como critério.

## Consequências

- A suíte roda em segundos na máquina e no CI, sem emulador.
- Compose UI, navegação real e o agendador do WorkManager não têm teste automatizado.
