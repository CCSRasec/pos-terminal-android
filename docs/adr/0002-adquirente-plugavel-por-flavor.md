# 0002 — Adquirente plugável: contrato no domínio, módulo por adquirente, escolha por flavor

**Status:** aceita

## Contexto

Em SmartPOS, cada adquirente distribui o próprio SDK (um `.aar` fechado, com API por callbacks e tipos próprios). Um mesmo app de checkout pode precisar rodar em terminais de adquirentes diferentes, e o binário de uma não deve carregar o SDK da outra: além do tamanho, alguns SDKs conflitam entre si ou exigem permissões e serviços específicos do terminal.

O app precisa também de um modo de demonstração que aprove tudo, para vitrine e testes de UI, sem depender de cartão.

## Decisão

1. **Contrato no domínio.** `PaymentTerminal` expõe `authorize(request): Flow<TerminalEvent>` (aguardando cartão → cartão lido → processando → concluído) e `refund(request): RefundResult`. Só tipos do domínio entram e saem.
2. **Um módulo por adquirente.** `:acquirer:acmepay` contém:
   - `sdk/AcmePaySdk`: simula o SDK do fornecedor, de propósito com cara de SDK de verdade (callbacks, `orderId`, `amountInCents`, códigos de resposta ISO 8583, latência e taxas de negação e erro configuráveis);
   - `AcmePayTerminal`: o adaptador. Converte callbacks em `Flow` com `callbackFlow` e `suspendCancellableCoroutine`, aborta a operação no SDK quando a coleta é cancelada e transforma `onError` em exceção.
   - `AcmePayModule`: o módulo Hilt que liga `PaymentTerminal` ao adaptador.

   `:acquirer:sandbox` tem um `SandboxTerminal` que aprova tudo em ~800 ms.
3. **Escolha por product flavor.** A dimensão `acquirer` tem os flavors `acmepay` (padrão) e `sandbox`. Cada flavor depende só do seu módulo:

   ```kotlin
   "acmepayImplementation"(project(":acquirer:acmepay"))
   "sandboxImplementation"(project(":acquirer:sandbox"))
   ```

   Como cada módulo instala o seu binding no `SingletonComponent`, o grafo do Hilt de cada variante tem exatamente uma implementação de `PaymentTerminal`. Configuração que varia por flavor e não pertence à adquirente (taxas de falha do backend simulado) fica em `app/src/<flavor>/.../FlavorModule.kt`.

Para testar negação de forma reproduzível, o SDK simulado usa a convenção comum em homologação: **os centavos do valor forçam o código de resposta** (R$ 10,51 → `51`, saldo insuficiente; `,05`, `,54`, `,55`, `,57` e `,91` também). No flavor `sandbox` esses valores aprovam.

## Alternativas consideradas

- **Escolha em runtime (configuração remota ou tela de setup).** Exigiria empacotar todos os SDKs no mesmo APK. Útil para um app "multi-SDK", mas aqui o terminal é sempre de uma adquirente só.
- **`if (BuildConfig.FLAVOR == ...)` dentro do app.** Espalha conhecimento da adquirente pela UI e não tira o SDK do binário.
- **Expor os tipos do SDK no domínio.** Mais rápido no começo, mas prende o app ao fornecedor e impede testes sem o `.aar`.

## Consequências

- Adicionar uma adquirente é criar `:acquirer:nova`, implementar o adaptador e declarar o flavor. Domínio, dados e UI não mudam.
- O adaptador é a única peça com conhecimento do SDK e é testado com tempo virtual (`AcmePayTerminalTest`).
- O nome exibido no comprovante vem de `PaymentTerminal.acquirerName`, então cada variante imprime a sua adquirente sem configuração extra.
- Variantes multiplicam tarefas de build e teste; o `scripts/ci.sh` roda as duas explicitamente.
