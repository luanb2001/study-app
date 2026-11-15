# Progresso — Study App

Atualizado em 2026-11-15 (America/Sao_Paulo).

## Retomada rápida

1. Ler [AGENTS.md](../AGENTS.md) e [IMPLEMENTATION_PLAN.md](IMPLEMENTATION_PLAN.md).
2. Conferir status/diffs e inspecionar o código da tarefa pretendida.
3. O usuário autorizou e foi implementada somente **T01** nesta conversa.
   Não iniciar T02 ou outra tarefa sem nova aprovação.
4. Próxima implementação recomendada: **T02 — atomicidade de entidade/revisão/fila**.
   A execução instrumentada de E01 continua pendente; os testes de T01 não a substituem.

## Situação geral e evidência

A análise inicial foi de leitura, sem builds/testes. Identificou autenticação,
SQLite, PostgreSQL configurado, REST, sincronização e fluxos de estudo existentes;
isso não comprova seu funcionamento completo em execução. Foram identificados
problemas de persistência, SQL e sincronização que originaram T01–T24.

**Na conversa inicial, nenhuma das 24 tarefas havia sido concluída.**
Nesta etapa, T01 foi concluída com as evidências registradas abaixo. A implementação
adicional aprovada anteriormente foi E01. O backend, banco remoto e IA real ainda não foram
implantados nem validados nesta sessão. Flashcards continuam demonstrativos;
separação dos dados de demonstração permanece em T04. A documentação antiga
informa mocks desativados, mas a análise encontrou `Data.ENABLED = true` em
`feature/study/data/mock/MockData.kt`; conferir o estado atual ao iniciar T04.

Há 11 testes de integração de backend identificados no código, com H2 e e-mail
simulado; não foram executados nesta sessão. Não há evidência aqui de aprovação
do backend em PostgreSQL real nem medição de cobertura.

## Decisões tomadas pelo usuário

| Decisão | Estado |
|---|---|
| Android Kotlin com backend Java Spring Boot | Manter tecnologias existentes. |
| Arquitetura offline-first | Manter SQLite imediato e sincronização autenticada por conta. |
| Trial de 30 dias | Preservar dados; bloquear novas operações até autenticar. E01 implementa bloqueio na tela de conta e pausa do Pomodoro. |
| Primeiro lançamento | Uso pessoal para testar o produto completo. |
| Orçamento | R$ 0 por mês; sem habilitar gastos ou fallback pago. |
| Objetivo remoto | Backend, PostgreSQL e geração real de flashcards na nuvem, sem PC ligado; frontend é aplicativo Android. |
| IA inicial | Avaliar Gemini Free; ainda sem integração real. |
| Provedores pessoais | Permitir futuramente configuração por chave de API, com planejamento/aprovação próprios. |
| ChatGPT/Claude | Não presumir créditos de API pela assinatura; verificar benefícios/regras oficiais específicos. |
| Método de trabalho | Uma tarefa aprovada por vez; explicar antes, testar/revisar e atualizar progresso depois; aguardar aprovação da próxima. |

Render Free + Neon Free + Gemini Free e Resend HTTPS para o e-mail pessoal são
uma proposta técnica, não serviços já contratados/configurados. Conta, limites,
elegibilidade e uso de dados devem ser revalidados na etapa correspondente.
Cold start/cotas são limitações aceitas para avaliar uma solução gratuita, não
garantia de disponibilidade ilimitada. A alternativa manual de copiar um prompt
para um chat gratuito e importar cartões não foi escolhida nem implementada.

## Estado das 24 tarefas

As descrições completas, prioridades, complexidades, dependências e critérios
estão no plano. Esta tabela registra execução, não aprovação implícita.

