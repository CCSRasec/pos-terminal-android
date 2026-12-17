# 0008 — Injeção de dependência com Hilt

**Status:** aceita

## Contexto

O grafo tem peças que variam por build (a adquirente, a configuração do backend simulado), peças com ciclo de vida do Android (ViewModel, Worker) e casos de uso puros. Montar isso à mão funciona, mas o `Worker` e o `ViewModel` precisam de fábricas próprias, e a troca por flavor viraria `if` no código de composição.

## Decisão

Hilt, com KSP:

- **Casos de uso** usam `@Inject constructor` no domínio (só `javax.inject`, sem Hilt), então não precisam de módulo.
- **`:core:data`** tem `DataBindings` (`@Binds` das interfaces para as implementações `internal`) e `DataModule` (Room, OkHttp, Retrofit, WorkManager).
- **Cada `:acquirer:*`** instala o seu `PaymentTerminal`. O flavor escolhe o módulo, e o Hilt valida em tempo de compilação que há exatamente um binding ([ADR 0002](0002-adquirente-plugavel-por-flavor.md)).
- **`:app`** fornece `Clock`, `BusinessCalendar`, `TerminalIdentity`, `RefundPolicy`, `ReceiptFormatter` e, por flavor, `FakeBackendConfig`.
- **`SyncWorker`** é `@HiltWorker`. A inicialização padrão do WorkManager é removida do manifesto e `PosApplication` fornece a `HiltWorkerFactory`.
- **ViewModels** são `@HiltViewModel`; os argumentos de navegação chegam pelo `SavedStateHandle`.

### Versões

O projeto usa AGP 8.13 e Kotlin 2.3. O Hilt 2.58+ exige AGP 9, então fica no **2.57.2**, cujo `kotlin-metadata-jvm` só lê metadata até Kotlin 2.2. O `build.gradle.kts` raiz força `kotlin-metadata-jvm` na versão do compilador. Quando o projeto migrar para AGP 9, sobe o Hilt e esse ajuste sai.

## Alternativas consideradas

- **DI manual (composition root).** Ótima para projetos pequenos e usada no domínio dos testes (os testes montam os casos de uso à mão com fakes). No app, exigiria fábricas para Worker e ViewModel e não validaria o grafo por variante.
- **Koin.** Mais leve de configurar, mas resolve em runtime: um binding faltando no flavor `sandbox` só apareceria ao abrir a tela.
- **Subir para AGP 9 para usar o Hilt mais novo.** Possível, mas a combinação AGP 8.13 + Kotlin 2.3 é a já validada nos outros projetos da máquina; a migração fica para quando o ecossistema (ktlint-gradle, Robolectric) estiver estável no AGP 9.

## Consequências

- Erro de grafo quebra o build da variante, não o app em produção.
- Os testes unitários não usam Hilt: constroem as classes diretamente, o que mantém os testes rápidos e explícitos.
- O ajuste de `kotlin-metadata-jvm` é um ponto de atenção documentado em código e aqui.
