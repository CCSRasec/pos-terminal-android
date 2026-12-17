# 0006 — Envio em lotes idempotente com WorkManager, retry com backoff e Retry-After

**Status:** aceita

## Contexto

Cada transação fechada (aprovada, negada ou estornada) precisa chegar ao backend de liquidação do lojista exatamente uma vez do ponto de vista do servidor. A rede do terminal cai, a resposta pode se perder depois de o servidor processar, e o servidor pode pedir para o cliente esperar (HTTP 429). O envio não pode depender de a tela estar aberta.

## Decisão

### Idempotência por item

Cada item do lote leva `idempotencyKey = "<id da transação>:<estado>"`. O servidor guarda as chaves já vistas e responde, por item, `ACCEPTED`, `DUPLICATE` ou `REJECTED`. O app trata `DUPLICATE` como enviado. Assim:

- reenviar um lote cuja resposta se perdeu não duplica nada;
- o estorno de uma venda já enviada tem chave nova (`:REFUNDED`) e entra como evento novo.

### Lotes

`SyncPendingTransactionsUseCase` (no domínio, testável sem Android) lê até 20 pendentes, das mais antigas para as mais novas, envia, marca o resultado item a item e repete até esvaziar a fila (no máximo 10 lotes por execução). Item que o servidor não mencionou continua pendente; `REJECTED` vira `FAILED` e só volta para a fila quando o lojista toca em "Reenviar".

### Agendamento e falhas

```mermaid
flowchart TD
  sale[Venda ou estorno gravado] --> enqueue["SyncScheduler.requestSync()<br/>enqueueUniqueWork APPEND_OR_REPLACE<br/>rede conectada"]
  enqueue --> worker[SyncWorker]
  worker --> usecase[SyncPendingTransactionsUseCase]
  usecase -->|lotes processados| ok[Result.success]
  usecase -->|429 + Retry-After| later["requestSync(delay = Retry-After)<br/>Result.success"]
  usecase -->|5xx / IOException| retry{tentativa < 5?}
  retry -->|sim| backoff[Result.retry<br/>backoff exponencial 10 s]
  retry -->|não| fail[Result.failure<br/>itens continuam PENDING]
```

- **`SyncWorkPolicy`** é uma função pura que decide o resultado do worker a partir do desfecho do caso de uso e do número da tentativa; o worker só executa a decisão.
- **5xx, timeout e falha de rede** usam o backoff exponencial do próprio WorkManager (10 s, 20 s, 40 s...), até 5 tentativas. Depois disso o worker desiste, mas os itens continuam `PENDING` e entram na próxima venda ou no próximo "Reenviar".
- **429** respeita o `Retry-After` do servidor (segundos ou data HTTP, `RetryAfterParser`), com padrão de 30 s se ausente e teto de 15 min. O WorkManager não permite escolher o atraso de um `Result.retry()`, então o worker termina com sucesso e agenda uma nova execução com `setInitialDelay`.
- **`APPEND_OR_REPLACE`** na fila única: uma venda fechada durante um envio em andamento ganha uma execução seguinte, em vez de ser ignorada (`KEEP`) ou cancelar o envio atual (`REPLACE`). Se a execução anterior falhou, ela é substituída.

## Alternativas consideradas

- **Enviar na hora, na própria tela.** Perde o envio se o app for fechado e mistura UI com rede.
- **`PeriodicWorkRequest`.** Mínimo de 15 min e execuções vazias; o envio por evento é mais rápido e econômico.
- **Uma chave de idempotência por lote.** Lotes mudam de composição entre tentativas (novas vendas entram), então a deduplicação precisa ser por item.
- **Cabeçalho `Idempotency-Key` com um item por requisição.** Correto, mas multiplica requisições num fim de dia com centenas de vendas.

## Consequências

- O lojista vê o estado de envio de cada venda (pendente, enviada, falha) e o total pendente no histórico.
- O comportamento sob 429, 503 e rede caída é testado no gateway (Retrofit + OkHttp reais contra o backend simulado), na política do worker e no próprio `SyncWorker` via `work-testing` + Robolectric.
- O worker não é testado com o agendador real do WorkManager (constraints e backoff de verdade); isso é configuração da biblioteca, e o teste ficaria lento e frágil.
