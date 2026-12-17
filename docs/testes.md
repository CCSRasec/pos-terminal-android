# Testes

## Como rodar

```bash
scripts/ci.sh --skip-build          # ktlint + Android Lint + todos os testes
./gradlew :core:domain:test         # só o domínio (JVM pura, segundos)
./gradlew :core:data:testDebugUnitTest
./gradlew :acquirer:acmepay:testDebugUnitTest :acquirer:sandbox:testDebugUnitTest
./gradlew :app:testAcmepayDebugUnitTest :app:testSandboxDebugUnitTest
```

Nenhum teste precisa de emulador. Os testes de Room e do `SyncWorker` usam Robolectric (SDK 35), que baixa o `android-all` na primeira execução.

## Resultado atual

**115 testes**, todos passando (137 execuções, porque os testes do `:app` rodam nos dois flavors).

| Módulo | Testes | Arquivos |
|---|---|---|
| `:core:domain` | 61 | `MoneyTest`, `AmountPolicyTest`, `InstallmentPolicyTest`, `TransactionTest`, `CardInfoTest`, `ResponseCodeMapperTest`, `RefundPolicyTest`, `ReceiptFormatterTest`, `ProcessPaymentUseCaseTest`, `RefundTransactionUseCaseTest`, `SyncPendingTransactionsUseCaseTest`, `ObserveTodayTransactionsUseCaseTest`, `RetryFailedSyncUseCaseTest` |
| `:core:data` | 24 | `TransactionMapperTest`, `RoomTransactionRepositoryTest` (Robolectric), `RetryAfterParserTest`, `RetrofitAcquirerGatewayTest`, `SettlementSyncIntegrationTest`, `SyncWorkPolicyTest`, `SyncWorkerTest` (Robolectric + work-testing) |
| `:acquirer:acmepay` | 7 | `AcmePayTerminalTest` (tempo virtual) |
| `:acquirer:sandbox` | 1 | `SandboxTerminalTest` |
| `:app` | 22 | `AmountViewModelTest`, `PaymentMethodViewModelTest`, `PaymentViewModelTest`, `HistoryViewModelTest`, `PaymentMethodArgTest` |

Não há relatório de cobertura configurado: o critério de qualidade das regras é a mutação manual abaixo ([ADR 0009](adr/0009-estrategia-de-testes.md)).

## O que cada camada cobre

**Domínio**
- `Money`: soma/subtração, recusa de negativo, overflow que falha em vez de dar a volta, formatação pt-BR com milhar.
- Limites de valor (inclusivos em R$ 1,00 e R$ 50.000,00).
- Parcelamento: resto na primeira parcela, soma sempre igual ao total (varredura de 5 valores × 12 parcelas), máximo de parcelas pela parcela mínima de R$ 5,00, opções oferecidas.
- Máquina de estados: as 25 combinações de transição, caminho feliz, transições inválidas, `syncStatus` só pendente em estado final, chave de idempotência por estado.
- Estorno: só aprovada, só no mesmo dia **no fuso da loja** (venda às 23h30 em São Paulo, já dia seguinte em UTC), limites do dia.
- Códigos ISO 8583: todos os mapeados, desconhecido vira `UNKNOWN`, e `00` passado como motivo também não vira aprovação.
- Comprovante: texto exato da via do cliente, 32 colunas no máximo, parcelado com e sem resto, estorno, negada sem comprovante.
- Casos de uso com fakes: progresso do terminal, gravação a cada estado, erro do SDK virando `TERMINAL_ERROR`, validação antes de chamar o terminal, estorno elegível/inelegível/negado/com erro, envio em lotes, `DUPLICATE`/`REJECTED`, item sem resposta, 429 interrompendo, servidor fora do ar, estorno feito durante o envio.