| ID | Estado | Observação |
|---|---|---|
| T01 | Concluída | Gravação por conta/ID corrigida; 5 testes instrumentados executados e aprovados. |
| T02 | Pendente | Atomicidade de entidade/revisão/fila. |
| T03 | Pendente | Salvar antes de limpar Pomodoro; E01 não resolve finalização. |
| T04 | Pendente | Mocks e identidade estável. |
| T05 | Pendente | SQL mensal e testes PostgreSQL. |
| T06 | Pendente | Chaves de assunto e migração. |
| T07 | Pendente | Sincronização tardia de agendamentos. |
| T08 | Pendente | Limites e operações inválidas na fila. |
| T09 | Pendente | Concorrência de versões e cursor. |
| T10 | Pendente | Conflitos na interface. |
| T11 | Pendente | Sessão, refresh/logout e troca de conta. |
| T12 | Pendente | Limites contra abuso de autenticação. |
| T13 | Pendente | Migrações versionadas e integridade. |
| T14 | Pendente | Operações fora da UI e estado de sincronização. |
| T15 | Pendente | Exclusão de conta no backend. |
| T16 | Pendente | Exclusão de conta no Android. |
| T17 | Pendente | CRUD persistente de flashcards no backend. |
| T18 | Pendente | Persistência/sync de flashcards no Android. |
| T19 | Pendente | Editor/revisão antes de salvar. |
| T20 | Pendente | Geração real, validação e cotas no backend. |
| T21 | Pendente | Integração Android por assunto/texto. |
| T22 | Pendente | Entrega de e-mail real compatível com nuvem gratuita. |
| T23 | Pendente | Deploy, HTTPS, segredos e backup/restauração. |
| T24 | Pendente | Release e validação completa em aparelho/nuvem. |

## E01 — preservação do trial

**Estado: implementada — validação instrumentada pendente.**

**Autorização:** o usuário aprovou explicitamente preservar os dados após os
30 dias em vez de apagá-los. Não foi aprovação para executar T01–T24 em sequência.

### Alterações realizadas

- Removidas as chamadas destrutivas ao abrir depois do vencimento, durante o
  uso e no `TrialExpiryWorker`; removido `StudyDatabase.clearTrialData`.
- Registros, agendamentos, revisões, fila, versões e conflitos ficam preservados.
- Criado `pauseAndStop` para pausar e salvar progresso do Pomodoro antes de
  parar o serviço, sem descartar a sessão. O worker faz essa operação na thread
  principal para coordenar com o temporizador.
- Mantido o bloqueio pela tela de conta; incluída mensagem sobre preservação.
  O vínculo posterior reutiliza o fluxo existente; sua validação real é pendente.
- Atualizadas as regras e o ADR. A limpeza legada de órfãos do backend não foi
  alterada por E01.
- Corrigidas duas leituras de mensagens na tela de conta apontadas pelo lint,
  usando `stringResource` no composable antes dos callbacks de erro.
- Adicionada dependência `work-testing` apenas para testes instrumentados.

### Arquivos alterados por E01

Caminhos abaixo de `study-app-ui-android/`:

- `app/src/main/java/com/example/myapplication/StudyApp.kt`
- `app/src/main/java/com/example/myapplication/feature/account/data/local/TrialExpiryWorker.kt`
- `app/src/main/java/com/example/myapplication/feature/account/ui/AccountScreen.kt`
- `app/src/main/java/com/example/myapplication/feature/pomodoro/data/service/PomodoroNotificationService.kt`
- `app/src/main/java/com/example/myapplication/feature/study/data/local/StudyDatabase.kt`
- `app/src/main/res/values/strings.xml`
- `app/src/androidTest/java/com/example/myapplication/TrialExpiryWorkerTest.kt` (novo)
- `app/build.gradle.kts`
- `gradle/libs.versions.toml`
- `APP_RULES.md`

Documentação na raiz: `README.md` e
`docs/architecture/0001-offline-first-and-user-data.md`.

### Testes e verificações executados

Diretório de execução: `study-app-ui-android/`. JDK disponível naquela execução:
`/home/luan/.jdks/ms-25.0.4.1` (caminho local, não requisito portátil).

