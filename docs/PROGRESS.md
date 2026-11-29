# Progresso — Study App

Atualizado em 2026-11-29 (America/Sao_Paulo).

## Retomada rápida

1. Ler [AGENTS.md](../AGENTS.md) e [IMPLEMENTATION_PLAN.md](IMPLEMENTATION_PLAN.md).
2. Conferir status/diffs e inspecionar o código da tarefa pretendida.
3. **T01 e T02 concluídas**, cada uma com autorização separada do usuário.
   Não iniciar T03 ou outra tarefa sem nova aprovação.
4. Próxima implementação recomendada: **T03 — finalizar Pomodoro somente após salvar**.
   E01 também foi validada e concluída; ver o registro de validação ao final.

## Situação geral e evidência

A análise inicial foi de leitura, sem builds/testes. Identificou autenticação,
SQLite, PostgreSQL configurado, REST, sincronização e fluxos de estudo existentes;
isso não comprova seu funcionamento completo em execução. Foram identificados
problemas de persistência, SQL e sincronização que originaram T01–T24.

**Na conversa inicial, nenhuma das 24 tarefas havia sido concluída.**
Nesta etapa, T01 e T02 foram concluídas com as evidências registradas abaixo. A implementação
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
| T01 | Concluída | Gravação por conta/ID corrigida e revalidada em 2026-11-29 com 5 testes SQLite e 1 teste de interface offline aprovados. |
| T02 | Concluída | Revalidada em 2026-11-29 com 13 testes instrumentados. Entidade, revisão e fila são transacionais, com publicação do estado após o commit. |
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

**Estado: concluída — validação instrumentada registrada em 2026-11-15 ao final deste documento.**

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

### Pendências originais de E01 — resolvidas na validação posterior

O trecho abaixo preserva o histórico da primeira entrega. Os três testes e os
cenários de interface foram executados posteriormente; ver evidências ao final.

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

## T02 — atomicidade de entidade, revisão e fila

**Data:** 2026-11-15 (America/Sao_Paulo). **Estado: concluída.**

**Autorização:** pedido explícito para executar T02, consultar continuidade,
confirmar dependências e seguir implementação, testes, revisão e documentação.
T03 permanece sem autorização. T01 foi conferida no código e no progresso;
o commit `89029da` já continha sua implementação ao iniciar T02. O diretório
estava sem alterações no início desta tarefa.

### Problema confirmado antes da correção

`LocalStudyRepository` alterava listas observáveis antes de confirmar os dados,
e chamava gravações de estudo/revisão/fila separadamente. Mesmo após T01,
falhas podiam deixar eventos sem entidade, exclusões parciais ou memória
diferente do banco.

Foram criados e executados primeiro nove testes instrumentados com triggers
SQLite `RAISE(ABORT, ...)`: **9 executados, 7 falharam por divergências esperadas
no banco/fila/estado visível e 2 cenários de sucesso passaram**. A reprodução
ocorreu no Android antes de alterar o código funcional. As falhas abrangeram
registro, agendamento, reagendamento, revisão por flashcards, cancelamento e
exclusão do último estudo com sua revisão.

### Implementação e arquivos

- `study-app-ui-android/app/src/main/java/com/example/myapplication/feature/study/data/local/StudyDatabase.kt`:
  operações transacionais para registrar estudo com revisão e dois eventos,
  salvar revisão e evento, agendar e enfileirar, cancelar e enfileirar, excluir
  estudo/revisões e enfileirar suas exclusões. Um helper privado confirma apenas
  quando todas as etapas passam; exceções desfazem a operação inteira. Mantidos
  mapeamentos, IDs, filtros por conta e cálculo das versões-base existentes.
- `study-app-ui-android/app/src/main/java/com/example/myapplication/feature/study/data/local/LocalStudyDataStore.kt`:
  delegação das operações completas ao mesmo `StudyDatabase`, evitando transação
  dividida entre helpers diferentes.
- `study-app-ui-android/app/src/main/java/com/example/myapplication/feature/study/data/local/LocalStudyRepository.kt`:
  cálculo sem mutação antecipada; persistência antes de recarregar o estado.
  As três listas são lidas antes de alterar memória e publicadas juntas usando
  `Snapshot.withMutableSnapshot`. A sincronização é agendada após a confirmação.
  Ao excluir, a revisão continua sendo removida apenas com o último estudo,
  preservando a regra existente de consideração dos mocks.