**Dados**
- Mapper Room ida e volta para todas as formas de pagamento e estados.
- Repositório Room real em memória: upsert, fila de envio ordenada e limitada, `markSync` condicional, `resetFailedSync`, `Flow` reagindo a gravações.
- Gateway com Retrofit + OkHttp reais contra o backend simulado: aceito, duplicado, estorno como evento novo, rejeitado, 429 com `Retry-After`, 503 e falha de rede.
- Teste de integração: caso de uso + gateway + backend, reenviando o mesmo lote sem duplicar.
- `SyncWorkPolicy` e o `SyncWorker` executado de verdade com `TestListenableWorkerBuilder`.

**Adquirentes**
- `callbackFlow` sobre o SDK: ordem dos eventos e latência com tempo virtual, negação forçada por centavos, taxa de negação 100%, erro de comunicação como exceção, cancelamento abortando a operação no SDK, estorno aprovado e negado.

**Apresentação**
- `AmountViewModel`: entrada por centavos, zeros à esquerda, apagar/limpar, limite do visor, validação, restauração pelo `SavedStateHandle`.
- `PaymentMethodViewModel`: opções e valores das parcelas, limite pela parcela mínima, sem parcelamento abaixo de R$ 10,00.
- `PaymentViewModel`: sequência de estados até o comprovante, negação com motivo e nova tentativa, "tentar de novo" ignorado durante o processamento, erro inesperado virando `Failed` (MockK).
- `HistoryViewModel`: total e pendências, estorno aprovado/negado/inelegível, bloqueio de estorno duplo (MockK com `CompletableDeferred`), comprovante só de aprovada, reenvio de falhas.

## Mutação manual

Cada mutação foi aplicada sozinha, só os testes da classe correspondente foram executados e o código foi restaurado em seguida.

| # | Onde | Mutação | Resultado |
|---|---|---|---|
| M1 | `InstallmentPolicy.split` | resto na última parcela em vez da primeira | morta (2 testes falharam) |
| M2 | `InstallmentPolicy.isAllowed` | `count in 2..max` → `count <= max` (aceita 1x) | morta |
| M3 | `RefundPolicy` | prazo de mesmo dia trocado por "venda não está no futuro" | morta |
| M4 | `BusinessCalendar.isSameDay` | comparar datas em UTC em vez do fuso da loja | morta |
| M5 | `SyncPendingTransactionsUseCase` | `DUPLICATE` vira `FAILED` em vez de enviado | morta |
| M6 | `Transaction.idempotencyKey` | chave sem o estado (`id` apenas) | morta (3 testes falharam) |
| M7 | `TransactionDao.markSync` | `AND status = :status` → `AND :status = :status` | morta (teste Room) |
| M8 | `SyncWorkPolicy` | `runAttemptCount + 1 < MAX` → `<=` | morta |
| M9 | `TransactionStatus` | permitir `APPROVED → DECLINED` | morta |
| M10 | `ProcessPaymentUseCase` | na negação, descartar o cartão já lido | morta |
| M11 | `AmountPolicy` | `amount < MINIMUM` → `<=` | morta |
| M12 | `AmountViewModel.onDigit` | `length >= MAX_DIGITS` → `>` | morta |
| M13 | `HistoryViewModel.onRefund` | remover a trava de estorno em andamento | morta |

Nenhum mutante sobreviveu. A M7 só é pega porque existe teste contra o Room real: o fake do repositório implementa a mesma regra, mas é o teste com Robolectric que garante que a query faz o que o contrato promete.

## Fora dos testes automatizados

- **UI em Compose e navegação**: verificadas manualmente. Testes de UI (`createAndroidComposeRule`) ou fluxos Maestro precisariam de emulador e não fazem parte deste repositório.
- **Agendador real do WorkManager** (constraints de rede e tempos de backoff): é comportamento da biblioteca; o teste cobre a decisão e a execução do worker.
- **SDK real de adquirente**: não existe neste projeto. O adaptador é testado contra o SDK simulado, que imita a API por callbacks.