Comando final registrado na conversa:

```bash
JAVA_HOME=/home/luan/.jdks/ms-25.0.4.1 ./gradlew --offline --no-daemon --no-configuration-cache :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug
```

Resultado: **BUILD SUCCESSFUL**, saída 0. O primeiro build online havia baixado
componentes ausentes no cache. O comando final offline validou os ajustes finais.

| Verificação | Evidência/resultado |
|---|---|
| Testes unitários | 8 passaram, 0 falhas/erros: 3 `StudyProgressCalculatorTest`, 4 `SpacedRepetitionScheduleTest`, 1 exemplo do template. Não são testes de trial. |
| APK debug | `:app:assembleDebug` passou. Isso não valida a integração remota. |
| APK de testes | `:app:assembleDebugAndroidTest` passou; testes compilados, não executados. |
| Lint | Passou com 0 erros, 93 avisos e 2 sugestões; não foi feita limpeza geral dos avisos. |
| Diff | `git diff --check` passou. |

Relatórios locais, regeneráveis e normalmente não versionados:

- `study-app-ui-android/app/build/test-results/testDebugUnitTest/TEST-*.xml`
- `study-app-ui-android/app/build/reports/lint-results-debug.html`
- `study-app-ui-android/app/build/intermediates/lint_intermediate_text_report/debug/lintReportDebug/lint-results-debug.txt`

A presença desses arquivos pode refletir execuções posteriores. O resultado
histórico acima é o observado na conversa, não autorização para presumir que
testes futuros passaram. Revalidar quando mudanças novas exigirem.

### Problemas encontrados durante a validação

- Sandbox inicialmente impediu escrita no cache Gradle e comunicação ADB;
  execução autorizada fora dele permitiu prosseguir. Isso descreve o ambiente
  anterior, não uma exigência de permissão para próximas sessões.
- Tentativa offline inicial falhou por componente AAPT2 não armazenado no cache;
  houve execução online para obter componentes e a biblioteca de teste.
- Lint inicialmente falhou em duas chamadas `context.getString` preexistentes
  na tela de conta. Foram corrigidas, e a execução final passou.
- ADB não encontrou aparelhos; a pasta de AVDs estava vazia. Não foi executado
  `connectedDebugAndroidTest`; nenhum resultado instrumentado foi aprovado.

### Pendências de E01

Executar `TrialExpiryWorkerTest` em aparelho/emulador de teste adequado. Os três
cenários criados são:

1. `expiryPreservesEveryDataTableAndPausesPomodoroWithoutDiscardingProgress`:
   comparar as sete tabelas e verificar progresso da sessão pausada.
2. `expiredDataAndPausedPomodoroCanStillBeLinkedToAnAccount`: verificar vínculo
   posterior dos registros, da fila e da sessão.
3. `expiryDoesNotPauseAnAuthenticatedAccountsPomodoro`: preservar conta ativa.

Esses testes contêm pré-condições para evitar interferência numa conta/Pomodoro
existentes. Verificar se executaram de fato, em vez de serem ignorados. Validar
também o bloqueio/mensagem na abertura após vencer e no vencimento durante uso.
Só então avaliar conclusão integral de E01; não confundir compilação com prova
de preservação em execução.

**Próxima tarefa recomendada:** T01, após aprovação. E01 não resolveu a falha de
inserções repetidas nem as demais limitações do diagnóstico.

## D01 — documentação para continuidade

**Estado: concluída como tarefa documental em 2026-11-15.**

**Autorização:** pedido explícito para organizar regras, 24 tarefas e progresso,
sem alterar código funcional e sem executar implementações pendentes.

- Criados `AGENTS.md`, `docs/IMPLEMENTATION_PLAN.md` e este `docs/PROGRESS.md`.
- Consolidadas as convenções existentes sem remover seus documentos de origem.
- Registradas decisões, dependências, prioridades, critérios de conclusão,
  evidências e limitações. T01–T24 continuam pendentes; E01 mantém validação pendente.
