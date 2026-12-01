# Progresso — Study App

Atualizado em 2026-12-01 (America/Sao_Paulo).

## Retomada rápida

1. Ler [AGENTS.md](../AGENTS.md) e [IMPLEMENTATION_PLAN.md](IMPLEMENTATION_PLAN.md).
2. Conferir status/diffs e inspecionar o código da tarefa pretendida.
3. **T01 a T15 e E01 concluídas.** Os registros por tarefa preservam as
   respectivas autorizações e evidências.
4. A T15 validou a exclusão transacional de conta no backend com PostgreSQL
   real. A T16, exclusão pelo Android, aguarda autorização.

## Situação geral e evidência

A análise inicial foi de leitura, sem builds/testes. Identificou autenticação,
SQLite, PostgreSQL configurado, REST, sincronização e fluxos de estudo existentes;
isso não comprova seu funcionamento completo em execução. Foram identificados
problemas de persistência, SQL e sincronização que originaram T01–T24.

**Na conversa inicial, nenhuma das 24 tarefas havia sido concluída.**
T01 a T15 e a implementação adicional E01 foram concluídas com as evidências
registradas abaixo. O PostgreSQL local foi usado na validação do resumo mensal
e na sincronização de estudos e revisões entre dois clientes. A publicação do
backend e a validação do banco remoto e da IA real seguem pendentes.
O app oferece uma demonstração isolada de flashcards.

Na T05, passaram os 11 testes de integração com H2 e os 7 casos de resumo
mensal com PostgreSQL 17.7 real. As suítes usam e-mail simulado.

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
| T03 | Concluída | O Pomodoro agendado foi recuperado após falhas de gravação e remoção. A nova tentativa confirmou um único estudo e a remoção do agendamento. |
| T04 | Concluída | Dados de demonstração isolados. ID da revisão validado após reabertura, vínculo e sincronização entre dois clientes autenticados. |
| T05 | Concluída | Consulta corrigida e validada com 7 casos em PostgreSQL 17.7 isolado, incluindo viradas de mês e ano. |
| T06 | Concluída | REST e sync usam a mesma chave. Migração, limites Unicode e exclusão por conta validados no PostgreSQL 17.7. |
| T07 | Concluída | Agendamento atrasado sincroniza junto com estudo e revisão. A criação direta rejeita datas inválidas. |
| T08 | Concluída | Limites validados e fila retomada após correção e descarte na interface, com PostgreSQL. |
| T09 | Concluída | Escritas por conta ordenadas no PostgreSQL. Sete testes coordenados validaram versões, cursores, reenvios, exclusões e paginação. |
| T10 | Concluída | Aviso imediato e as duas resoluções validadas no emulador com PostgreSQL. |
| T11 | Concluída | Renovação atrasada, revogação após falha de rede e novo login com estudos preservados validados no emulador e no PostgreSQL. |
| T12 | Concluída | Limites por conta e IP, respostas equivalentes e recuperação após o prazo validados com PostgreSQL. |
| T13 | Concluída | PostgreSQL 17.7 novo e legado chegaram à V3. Vínculos por conta, rollback e restauração em banco separado validados. |
| T14 | Concluída | Fluxos de estudo, sincronização e sessão de conta em I/O. Persistência, navegação offline, nova tentativa e isolamento por proprietário validados no emulador API 37. |
| T15 | Concluída | Exclusão integral e rollback validados com duas contas em PostgreSQL 17.7. JWT, fila antiga e operações em voo não restauraram a conta excluída. |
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

## T05 — resumo mensal no PostgreSQL

**Data:** 2026-11-29 (America/Sao_Paulo). **Estado:** concluída.

O usuário autorizou implementar a T05, reproduzir o defeito antes da correção,
conferir os totais nas viradas de mês e ano e entregar um roteiro com banco
isolado. O diretório de trabalho estava limpo no início.

### Reprodução e correção

- Com o SQL original, `StudySummaryPostgresIT` executou 7 casos e os 7
  falharam com `function year(date) does not exist` no PostgreSQL 17.7.
  A reprodução incluiu `GET /api/studies/summary` com um JWT de teste.
- `StudyDataRepository.java` passou a consultar por `user_id` e pelo intervalo
  entre o primeiro dia do mês, inclusive, e o primeiro dia do mês seguinte,
  exclusivo. Os parâmetros são `LocalDate`. O filtro pode usar o índice
  existente `(user_id, study_date)`. A API continua retornando horas inteiras.
- `StudySummaryPostgresIT.java` cobre dezembro → janeiro, janeiro → fevereiro,
  fevereiro bissexto → março, janeiro de anos diferentes, total zero para uma
  conta sem registros no mês e exclusão dos estudos de outra conta.
- `backend/scripts/test-postgres-summary.sh` cria uma instância temporária em
  loopback com porta própria e senha gerada por execução. O script removeu o
  diretório da instância após a falha reproduzida e após a execução aprovada.
  O procedimento está em `backend/README.md`.

### Comandos, resultados e limites

Em `backend/`, com JDK 25.0.2, Maven 3.9.12 e binários PostgreSQL 17.7 no `PATH`:

```bash
./scripts/test-postgres-summary.sh
mvn verify
```

- Após a correção, o script retornou `BUILD SUCCESS` com **7 casos aprovados**
  no PostgreSQL real. `mvn verify` retornou `BUILD SUCCESS` com **11 testes
  aprovados** em H2. Ambas as suítes terminaram sem testes ignorados.
- Na preparação, dois literais JSON inválidos em `StudyApiIntegrationTest.java`
  bloqueavam a compilação. Os mesmos valores passaram a ser serializados pelo
  `ObjectMapper` já usado no teste. A suíte PostgreSQL inicializa explicitamente
  o schema e usa o remetente de e-mail simulado, seguindo o padrão da suíte H2.
- `bash -n backend/scripts/test-postgres-summary.sh` e `git diff --check`
  passaram. Evidências locais regeneráveis em `backend/target/t05/`
  (`before.log`, `after.log`, `verify.log`) e `backend/target/surefire-reports/`.
- Os critérios da T05 foram validados localmente. Publicação e operação em nuvem
  seguem reservadas às respectivas tarefas.

**Próxima tarefa recomendada:** T03, mediante aprovação.

## T03 — finalizar Pomodoro somente após salvar

**Data:** 2026-11-29 (America/Sao_Paulo). **Estado:** concluída.

O usuário autorizou corrigir o fluxo de finalização, reproduzir falhas na
gravação e na remoção do agendamento, e executar os testes de atomicidade
e de registro offline. As alterações preexistentes da T05 foram preservadas.

### Reprodução e correção

- No APK original, um gatilho SQLite que abortava a inserção em
  `study_entries` encerrou o processo com `SQLiteConstraintException` ao
  tocar em **Finalizar estudo**. A tela chamava o reset antes da gravação.
  Nessa reprodução, o arquivo de preferências ainda continha a sessão após
  o encerramento, pois a limpeza usava gravação assíncrona.
- `PomodoroScreen.kt`, `PomodoroSessionState.kt` e
  `PomodoroSessionStore.kt` mantêm a sessão recuperável em caso de falha.
  O ID do estudo é gravado nas preferências antes da transação e reaproveitado
  na tentativa seguinte. Sessões antigas recebem um ID ao finalizar. A tela
  informa o erro e só limpa a sessão quando a gravação retorna com sucesso.
- `AppNavigation.kt` usa minutos, sessões e origem do estado do Pomodoro.
  `StudyRepository.kt`, `LocalStudyRepository.kt`, `LocalStudyDataStore.kt` e
  `StudyDatabase.kt` gravam estudo, revisão, remoção do agendamento da conta e
  eventos de sincronização na mesma transação. Após o commit, a existência do
  estudo com o mesmo ID evita repetir a gravação e os eventos. A mensagem
  fica em `strings.xml`, e a regra foi registrada em `APP_RULES.md`.

### Comandos e resultados

Em `study-app-ui-android/`, com JDK 25.0.2 e um emulador descartável Android
API 37 x86_64 em modo avião, com Wi-Fi e dados móveis desativados:

```bash
JAVA_HOME=/home/luan/.jdks/openjdk-25.0.2 ./gradlew --offline --no-configuration-cache :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug
adb -s emulator-5570 shell am instrument -w -r -e class com.example.myapplication.PomodoroFinalizationTest com.example.myapplication.test/androidx.test.runner.AndroidJUnitRunner
adb -s emulator-5570 shell am instrument -w -r -e class com.example.myapplication.LocalStudyRepositoryAtomicityTest com.example.myapplication.test/androidx.test.runner.AndroidJUnitRunner
adb -s emulator-5570 shell am instrument -w -r -e class com.example.myapplication.ManualStudyOfflineE2eTest com.example.myapplication.test/androidx.test.runner.AndroidJUnitRunner
```