- `study-app-ui-android/app/src/androidTest/java/com/example/myapplication/LocalStudyRepositoryAtomicityTest.kt`:
  12 testes instrumentados; banco e preferências exclusivos com prefixo
  `t02-test-`, operações do repositório na thread principal e falhas simuladas
  somente no banco de teste. Comparação das sete tabelas e do estado consumido
  pela interface antes/depois das falhas.
- `docs/PROGRESS.md`: continuidade e evidências desta entrega.

Não houve mudança de esquema, nova dependência, alteração do contrato
`StudyRepository`, backend ou finalização do Pomodoro. O marcador legado em
SharedPreferences usado para ocultar estudos de demonstração foi preservado e
é escrito somente após o sucesso da operação SQLite; não é parte do protocolo
de sincronização nem da transação SQLite. Separação dos mocks continua em T04.

### Testes, comandos e resultados

Diretório: `study-app-ui-android/`. JDK local:
`/home/luan/.jdks/ms-25.0.4.1`. Imagem Android API 37 x86_64 já instalada,
emulador temporário com KVM, sem conta/dados pessoais.

Compilação antes da correção: `:app:assembleDebug :app:assembleDebugAndroidTest`
e, após ajustar a captura de asserções na thread principal do teste,
`:app:assembleDebugAndroidTest`, com as mesmas opções offline/JDK abaixo:
**BUILD SUCCESSFUL**. Execução inicial via ADB da classe
`com.example.myapplication.LocalStudyRepositoryAtomicityTest`: **9 testes, 7 falhas**,
registradas como reprodução, não como validação aprovada.

Verificação final:

```bash
JAVA_HOME=/home/luan/.jdks/ms-25.0.4.1 ./gradlew --offline --no-daemon --no-configuration-cache :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug
/home/luan/Android/Sdk/platform-tools/adb -e install -r app/build/outputs/apk/debug/app-debug.apk
/home/luan/Android/Sdk/platform-tools/adb -e install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
/home/luan/Android/Sdk/platform-tools/adb -e shell am instrument -w -r -e class com.example.myapplication.LocalStudyRepositoryAtomicityTest,com.example.myapplication.StudyDatabasePersistenceTest com.example.myapplication.test/androidx.test.runner.AndroidJUnitRunner
```

- Gradle: **BUILD SUCCESSFUL**, saída 0; APKs gerados e instalados com sucesso.
- Unitários: **8 passaram**, sem falhas/erros/ignorados (3 de progresso, 4 de
  revisão espaçada e 1 do template). Na execução final, a tarefa estava atualizada;
  os XMLs correspondem à execução após a alteração funcional desta tarefa.
- Instrumentação: **OK (17 tests)**, 12 de T02 e os 5 de T01, sem falhas ou
  testes ignorados. São testes executados, não apenas compilados.
- Lint final: **0 erros, 97 avisos e 2 sugestões**. O helper transacional mantém
  o padrão existente; há uma sugestão adicional `UseKtx` para usar extensão de
  transação, sem necessidade de alterar o padrão do restante do banco.
- Revisão: filtros por conta/ID, rollback, versões-base, exclusões, chamadas do
  repositório e escopo dos arquivos conferidos. `git diff --check` passou.

Cenários T02 aprovados: dez cenários de falha nas escritas de entidade ou fila,
incluindo rollback de estudo/revisão/eventos, atualização de registro existente,
preservação de cursor e metadados de conflito, cancelamento e exclusão conjunta;
dois cenários de sucesso conferem persistência/reabertura, estado observável,
payload de revisão, sequência de versões-base, remoção da revisão apenas no
último estudo e isolamento das exclusões por conta. A regressão T01 confirma
gravações repetidas, ausência de duplicatas, identidade e reabertura.

Evidências locais regeneráveis (não versionadas):
`app/build/reports/t02/before-instrumentation.txt`,
`app/build/reports/t02/instrumentation.txt`,
`app/build/reports/t02/build.txt`, XMLs em
`app/build/test-results/testDebugUnitTest/` e relatório
`app/build/reports/lint-results-debug.html`.

### Problemas, limites e continuidade

- Primeira instalação no emulador foi tentada enquanto ele ainda iniciava;
  aguardada a conclusão e repetida com sucesso.