- Verificação: referências locais e presença dos 24 IDs conferidas; comparação
  de hashes dos arquivos existentes para confirmar ausência de mudanças fora
  destes três documentos; `git diff --check` sem erros.
- Builds/testes não foram repetidos nesta etapa documental. XMLs e relatório
  lint existentes foram lidos para conferir os resultados registrados.
- Problemas/pendências: não havia `AGENTS.md` ou os dois documentos de plano e
  progresso no repositório; foram criados. Validação instrumentada e aprovação
  da próxima implementação permanecem pendentes.
- Próxima tarefa recomendada: T01, com escopo e testes definidos antes de editar.

## Alterações preexistentes no diretório

Antes de E01 já havia alterações não commitadas em `README.md`,
`backend/README.md`, `backend/pom.xml`,
`backend/src/main/java/com/studyapp/backend/repository/LegacyDataRepository.java`,
`backend/src/main/resources/application.properties`,
`backend/src/main/resources/schema.sql`, no ADR e em arquivos `.idea` do Android,
além de `backend/compose.yaml` não rastreado. Não atribuir essas mudanças a E01/D01,
não revertê-las e não presumir sua validação. README e ADR receberam alterações
adicionais pontuais em E01. Conferir o diff atual para separar responsabilidades.

## Modelo para próximas entregas

```text
ID e título:
Data e estado:
Autorização e escopo:
Alterações realizadas:
Arquivos modificados:
Testes/comandos, resultados e evidências:
Problemas encontrados:
Pendências e limitações:
Decisões novas:
Próxima tarefa recomendada e necessidade de aprovação:
```

Atualize o status da tabela e adicione o registro. Preserve o histórico de
resultados relevantes. Não registre segredos nem cole logs extensos.

## T01 — inserção/atualização SQLite

**Data:** 2026-11-15 (America/Sao_Paulo). **Estado: concluída.**

**Autorização:** pedido explícito para implementar somente a tarefa 1, confirmar
primeiro o problema, testar/revisar e atualizar este documento. T02–T04 não foram
implementadas nem aprovadas por esse pedido.

### Confirmação e escopo

- Conferidos AGENTS.md, plano, progresso, regras Android, instruções de formatação,
  ADR, status/diffs e os chamadores da persistência.
- `replaceStudies`, `replaceScheduledStudies` e `replaceReviews` usavam somente
  `insertOrThrow` para listas contendo registros já persistidos.
- Antes da correção, script Python com SQLite e os três esquemas extraídos do
  código reproduziu `UNIQUE constraint failed` nas três tabelas ao repetir inserções.
  Essa reprodução local não foi uma execução Android do código original.
- Os chamadores usam métodos próprios para exclusão. Gravar uma lista mantém
  registros omitidos; uma lista vazia não apaga dados.

### Alterações e arquivos

- `study-app-ui-android/app/src/main/java/com/example/myapplication/feature/study/data/local/StudyDatabase.kt`:
  atualização parametrizada por `(account_id, id)` e inserção apenas quando não
  existe a linha. Mantidas as transações por lote e reaproveitados `studyValues`,
  `scheduledValues` e `reviewValues`. Atualizações preservam a linha física;
  conflitos de assunto com outro ID continuam falhando, com rollback do lote,
  sem apagar outra revisão para contornar a restrição.
- `study-app-ui-android/app/src/androidTest/java/com/example/myapplication/StudyDatabasePersistenceTest.kt`:
  cinco testes com banco/preferências de nomes exclusivos `t01-test-*`, sem usar
  o banco ou as preferências normais do aplicativo.
- `docs/PROGRESS.md`: status, evidências e continuidade.
- Sem migração de esquema, nova dependência, mudança de contratos ou alteração
  na lógica de mocks, sincronização ou finalização do Pomodoro. A remoção de
  `clearTrialData` já existia por E01 e foi preservada.