- Gradle retornou `BUILD SUCCESSFUL`, com **8 testes unitários aprovados**,
  os dois APKs gerados e lint com 0 erros, 98 avisos e 2 sugestões.
- `PomodoroFinalizationTest.kt` passou **1 teste instrumentado**. O cenário
  iniciou pelo agendamento na tela Início e usou o serviço real para avançar
  o cronômetro. Gatilhos abortaram a inserção do estudo e, em outra tentativa,
  a remoção do agendamento. Em ambas as falhas, a reabertura da atividade
  restaurou os 50 minutos, as duas sessões e o ID de origem. O agendamento e
  seu evento original foram preservados, sem estudo, revisão ou novos eventos.
- A nova tentativa confirmou um único estudo de 50 minutos e duas sessões,
  uma revisão e uma remoção, com os respectivos eventos. Restaurar a sessão
  anterior para simular interrupção entre o commit e a limpeza e finalizar
  novamente manteve os mesmos registros e eventos.
- Passaram os **13 testes instrumentados de atomicidade** e **1 teste de
  registro manual offline**, sem falhas ou testes ignorados. O teste de
  registro offline usou uma instalação limpa.
- Evidências locais em `app/build/reports/t03/` (`before-instrumentation.txt`,
  `before-crash.txt`, `final-build.txt`, `instrumentation.txt`,
  `atomicity.txt` e `manual-study-offline.txt`). O emulador foi encerrado.
  `git diff --check` passou.

**Pendências da T03:** nenhuma. **Próxima tarefa recomendada:** T04,
mediante aprovação.

## T04 — separar demonstração e garantir IDs estáveis

**Data:** 2026-11-29 (America/Sao_Paulo). **Estado:** concluída.

O usuário autorizou isolar a demonstração, verificar as regras e os dados de
contas autenticadas e testar a identidade da revisão depois de reabrir e entre
dois clientes. As alterações locais preexistentes de T03 e T05 foram preservadas.

### Alterações

- O teste de repositório autenticado reproduziu no APK anterior a presença de
  estudos de exemplo em uma conta com SQLite vazio. `LocalStudyRepository.kt`
  passou a consultar só os dados da partição ativa para histórico, agendamentos,
  revisões, resumo e regras de gravação/exclusão. Os exemplos de registros
  ficaram em `DemoStudyData.kt`, no código de testes. `LocalStudyDataStore.kt`
  deixou de escrever a preferência usada para ocultar exemplos excluídos.
- `AppNavigation.kt`, `StudyApp.kt`, `FlashcardsScreen.kt`,
  `MockFlashcardGenerator.kt` e `strings.xml` mantêm uma prévia de flashcards
  com conteúdo de exemplo. Ela não usa resumos do usuário e não grava a
  avaliação na revisão. A regra está em `APP_RULES.md`.
- `ReviewIdentity.kt` concentra o cálculo pelo ID da conta e pelo assunto sem
  espaços nas extremidades e em minúsculas. `LocalStudyRepository.kt` reutiliza
  a revisão gravada para aquele assunto. Ao vincular o dispositivo,
  `StudyDatabase.kt` reaproveita o ID já conhecido na partição da conta, ou
  calcula o ID da conta para a revisão que veio do trial. Registros existentes
  foram preservados. A fila usa o mesmo ID da revisão gravada.

### Comandos e resultados

O Gradle rodou em `study-app-ui-android/` com JDK 25.0.2. O cenário de
sincronização usou Android API 37 x86_64, o Spring Boot local e PostgreSQL
17.7 descartável. As contas sintéticas `t04-first@example.test` e
`t04-other@example.test` foram cadastradas e verificadas com SMTP local
de captura. A API ouviu na porta 8080 do host. Antes do teste, instale os
dois APKs no emulador descartável e use contas sem estudos nem revisões no
servidor de teste.

```bash
JAVA_HOME=/home/luan/.jdks/openjdk-25.0.2 ./gradlew --offline --no-configuration-cache :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug
adb -s emulator-5570 reverse tcp:18080 tcp:8080
adb -s emulator-5570 shell am instrument -w -r -e t04ApiUrl http://127.0.0.1:18080 -e t04Password "$T04_TEST_PASSWORD" -e class com.example.myapplication.StudyReviewIdentityTest com.example.myapplication.test/androidx.test.runner.AndroidJUnitRunner
```

- `StudyReviewIdentityTest.kt`: **4 testes aprovados**. Uma conta vazia ficou
  sem exemplos no resumo, nas listas e na fila. O primeiro estudo em Kotlin,
  assunto que existia na demonstração, iniciou no primeiro intervalo. O mesmo
  ID foi reaproveitado com outra grafia e após reabrir. O vínculo manteve o ID
  que a conta já conhecia e gerou o mesmo ID que um segundo cliente ao criar
  uma revisão para uma conta que ainda não a tinha.
- Dois clientes com bancos SQLite e sessões separados no mesmo emulador
  autenticaram na mesma conta e usaram o `StudyApiClient` para enviar e receber
  dados de `/api/sync`. O segundo recebeu a revisão, avançou seu intervalo e
  sincronizou. O primeiro recebeu o novo vencimento com o mesmo ID. Após
  reabrir, ambos liam uma única revisão. Outra conta não recebeu esses dados;
  ao registrar Kotlin, recebeu um ID próprio. Uma chamada autenticada a
  `GET /api/reviews` retornou uma revisão por conta, com dois IDs distintos.
- Na interface, uma conta autenticada concluiu os três cartões da demonstração.
  O estudo, o vencimento, o intervalo, o ID da revisão e a fila local foram
  conferidos ao encerrar a atividade.
- Build e lint passaram com **8 testes unitários**, 0 erros de lint, 97 avisos
  e 2 sugestões. Em modo avião, passaram **19 testes instrumentados** de
  persistência SQLite, atomicidade e finalização do Pomodoro, mais **1 teste
  de registro manual offline** em instalação limpa.
- Na primeira execução das regressões, o teste de Pomodoro acionou um controle
  homônimo durante a transição. `PomodoroFinalizationTest.kt` passou a aguardar
  a tela de conclusão antes do último clique. A primeira tentativa do teste
  em rede também atingiu um timeout no endereço do gateway do emulador. O
  redirecionamento com `adb reverse` permitiu o acesso ao mesmo backend local.
- Evidências em `app/build/reports/t04/` (`before-mocks.txt`, `final-build.txt`,
  `identity-final.txt`, `postgres-check.txt`, `regressions-final.txt` e
  `manual-offline.txt`). Os serviços locais de teste e o emulador foram
  encerrados. `git diff --check` passou.

**Próxima tarefa recomendada:** T06, mediante aprovação.

## 2026-11-29 — revalidação da T05

O usuário solicitou reproduzir o defeito e validar novamente o resumo mensal
com PostgreSQL isolado. A consulta por intervalo, os testes e o roteiro já
estavam presentes nas alterações locais. Foram preservados.

- Em uma cópia temporária de `HEAD`, os testes atuais rodaram contra a
  consulta original. Os **7 casos** reproduziram o erro
  `function year(date) does not exist` no PostgreSQL 17.7.
- No checkout de trabalho, `./scripts/test-postgres-summary.sh` retornou
  `BUILD SUCCESS`, com **7 casos aprovados**, incluindo viradas de mês e
  ano, fevereiro bissexto, conta sem registros no período e endpoint
  autenticado. O filtro passou a usar o início do mês inclusivo e o início
  do mês seguinte exclusivo. As duas execuções usaram instâncias separadas
  em loopback, encerradas e removidas pelo script.
- Com JDK 25.0.2 e Maven 3.9.12, `mvn -o verify` passou os **11 testes em H2**.
  `bash -n scripts/test-postgres-summary.sh` e `git diff --check` passaram.
  Logs em `backend/target/t05-revalidation/` (`before.log`, `after.log`
  e `verify.log`). O roteiro está no [README do backend](../backend/README.md).

**Estado:** T05 continua concluída. **Próxima tarefa recomendada:** T06,
mediante aprovação.

## T06 — chaves de assunto no REST e na sincronização

Em 2026-11-29, o usuário autorizou unificar as chaves do backend, validar
leitura, contagem e exclusão, e testar a migração em PostgreSQL isolado.

- Antes da correção, o histórico REST retornou apenas um dos dois estudos
  do mesmo assunto. A sincronização gravava o prefixo da conta na chave e
  o REST consultava os estudos pela chave sem prefixo. Também foi reproduzido
  o erro PostgreSQL de valor longo demais para `VARCHAR(120)`.
