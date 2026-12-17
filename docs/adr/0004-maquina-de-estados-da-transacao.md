# 0004 — Máquina de estados explícita para a transação

**Status:** aceita

## Contexto

Uma venda passa por etapas que não podem ser puladas nem revertidas: não existe "aprovada" sem ter passado pela autorização, nem estorno de venda negada. Bugs desse tipo em pagamento costumam aparecer como cobrança duplicada ou estorno de algo que nunca foi cobrado.

## Decisão

`TransactionStatus` define as transições permitidas e `Transaction` só muda de estado por métodos que as validam (`startAuthorization`, `approve`, `decline`, `refund`). Transição inválida lança `IllegalTransitionException`.

```mermaid
stateDiagram-v2
  [*] --> CREATED
  CREATED --> AUTHORIZING: startAuthorization
  AUTHORIZING --> APPROVED: approve (cartão, AUT, NSU)
  AUTHORIZING --> DECLINED: decline (motivo)
  APPROVED --> REFUNDED: refund (mesmo dia)
  DECLINED --> [*]
  REFUNDED --> [*]
```

Regras ligadas à máquina:

- **Persistência a cada passo.** `ProcessPaymentUseCase` grava `CREATED` e `AUTHORIZING` antes de chamar o terminal. Se o app morrer no meio, fica o registro de que havia uma autorização em andamento.
- **Estado final libera o envio.** Ao entrar em `APPROVED`, `DECLINED` ou `REFUNDED`, a transação passa para `syncStatus = PENDING`. Estados intermediários ficam `NOT_READY` e nunca vão para o backend.
- **Erro do SDK não deixa venda pendurada.** Exceção do terminal ou fluxo que termina sem resultado vira `DECLINED` com `TERMINAL_ERROR`.
- **Estorno** (`RefundPolicy`): só de `APPROVED` e só no mesmo dia de negócio da venda, no fuso da loja ([ADR 0005](0005-room-como-fonte-unica.md)). Depois disso, em operação real, o cancelamento é feito pelo portal da adquirente.
- **Códigos de resposta** (`ResponseCodeMapper`): os códigos ISO 8583 que a adquirente repassa viram um `DeclineReason` do domínio, e só a UI transforma o motivo em texto. Código desconhecido vira `UNKNOWN`; nada além de `00` é tratado como aprovado.

## Alternativas consideradas

- **Status como campo livre (`copy(status = ...)`).** Simples, mas permite qualquer transição e espalha a validação.
- **Biblioteca de state machine.** Exagero para cinco estados; a tabela de transições cabe num `when` e é testada exaustivamente (todas as 25 combinações).
- **Um tipo por estado (`ApprovedTransaction`, ...).** Mais seguro em tempo de compilação, mas complica persistência e listas heterogêneas no histórico.

## Consequências

- A tabela de transições é verificável num teste só, e qualquer mudança nela quebra o teste.
- Transações que ficarem em `AUTHORIZING` por queda do app aparecem como "Em andamento" no histórico. O desfazimento automático junto à adquirente está em "Evolução para produção" no README.
