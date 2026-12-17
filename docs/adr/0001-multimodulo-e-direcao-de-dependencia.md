# 0001 — Multimódulo com domínio puro no centro

**Status:** aceita

## Contexto

Um app de maquininha tem três coisas que mudam em ritmos diferentes: as regras de pagamento (parcelamento, estorno, estados da transação), a integração com o SDK da adquirente (troca de fornecedor, versão nova do `.aar`) e a infraestrutura do app (banco, rede, agendamento). Se tudo mora no mesmo módulo, trocar de adquirente vira uma refatoração e testar uma regra de parcelamento exige subir o Android.

## Decisão

Cinco módulos Gradle, com dependências sempre apontando para o domínio:

```mermaid
flowchart TD
  app[":app<br/>Compose, ViewModels, navegação, DI de composição"]
  data[":core:data<br/>Room, Retrofit/OkHttp, WorkManager"]
  acme[":acquirer:acmepay<br/>SDK simulado + adaptador"]
  sandbox[":acquirer:sandbox<br/>terminal que sempre aprova"]
  domain[":core:domain<br/>Kotlin/JVM puro"]

  app --> data
  app -. flavor acmepay .-> acme
  app -. flavor sandbox .-> sandbox
  data --> domain
  acme --> domain
  sandbox --> domain
  app --> domain
```

- **`:core:domain`** é um módulo `kotlin("jvm")`, sem Android. Contém `Money`, `PaymentMethod`, `InstallmentPolicy`, `AmountPolicy`, `Transaction` e sua máquina de estados, `RefundPolicy`, `ResponseCodeMapper`, `ReceiptFormatter`, os casos de uso e os contratos (`PaymentTerminal`, `AcquirerGateway`, `TransactionRepository`, `SyncScheduler`). Só depende de coroutines e de `javax.inject` (anotações, para o Hilt construir os casos de uso sem módulo extra).
- **`:core:data`** implementa os contratos de persistência, rede e agendamento. Classes de implementação são `internal`; o resto do app só enxerga as interfaces do domínio.
- **`:acquirer:*`** implementam `PaymentTerminal`. Um módulo por adquirente ([ADR 0002](0002-adquirente-plugavel-por-flavor.md)).
- **`:app`** tem a UI (Compose + MVVM) e é o único que conhece todos os módulos, porque é ele quem monta o grafo de dependências.

Na apresentação, cada tela tem um ViewModel que expõe um único `StateFlow` de estado imutável (data class ou `sealed interface`). A tela só renderiza o estado e devolve eventos (`onDigit`, `onRefund`...). Efeitos únicos, como a mensagem do estorno, ficam no próprio estado e são consumidos com `onMessageShown()`, o que evita perder evento em rotação.

## Alternativas consideradas

- **Módulo único com pacotes por camada.** Mais simples, mas nada impede `ui` de importar `Room` e o domínio não roda sem Android.
- **Módulo por feature (`:feature:checkout`, `:feature:history`).** Faz sentido quando há times por feature. Com quatro telas, só adiciona arquivos de build sem ganho de isolamento.
- **Domínio como Android library.** Funcionaria, mas perde a garantia de que nenhuma regra depende do framework e os testes ficam mais lentos.

## Consequências

- As regras de negócio são testadas em JVM pura, em segundos.
- Trocar de adquirente não toca no domínio nem nos ViewModels.
- O custo é mais configuração de Gradle (cinco `build.gradle.kts`), compensado pelo Version Catalog compartilhado.
- `javax.inject` no domínio é a única concessão a infraestrutura; são só anotações, sem runtime.