- `SubjectKey.java`, `StudyDataRepository.java`, `SyncDataRepository.java`,
  `StudyService.java` e `SyncService.java` usam a mesma regra para o assunto.
  A identificação da conta continua vindo da autenticação. A grafia exibida,
  os acentos e os espaços internos são preservados.
- `LegacyDataCleanup.java`, `LegacyDataRepository.java` e `schema.sql`
  aplicam a migração uma vez, na inicialização. Ela deriva a chave do nome
  armazenado e mantém IDs, datas, intervalos e versões. O teste incluiu
  nomes com dois-pontos e prefixo literal, chaves antigas de 120 e 200
  caracteres, e comprimento expandido de 240 após a conversão Unicode.
- Se duas revisões da mesma conta convergirem para a mesma chave, o
  PostgreSQL reverte a transação. A reconciliação desses IDs exige uma
  decisão sobre os dados daquela conta. A execução em base de teste
  confirmou a preservação das duas revisões e das chaves anteriores.
- `SubjectKeyPostgresIT.java` exercitou os endpoints autenticados, o
  histórico por assunto, contagem, exclusão do último estudo, propagação de
  exclusões, isolamento entre contas, migração e repetição da inicialização.
  Uma revisão com assunto de 121 caracteres foi rejeitada pelo sync.
- Em `backend/`, com JDK 25.0.2, Maven 3.9.12 e PostgreSQL 17.7,
  `./scripts/test-postgres-summary.sh 'SubjectKeyPostgresIT,StudySummaryPostgresIT'`
  passou **13 testes** (6 da T06 e 7 da T05). O script encerrou e removeu o
  banco temporário. `mvn -o verify` passou os **11 testes com H2**.
  `bash -n scripts/test-postgres-summary.sh` e `git diff --check` passaram.
  Relatórios locais em `backend/target/t06/`, arquivos `before.log`,
  `final-postgres.log` e `final-verify.log`. O procedimento está no
  [README do backend](../backend/README.md).

**Estado:** T06 concluída. **Próxima tarefa recomendada:** T07, mediante aprovação.

## T07 — sincronização tardia de agendamentos

Em 2026-11-29, o usuário autorizou corrigir a rejeição de agendamentos
válidos recebidos depois da data e validar o lote e a criação corrente.

- Em PostgreSQL 17.7, o lote original com estudo, agendamento de ontem e
  revisão retornou HTTP 400. O teste registrou uma falha esperada em três casos.
- `SyncService.java` aceita a data original ao sincronizar agendamentos
  atrasados. A validação dos demais campos e a exigência de uma data foram
  verificadas. `backend/README.md` documenta a diferença entre o envio da
  fila offline e a criação direta.
- `ScheduledStudySyncPostgresIT.java` confirmou que os três eventos foram
  aceitos e os registros persistiram. Uma consulta posterior confirmou a data,
  os minutos, o número de sessões e o ID do agendamento. O reenvio do lote
  conservou os três eventos, sem duplicar o agendamento. A criação direta
  rejeitou data passada, ausente e impossível, e aceitou uma data futura.
  O sync rejeitou agendamento sem data ou com intervalo inválido.
- Em `backend/`, com JDK 25.0.2 e Maven 3.9.12,
  `./scripts/test-postgres-summary.sh 'ScheduledStudySyncPostgresIT,SubjectKeyPostgresIT,StudySummaryPostgresIT'`
  passou **16 testes** no PostgreSQL isolado. O script encerrou a instância.
  `mvn -o verify` passou **11 testes** em H2. `git diff --check` passou.
  Evidências em `backend/target/t07/` nos arquivos `before.log`,
  `postgres.log` e `verify.log`.

T07 concluída. A próxima tarefa recomendada é T08, mediante aprovação.

## T08 — limites Android/API e recuperação da fila

Em 2026-11-29, o usuário autorizou alinhar os limites e permitir correção ou
descarte explícito de uma operação que bloqueia a sincronização.

- Android e API validam assunto de 1 a 120 caracteres, descrição opcional
  de até 2.000 e duração total de 1 a 1.440 minutos. REST e sync usam as
  mesmas anotações de validação nos DTOs de estudo e agendamento.
  `StudyModels.kt`, `LocalStudyRepository.kt` e as telas de registro,
  agendamento e início de estudo aplicam os limites no Android.
- `PomodoroScreen.kt` verifica o total ao iniciar e ao adicionar ciclos,
  contando o progresso anterior. A finalização permite informar valores
  válidos para sessões legadas com assunto ou duração fora do limite.
- `SyncService.java` e `ApiExceptionHandler.java` devolvem `changeId`
  e o motivo quando uma alteração específica falha, com rollback do lote.
  `StudyDatabase.kt` migra o SQLite para a versão 4, persiste a rejeição
  por conta e resolve o item em transação. A correção mantém a entidade e
  a posição, com um novo identificador de operação. O descarte conserva
  o registro local e ajusta a versão-base das operações posteriores da
  mesma entidade, preservando as demais operações.
- `StudySyncWorker.kt`, `StudyApp.kt` e `RejectedSyncChangeDialog.kt`
  pausam a reexecução do lote rejeitado, mostram a entidade e o motivo,
  pedem confirmação para o descarte e solicitam nova sincronização após
  a decisão. Os textos ficam em `strings.xml`. As regras atualizadas
  estão em `APP_RULES.md` e no README do backend.
- `InvalidSyncChangePostgresIT.java` verificou os valores exatos e
  imediatamente superiores aos limites, a duração zero e a retomada
  depois de corrigir ou remover operações. O lote inicial não gravou
  dados e o lote resolvido gravou três estudos. Em `backend/`, com JDK
  25.0.2, Maven 3.9.12 e PostgreSQL 17.7, foram executados:

  ```bash
  ./scripts/test-postgres-summary.sh 'InvalidSyncChangePostgresIT,ScheduledStudySyncPostgresIT,SubjectKeyPostgresIT,StudySummaryPostgresIT'
  mvn -o verify
  ```

- `StudyLimitsTest.kt` e a suíte Android foram executados com
  `./gradlew --offline --no-configuration-cache :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest`.
  Passaram 11 testes unitários. No emulador Android API 37, passaram 14
  testes de atomicidade e Pomodoro, 1 de registro manual offline e 2 de
  recuperação da fila. A massa de atomicidade usa um agendamento futuro.
- A instrumentação de `RejectedSyncChangeTest` foi executada com
  `adb shell am instrument -w -r` e PostgreSQL local descartável, com
  `adb reverse tcp:18088 tcp:18088`, `t08ApiUrl=http://127.0.0.1:18088`,
  `t08AccountId` e um `t08Token` assinado para a conta de teste. A tela
  corrigiu 1.441 para 1.440 minutos e confirmou o descarte do envio de um
  assunto de 121 caracteres. O worker esvaziou a fila e o servidor
  recebeu os três estudos válidos. O quarto estudo permaneceu no SQLite.
  Também foi conferido o ajuste de versão-base após reabrir o SQLite e o
  isolamento entre contas.
- Evidências em `backend/target/t08/` e
  `study-app-ui-android/app/build/reports/t08/`. A instância do backend
  usada pelo emulador e o PostgreSQL correspondente foram encerrados.

- Passaram 18 testes no PostgreSQL e 11 no H2. A execução separada de
  `./gradlew --offline --no-daemon --no-configuration-cache :app:lintDebug`
  passou com 0 erros, 100 avisos e 2 sugestões após uma falha interna do
  analisador de Kotlin na primeira execução. `git diff --check` passou.

T08 concluída. A próxima tarefa recomendada é T09, mediante aprovação.

## T09 — versões e cursor sob concorrência

O usuário autorizou a correção da concorrência entre transações REST e sync.
Na reprodução em PostgreSQL isolado, duas edições com a mesma versão-base
receberam HTTP 200. Em outro cenário, um download entre dois commits recebeu
o evento de sequência maior e perdeu o anterior ao retomar do cursor.
Uma revisão concorrente também avançou para o intervalo 1 quando deveria
ter avançado para o 3.

- `StudyService`, `SyncService` e `SyncDataRepository` bloqueiam a linha da
  conta autenticada antes da primeira leitura usada para gravar. O bloqueio
  abrange a validação da versão, os dados da entidade e a publicação de todos
  os eventos até o commit. Downloads e escritas de outras contas puderam
  prosseguir durante uma transação aberta.
- O sync consulta o evento original por conta e `changeId`, com índice em
  `schema.sql`. Um reenvio confirma a versão da operação mesmo depois de
  alterações ou exclusões posteriores. Uma reutilização do ID com conteúdo
  diferente identifica o item inválido. A API aceita exclusões com o campo
  de conteúdo omitido ou nulo.
