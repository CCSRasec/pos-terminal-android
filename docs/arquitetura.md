# Arquitetura

## Visão geral

Clean Architecture enxuta em cinco módulos, com MVVM na apresentação. O domínio é Kotlin puro e define os contratos; os outros módulos implementam esses contratos e o `:app` monta tudo com Hilt.

```mermaid
flowchart LR
  subgraph app[":app"]
    UI[Telas Compose] -->|eventos| VM[ViewModels]
    VM -->|StateFlow de estado imutável| UI
  end

  subgraph domain[":core:domain"]
    UC[Casos de uso]
    RULES[Money · InstallmentPolicy · AmountPolicy<br/>Transaction + máquina de estados<br/>RefundPolicy · ResponseCodeMapper · ReceiptFormatter]
    PORTS[[PaymentTerminal · AcquirerGateway<br/>TransactionRepository · SyncScheduler]]
  end

  subgraph data[":core:data"]
    ROOM[(Room)]
    NET[Retrofit + OkHttp<br/>backend simulado]
    WM[WorkManager<br/>SyncWorker]
  end

  subgraph acq[":acquirer:acmepay | :acquirer:sandbox"]
    ADAPTER[Adaptador] --> SDK[SDK da adquirente]
  end

  VM --> UC
  UC --> RULES
  UC --> PORTS
  ROOM -. implementa .-> PORTS
  NET -. implementa .-> PORTS
  WM -. implementa .-> PORTS
  ADAPTER -. implementa .-> PORTS
```

| Módulo | Tipo | Responsabilidade |
|---|---|---|
| `:core:domain` | Kotlin/JVM | Entidades, regras, casos de uso e contratos. Sem Android. `testFixtures` com os fakes compartilhados. |
| `:core:data` | Android library | Room (`TransactionEntity`, DAO, repositório), Retrofit/OkHttp (`SettlementApi`, `RetrofitAcquirerGateway`, `FakeSettlementBackend`), WorkManager (`SyncWorker`, `WorkManagerSyncScheduler`, `SyncWorkPolicy`). |
| `:acquirer:acmepay` | Android library | `AcmePaySdk` (SDK simulado, callbacks) e `AcmePayTerminal` (adaptador para `PaymentTerminal`). |
| `:acquirer:sandbox` | Android library | `SandboxTerminal`, aprova tudo. |
| `:app` | Android application | Compose + Material 3, ViewModels, Navigation Compose com rotas tipadas, módulos Hilt de composição e por flavor. |

## Telas

| Tela | ViewModel | Estado |
|---|---|---|
| Valor (teclado numérico) | `AmountViewModel` | `AmountUiState(amount, validation)`; valor guardado no `SavedStateHandle` |
| Forma de pagamento | `PaymentMethodViewModel` | `PaymentMethodUiState(amount, installmentOptions)` |
| Pagamento e comprovante | `PaymentViewModel` | `sealed interface PaymentUiState`: `WaitingCard`, `Processing`, `Approved(receipt)`, `Declined(reason)`, `Failed` |
| Vendas do dia | `HistoryViewModel` | `HistoryUiState(items, refundingId, receipt, message)` com total aprovado e pendências de envio |

Navegação: `AmountRoute → PaymentMethodRoute(amountCents) → PaymentRoute(amountCents, method, installments)`, e `HistoryRoute` a partir da tela de valor. As rotas carregam só primitivos; `PaymentMethodArg` codifica a forma de pagamento. Durante a autorização o botão voltar é ignorado, para a venda não ficar sem desfecho na tela.

## Fluxo principal: venda no crédito parcelado

```mermaid
sequenceDiagram
  actor L as Lojista
  participant VM as PaymentViewModel
  participant UC as ProcessPaymentUseCase
  participant DB as Room
  participant T as PaymentTerminal (Acme Pay)
  participant S as SyncScheduler
  participant W as SyncWorker
  participant B as Backend (simulado)

  L->>VM: R$ 150,00 em 3x
  VM->>UC: invoke(Money(15000), CreditInstallments(3))
  UC->>UC: valida limites e parcela mínima
  UC->>DB: save(CREATED) e save(AUTHORIZING)
  UC->>T: authorize(request)
  T-->>UC: WaitingCard
  UC-->>VM: WaitingCard ("Aproxime, insira ou passe o cartão")
  T-->>UC: CardDetected(VISA, 4242)
  T-->>UC: Processing
  T-->>UC: Completed(Approved(AUT, NSU))
  UC->>DB: save(APPROVED, syncStatus = PENDING)
  UC->>S: requestSync()
  UC-->>VM: Finished(transaction)
  VM->>VM: ReceiptFormatter.customerCopy()
  VM-->>L: Aprovado + via do cliente
  S->>W: enqueueUniqueWork (rede conectada)
  W->>DB: pendingSync(20)
  W->>B: POST /v1/settlement/batches (idempotencyKey por item)
  B-->>W: ACCEPTED / DUPLICATE / REJECTED, ou 429 + Retry-After
  W->>DB: markSync (só se o estado não mudou)
```

## Estorno

`HistoryViewModel.onRefund` → `RefundTransactionUseCase`: busca a venda, aplica `RefundPolicy` (aprovada e mesmo dia no fuso da loja), chama `PaymentTerminal.refund` com código de autorização e NSU, grava `REFUNDED` com `syncStatus = PENDING` e agenda o envio. A chave de idempotência do estorno (`<id>:REFUNDED`) é diferente da venda, então o backend recebe os dois eventos.

## Onde cada decisão está

Os porquês estão nos [ADRs](adr/README.md). A estratégia de testes e as mutações feitas estão em [testes.md](testes.md).