- Uma execução intermediária do lint foi interrompida após permanecer sem
  avanço; inspeção da JVM mostrou processamento repetido na análise de comentários
  Kotlin. Arquivos de teste haviam sido ajustados durante aquela execução;
  a causa não foi estabelecida. A execução final, com fontes estabilizadas,
  passou. A execução interrompida não foi contada como aprovação.
- Instrumentação via ADB, reutilizando a alternativa da T01 para não depender do
  componente UTP ausente no cache offline. Emulador de teste encerrado ao final.
- Testado o estado observável consumido pelas telas; não foi executado roteiro
  visual completo, sincronização remota ou testes de concorrência de backend.
- E01 continua com sua validação instrumentada pendente; sua classe foi
  compilada, mas não executada aqui. T14 continua responsável pela evolução de
  operações assíncronas e apresentação de erros/sincronização na interface.
- Finalizar Pomodoro ainda limpa a sessão antes de salvar e cancela o agendamento
  em uma chamada separada: **T03 permanece pendente**, sem implementação nesta
  entrega. Mocks e identidade entre dispositivos permanecem em T04.

**Próxima recomendada:** T03, somente após aprovação do usuário.

## E01 — validação instrumentada da preservação do trial

**Data:** 2026-11-15 (America/Sao_Paulo). **Estado: concluída.**

**Autorização:** pedido explícito “valide a e01”. Escopo: executar a validação
pendente, complementar a cobertura dos critérios e atualizar documentação.
T03 não foi iniciada. As alterações de T02 já presentes foram preservadas.
Nenhum código funcional ou dependência foi alterado nesta validação.

### Execução e cobertura

Emulador temporário Android API 37 x86_64, KVM, sem conta ou registros pessoais.
Reutilizada a imagem já instalada; concedida a permissão de notificações somente
nessa instalação de teste para validar o serviço sem diálogo de permissão.

- `TrialExpiryWorkerTest`: **OK (3 tests)**, três aprovações, nenhuma falha ou
  teste ignorado. Comparação das sete tabelas antes/depois do vencimento;
  pausa com minutos/sessões e origem preservados; vínculo local dos dados/fila
  e sessão pausada a uma conta; sessão local autenticada não é pausada.
- Novo `study-app-ui-android/app/src/androidTest/java/com/example/myapplication/TrialExpiryUiTest.kt`:
  **OK (2 tests)**, duas aprovações, nenhuma falha ou teste ignorado.
  Abre a `MainActivity` real via `ActivityScenario` e verifica o conteúdo de
  acessibilidade da tela. Usa pré-condições para não interferir em conta,
  Pomodoro ou registros existentes e restaura as preferências alteradas.
  - Abertura já vencida: mensagem de preservação exibida, opção de continuar sem
    conta ausente, dados/fila preservados e sessão pausada com progresso salvo.
  - Vencimento durante uso: prazo reduzido a dez segundos para o teste, serviço
    Pomodoro iniciado e observado ativo, transição para a tela de conta,
    preservação dos registros/progresso e encerramento efetivo do serviço.

O snapshot do worker cobre estudos, agendamentos, revisões, fila, versões,
cursor e conflitos com dados de teste. Os testes de interface comparam as mesmas
sete tabelas da partição local, com estudos, agendamentos, revisão e fila
preenchidos. Nenhum teste foi considerado aprovado por simples compilação.

### Comandos e resultados

Diretório: `study-app-ui-android/`; JDK local:
`/home/luan/.jdks/ms-25.0.4.1`.

```bash
JAVA_HOME=/home/luan/.jdks/ms-25.0.4.1 ./gradlew --offline --no-daemon --no-configuration-cache :app:assembleDebug :app:assembleDebugAndroidTest
/home/luan/Android/Sdk/platform-tools/adb -e install -r app/build/outputs/apk/debug/app-debug.apk
/home/luan/Android/Sdk/platform-tools/adb -e install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
/home/luan/Android/Sdk/platform-tools/adb -e shell am instrument -w -r -e class com.example.myapplication.TrialExpiryWorkerTest com.example.myapplication.test/androidx.test.runner.AndroidJUnitRunner
```

**BUILD SUCCESSFUL**, saída 0, instalação com sucesso, instrumentação:
**OK (3 tests)**. Depois de adicionar/ajustar apenas os testes de interface:

```bash
JAVA_HOME=/home/luan/.jdks/ms-25.0.4.1 ./gradlew --offline --no-daemon --no-configuration-cache :app:assembleDebugAndroidTest :app:lintDebug
/home/luan/Android/Sdk/platform-tools/adb -e shell pm grant com.example.myapplication android.permission.POST_NOTIFICATIONS
/home/luan/Android/Sdk/platform-tools/adb -e install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
/home/luan/Android/Sdk/platform-tools/adb -e shell am instrument -w -r -e class com.example.myapplication.TrialExpiryUiTest com.example.myapplication.test/androidx.test.runner.AndroidJUnitRunner
```

**BUILD SUCCESSFUL**, saída 0, instalação com sucesso, instrumentação:
**OK (2 tests)**. Lint final: **0 erros, 97 avisos e 2 sugestões**.
Revisados os testes e o escopo dos diffs; `git diff --check` passou. Os testes
unitários e as suítes de T01/T02 não foram repetidos: nenhum código funcional
foi alterado e suas últimas evidências permanecem nos registros respectivos.

### Problemas encontrados e solução

- A primeira compilação do novo teste apontou um import incorreto de
  `assertDoesNotExist`, corrigido na preparação dos testes.
- Uma tentativa com a infraestrutura Compose/Espresso falhou antes de executar
  os cenários: `NoSuchMethodException: android.hardware.input.InputManager.getInstance`.
  O Espresso 3.5.1 existente é incompatível com esse caminho no Android API 37.
  Substituída a preparação do novo teste por `ActivityScenario` e inspeção da
  acessibilidade com `UiAutomation`, sem mudar dependências ou código do app.
  As duas falhas dessa tentativa não são defeitos reproduzidos da E01 e não
  foram contadas como aprovação. A versão final executou os dois cenários.
- Evidências locais regeneráveis, não versionadas:
  `app/build/reports/e01/worker.txt`, `app/build/reports/e01/ui.txt`,
  `app/build/reports/e01/build.txt` e relatório lint em
  `app/build/reports/lint-results-debug.html`.

### Limites e continuidade

Os critérios locais da E01 foram validados. A conta autenticada do teste do
worker usa uma sessão de teste cifrada, e o vínculo posterior foi verificado
localmente pelos componentes usados no aplicativo. Não houve login real,
envio de credenciais de teste ao backend nem sincronização com a nuvem;
essas integrações continuam com a validação própria das tarefas posteriores.
O emulador temporário foi encerrado ao final.

Arquivos desta validação: novo `TrialExpiryUiTest.kt`, `docs/PROGRESS.md` e
ajuste pontual em `docs/IMPLEMENTATION_PLAN.md` para não descrever a validação
de E01 como ainda pendente. Histórico das limitações anteriores preservado.

**Próxima tarefa recomendada:** T03, somente após aprovação do usuário.

## 2026-11-28 — proposta incremental de regressão ponta a ponta

O usuário autorizou a análise e solicitou aprovação separada antes de implementar.
T01, T02 e E01 continuam concluídas. A primeira automação proposta usa o fluxo já
entregue por T01/T02 e antecipa parte do roteiro de T24. T03 continua sendo a
próxima correção funcional recomendada.

**Base conferida.** Leitura dos fluxos de navegação, registro, Pomodoro, vínculo
e sincronização, dos testes Android e de `StudyApiIntegrationTest`. Há oito
unitários Android (um de exemplo), cinco instrumentados de persistência, doze
de atomicidade, três de worker e dois de UI para o trial, além do instrumentado
de exemplo. As aprovações anteriores constam acima. Os onze testes do backend
usam MockMvc, H2 e remetente simulado. Faltam percursos que atravessem as telas
de estudo e a reabertura, e que liguem Android, HTTP e PostgreSQL. O Android usa
`Data.ENABLED = true` e `MockFlashcardGenerator`. O endpoint de geração também
devolve cartões de demonstração.