- Uma única consulta lê até 501 eventos para devolver até 500 e calcular
  `hasMore`. O cursor aponta para o último evento entregue. Foram conferidas
  páginas de 500 e 1 eventos e uma página vazia que conservou o cursor.
- `SyncConcurrencyPostgresIT` mantém aberta a transação de uma requisição
  autenticada, aguarda o commit da segunda requisição ou a espera por bloqueio
  observada pelo PostgreSQL e lê por uma terceira conexão. Os sete casos
  cobrem criação, edição, rollback do lote em conflito, reenvio, exclusão
  do último estudo e de sua revisão, cálculo de intervalo REST, paginação
  e independência de contas. As suítes T06–T08 usam `PostgresTestAccount`
  para criar a conta correspondente ao token das requisições de escrita.

Em `backend/`, passaram **25 testes no PostgreSQL isolado**, incluindo os
sete da T09, e **11 testes no H2**. A instância temporária foi encerrada.
Foram executados os comandos abaixo.

```bash
./scripts/test-postgres-summary.sh 'SyncConcurrencyPostgresIT,InvalidSyncChangePostgresIT,ScheduledStudySyncPostgresIT,SubjectKeyPostgresIT,StudySummaryPostgresIT'
mvn -o verify
```

O procedimento da T09 está no [README do backend](../backend/README.md).
Evidências locais em `backend/target/t09/`, nos arquivos `before.log`,
`postgres-final.log` e `verify.log`. A verificação `git diff --check` passou.

T09 concluída. A próxima tarefa recomendada é a T10, mediante aprovação.

## T10 — conflitos na interface e retomada da sincronização

Em 2026-11-30, o usuário autorizou exibir conflitos na tela aberta e validar
separadamente as duas opções de resolução.

- `StudyApp.kt` relê os conflitos da conta ao receber o aviso do worker. O
  banner e o diálogo usam o conflito persistido. `SyncConflictDialog.kt`
  mantém a escolha explícita e avisa se ela não puder ser salva.
- `StudySyncWorker.kt` pausa os envios enquanto houver conflito. O trabalho
  que detecta HTTP 409 conclui depois de persistir a pausa, permitindo que
  o WorkManager execute a retomada agendada pela escolha.
- `StudyDatabase.kt` registra a última operação local e grava a escolha
  em transação. Manter o servidor aplica seus dados ou sua exclusão e
  remove da fila as operações substituídas desse registro. Manter o
  dispositivo preserva o resultado local e reenvia sua última alteração
  com ID novo e a versão do servidor como base. Os demais itens permanecem
  na fila. Confirmações, downloads e cursor são gravados atomicamente por
  página, com proteção contra versões anteriores do mesmo registro.
- `SyncConflictResolutionTest.kt` abriu a atividade antes do HTTP 409 e
  usou duas contas de teste com o Spring Boot e PostgreSQL 17.7 isolados.
  **Manter servidor** preservou a exclusão na versão 2 e **Manter neste
  dispositivo** enviou a exclusão local com base 2, confirmada na versão 3.
  Ambos drenaram a fila e enviaram o item vizinho com seu ID original.
  O terceiro teste reabriu o SQLite e confirmou que uma página mais antiga
  não desfez uma exclusão já resolvida.

Em `study-app-ui-android/`, foram executados os comandos abaixo com JDK 25.0.2.

```bash
./gradlew --offline --no-configuration-cache :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest
```

Passaram 11 testes unitários. No emulador Android API 37, os 3 testes da T10
e as 16 regressões selecionadas de atomicidade, Pomodoro, descarte na fila e
registro manual offline passaram via `adb shell am instrument -w -r`. Os cenários da T10
usaram `adb reverse tcp:18089 tcp:18089`, `t10ApiUrl=http://127.0.0.1:18089`
e os argumentos `t10ServerAccount`, `t10ServerToken`, `t10DeviceAccount` e
`t10DeviceToken` de duas contas descartáveis no backend. O WorkManager de teste
liberou a restrição de rede para cada trabalho verificando o agendamento feito
pela própria interface. O backend, o PostgreSQL e o emulador descartáveis
foram encerrados.

A primeira execução do lint encontrou uma falha interna do analisador Kotlin
nos testes instrumentados. A nova execução de
`./gradlew --offline --no-daemon --no-configuration-cache --max-workers=2 :app:lintDebug`
passou com 0 erros, 92 avisos e 2 sugestões. `git diff --check` passou.
Evidências locais em `study-app-ui-android/app/build/reports/t10/`.

T10 concluída. A próxima tarefa recomendada é a T11, mediante aprovação.

## T11 — renovação em andamento, logout e recuperação

Em 2026-11-30, o usuário autorizou continuar a T11. A retomada encontrou a
coordenação de sessão, a revogação no backend e cinco testes instrumentados
já implementados no diretório. Nesta etapa, as respostas de erro do worker
passaram a respeitar a mesma verificação de sessão usada para aplicar uma
página de sincronização. A validação passou a exercitar também o trabalho
agendado pelo app, a perda da chave e os dois casos de HTTP 401.

- No Android, `AccountSessionStore.kt` só grava a rotação se a sessão que
  iniciou o pedido ainda estiver ativa. Sair ou entrar novamente substitui as
  credenciais e persiste a revogação numa única gravação de preferências.
  `SessionRevocationWorker.kt` usa a cópia cifrada do refresh token e retoma
  o envio quando há rede. Uma resposta de renovação superada também entra
  na fila de revogação.
- `StudySyncWorker.kt` verifica a sessão ao aplicar resultados e erros ao
  SQLite e ao estado da sincronização. Um HTTP 401 definitivo da sessão atual
  exige login e libera a cadeia do WorkManager para a próxima autenticação.
  `StudyApp.kt` observa as credenciais, `AccountScreen.kt` apresenta o pedido
  de login e `TrialExpiryWorker.kt` confirma a sessão antes de vincular dados.
- No backend, `AuthenticationService.java`, `AuthenticationRepository.java` e
  `schema.sql` associam as rotações ao login de origem. Renovação e logout
  coordenam as transações pela linha da conta. Um token anterior permite
  revogar o sucessor inclusive se a resposta se perder. Outro login da mesma
  conta continua válido. O JWT de acesso já emitido mantém a validade de até
  15 minutos. A revogação remota depende de conectividade e de uma credencial
  de revogação legível. A cópia atual usa uma chave separada da chave da sessão.

### Validação

- Em `AccountSessionLifecycleTest.kt`, uma barreira retém o resultado depois
  da resposta real do backend e antes de o worker aplicá-la. Logout, troca de
  A para B e novo login em A aconteceram enquanto a resposta estava retida.
  Após liberá-la, a sessão esperada, os IDs da fila e o cursor estavam
  preservados. A conta B continuou isolada.
- A falha de rede simulada manteve a revogação cifrada pendente após reabrir
  o armazenamento. Liberar a restrição de rede do trabalho enfileirado pelo
  app esvaziou a fila. O backend recusou a renovação do token sucessor com
  HTTP 401. Uma renovação válida enviou apenas a fila da conta ativa.
- O emulador também recebeu um 401 da sessão atual e um 401 atrasado após
  novo login na mesma conta. Só a sessão atual exigiu novo login. Em dois
  outros testes, a alteração do conteúdo cifrado e a remoção da chave do
  Android Keystore levaram à tela de login mesmo após recriar a atividade.
  A autenticação pela interface recuperou o estudo e a fila com os mesmos IDs.
- No emulador API 37, os **8 testes da T11 passaram** com Spring Boot e
  PostgreSQL 17.7 locais. A execução usou duas contas verificadas descartáveis
  (`t11-a@example.test` e `t11-b@example.test`) com a senha de teste fornecida
  ao runner em `t11Password`. Com a API local em 8080, usou-se
  `adb reverse tcp:18081 tcp:8080`, o build abaixo e
  `adb shell am instrument -w -r` selecionando a classe
  `com.example.myapplication.AccountSessionLifecycleTest`.
  Sem o argumento de senha, a suíte instrumentada pula esses cenários.
- Em `study-app-ui-android/`, com JDK 25.0.2, o build dos dois APKs e os 11
  testes unitários passaram.

  ```bash
  ./gradlew --offline --no-configuration-cache --max-workers=2 \
    -PstudyAppApiBaseUrl=http://127.0.0.1:18081 \
    :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest
  ```

- Os relatórios da execução anterior no backend foram conferidos. Em
  `backend/`, `mvn verify` passou os 11 testes com H2 e
  `./scripts/test-postgres-summary.sh 'RefreshLogoutPostgresIT,SyncConcurrencyPostgresIT'`
  passou 8 testes com PostgreSQL. `RefreshLogoutPostgresIT.java` aguardou o
  bloqueio real da transação de logout, confirmou a rotação de um token legado
  e verificou a revogação do sucessor e a independência do segundo login.
