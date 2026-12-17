# POS Terminal — checkout para SmartPOS em Kotlin

[![CI](https://github.com/CCSRasec/pos-terminal-android/actions/workflows/ci.yml/badge.svg)](https://github.com/CCSRasec/pos-terminal-android/actions/workflows/ci.yml)

App de checkout para maquininha Android (SmartPOS): o lojista digita o valor, escolhe débito, crédito à vista ou parcelado em até 12x, o terminal lê o cartão pelo SDK da adquirente e o app mostra o resultado com a via do cliente. As vendas do dia ficam num histórico com estorno e com o estado de envio de cada uma para o backend de liquidação, feito em lotes idempotentes em segundo plano. A adquirente é a fictícia **Acme Pay**, com um SDK simulado; tudo roda offline, sem conta nem chave.

O projeto comprova: **Kotlin**, **Jetpack Compose (Material 3)**, **MVVM com StateFlow e estados selados**, **Coroutines/Flow**, **Hilt**, **Room**, **Retrofit + OkHttp**, **WorkManager**, **Navigation Compose com rotas tipadas**, **arquitetura multimódulo** com domínio puro, **integração com SDK de adquirente** (callbacks → `Flow`), **multiadquirente por product flavor**, **offline-first**, **idempotência e retry com backoff/Retry-After**, regras de **dinheiro em centavos e parcelamento**, **segurança de dados de cartão** e **testes** (JUnit, MockK, Turbine, Robolectric, mutação manual).

## Pré-requisitos

| Ferramenta | Versão |
|---|---|
| JDK | 17 ou superior (o CI usa Temurin 21; na máquina, o JBR do Android Studio) |
| Android SDK | Platform 36 (compileSdk/targetSdk 36), minSdk 26 |
| Gradle | 8.14.4 via wrapper (`./gradlew`) |
| Android Gradle Plugin | 8.13.2 |
| Kotlin | 2.3.21 (KSP 2.3.16) |
| Compose BOM | 2026.06.01 |

Versões de bibliotecas em [`gradle/libs.versions.toml`](gradle/libs.versions.toml).

## Como rodar

Abra a pasta no Android Studio, ou pela linha de comando:

```bash
./gradlew :app:installAcmepayDebug    # Acme Pay simulada (latência, negações e falhas de rede)
./gradlew :app:installSandboxDebug    # Sandbox: aprova tudo, instala ao lado como "POS Sandbox"
```

Não há arquivo de configuração nem segredo: o backend de liquidação é simulado dentro do OkHttp ([ADR 0007](docs/adr/0007-backend-simulado-no-okhttp.md)).

### Flavors

| Flavor | Adquirente | Backend simulado |
|---|---|---|
| `acmepay` (padrão) | `:acquirer:acmepay`: leitura do cartão em ~1,5 s, autorização em ~1,2 s, 10% de negação, 2% de erro de comunicação | 10% de falha de rede, 10% de 429 com `Retry-After: 20`, 5% de 503 |
| `sandbox` | `:acquirer:sandbox`: aprova tudo em ~0,8 s | sem falhas |

### Valores para testar negação (flavor `acmepay`)

Os centavos do valor forçam o código de resposta, como nos ambientes de homologação:

| Centavos | Código | Mensagem |
|---|---|---|
| `,05` | 05 | Transação não autorizada pelo emissor |
| `,51` | 51 | Saldo insuficiente |
| `,54` | 54 | Cartão vencido |
| `,55` | 55 | Senha inválida |
| `,57` | 57 | Transação não permitida para este cartão |
| `,91` | 91 | Emissor indisponível |

Ex.: R$ 10,51 sempre nega com saldo insuficiente. Para os demais valores, a aprovação depende da taxa de negação aleatória.

## Testes

```bash
scripts/ci.sh --skip-build
```

- **115 testes** unitários (137 execuções, porque os do `:app` rodam nos dois flavors), todos na JVM, sem emulador.
- Domínio, ViewModels, Room real (Robolectric), Retrofit/OkHttp contra o backend simulado, `SyncWorker` com `work-testing` e o adaptador do SDK com tempo virtual.
- **Mutação manual**: 13 mutações nas regras de negócio, todas mortas pelos testes.

Estratégia, cobertura por camada, mutações e o que ficou de fora em [docs/testes.md](docs/testes.md).

## CI

A mesma pipeline roda na máquina e no GitHub Actions:

```bash
scripts/ci.sh                # ktlint → Android Lint (warnings como erro) → testes → APKs debug
scripts/ci.sh --skip-build   # sem os APKs
```

O script usa o `JAVA_HOME` do ambiente quando aponta para um JDK 17+; senão, tenta o JBR do Android Studio no macOS.

No GitHub, [`.github/workflows/ci.yml`](.github/workflows/ci.yml) roda o `scripts/ci.sh` em `ubuntu-latest` (Temurin 21, cache do Gradle) em push na `main` e em pull requests, com permissão só de leitura e cancelando execuções antigas do mesmo branch. Os relatórios de teste e lint e os APKs debug dos dois flavors ficam como artefatos da execução. Em repositório público, os runners padrão do GitHub não têm custo.

## Arquitetura

Cinco módulos, dependências apontando para o domínio:

```
app/                 Compose, ViewModels, navegação, Hilt (composição + FlavorModule por flavor)
core/domain/         Kotlin/JVM puro: Money, parcelamento, limites, Transaction + máquina de estados,
                     RefundPolicy, ResponseCodeMapper, ReceiptFormatter, casos de uso, contratos
core/data/           Room, Retrofit/OkHttp + backend simulado, WorkManager (SyncWorker)
acquirer/acmepay/    SDK simulado da Acme Pay (callbacks) + adaptador PaymentTerminal
acquirer/sandbox/    terminal que sempre aprova
```

```mermaid
flowchart LR
  View[Compose] -->|eventos| VM[ViewModel]
  VM -->|StateFlow| View
  VM --> UC[Casos de uso]
  UC --> Terminal[[PaymentTerminal]]
  UC --> Repo[[TransactionRepository]]
  UC --> Sched[[SyncScheduler]]
  Terminal -.flavor.-> Acme[Acme Pay SDK] & Sandbox[Sandbox]
  Repo -.-> Room[(Room)]
  Sched -.-> WM[WorkManager] --> Sync[Envio em lotes] --> API[Retrofit + OkHttp]
```

Camadas, telas, fluxo da venda e do estorno em [docs/arquitetura.md](docs/arquitetura.md).

## Decisões (ADRs)

| ADR | Decisão |
|---|---|
| [0001](docs/adr/0001-multimodulo-e-direcao-de-dependencia.md) | Multimódulo com domínio puro no centro |
| [0002](docs/adr/0002-adquirente-plugavel-por-flavor.md) | Adquirente plugável: contrato no domínio, módulo por adquirente, escolha por flavor |
| [0003](docs/adr/0003-dinheiro-em-centavos-e-parcelamento.md) | Dinheiro em centavos e parcelamento sem perder centavo |
| [0004](docs/adr/0004-maquina-de-estados-da-transacao.md) | Máquina de estados explícita para a transação |
| [0005](docs/adr/0005-room-como-fonte-unica.md) | Room como fonte única de verdade, offline-first, datas em UTC |
| [0006](docs/adr/0006-sincronizacao-em-lotes-idempotente.md) | Envio em lotes idempotente com WorkManager, retry com backoff e Retry-After |
| [0007](docs/adr/0007-backend-simulado-no-okhttp.md) | Backend de liquidação simulado dentro do OkHttp |
| [0008](docs/adr/0008-injecao-de-dependencia-com-hilt.md) | Injeção de dependência com Hilt |
| [0009](docs/adr/0009-estrategia-de-testes.md) | Estratégia de testes |
| [0010](docs/adr/0010-seguranca-de-dados-de-cartao.md) | Segurança: nenhum dado sensível de cartão no app |

## Segurança

- O app nunca vê PAN, trilha, CVV ou PIN: o contrato do terminal entrega só bandeira e últimos 4 dígitos, e `CardInfo` recusa qualquer outra coisa ([ADR 0010](docs/adr/0010-seguranca-de-dados-de-cartao.md)).
- Persistidos apenas os dados que já saem no comprovante: bandeira, final do cartão, código de autorização e NSU.
- `allowBackup="false"` e regras de extração excluindo tudo.
- Sem tráfego em claro (`usesCleartextTraffic="false"` e `network_security_config`).
- Nenhuma chave, token ou endpoint real no repositório; o backend aponta para um domínio `.invalid`.
- Release com R8.

## Limitações conhecidas

- **SDK e backend simulados.** Não há integração com adquirente nem servidor reais; os contratos estão documentados nos ADRs 0002 e 0007.
- **Sem desfazimento automático.** Se o app morrer durante a autorização, a venda fica "Em andamento" no histórico. Em produção, o terminal consultaria a adquirente e desfaria a transação pendente.
- **Sem impressão.** O comprovante é exibido na tela no formato da bobina de 32 colunas; a impressora térmica do SmartPOS não está integrada.
- **Chaves de idempotência do backend simulado ficam em memória** e se perdem quando o app reinicia.
- **Sem testes de UI.** Compose e navegação não têm teste automatizado (precisariam de emulador).
- **Hilt 2.57.2** por causa do AGP 8; o `build.gradle.kts` raiz força `kotlin-metadata-jvm` para ler classes do Kotlin 2.3 ([ADR 0008](docs/adr/0008-injecao-de-dependencia-com-hilt.md)).

## Evolução para produção

- Adaptador para o SDK real da adquirente em um novo módulo `:acquirer:*`, com o flavor correspondente.
- Backend real no lugar do interceptor, com autenticação do terminal e certificate pinning.
- Desfazimento de transações pendentes na abertura do app e fechamento de lote no fim do dia.
- Impressão do comprovante pela API de impressora do terminal.
- Limites de valor e parcelamento vindos da configuração do estabelecimento.
- Testes de UI com Compose Test em emulador e fluxos Maestro.
- Migração para AGP 9 e Hilt atual.

## Uso de IA

Usei o Claude Code (Anthropic) como assistente para acelerar a escrita de código, testes e documentação.

Ficaram comigo o escopo, as decisões de arquitetura e trade-offs registrados nos ADRs e a revisão do que entrou no repositório.

Como validei o que foi gerado:

- 115 testes unitários rodando na JVM, incluindo Room real e o worker de envio;
- mutação manual nas regras de negócio para confirmar que os testes pegam o erro;
- ktlint e Android Lint com warnings tratados como erro;
- build dos APKs dos dois flavors pela mesma pipeline local e do GitHub Actions.

## Contribuições

Este é um projeto de portfólio pessoal e não aceita pull requests externos. Detalhes em [CONTRIBUTING.md](CONTRIBUTING.md); para relatar uma vulnerabilidade, veja [SECURITY.md](SECURITY.md).

## Licença

[MIT](LICENSE) © 2026 Chrystian Cesar dos Santos