| Incremento e IDs | Pré-requisito e ambiente isolado | Comportamento esperado e critério de aprovação |
|---|---|---|
| Registro manual offline (T01, T02 → T24) | APK debug e instrumentação em emulador descartável, sem rede ou conta, trial válido, assunto exclusivo. Reutilizar MainActivity, ActivityScenario e acessibilidade. | Pular onboarding, registrar pela tela um estudo na data D com resumo, 25 minutos e 1 sessão. Fechar a Activity e abri-la de novo. Histórico com exatamente um estudo e campos corretos, calendário com uma revisão em D+1, SQLite da instalação com os mesmos IDs antes/depois e exatamente dois eventos do cenário, um UPSERT por entidade. |
| Finalização do Pomodoro (T03, após T02) | Mesmo ambiente, agendamento sintético e sessão concluída retomável. Injetar falha somente no SQLite de teste, conforme precedente de T02. | Acionar Finalizar, falhar ao persistir e reabrir. Progresso e origem recuperáveis, agendamento preservado e nenhuma escrita parcial. Remover a falha e repetir. Um estudo, uma revisão, uma exclusão do agendamento e respectivos eventos, mesmo ao tentar finalizar novamente. Investigar também falha na exclusão do agendamento. |
| Banco real e contrato (T05–T07, T13) | Backend local, PostgreSQL 17 com porta, banco e volume exclusivos. Massa com dois proprietários, virada do ano e legado sintético. Tratar cada caso junto ao seu ID. | Conferir total do mês com datas dos dois lados da virada, igualdade de resultados entre REST e sync para o mesmo assunto, e aceitação do agendamento criado offline que chega atrasado. Em T13, migrar e restaurar em banco novo e conferir proprietários, contagens e política documentada dos órfãos. |
| Trial → conta → segundo aparelho (E01, T04, T07, T11, T22, T24) | Dois emuladores limpos, backend local na porta de debug, banco exclusivo e caixa SMTP local de captura. Usar código entregue e autenticação pelo app. | Estudo criado no trial permanece no bloqueio e sincroniza após autenticar. A segunda instalação da mesma conta recebe estudo e revisão uma vez. O Pomodoro pausado permanece no aparelho de origem. Outra conta não recebe esses registros. |
| Sincronização sob falhas (T08–T10, T14) | Ambiente anterior, mesma conta nos dois clientes, rede controlável, dados para mais de uma página. Em T09 acrescentar transações concorrentes coordenadas no PostgreSQL. | Reenviar após perda da resposta, resolver 409 pela tela em cada direção e propagar exclusão. Aprovar com IDs/versões convergentes, exclusão preservada, cursor sem saltar eventos e fila drenada. Item inválido deve ser identificável e resolvido explicitamente para liberar as pendências válidas. |
| Sessão e exclusão (T11–T12, T15–T16) | Contas A/B descartáveis, renovação atrasada de forma controlada, backend e SMTP locais. Habilitar o caso de exclusão após T15/T16. | Trocar conta/sair durante renovação mantém o proprietário correto; recuperação revoga a sessão anterior e limites permitem nova tentativa após o prazo. Falha de exclusão fica visível; após confirmação bem-sucedida, token e fila antigos não restauram A. B conserva seus dados. |
| Flashcards (T17–T21) | CRUD e sincronização entregues nos IDs correspondentes, duas instalações, respostas controladas do gerador no backend de teste. | Gerar por assunto/texto, editar, selecionar, cancelar e rever offline. Só os selecionados persistem e reaparecem no outro aparelho. Resposta inválida, timeout e cota esgotada têm tratamento visível, sem gravação parcial nem fallback pago. |
| Release pessoal (T20–T24) | Aprovação de publicação própria, APK assinado, API HTTPS, banco, caixa de e-mail e conteúdo de teste isolados. Verificar elegibilidade e condições de custo zero antes de ativar serviços. | Com o PC desligado, verificar e-mail, autenticar, sincronizar, gerar cartões reais e reabrir após reinício remoto. Validar restauração em base separada e exclusão com conta descartável. Cota esgotada interrompe a operação com mensagem clara e custo de R$ 0. |

Executar o primeiro cenário nas mudanças de registro, navegação e persistência;
adicionar os demais quando a respectiva entrega oferecer o comportamento
testável. Registrar versão, ambiente, casos executados, falhas ou casos
ignorados. Emulador dedicado por execução, esperas por condições observáveis
com prazo e identificadores por cenário permitem repetir a suíte sem dados
pessoais. Reservar chamadas reais a serviços para a validação de release.

**Evidência desta análise.** Inspeção com `rg`, leitura dos arquivos, `git status
--short` e `git diff`. Único arquivo editado nesta análise: `docs/PROGRESS.md`.
Nenhum build ou teste executado. A alteração anterior em
`study-app-ui-android/.idea/workspace.xml` foi preservada. Pendente de aprovação:
automatizar somente o primeiro cenário.

## 2026-11-29 — registro manual offline ponta a ponta (T01, T02 → T24)