- Passaram também as 5 regressões instrumentadas de fila rejeitada e conflitos
  (`RejectedSyncChangeTest` e `SyncConflictResolutionTest`), com três contas
  descartáveis adicionais no mesmo backend. A execução final de
  `:app:lintDebug`, offline e sem daemon, terminou com 0 erros, 92 avisos e
  2 sugestões. A primeira execução emitiu mensagens internas do gerador de
  sugestões de correção. `git diff --check` passou.

Os relatórios locais desta retomada estão em
`study-app-ui-android/app/build/reports/t11/` e as evidências do backend
em `backend/target/t11/`. T11 concluída. A próxima tarefa recomendada é a
T12, mediante aprovação.

## T12 — limites de autenticação por conta e origem

Em 2026-11-30, o usuário autorizou limitar os fluxos de autenticação por
conta e origem, preservar a proteção dos códigos e validar a recuperação
após o prazo e a equivalência das respostas.

- `AuthenticationRateLimiter.java`, `AuthenticationController.java` e
  `ApiExceptionHandler.java` aplicam limites por operação em janelas de
  15 minutos. Solicitações válidas contam por IP da conexão e por e-mail
  normalizado, inclusive para endereços inexistentes. Na renovação, a conta
  é identificada por um token válido. No logout, vale o limite por IP.
  HTTP 429 traz o tempo restante em `Retry-After`. Os contadores têm
  capacidade limitada, expiram sem prolongar a janela em tentativas
  bloqueadas e são reiniciados junto com cada instância.
- `AuthenticationService.java` realiza uma verificação BCrypt também
  quando não encontra a conta no login ou um código utilizável. Cadastro,
  reenvio e recuperação mantêm as respostas condicionais. Quando o
  `SmtpAccountEmailSender.java` falha, a transação reverte a emissão e o log
  recebe um aviso sem dados de credenciais. A entrega ainda é síncrona e
  pode influenciar o tempo da resposta.
- `AuthenticationRepository.java` bloqueia a conta antes de emitir ou
  verificar um código. O prazo continua em 15 minutos, com cinco tentativas
  por código. O registro esgotado preserva o horário de emissão para manter
  os 60 segundos de intervalo antes de um reenvio.
- No Android, `AccountScreen.kt` e `strings.xml` apresentam a mensagem em
  português. `StudySyncWorker.kt` trata o 429 como temporário e retorna a
  tentativa ao WorkManager, preservando a sessão e os estudos pendentes.
  `AccountSessionLifecycleTest.kt` confirma a fila preservada e o envio na
  próxima tentativa.
- Os valores dos limites e a configuração de origem estão no
  [README do backend](../backend/README.md). O padrão em
  `application.properties` ignora cabeçalhos de encaminhamento do cliente.
  A origem atrás do proxy de produção precisa ser configurada na T23.

### Validação

- Em `backend/`, com JDK 25.0.2 e Maven 3.9.12, `mvn -o verify` passou
  18 testes com H2. O comando abaixo passou oito testes com PostgreSQL
  17.7 temporário, incluindo a regressão de renovação e logout da T11.

  ```bash
  ./scripts/test-postgres-summary.sh 'AuthenticationRateLimitTest,RefreshLogoutPostgresIT'
  ```

- `AuthenticationRateLimitTest.java` comparou status, corpo e
  `Retry-After` para endereços existentes e inexistentes. Exercitou
  limites por conta e IP, concorrência por conta, cabeçalhos forjados,
  expiração da janela, recuperação com o mesmo refresh token, tentativas
  e reenvio dos dois tipos de código, além de rollback com falha de SMTP.
  O relógio de teste avançou sem aguardar os 15 minutos. A primeira
  execução em PostgreSQL precisou de inicialização explícita do esquema
  na nova suíte. A execução com essa correção passou.
- Em `study-app-ui-android/`, com o mesmo JDK, passaram 11 testes
  unitários e os dois builds de APK.

  ```bash
  ./gradlew --offline --no-configuration-cache --max-workers=2 \
    -PstudyAppApiBaseUrl=http://127.0.0.1:18081 \
    :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest
  ```

- No emulador API 37, `adb shell am instrument -w -r` executou os nove
  testes de `AccountSessionLifecycleTest`, com o backend local e as contas
  de teste da T11. O novo caso injeta o 429 no retorno de renovação.
  O segundo envio usa a renovação real e sincroniza o estudo pendente.
- A execução de `:app:lintDebug` offline, sem daemon e com dois workers
  concluiu com zero erros, 92 avisos e duas sugestões.
  `git diff --check` passou.

As evidências locais estão em `backend/target/t12/` e
`study-app-ui-android/app/build/reports/t12/`. T12 concluída. A próxima
tarefa recomendada é a T13, mediante aprovação.

## T13 — migrações versionadas e integridade por proprietário

**Concluída em 2026-11-30.** O usuário autorizou implementar a T13 e validar
PostgreSQL novo, legado sintético, órfãos, integridade por proprietário e
restauração em um banco separado.

- O Flyway passou a executar o antigo `schema.sql` como V1. V2 incorpora a
  limpeza autorizada dos três tipos de registro sem proprietário e reutiliza
  a normalização da T06 quando pendente. V3 exige proprietário existente nas
  oito tabelas e protege os vínculos entre evento, versão e operação aplicada
  pela conta. A sincronização grava o evento antes da marca de aplicação na
  mesma transação. A referência à versão preserva o histórico de exclusões.
- A primeira adoção de um esquema preenchido é explícita, com baseline 0.
  O PostgreSQL aplica V1–V3 em grupo. Proprietário preenchido sem conta
  correspondente ou colisão de revisões interrompe a atualização e reverte
  as mudanças, inclusive a limpeza. A cópia sintética com referência
  inválida conservou todas as linhas e migrou após corrigir a referência.
- Arquivos principais em `backend/`: `pom.xml`, `application.properties`,
  `src/main/resources/db/migration/`, migração Java V2 em `src/main/java/db/migration/`,
  `LegacyDataRepository` e `SyncService`. O Flyway substitui o antigo
  `LegacyDataCleanup` de inicialização. Os testes usam o mesmo caminho de
  migração do backend. Foram atualizados os testes de inicialização e suas
  massas de contas, e adicionados `MigrationPostgresIT`, `PostgresMigrationDatabase`
  e os SQLs em `src/test/resources/migration/`. O procedimento de backup,
  adoção e restauração está no README do backend. A regra consta no ADR 0001.

### Validação local

Em `backend/`, com JDK 25.0.2, Maven 3.9.12, PostgreSQL 17.7 e clientes
`pg_dump` e `pg_restore` 18.6, passaram **18 testes com H2** e **37 com
PostgreSQL**, sem falhas ou testes ignorados.

```bash
mvn verify
./scripts/test-postgres-summary.sh 'MigrationPostgresIT,SubjectKeyPostgresIT,StudySummaryPostgresIT,InvalidSyncChangePostgresIT,ScheduledStudySyncPostgresIT,SyncConcurrencyPostgresIT,RefreshLogoutPostgresIT,AuthenticationRateLimitTest'
```

- Um banco vazio aplicou as três versões e uma segunda inicialização do
  migrador aplicou zero. Também foi adotado um esquema anterior à T13 com
  a T06 já concluída, chave Unicode expandida e sessão existente.
- Foi gerado um dump do esquema anterior à T06, com duas contas e um órfão
  em cada tabela de estudo. O dump foi restaurado em um banco vazio. Após a
  migração dessa cópia, a comparação das linhas preservou ambas as contas e
  seus dados nas oito tabelas. Apenas os três órfãos saíram. Backup e
  restauração da V3 em outro banco preservaram os dados, as restrições,
  o histórico Flyway e o cursor. Um novo evento avançou a sequência.
- O PostgreSQL rejeitou proprietário nulo ou inexistente, referência de
  sincronização cruzada, exclusão de conta com dependências e revisão
  duplicada por conta. O mesmo assunto em contas distintas foi aceito.
  As regressões cobriram normalização, idempotência, concorrência, resumo
  mensal, autenticação e agendamentos.
- O JAR de `mvn verify` iniciou em um cluster isolado com o legado sintético
  usando `--spring.flyway.baseline-on-migrate=true`. A consulta via `psql`
  confirmou baseline 0 e V1–V3 com sucesso e um estudo por conta.
- Nos primeiros ensaios, a criação de banco dentro da transação do teste e a
  conexão implícita de `pg_dump` impediram duas validações. A suíte final cria
  bancos fora dessa transação e passa a URL explícita aos dois clientes.