### Validação e evidências

Diretório: `study-app-ui-android/`. JDK: `/home/luan/.jdks/ms-25.0.4.1`.

```bash
JAVA_HOME=/home/luan/.jdks/ms-25.0.4.1 ./gradlew --offline --no-daemon --no-configuration-cache :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug
```

**BUILD SUCCESSFUL**, saída 0. Oito testes unitários passaram (3 de progresso,
4 de revisão espaçada e 1 do template). APKs debug e instrumentado gerados.
Após ajustar somente a preparação dos testes, executado novamente:

```bash
JAVA_HOME=/home/luan/.jdks/ms-25.0.4.1 ./gradlew --offline --no-daemon --no-configuration-cache :app:assembleDebugAndroidTest :app:lintDebug
```

**BUILD SUCCESSFUL**, saída 0. Lint final: **0 erros, 96 avisos e 2 sugestões**;
nenhuma limpeza geral de avisos foi feita.

Emulador temporário com imagem já instalada Android API 37, x86_64, com KVM,
sem conta/dados pessoais. Instalação e execução final:

```bash
/home/luan/Android/Sdk/platform-tools/adb -e install -r app/build/outputs/apk/debug/app-debug.apk
/home/luan/Android/Sdk/platform-tools/adb -e install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
/home/luan/Android/Sdk/platform-tools/adb -e shell am instrument -w -r -e class com.example.myapplication.StudyDatabasePersistenceTest com.example.myapplication.test/androidx.test.runner.AndroidJUnitRunner
```

**OK (5 tests)**, cinco execuções, nenhuma falha ou teste ignorado:

1. Estudos: inserções repetidas, atualização de campos, ausência de duplicatas,
   preservação de registros omitidos/lista vazia, outra conta e reabertura.
2. Agendamentos: mesmos cenários, incluindo mudança de configuração/data.
3. Revisões: atualização/reagendamento com mesmo ID, mudança de capitalização,
   preservação das outras revisões/conta e reabertura.
4. Conflito de assunto com outro ID: erro explícito e rollback integral do lote.
5. Atualização preserva `rowid` e fila existente; exclusão explícita permanece
   após salvar lista vazia e reabrir.

Revisado o diff, os filtros por conta/ID, os campos reaproveitados e os caminhos
que chamam essas gravações. `git diff --check` passou. Alterações anteriores
foram preservadas; não foram atribuídas a T01.

Evidências locais regeneráveis (não versionadas): XMLs em
`app/build/test-results/testDebugUnitTest/`, lint em
`app/build/reports/lint-results-debug.html` e saída da instrumentação em
`app/build/reports/t01/instrumentation.txt`.

### Problemas e limites

- A primeira tentativa de `connectedDebugAndroidTest` offline não executou testes:
  faltava `com.android.tools.utp:gradle-work-action:32.4.1` no cache. A validação
  foi realizada diretamente com ADB, sem adicionar dependências ao projeto.
- Houve contenção de disco na inicialização do emulador/build. Foi usado um AVD
  temporário com menos memória e sem alterar configurações do projeto.
- Duas tentativas de preparação dos testes falharam: contexto do APK de testes
  sem `applicationContext`, depois acesso ao diretório de outro pacote. Corrigido
  com ContextWrapper usando nomes exclusivos no armazenamento do aplicativo.
  Esses resultados não foram tratados como reprodução do defeito da aplicação.
- Testes instrumentados restritos à nova classe; E01 e fluxos completos de UI,
  backend e sincronização remota não foram validados nesta tarefa.
- Atomicidade entre entidade/revisão/fila e estado da UI permanece em **T02**;
  limpeza prematura do Pomodoro em **T03**; mocks/IDs entre dispositivos em **T04**.

**Próxima recomendada:** T02, somente após aprovação do usuário. Não há pendência
nos critérios de T01 cobertos acima; permanecem os riscos das tarefas seguintes.