**Autorização e escopo.** O usuário aprovou a implementação do primeiro cenário
da proposta de regressão. O novo teste instrumentado é
`study-app-ui-android/app/src/androidTest/java/com/example/myapplication/ManualStudyOfflineE2eTest.kt`.

O teste abre a `MainActivity` com trial novo, pula o onboarding pela interface e
registra um assunto exclusivo com resumo, 25 minutos e uma sessão na data
preenchida pelo formulário. Fecha a Activity e abre outra com `ActivityScenario`.
Confere o registro no histórico e a revisão no dia seguinte no calendário.
Antes e depois da reabertura, lê o SQLite da instalação e valida um estudo,
uma revisão e dois eventos pendentes `UPSERT`, com IDs, conteúdo e versão-base
preservados.

### Reprodução

No diretório `study-app-ui-android/`, use JDK 25 e um emulador descartável
desbloqueado. Substitua `emulator-5570` pelo serial correspondente. Use uma
instalação nova a cada execução, pois o cenário passa pelo primeiro acesso e
grava um estudo. A instalação com `-g` concede a permissão de notificações
para o diálogo do sistema ficar fora do percurso de registro.

```bash
./gradlew --no-configuration-cache :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug
adb -s emulator-5570 shell cmd connectivity airplane-mode enable
adb -s emulator-5570 shell svc wifi disable
adb -s emulator-5570 shell svc data disable
adb -s emulator-5570 install -g app/build/outputs/apk/debug/app-debug.apk
adb -s emulator-5570 install app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb -s emulator-5570 shell am instrument -w -r -e class com.example.myapplication.ManualStudyOfflineE2eTest com.example.myapplication.test/androidx.test.runner.AndroidJUnitRunner
```

### Validação e continuidade

- Ambiente usado: emulador temporário Android API 37 x86_64, JDK 25.0.2,
  modo avião, Wi-Fi e dados móveis desativados e ausência de rede ativa
  confirmada durante o cenário.
- Gradle: APKs e lint concluídos com sucesso. A versão final do teste foi
  recompilada com `--offline` depois de carregar as dependências existentes
  que faltavam no cache. Lint final com 0 erros, 99 avisos e 2 sugestões.
- Instrumentação: três execuções finais em instalações limpas, cada uma com
  **OK (1 test)**, sem falhas ou testes ignorados. A terceira usou o relógio
  do emulador ajustado para 30/11/2026 via `adb shell cmd alarm set-time`
  para conferir a revisão no mês seguinte. O emulador temporário foi encerrado.
  `git diff --check` passou.
- Nas tentativas iniciais, a aba Histórico já estava selecionada ao abrir o
  assunto. O teste passou a verificar o conteúdo da aba, aguardar a ação
  de exclusão do registro aparecer e atualizar a leitura da árvore de
  acessibilidade para acompanhar a troca de dia no calendário.
- Evidências locais em `app/build/reports/manual-study-e2e/`
  (`build.txt`, `final-build.txt`, `lint.txt`, `instrumentation.txt` e
  `repeat-instrumentation.txt` e `month-end-instrumentation.txt`).

**Estado:** primeiro cenário concluído. A cobertura é do fluxo Android
e da persistência local. T24 permanece pendente para a validação do release
com a API publicada. A próxima correção recomendada é T03, mediante aprovação.

## 2026-11-29 — revalidação da T01

O usuário autorizou repetir a validação da persistência SQLite e documentar
qualquer regressão reproduzida. Foi usado o checkout em `bb00096`, com as
alterações locais preexistentes preservadas, em uma instalação descartável
no emulador Android API 37 x86_64, em modo avião, com Wi-Fi e dados móveis
desativados. Somente este documento foi editado na revalidação.

### Comandos e resultados

No diretório `study-app-ui-android/`, com `adb` no PATH e o serial do emulador
descartável no lugar de `emulator-5570`:

```bash
JAVA_HOME=/home/luan/.jdks/openjdk-25.0.2 ./gradlew --offline --no-configuration-cache :app:assembleDebug :app:assembleDebugAndroidTest
adb -s emulator-5570 install -g app/build/outputs/apk/debug/app-debug.apk
adb -s emulator-5570 install app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb -s emulator-5570 shell am instrument -w -r -e class com.example.myapplication.StudyDatabasePersistenceTest com.example.myapplication.test/androidx.test.runner.AndroidJUnitRunner
adb -s emulator-5570 shell am instrument -w -r -e class com.example.myapplication.ManualStudyOfflineE2eTest com.example.myapplication.test/androidx.test.runner.AndroidJUnitRunner
```