- Evidências atuais em `backend/target/surefire-reports/`. Uma execução
  inicial de `mvn clean verify` recriou `backend/target/`. Os diretórios de
  logs históricos citados em tarefas anteriores não estão mais disponíveis
  nesse local. Os registros anteriores deste documento foram preservados.
  `git diff --check` passou.

A validação utilizou apenas bancos locais sintéticos. A validação em
hospedagem pertence à T23. A próxima tarefa recomendada é a T14, mediante
aprovação.

## T14 — primeiro incremento do registro manual

O usuário autorizou implementar a T14 em incrementos revisáveis a partir do
registro manual e repetir a regressão offline. Neste incremento:

- O formulário chama uma operação suspensa em `StudyRepository`. A
  implementação em `LocalStudyRepository` valida e grava no contexto de I/O.
  A transação em `StudyDatabase` preserva estudo, revisão e fila juntos.
  Reutiliza a verificação de identidade que já protege a conclusão do Pomodoro.
  O identificador permanece com o formulário durante a gravação e a retomada.
- `RegisterStudiedStudyScreen` indica gravação em andamento, impede envios
  repetidos e conserva os campos quando a gravação falha. `AppNavigation`
  volta à tela anterior após a confirmação do SQLite, se o formulário ainda
  estiver aberto.
- `StudyApp` carrega o repositório e lê o estado da sincronização em I/O.
  A interface observa a contagem na fila da conta ou do trial e a execução
  do WorkManager. Falhas transitórias levam a uma nova tentativa automática.
  Erros terminais do servidor com possibilidade de nova tentativa exibem
  o botão para reenfileirar. Os avisos de conflito e rejeição continuam
  levando aos fluxos de resolução existentes.
- `StudySyncWorker` executa o acesso local e HTTP em I/O. O erro de uma
  tentativa transitória é registrado no estado da conta ativa. As mensagens
  foram adicionadas a `values/strings.xml`, e o comportamento foi registrado
  em `study-app-ui-android/APP_RULES.md`.

### Validação do incremento

Em `study-app-ui-android/`, com JDK 25.0.2 e Android API 37 x86_64 descartável,
em modo avião e com Wi-Fi e dados móveis desativados:

```bash
./gradlew --offline --no-configuration-cache --max-workers=2   :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug
```

O Gradle montou os dois APKs e executou **11 testes unitários**. O lint
registrou **0 erros, 92 avisos e 2 sugestões**. `git diff --check` passou.

A instrumentação usou `adb shell am instrument -w -r -e class`, com as classes
`ManualStudyOfflineE2eTest`, `LocalStudyRepositoryAtomicityTest`,
`StudyDatabasePersistenceTest` e `PomodoroFinalizationTest` no pacote
`com.example.myapplication`.

- O cenário manual usou instalação limpa. Um escritor reteve o SQLite
  enquanto o formulário passou a mostrar progresso. Um gatilho rejeitou a
  primeira gravação da revisão. O rollback deixou as três tabelas do fluxo
  vazias e o formulário manteve os dados após recriar a Activity. A nova
  tentativa voltou à lista de assuntos. Após reabrir o app, o histórico e
  o calendário mostraram o estudo e a revisão do dia seguinte. Os IDs e as
  duas operações pendentes foram preservados e a interface mostrou a contagem
  antes e depois da reabertura. Resultado **OK (1 test)**.
- As regressões de atomicidade, persistência e Pomodoro passaram juntas,
  **OK (20 tests)**. O primeiro ensaio do Pomodoro encontrou o estudo criado
  pelo cenário manual. Na repetição, a instalação descartável foi limpa
  entre as suítes. O teste de repetição do registro manual manteve os mesmos
  dois IDs de fila quando o mesmo estudo foi submetido novamente.

- A regressão de sessão em `AccountSessionLifecycleTest` usou Spring Boot
  e PostgreSQL 17.7 isolados e o APK debug apontado para a API local por
  `adb reverse`. Cinco cenários passaram no primeiro lote. Os demais
  atingiram o limite de login das contas de teste e passaram em um segundo
  lote após reiniciar a instância local, totalizando **9 cenários**. A suíte
  inclui renovação limitada com fila preservada e recuperação da sessão.
  A instrumentação cobriu a nova tentativa de gravação pela interface.
  O botão de nova tentativa para erro terminal de envio segue sem cenário
  instrumentado de interface.

Os resultados ficam em `app/build/reports/t14/`. O emulador, o backend e o
PostgreSQL descartáveis foram encerrados. A T14 permanece em andamento.
O próximo incremento recomendado é a migração das operações de agendamento
e calendário. A atualização dos demais caminhos de dados, incluindo as ações
dos diálogos de sincronização, continua no escopo da T14.

## T14 — incremento de agendamento e calendário

O usuário autorizou continuar a T14. Este incremento migra a criação e o
cancelamento de agendamentos, a exclusão de estudos e o reagendamento de
revisões para operações suspensas. A exclusão no histórico reaproveita o
mesmo diálogo do calendário.

- `StudyRepository`, `LocalStudyRepository`, `LocalStudyDataStore` e
  `StudyDatabase` aplicam as gravações em I/O e mantêm os eventos da fila na
  mesma transação. O reagendamento lê o índice atual da revisão dentro da
  transação. A exclusão verifica os estudos do assunto e remove a revisão
  somente após excluir o último estudo da mesma conta.
- `ScheduleStudyScreen`, `CalendarScreen`, `SubjectDetailScreen` e
  `AppNavigation` tratam progresso e falha local. O formulário volta à tela
  de origem após salvar. No calendário os diálogos preservam a ação e permitem
  nova tentativa, e a tela conserva o dia selecionado. O reagendamento exige
  uma data de hoje em diante.
- `LocalSaveAction` reúne o estado restaurável e o feedback usados pelos
  formulários e confirmações, inclusive o registro manual. A nova tentativa
  reaproveita a identidade do agendamento. Se a gravação já ocorreu, os
  registros existentes, a fila ou a versão conhecida impedem novo envio com
  o mesmo ID. A proteção também vale para o registro manual restaurado.
  `strings.xml` e `APP_RULES.md` registram o comportamento visível.

### Validação do incremento

Executado em `study-app-ui-android/` com JDK 25.0.2.

```bash
./gradlew --offline --no-configuration-cache --max-workers=2 \
  :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug
```

- Passaram 11 testes unitários e os builds dos dois APKs. O lint registrou
  zero erros, 92 avisos e duas sugestões. `git diff --check` passou.
- Emulador descartável Android API 37 em modo avião, com Wi-Fi e dados móveis
  desativados. A instrumentação usou `adb shell am instrument -w -r -e class`
  e AndroidJUnitRunner. Os cenários de interface usaram instalações limpas.
- `ManualStudyOfflineE2eTest` passou novamente. Passaram também os 22 testes
  de `LocalStudyRepositoryAtomicityTest`,
  `StudyDatabasePersistenceTest` e `PomodoroFinalizationTest`. A repetição de
  um agendamento cancelado preservou a exclusão e os mesmos eventos.
  Uma revisão alterada no banco manteve o intervalo atual após reagendar,
  e a exclusão preservou a revisão quando havia outro estudo do assunto.
- O caso de isolamento local de `StudyReviewIdentityTest` passou. Ele usa
  uma sessão de teste e SQLite local.
- `CalendarStudyOfflineE2eTest` passou. Com o SQLite ocupado, o formulário
  mostrou progresso. Falhas injetadas na fila reverteram a criação e o
  cancelamento. A nova tentativa funcionou, e o formulário preservou os
  campos após recriar a Activity. O cenário navegou ao mês seguinte,
  reagendou mantendo o ID e o intervalo, reabriu o calendário e excluiu
  o último estudo com a revisão. A contagem observável refletiu a fila
  confirmada ao longo do percurso.
- A primeira tentativa encontrou um aviso de travamento do Android System UI.
  As seguintes usaram a interface desbloqueada. Para estabilizar a automação,
  a massa colocou o estudo e o agendamento em dias distintos, o seletor foi
  acionado pela descrição completa da data e o último ensaio usou o emulador
  com `wm size 864x1920` e `wm density 320`. O APK de instrumentação foi
  recompilado após o ajuste do seletor.

Os 25 testes instrumentados e as evidências de build estão registrados em
`app/build/reports/t14-calendar/`. O emulador descartável foi encerrado.
A T14 permanece em andamento. O próximo incremento recomendado é migrar
a finalização do Pomodoro e as ações dos diálogos de sincronização para I/O
e testar a nova tentativa manual de envio.

## T14 — finalização do Pomodoro e diálogos de sincronização

O usuário autorizou continuar a melhoria T14 em 2026-11-30. Este incremento
retoma os três itens recomendados após o calendário.

