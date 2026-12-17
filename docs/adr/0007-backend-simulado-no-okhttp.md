# 0007 — Backend de liquidação simulado dentro do OkHttp

**Status:** aceita

## Contexto

O projeto é público e precisa rodar com um `git clone`, sem chave, conta ou servidor. Ao mesmo tempo, a camada de rede deve ser a de um app de produção: Retrofit, serialização, códigos HTTP, cabeçalhos, timeouts. Um repositório "fake" em memória no lugar do gateway não exercitaria nada disso.

## Decisão

`FakeSettlementBackend` é um `Interceptor` do OkHttp que responde às requisições sem sair do aparelho:

- desserializa o corpo de verdade (`SettlementBatchRequest`), aplica as regras do servidor e serializa a resposta;
- guarda as chaves de idempotência já processadas e responde `DUPLICATE` para repetidas;
- rejeita item inconsistente (aprovada sem código de autorização/NSU);
- injeta falhas configuráveis por `FakeBackendConfig`: falha de rede (`IOException`), 429 com `Retry-After` e 503.

O `Retrofit` aponta para `https://settlement.acmepay.invalid/`. O TLD `.invalid` é reservado (RFC 2606) e nunca resolve: se o interceptor sair da cadeia por engano, a chamada falha em vez de ir para algum host real.

As taxas de falha variam por flavor (`app/src/<flavor>/.../FlavorModule.kt`): no `acmepay` há 10% de falha de rede, 10% de 429 e 5% de 503, para ver retry e backoff acontecendo; no `sandbox` nada falha.

### Contrato

`POST /v1/settlement/batches`

```json
{
  "terminalId": "POS00001",
  "items": [
    {
      "idempotencyKey": "6f1c...:APPROVED",
      "transactionId": "6f1c...",
      "status": "APPROVED",
      "amountCents": 15000,
      "method": "CREDIT_INSTALLMENTS",
      "installments": 3,
      "authorizationCode": "123456",
      "nsu": "000001",
      "occurredAt": "2026-12-16T15:00:00Z"
    }
  ]
}
```

Resposta `200`: `{"results":[{"idempotencyKey":"6f1c...:APPROVED","result":"ACCEPTED"}]}`. `result` pode ser `ACCEPTED`, `DUPLICATE` ou `REJECTED` (com `reason`). `429` traz `Retry-After`. Qualquer outro código é tratado como indisponibilidade temporária.

## Alternativas consideradas

- **MockWebServer em runtime.** Sobe um servidor HTTP local de verdade, mas é dependência de teste e exigiria cleartext para `localhost`, o que contraria a política de rede do app ([ADR 0010](0010-seguranca-de-dados-de-cartao.md)).
- **Implementação in-memory de `AcquirerGateway`.** Não exercita Retrofit, serialização nem cabeçalhos.
- **Backend real gratuito (mock API pública).** Depende de terceiros, rede e disponibilidade; não reproduz 429 sob demanda.

## Consequências

- O app inteiro roda offline, e os testes de rede usam a mesma cadeia OkHttp/Retrofit do app.
- Trocar pelo backend real é remover o interceptor e trocar a base URL no `DataModule`. O contrato acima é o que o servidor precisa implementar.
- As chaves processadas vivem em memória: reiniciar o app "esquece" o que o servidor viu. Para a demonstração isso é aceitável; o teste de integração cobre o reenvio dentro da mesma sessão.