- Gradle retornou `BUILD SUCCESSFUL` com as tarefas de montagem atualizadas.
- `StudyDatabasePersistenceTest` retornou **OK (5 tests)**. Em estudos,
  agendamentos e revisões, o mesmo ID pôde ser gravado novamente e atualizado.
  Após fechar e reabrir o banco, cada conta manteve os IDs e valores esperados.
  A partição principal tinha exatamente dois registros de cada entidade, e a
  outra conta manteve o registro com o mesmo ID. Listas parciais e vazias
  preservaram os registros omitidos. Também passaram as verificações de
  rollback por conflito de identidade da revisão, preservação do `rowid` do
  estudo e da fila, e persistência de uma exclusão explícita.
- `ManualStudyOfflineE2eTest` retornou **OK (1 test)**. Após reabrir a tela do
  app, o histórico e o calendário mostraram respectivamente o estudo e a
  revisão do dia seguinte. O SQLite conservou um registro de cada entidade
  com os mesmos IDs e dois eventos de gravação pendentes.
- As duas execuções terminaram sem falhas ou testes ignorados. Os logs ficaram
  em `app/build/reports/t01-revalidation/` (`build.txt`, `instrumentation.txt`
  e `manual-study-instrumentation.txt`). O emulador foi encerrado após os testes.
  `git diff --check` passou.

**Estado:** T01 continua concluída. Nenhuma regressão foi observada nos
cenários executados. A reabertura de agendamentos foi verificada no SQLite.
A cobertura de interface foi a de registro manual e revisão offline. A próxima
correção recomendada segue sendo T03, mediante aprovação.

## 2026-11-29 — revalidação da T02

O usuário autorizou reexecutar os cenários de falha e sucesso e confirmar a
ordem entre o commit no SQLite e a atualização do estado consumido pelas telas.
A validação partiu de `bb00096` e preservou as alterações locais existentes.
Foi acrescentado um teste em `LocalStudyRepositoryAtomicityTest.kt` para
observar a publicação do estado pelo Compose. O código de produção foi
conferido e permaneceu intacto.

### Comandos e resultados

Executados em `study-app-ui-android/` com JDK 25.0.2 e emulador descartável
Android API 37 x86_64, em modo avião, com Wi-Fi e dados móveis desativados.
Para repetir, use o serial do emulador descartável no lugar de `emulator-5570`.

```bash
JAVA_HOME=/home/luan/.jdks/openjdk-25.0.2 ./gradlew --offline --no-configuration-cache :app:assembleDebug :app:assembleDebugAndroidTest
adb -s emulator-5570 install app/build/outputs/apk/debug/app-debug.apk
adb -s emulator-5570 install app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb -s emulator-5570 shell am instrument -w -r -e class com.example.myapplication.LocalStudyRepositoryAtomicityTest com.example.myapplication.test/androidx.test.runner.AndroidJUnitRunner
```

- Gradle retornou `BUILD SUCCESSFUL`. A instrumentação retornou
  **OK (13 tests)**, sem falhas ou testes ignorados.
- Os dez cenários de falha reproduziram erros controlados de escrita no banco
  de teste. As sete tabelas e o estado observado ficaram iguais aos de antes
  da operação. Quando falhou a gravação do evento da revisão, o SQLite
  reverteu também o estudo, a revisão e o evento do estudo gravados antes.
- Os cenários de sucesso confirmaram estudos, agendamentos, revisões e seus
  eventos após reabrir o banco. As exclusões preservaram os dados da outra conta.
- No novo teste, abortar o evento da revisão não gerou publicação de estado.
  Ao retirar a falha e repetir o registro, o Compose recebeu uma atualização
  com estudo e revisão juntos. No momento da publicação, a transação SQLite
  estava encerrada, os dois eventos estavam na fila e o estado lido pelo
  Compose correspondia aos registros persistidos.
- Os logs ficaram em `app/build/reports/t02-revalidation/` (`build.txt` e
  `instrumentation.txt`). O emulador foi encerrado. `git diff --check` passou.

**Estado:** T02 continua concluída. Nenhuma regressão foi observada. A revalidação
cobriu o estado que alimenta as telas e a fila SQLite local. A próxima correção
recomendada segue sendo T03, mediante aprovação.