- `PomodoroScreen`, `PomodoroSessionStore`, `AppNavigation` e
  `StudyRepository` coordenam a identidade persistida do cronômetro, a
  confirmação do SQLite e a limpeza da sessão na partição que iniciou a
  operação. O formulário usa `LocalSaveAction`, indica progresso e conserva
  os campos para nova tentativa. A navegação para o início verifica se a
  tela de origem ainda está aberta.
- `LocalStudyRepository`, `LocalStudyDataStore` e `StudyDatabase` calculam a
  próxima revisão do Pomodoro a partir do registro da conta lido na própria
  transação de finalização. Repetir o mesmo ID preserva a revisão e a fila.
- `StudyApp`, `SyncConflictDialog` e `RejectedSyncChangeDialog` executam em
  I/O a escolha entre versões, a correção e o descarte. Durante a gravação,
  os controles indicam progresso e impedem nova submissão. Uma falha local
  mantém o diálogo aberto. Após o commit, o app agenda o envio e atualiza os
  dados pelo mesmo aviso que já observa do worker.
- `APP_RULES.md` descreve o comportamento das telas. Os cenários de regressão
  ficam em `PomodoroFinalizationTest`, `LocalStudyRepositoryAtomicityTest`,
  `SyncConflictResolutionTest` e `RejectedSyncChangeTest`.

### Validação do incremento

Em `study-app-ui-android/`, os relatórios de `:app:testDebugUnitTest` confirmam
**11 testes unitários aprovados**, sem casos ignorados. As tarefas
`:app:assembleDebug` e `:app:assembleDebugAndroidTest` geraram os APKs
instalados no emulador descartável Android API 37.

A instrumentação usou `adb shell am instrument -w -r -e class` com
`AndroidJUnitRunner`. Passaram **23 testes instrumentados**.

- Nos cenários locais passaram os 17 testes de `LocalStudyRepositoryAtomicityTest`,
  o registro manual offline e a finalização do Pomodoro. O teste do cronômetro
  começou com uma sessão legada sem ID, reteve o SQLite até a tela indicar
  gravação, injetou falhas no registro do estudo e na remoção do agendamento
  e recriou a Activity. Ao retomar, confirmou um único estudo, a mesma revisão
  e os mesmos eventos, inclusive ao simular uma reabertura logo após o commit.
- Os quatro cenários de sincronização usaram contas descartáveis, Spring Boot e
  PostgreSQL 17.7 locais via `adb reverse`. Passaram as duas escolhas de
  conflito, incluindo falha local e nova tentativa. No cenário de rejeição,
  a correção da duração sobreviveu à falha de gravação e o descarte do item
  seguinte liberou o envio dos três estudos válidos, preservando os quatro
  registros locais.
- O teste do botão **Tentar novamente** simulou HTTP 403 no primeiro envio.
  A interface reenfileirou o trabalho e o backend aceitou o mesmo ID de
  alteração. O SQLite ficou sem pendências.

A primeira execução com JDK 25.0.2 encontrou um JAR corrompido no cache
transformado do Gradle. Um cache isolado resolveu a falha nos testes unitários
e permitiu montar os dois APKs. Durante o lint, a mesma JVM encerrou com
SIGSEGV. A execução final usou a JVM 25.0.4.1 do Android Studio, o cache
isolado e este comando, a partir de `study-app-ui-android/`:

```bash
JAVA_HOME=/snap/android-studio/current/jbr ./gradlew --offline --no-daemon \
  --no-configuration-cache --max-workers=1 \
  '-Dorg.gradle.jvmargs=-Xmx2048m -XX:ActiveProcessorCount=2' :app:lintDebug
```

O lint terminou com **0 erros, 92 avisos e 2 sugestões**. `git diff --check`
passou. Os resultados estão em `app/build/reports/t14-pomodoro-sync/` e
`app/build/reports/lint-results-debug.html`. A retomada repetiu o cenário de
rejeição, que havia sido interrompido. O emulador, o backend e o PostgreSQL
descartáveis deste incremento foram encerrados.

**T14 em andamento.** O próximo incremento recomendado é migrar as leituras
da sessão do Pomodoro que ainda ocorrem na interface de navegação, na tela do
cronômetro e em picture-in-picture. Também restam a leitura da sessão de conta
na abertura do app e a saída da conta em `StudyApp`.

## T14 — observação da sessão do Pomodoro

Em 2026-11-30 o usuário autorizou o próximo incremento da T14. Além da
navegação, do cronômetro e da janela flutuante, o cartão da tela Início fazia
uma leitura periódica própria. As quatro interfaces agora usam a mesma sessão.

- `PomodoroSessionStore.observe` registra o observador antes da primeira
  leitura. Ele lê em I/O um retrato das preferências da partição ativa e
  volta a ler quando uma das chaves desse proprietário muda. O cancelamento
  remove o observador. O formato das preferências e a migração legada foram
  preservados.
- `StudyApp` aguarda o carregamento dos estudos e a primeira leitura da sessão
  antes de habilitar a navegação. Um erro de tipo nas preferências permite
  tentar a leitura de novo. `AppNavigation`, `HomeScreen` e `PomodoroScreen`
  usam a sessão recebida. Ao reabrir o cronômetro, o serviço recebe o comando
  para apresentar a sessão persistida, sem regravar uma cópia da tela.
- `PomodoroCountdown.kt` atualiza o tempo visível a partir do prazo no relógio
  monotônico. O cartão, o cronômetro e o modo picture-in-picture continuam a
  contar entre mudanças persistidas de fase. A pausa interrompe a atualização
  da contagem.

### Validação do incremento

Em `study-app-ui-android/`, a execução offline com a JVM 25.0.4.1 do Android
Studio usou `./gradlew --offline --no-configuration-cache --max-workers=2`
com `-Dorg.gradle.jvmargs=-Xmx2048m -XX:ActiveProcessorCount=3`. As tarefas
`:app:testDebugUnitTest`, `:app:assembleDebug` e
`:app:assembleDebugAndroidTest` passaram. Os XMLs confirmam **11 testes
unitários**, sem falhas ou casos ignorados. A execução final de
`:app:lintDebug` registrou **0 erros, 92 avisos e 2 sugestões**.

Foram executados **5 testes instrumentados** em um emulador Android API 37,
em modo avião, com Wi-Fi e dados móveis desativados. O comando foi
`adb shell am instrument -w -r -e class`, com AndroidJUnitRunner e dados
limpos entre as três classes.

- `PomodoroObservationTest` passou nos dois cenários novos. Uma sessão
  pausada apareceu com 08:41 no Início e no cronômetro. Após retomar e navegar
  até Assuntos, o teste entrou em picture-in-picture pelo sistema e verificou
  que os segundos avançaram. A janela refletiu uma pausa e a atualização para
  um intervalo de 01:27. Ao limpar a sessão do proprietário, o relógio foi
  a zero mesmo havendo uma sessão em outra partição. No segundo cenário,
  uma preferência com tipo inválido mostrou o erro de leitura e a nova
  tentativa recuperou o cronômetro pausado.
- `PomodoroFinalizationTest` passou na regressão de recuperação e gravação
  única. Os dois cenários de `TrialExpiryUiTest` confirmaram o bloqueio na
  abertura e durante o uso, com sessão pausada e dados preservados.
- No primeiro ensaio, um aviso de travamento do Android System UI cobriu o
  aplicativo. Os dois testes de observação passaram após liberar a tela e
  passaram novamente na execução com os APKs finais.

`git diff --check` passou. Evidências em
`study-app-ui-android/app/build/reports/t14-pomodoro-observe/`. O emulador
descartável foi encerrado. A validação deste incremento foi local e offline.

**T14 em andamento.** O próximo incremento recomendado é mover para I/O a
leitura, a atualização observada e a saída da sessão de conta em `StudyApp`,
com regressão do vínculo do trial e do isolamento ao sair ou trocar de conta.

## T14 — sessão de conta e conclusão da regressão offline

O usuário autorizou o último incremento em 2026-11-30 e a continuação em
2026-12-01. A leitura inicial em I/O, o observador da sessão e parte do fluxo
de saída já estavam no diretório de trabalho ao iniciar este incremento.

- `StudyApp` usa o estado observado para liberar a navegação e atualizar a
  partição ao entrar, trocar de conta ou sair. A saída confere a sessão sob o
  mesmo bloqueio usado pela renovação. Uma renovação entre o toque e a
  gravação mantém a sessão e permite repetir a saída. O erro de saída e a
  abertura voluntária da tela de conta sobrevivem à recriação da Activity
  para o mesmo proprietário.
- `AccountSessionStore` observa as chaves da sessão cifrada, da revogação
  ativa e da exigência de login. O observador lê a sessão e a exigência de
  login juntas em I/O. `AccountScreen` vincula o trial e salva a sessão em
  I/O após a autenticação. As regras visíveis estão em `APP_RULES.md`.
- `AccountAccessOfflineTest` verifica a leitura bloqueada sem congelar a
  tela, a recuperação de uma preferência inválida, a troca de conta com um
  histórico aberto e a saída após renovar a sessão. O teste compara os
  registros e os IDs da fila de cada proprietário depois de reabrir.
- Em `AccountSessionLifecycleTest`, uma falha induzida no SQLite durante
  o login preservou os dados do trial vencido. A nova tentativa vinculou o
  estudo e a fila. Ao sair, a tela de conta voltou a bloquear o acesso,
  inclusive após a recriação da Activity.
- Na virada do mês, a regressão do calendário tentou tocar no dia 1 enquanto
  a grade do mês anterior saía da tela. `CalendarScreen` agora identifica
  cada dia pela data completa para acessibilidade. `OfflineStudyUiTest`,
  `ManualStudyOfflineE2eTest` e `CalendarStudyOfflineE2eTest` usam essa data
  e aguardam o cabeçalho do mês correto. O cenário do calendário sempre
  atravessa ao menos uma mudança de mês.

### Validação

- Em `study-app-ui-android/`, com a JVM do Android Studio, foi executado
  `./gradlew --offline --no-configuration-cache --max-workers=2 '-Dorg.gradle.jvmargs=-Xmx2048m -XX:ActiveProcessorCount=3' :app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest :app:lintDebug`.
- A instrumentação usou `adb shell am instrument -w -r -e class` com
  `AndroidJUnitRunner`, em emuladores descartáveis Android API 37. Em
  30/11 passaram os dois testes de interface de expiração do trial e os
  três do worker de expiração, incluindo o vínculo do Pomodoro pausado.
  Também passaram três cenários com Spring Boot e PostgreSQL 17.7 locais
  via `adb reverse`: vínculo pelo login, recuperação da sessão cifrada
  corrompida e saída durante uma renovação cuja resposta estava retida.
- No primeiro ensaio de 30/11, um aviso de travamento do Android System UI
  cobriu o app. O registro manual passou após liberar a tela. O último
  ensaio do calendário naquele dia revelou o toque ambíguo na troca de mês,
  corrigido nesta retomada.
- Em 01/12, os APKs finais passaram nos quatro casos de
  `ManualStudyOfflineE2eTest`, `CalendarStudyOfflineE2eTest` e
  `AccountAccessOfflineTest` em modo avião, com Wi-Fi e dados móveis
  desativados. O registro manual preservou estudo, revisão e os dois eventos
  da fila após erro, nova tentativa e reabertura. O histórico e o calendário
  exibiram os dados persistidos. O calendário confirmou o reagendamento e a
  exclusão no SQLite e a sequência dos eventos. Os testes de conta
  confirmaram a nova tentativa e o isolamento dos dados e da navegação.
- No total do incremento, os relatórios confirmam **12 cenários
  instrumentados distintos e 11 testes unitários aprovados**, sem casos
  ignorados. O lint registrou **0 erros, 92 avisos e 2 sugestões**.
  `git diff --check` passou. Relatórios em
  `study-app-ui-android/app/build/reports/t14-account/`, com prefixo
  `resumed-` para os resultados de 01/12.

**T14 concluída.** A próxima tarefa recomendada é a T15, exclusão de conta
no backend, mediante autorização.

## T14 — correção de aderência às convenções

Em 2026-12-01, o usuário autorizou corrigir os desvios de estilo encontrados
na revisão das alterações existentes, sem iniciar a T15.

- `PomodoroSessionStore` passou a qualificar com `this` ou
  `this@PomodoroSessionStore` os acessos ao mutex e aos métodos do próprio
  objeto. O `if` multilinha da finalização também usa um bloco explícito.
- As duas novas serializações de `StudyApiIntegrationTest` passaram a acessar
  o campo `objectMapper` com `this`.
- Os tipos auxiliares privados revisados permaneceram inalterados: são pequenos
  e exclusivos de seus contextos ou tipos no nível do arquivo, dentro da
  exceção documentada para classes internas.
- Em `study-app-ui-android/`, com JDK 25.0.2, o comando
  `JAVA_HOME=/home/luan/.jdks/openjdk-25.0.2 ./gradlew --offline --no-daemon --no-configuration-cache :app:testDebugUnitTest`
  passou. O build compilou o código Kotlin alterado e executou os testes
  unitários com sucesso.
- `git diff --check` passou. No backend, o Maven do sistema foi executado com
  o JDK completo em `/home/luan/.jdks/openjdk-25.0.2`; `mvn test` compilou os
  testes e passou **18 testes**, sem falhas, erros ou casos ignorados. O runtime
  Java 25 instalado em `/usr/lib/jvm/java-25-openjdk-amd64` não contém `javac`;
  para usá-lo na compilação é necessário instalar o pacote JDK correspondente.

A T14 permanece concluída. A T15 continua pendente e sem início.

## T15 — exclusão transacional da conta no backend

O usuário autorizou a T15 em 2026-12-01, com prova de rollback, rejeição de
credenciais e fila antigas e preservação de uma segunda conta. T11 e T13
já estavam concluídas. A árvore de trabalho estava limpa na retomada.

- `AccountController` recebe `DELETE /api/account` com JWT e senha atual.
  `AuthenticationService` revalida a senha e confere o ID autenticado.
  Login e exclusão bloqueiam a mesma linha usada por refresh e upload.
  `AuthenticationRateLimiter` aplica à exclusão uma janela própria, com os
  mesmos limites do login.
- `AuthenticationRepository` remove, em uma transação, operações aplicadas,
  eventos, versões, estudos, agendamentos, revisões, refresh tokens, códigos
  de ação e a conta. As chaves estrangeiras da V3 continuam ativas.
  `JwtAuthenticationFilter` consulta o ID da conta ao aceitar o JWT.
  O contrato HTTP e o comando de reprodução estão em `backend/README.md`.
- `AccountDeletionPostgresIT` usa contas sintéticas verificadas, entrega de
  códigos simulada, sessões independentes, um token rotacionado e uma fila
  com as três entidades. O teste preenche e confere todas as nove tabelas.
  `AuthenticationRateLimitTest` passou a usar o nome da consulta com bloqueio.

### Evidências de validação

Em `backend/`, com JDK 25.0.2 e PostgreSQL 17.7 no diretório temporário de
ferramentas, a execução usou o script de cluster isolado do projeto.

```bash
./scripts/test-postgres-summary.sh AccountDeletionPostgresIT,RefreshLogoutPostgresIT,SyncConcurrencyPostgresIT
mvn verify
```

- **5 cenários da T15 no PostgreSQL.** Após o HTTP 204, as nove tabelas
  tinham zero linhas de A. O JWT, o login e os refresh tokens antigos foram
  recusados com HTTP 401. O código de recuperação foi recusado com HTTP 400.
  Um cadastro verificado posterior com o mesmo e-mail recebeu outro ID e
  histórico vazio. O reenvio da fila com o JWT antigo permaneceu bloqueado.
  As linhas de B conservaram todos os valores. B pôde reenviar a própria fila
  e renovar a sessão.
- Uma chave estrangeira criada somente no banco de teste provocou o erro
  PostgreSQL `23503` no último passo, ao remover a linha de A. A comparação
  com o estado anterior confirmou todas as linhas de A e B intactas.
  A sessão de A continuou funcional. Ao remover o impedimento no teste, a
  nova tentativa de exclusão concluiu com HTTP 204.
- Em três disputas, o teste observou uma segunda conexão bloqueada antes
  de confirmar a exclusão. O upload já autenticado encontrou a conta ausente
  (HTTP 404). Login e refresh retornaram HTTP 401. As nove tabelas
  continuaram vazias para A.
- No total, **13 testes PostgreSQL** passaram, incluindo 1 de refresh/logout
  e 7 de concorrência da sincronização. O cluster descartável foi encerrado.
  `mvn verify` passou com **18 testes em H2** e gerou o JAR. Nenhum caso
  falhou ou foi ignorado. Os resultados estão em
  `backend/target/surefire-reports/`. A revisão incluiu `git diff --check`.
- O backend não tem tarefa de lint configurada. A mudança ficou no backend
  e na documentação. O registro manual offline, o build e o lint do Android
  ficaram fora da validação desta tarefa. A execução foi local, com custo
  de R$ 0 e sem publicação.

**T15 concluída.** A próxima tarefa recomendada é a T16, exclusão pelo
Android com confirmação e limpeza local, mediante autorização.
