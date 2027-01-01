# Progresso — Study App

Atualizado em 2026-12-31 (America/Sao_Paulo).

## Retomada rápida

1. Ler [AGENTS.md](../AGENTS.md) e [IMPLEMENTATION_PLAN.md](IMPLEMENTATION_PLAN.md).
2. Conferir status/diffs e inspecionar o código da tarefa pretendida.
3. **T01 a T21 e E01 concluídas.** Os registros por tarefa preservam as
   respectivas autorizações e evidências.
4. A T19 validou a revisão e a gravação offline dos cartões selecionados.
   A T20 validou a geração real no backend local com uma chamada ao Gemini Free.
   A T21 validou o Android com Gemini Free pelo backend HTTPS local.
5. A T22 confirmou a entrega real de cadastro, reenvio de verificação e
   recuperação pelo Resend Free, com backend HTTPS e PostgreSQL locais.
6. A T23 publicou a API de teste no Render Free com PostgreSQL 17 no Neon
   Free. A seção da T23 registra a restauração, o redeploy e a leitura com o PC desligado.
7. A T24 gerou o APK pessoal 1.0 (1) e o instalou no telefone e em dois
   emuladores. O aceite remoto com conta descartável foi concluído em 03/12.
8. A T25 melhora a legibilidade da autenticação no tema escuro e mantém o
   e-mail visível e bloqueado durante a verificação.
9. A T26 ajusta timeout de cold start, campos com teclado aberto, cabeçalho do
   Pomodoro e retornos/trocas de tela.
10. A T27 associa as demonstrações de flashcards ao assunto e aos resumos dos
    estudos locais.
11. A T28 envia metadados estruturados ao Gemini após consentimento e abre as
    sugestões no editor de revisão.
12. A T29 fixa o JDK completo usado pelo daemon Gradle, evitando o JRE sem
    `jlink` selecionado automaticamente pela IDE.
13. A T30 integra a busca e leitura consentida de páginas compartilhadas do
    Notion à geração de flashcards.
14. A T31 muda a integração para OAuth com várias contas Notion conectadas por
    usuário Study App e escolha da conexão na geração. Veja o handoff em
    [AI_HANDOFF_NOTION_MULTI_ACCOUNT.md](AI_HANDOFF_NOTION_MULTI_ACCOUNT.md).

## Situação geral e evidência

A análise inicial foi de leitura, sem builds/testes. Identificou autenticação,
SQLite, PostgreSQL configurado, REST, sincronização e fluxos de estudo existentes;
isso não comprova seu funcionamento completo em execução. Foram identificados
problemas de persistência, SQL e sincronização que originaram T01–T24.

**Na conversa inicial, nenhuma das 24 tarefas havia sido concluída.**
T01 a T20 e a implementação adicional E01 foram concluídas com as evidências
registradas abaixo. O PostgreSQL local foi usado na validação do resumo mensal
e na sincronização de estudos e revisões entre dois clientes. A T23 publicou
o backend e verificou o banco remoto com dados sintéticos. O backend local já
gerou sugestões com o Gemini Free. O Android oferece a demonstração isolada.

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
| IA inicial | Gemini Free validado com conteúdo sintético e projeto de teste autorizado na T20. |
| Provedores pessoais | Permitir futuramente configuração por chave de API, com planejamento/aprovação próprios. |
| ChatGPT/Claude | Não presumir créditos de API pela assinatura; verificar benefícios/regras oficiais específicos. |
| Método de trabalho | Uma tarefa aprovada por vez; explicar antes, testar/revisar e atualizar progresso depois; aguardar aprovação da próxima. |

Render Free e Neon Free hospedam o ensaio pessoal da T23. O Gemini Free foi
usado no ensaio da T20. A T22 selecionou Resend Free por HTTPS para o e-mail
pessoal e revalidou a elegibilidade, os limites e o tratamento de dados.
Cold start/cotas são limitações aceitas para avaliar uma solução gratuita, não
garantia de disponibilidade ilimitada. A alternativa manual de copiar um prompt
para um chat gratuito e importar cartões não foi escolhida nem implementada.

## Estado das 31 tarefas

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
| T16 | Concluída | Confirmação com senha, reautenticação e limpeza local após HTTP 204 validadas no emulador com PostgreSQL 18.6, inclusive com fila pendente. |
| T17 | Concluída | CRUD autenticado, isolamento, validação e persistência após reinício do backend verificados em PostgreSQL 18.6. |
| T18 | Concluída | Criação e edição offline após reabrir, conflitos, reenvios e exclusão validados com SQLite e PostgreSQL 18.6. |
| T19 | Concluída | Revisão, edição, seleção, remoção e cancelamento verificados em emulador offline. Gravação atômica, estados da geração e avaliação cobertos. |
| T20 | Concluída | Uma geração real autorizada retornou sugestões válidas sem gravação. Timeout, repetição e cotas foram testados com respostas controladas. |
| T21 | Concluída | Android gerou por assunto e texto com Gemini Free real via HTTPS local. Seleção, reabertura e sincronização validadas em SQLite e PostgreSQL 18.6. |
| T22 | Concluída | Três mensagens do Resend Free recebidas no endereço autorizado. Verificação e recuperação concluídas com os códigos reais. Falhas e cotas validadas localmente. |
| T23 | Concluída | HTTPS, restauração remota, persistência após reinício e redeploy, retomada após inatividade e leitura autenticada com o PC desligado verificados a R$ 0. |
| T24 | Concluída | APK pessoal 1.0 (1) instalado. Trial, vínculo, estudo offline, sync entre instalações, Gemini Free e exclusão validados com a API publicada. |
| T25 | Implementada — validação pendente | Fundo da autenticação acompanha o tema e o e-mail permanece visível, somente leitura, na etapa de verificação. `git diff --check` no escopo passou; build e testes não executados. |
| T26 | Implementada — validação pendente | A API tolera o cold start observado, os formulários consideram o teclado, o título longo é truncado e a navegação evita duplicar o Pomodoro ativo. Build e validação visual não executados. |
| T27 | Implementada — validação pendente | A demonstração recebe o assunto de revisão ou o assunto escolhido na coleção, junto dos resumos locais; não depende mais de Kotlin fixo. Revisão estática; build e testes não executados. |
| T28 | Implementada — validação local aprovada; publicação pendente | 52 testes backend e 11 testes unitários Android aprovados; APK debug compilado; lint com 0 erros, 106 avisos e 2 dicas. A API publicada ainda não recebeu o endpoint. |
| T29 | Implementada — validação aprovada | Gradle fixa JDK 25 (Amazon Corretto desde 2026-12-19) e provisiona uma distribuição completa; testes unitários, APK debug e lint passam sem configurar `JAVA_HOME` manualmente. |
| T30 | Implementada — validação local aprovada; modelo substituído pela T31 | A versão com conexão interna passou 57 testes backend e validação Android; não validava workspace real. O usuário escolheu OAuth individual e múltiplas conexões; as alterações atuais não foram validadas. |
| T31 | Concluída | Até dez conexões Notion por conta, com escolha por geração. Testes locais com Notion falso; em 2026-12-19 o usuário publicou e confirmou o funcionamento com uma conta real. |
| T32 | Implementada — validação local aprovada | A revisão usa cartões salvos e gera os que faltam, com quantidade adaptada. Falta publicar o backend e confirmar com o Gemini real. |
| T33 | Implementada — validação local aprovada | A revisão começa pelos cartões salvos, confirma a saída, fixa as ações, pede permissão de envio e pode ser aberta pela coleção. Faltam conferir com o Gemini real e com o TalkBack. |
| T34 | Implementada — validação local aprovada | Início e Assuntos viraram a estante de livros, com temas novos, e a revisão com flashcards entra no histórico. Faltam o aceite do usuário no aparelho e a conferência com o TalkBack. |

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

## T16 — exclusão de conta no Android

Em 2026-12-01, o usuário autorizou a T16 e pediu confirmação, reautenticação,
tratamento de falha remota e limpeza local com sincronização pendente. O
endpoint da T15 já estava implementado e a árvore de trabalho estava limpa.

- `ProfileScreen`, `AppNavigation`, `StudyApp`, `AccountDeletionDialog` e
  `strings.xml` apresentam a ação em **Perfil → Configurações**, avisam sobre
  a perda das alterações pendentes e pedem a senha atual.
- `AccountDeletion` e `StudyApiClient` exigem HTTP 204 de `DELETE /api/account`.
  Em sessão vencida, tentam renovação e repetem a requisição uma vez. Se as
  credenciais da sessão forem recusadas, o app pede novo login e conserva os
  dados. A senha digitada fica apenas em memória.
- `AccountSessionStore` persiste a confirmação do servidor e encerra a sessão
  correspondente. A limpeza local pode ser retomada. Ela cancela o
  `StudySyncWorker`, remove os registros em uma transação de oito tabelas
  em `StudyDatabase` e limpa o Pomodoro e os lembretes. `LocalStudyRepository`, `AccountScreen` e
  `PomodoroSessionStore` bloqueiam gravações tardias da conta excluída. O
  aviso de sucesso aparece após a conclusão da limpeza.
- `AccountDeletionUiTest` cobre o fluxo da interface com dados sintéticos.
  `study-app-ui-android/APP_RULES.md` descreve o comportamento.

### Validação

Com JDK 25.0.2, em `study-app-ui-android/`:

```bash
./gradlew --offline --no-daemon --no-configuration-cache \
  -PstudyAppApiBaseUrl=http://127.0.0.1:18016 \
  :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug
```

- **11 testes unitários aprovados**, APKs debug montados e lint executado
  com **0 erros, 95 avisos e 2 sugestões**.
- Em `backend/`, `./scripts/test-postgres-summary.sh AccountDeletionPostgresIT`
  passou com **5 testes** em PostgreSQL 18.6 real e descartável. A suíte
  confirmou isolamento, rollback, revogação e as operações concorrentes
  que atingem a exclusão.
- No emulador API 37 descartável, executou-se `adb shell am instrument -w -r`
  com `-e class` e o runner
  `com.example.myapplication.test/androidx.test.runner.AndroidJUnitRunner`.
  Os dois casos reais de `AccountDeletionUiTest` usaram
  `adb reverse tcp:18016 tcp:18016` para o Spring Boot local com PostgreSQL
  18.6, duas contas verificadas sintéticas (`t16-a@example.test` e
  `t16-b@example.test`) e senha de teste via `-e t16Password`. O emulador
  ficou em modo avião, com Wi-Fi e dados móveis desligados, para manter
  pendente a sincronização normal durante o teste.
- Os casos reais passaram. A senha errada preservou sessão e dados. Depois
  da renovação do token, o servidor excluiu a conta A e recusou o JWT e a
  fila antigos. Um gatilho de teste fez a última exclusão no SQLite falhar.
  A transação reverteu as oito tabelas, a interface adiou o sucesso e a
  limpeza voltou a ser oferecida após recriar a atividade. Ao retirar o
  gatilho, a nova tentativa removeu os registros de A nas oito tabelas, a
  sessão, o Pomodoro e o status da sincronização. O trabalho pendente ficou cancelado,
  as gravações antigas testadas foram barradas, e B e o trial mantiveram
  seus dados. A consulta direta em PostgreSQL encontrou zero contas A e
  uma conta B. A recusa do refresh de B exigiu login e preservou sua fila.
- Com `-e t16RemoteFailure 500`, `200` e `offline`, o teste de confirmação
  passou nos três cenários. Um servidor local simulado respondeu HTTP 500
  e HTTP 200, e o ensaio offline retirou o redirecionamento. Cancelar ou
  receber qualquer uma dessas falhas preservou o SQLite e a sessão, sem
  exibir confirmação.
- `ManualStudyOfflineE2eTest` passou com erro local, nova tentativa e
  reabertura comprovando estudo, revisão e fila. Os dois testes de
  `AccountAccessOfflineTest` e o de `PomodoroFinalizationTest` também
  passaram. Foram **9 execuções instrumentadas** no total. Os relatórios estão em
  `study-app-ui-android/app/build/reports/t16/` e
  `backend/target/surefire-reports/`. `git diff --check` passou.

Os ensaios iniciais apontaram colisão de assunto entre fixtures e novo toque
na aba Perfil já selecionada. Os ajustes ficaram no teste, e os cenários
finais foram executados em instalações limpas. Se a conexão cair depois da
exclusão no servidor e antes de o app receber o HTTP 204, o app informa que
não recebeu confirmação e conserva os dados locais. A validação foi local,
com custo de R$ 0 e sem publicação.

**T16 concluída.** A próxima tarefa recomendada é a T17, persistência e CRUD de
flashcards no backend, mediante autorização.

## T17 — modelo persistente e CRUD de flashcards no backend

Em 2026-12-01, o usuário autorizou a T17 e pediu validação, isolamento em
cada operação e persistência após reiniciar o backend. A T13 já estava
concluída. As alterações preexistentes da T16 foram preservadas.

- `V4__create_flashcards.sql` cria UUID, proprietário obrigatório, assunto,
  chave normalizada, pergunta e resposta. A chave estrangeira remove os
  cartões dentro da transação de exclusão da conta.
- `StoredFlashcard`, `FlashcardRepository`, `FlashcardService`,
  `FlashcardController` e `ApiModels` implementam criação, listagem com
  filtro opcional, consulta individual, edição e exclusão em
  `/api/flashcards`. O servidor gera o UUID e obtém o proprietário do JWT.
  O contrato está em `backend/README.md`.
- O primeiro ensaio HTTP expôs uma resposta 401 para o filtro acima de 120
  unidades UTF-16. A validação gerava HTTP 400, mas o despacho de erro
  acionava a autenticação outra vez. `ApiExceptionHandler` passou a
  devolver HTTP 400 diretamente para falhas de validação de parâmetros.

### Validação

Em `backend/`, com JDK 25.0.2:

```bash
./scripts/test-postgres-summary.sh 'FlashcardPostgresIT,MigrationPostgresIT,AccountDeletionPostgresIT'
mvn verify
git diff --check
```

- **12 testes passaram em PostgreSQL 18.6 descartável.** Os dois testes
  HTTP da T17 usaram duas contas sintéticas, verificaram cada operação,
  a recusa de dados inválidos e os limites aceitos, incluindo a expansão
  Unicode na chave de assunto. O backend foi encerrado e iniciado novamente
  sobre o mesmo banco. Os cartões salvos e editados reapareceram com os
  mesmos UUIDs, e o cartão excluído continuou ausente.
- Cinco testes de migração confirmaram instalação nova, atualização e
  restauração, incluindo V3 → V4 com dados existentes. Cinco testes de
  exclusão de conta incluíram os flashcards nas verificações de isolamento
  e rollback. O cluster descartável foi encerrado. O Flyway instalado
  advertiu que sua versão declara suporte testado até PostgreSQL 17.
- `mvn verify` passou com **18 testes** e gerou o JAR. Nenhum teste falhou
  ou foi ignorado. `git diff --check` passou. Relatórios em
  `backend/target/surefire-reports/` e logs em `backend/target/t17/`.
- O backend não tem lint configurado. O registro manual offline e as
  tarefas Android ficaram fora do escopo desta mudança de backend. A
  validação foi local, com custo de R$ 0 e sem publicação.

**T17 concluída.** A próxima tarefa recomendada é a T18, persistência e
sincronização dos flashcards no Android, mediante autorização.

## T18 — flashcards offline no Android e sincronização por conta

Em 2026-12-01, o usuário autorizou a T18. A T09 e a T17 já forneciam o
controle de versões por conta e o CRUD persistente. A árvore de trabalho
continha mudanças anteriores da T16 e da T17.

- Em **Assuntos → Flashcards**, é possível criar, ler, editar e apagar
  cartões manualmente. `StoredFlashcardsScreen` acessa `StudyRepository`.
  `LocalStudyRepository`, `LocalStudyDataStore` e `StudyDatabase` mantêm
  UUID, assunto, pergunta e resposta na partição do proprietário. A versão 5
  do SQLite adiciona a tabela. Cada gravação ou exclusão confirma o cartão e
  a operação da fila na mesma transação. O vínculo do trial transfere os
  cartões e a exclusão de conta limpa a partição correspondente.
- `SyncService`, `SyncDataRepository` e `FlashcardService` integram o tipo
  `FLASHCARD` a `/api/sync` e ao histórico das operações REST. A migração
  Flyway V5 publica um evento inicial para cada cartão da V4. O Android usa
  os diálogos existentes de conflito e rejeição. Para um UUID já excluído,
  o servidor recusa outra gravação e o cliente pode confirmar a exclusão.
  O contrato e o acesso pela interface estão em `backend/README.md` e
  `study-app-ui-android/APP_RULES.md`.

### Validação local

Em `backend/`, com JDK 25.0.2 e PostgreSQL 18.6 descartável:

```bash
mvn verify
./scripts/test-postgres-summary.sh AccountDeletionPostgresIT,FlashcardPostgresIT,SyncConcurrencyPostgresIT,MigrationPostgresIT
```

O Maven gerou o JAR e aprovou 18 testes. O cluster PostgreSQL aprovou 21
testes, incluindo a atualização de uma V4 com cartão existente, leitura
pelo cursor anterior, eventos REST, edição pela fila, isolamento, exclusão
e rollback. A regressão de rollback da T15 contava três eventos na
resposta. Ela passou a verificar também o quarto evento, produzido pelo
cartão da conta. O Flyway advertiu que declara suporte testado até PostgreSQL 17.

Em `study-app-ui-android/`, com JDK 25.0.2:

```bash
./gradlew --offline --max-workers=2 :app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest :app:lintDebug
```

A instrumentação executou `adb shell am instrument -w -r -e class` com
`AndroidJUnitRunner`, usando um AVD API 37 criado para a validação, em
modo avião. Para o caso autenticado, `adb reverse tcp:18018 tcp:18018`
conectou o emulador ao Spring Boot em loopback. O teste recebeu
`t18ApiUrl` e `t18Password` para a conta sintética `t18@example.test`.

- `FlashcardOfflineUiTest` criou e editou um cartão pela tela, encerrou
  e reabriu a Activity e conferiu a resposta editada, o mesmo UUID e as
  duas versões base na fila.
- `FlashcardSyncTest` verificou a atualização do SQLite v4 preservando
  estudo, fila e cursor. Uma falha induzida ao inserir na fila desfez a
  criação do cartão. Reabrir o banco preservou as edições. O vínculo
  transferiu a versão final e a limpeza por conta respeitou o proprietário.
- Dois clientes com bancos SQLite independentes e sessões distintas da
  mesma conta trocaram cartões pelo HTTP real. Edições concorrentes
  produziram HTTP 409. Após aceitar a edição do servidor, uma edição
  atrasada encontrou a exclusão remota. Reaplicar uma página antiga e
  reenviar a criação já aceita preservaram a exclusão nos dois clientes.
- `ManualStudyOfflineE2eTest` exercitou erro de gravação, nova tentativa,
  reabertura, histórico e revisão do registro manual offline.

Passaram os cinco casos instrumentados, os 11 testes unitários do Android e
os builds dos APKs. O lint final apresentou 0 erros, 96 avisos e 2 sugestões.
A consulta direta ao PostgreSQL encontrou zero cartões e as marcas de exclusão
na versão 3 para os dois ensaios de sincronização. Relatórios em
`study-app-ui-android/app/build/reports/t18/isolated-*.log`,
`study-app-ui-android/app/build/reports/lint-results-debug.html` e
`backend/target/surefire-reports/`. A revisão incluiu `git diff --check`.

No ensaio preliminar, o emulador usou o disco do AVD já configurado apesar
de receber `-datadir`. Nesse AVD houve instalação dos APKs, limpeza dos dados
do app entre cenários e ajustes de rede, animações e permissão de notificações.
O diálogo de notificações encobriu a interface no primeiro ensaio. Para a
validação final foi criado um AVD T18 com `ANDROID_AVD_HOME` temporário,
disco de dados conferido e permissão concedida antes dos testes. Uma análise
preliminar de lint falhou ao resolver um enum; a execução final completou.
Os serviços locais de teste e o emulador foram encerrados. Custo de R$ 0.

**T18 concluída.** A próxima tarefa recomendada é a T19, revisão dos cartões
gerados antes de salvar, mediante autorização.

## T19 — revisão de cartões gerados antes de salvar

Em 2026-12-01, o usuário autorizou a T19. A T18 já oferecia coleção local,
identidade por cartão e fila de sincronização. As alterações preexistentes
foram preservadas.

- **Assuntos → Flashcards → Gerar cartões de exemplo** abre o rascunho
  gerado localmente pelo contrato `FlashcardGenerator`. Em
  `GeneratedFlashcardsScreen`, os cartões começam selecionados. A pessoa
  pode revisar, editar a pergunta e a resposta pelo formulário da coleção,
  desmarcar, remover ou cancelar. O rascunho sobrevive à recriação da Activity.
- `StudyRepository`, `LocalStudyRepository`, `LocalStudyDataStore` e
  `StudyDatabase` gravam os escolhidos e os respectivos eventos em uma
  transação SQLite na partição ativa. A operação reaproveita as validações,
  os UUIDs estáveis e a proteção contra reenvio da criação manual.
- `FlashcardGenerationContent` apresenta carregamento, vazio, erro e nova
  tentativa nas duas telas. A demonstração acessada pela revisão diária
  continua com pergunta, revelação, avaliação e conclusão. A navegação,
  os textos e as regras do Android foram atualizados.

### Validação local

Em `study-app-ui-android/`, com JDK 25.0.5.1:

```bash
./gradlew --offline --max-workers=2 :app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest :app:lintDebug
```

Os dois APKs foram gerados e os **11 testes unitários** passaram. O lint
apresentou 0 erros, 96 avisos e 2 sugestões, os mesmos totais da T18.
Foram executados **6 testes instrumentados** em um AVD API 37 descartável,
em modo avião. Os APKs foram instalados com `adb install -r -g`. Entre as
classes, os dados do app foram limpos e a permissão de notificações foi
concedida no AVD. Cada classe rodou com o comando abaixo, usando o nome
completo da classe em `CLASSE`.

```bash
adb -s emulator-5560 shell am instrument -w -r -e class CLASSE com.example.myapplication.test/androidx.test.runner.AndroidJUnitRunner
```

- `GeneratedFlashcardsUiTest` cobriu carregamento, vazio, erro e nova
  tentativa no editor e na avaliação. Verificou a revelação da resposta,
  a dificuldade final e a conclusão. Também confirmou que a seleção vazia
  desabilita o salvamento e que somente os dois escolhidos reaparecem no
  SQLite e na fila após reabrir o banco. Um gatilho abortou a inserção do
  segundo evento, revertendo ambos os cartões e preservando a fila anterior.
  A nova tentativa confirmou o lote e o reenvio dos mesmos UUIDs preservou
  a fila.
- `GeneratedFlashcardCollectionUiTest` abriu o editor pela navegação do
  app, editou um cartão, recriou a Activity e cancelou. A reabertura
  confirmou a coleção anterior e os mesmos eventos na fila.
- `FlashcardOfflineUiTest` e `ManualStudyOfflineE2eTest` passaram.
  A regressão cobriu criação e edição manual de flashcards, registro manual
  de estudo, nova tentativa após falha, histórico e revisão offline.

Os ensaios preliminares expuseram dois erros de compilação nas novas telas e
uma incompatibilidade do harness Compose com `InputManager.getInstance` na
API 37. A execução final usou `ActivityScenario` e o auxiliar de acessibilidade
já usado no projeto. Evidências em
`study-app-ui-android/app/build/reports/t19/` e
`study-app-ui-android/app/build/reports/lint-results-debug.html`.
`git diff --check` passou.

A validação foi local, com dados sintéticos e custo de R$ 0. A mudança
reutiliza o protocolo de sincronização da T18 e a validação específica da
T19 ficou no Android e no SQLite. A geração real e a integração com API
ficam nas T20 e T21. Nenhum serviço externo foi ativado.

**T19 concluída.** A próxima tarefa recomendada é a T20, geração real e
controle de cotas no backend, mediante autorização.

## Revisão corretiva de T15–T19

Em 2026-12-01, o usuário autorizou corrigir os pontos encontrados na revisão
das alterações. A correção não iniciou a T20 nem mudou os contratos públicos.

- A normalização de assunto, pergunta e resposta foi centralizada em
  `StoredFlashcard`, mantendo REST e sincronização consistentes ao remover
  espaços externos antes da persistência.
- O teste PostgreSQL de integração passou a enviar espaços externos pelo sync
  e conferir o cartão normalizado pelo CRUD.
- O bloco condicional de serialização foi ajustado às convenções de formatação.
- A alteração local de `.idea/workspace.xml`, sem relação com as tarefas, foi
  removida do conjunto de mudanças.

Validação: `JAVA_HOME=/home/luan/.jdks/openjdk-25.0.2 mvn test` recompilou o
backend e executou 18 testes com sucesso. O teste `FlashcardPostgresIT` foi
ampliado, mas não foi executado nesta revisão porque as variáveis do PostgreSQL
temporário não estavam configuradas. `git diff --check` passou. A tentativa
inicial com o runtime Java do sistema falhou antes da compilação porque ele não
inclui `javac`; a repetição com o JDK completo passou.

## T20 — geração de flashcards com Gemini Free

Em 2026-12-01, o usuário autorizou implementar a T20 e condicionou a geração
real ao acesso autorizado. As dependências T12 e T17 estavam concluídas.
A rota autenticada ainda gerava três sugestões fixas. A mudança substituiu
esse comportamento e preservou o CRUD, a sincronização e as alterações locais
anteriores à tarefa.

**Implementação.** `FlashcardController` encaminha a identidade do JWT e o
pedido validado em `ApiModels` ao `GeminiFlashcardGenerator`. O cliente usa
HTTPS, chave no cabeçalho e um único modelo. O prompt `flashcards-v1.txt`
fica separado do material enviado pelo usuário. `GeminiFlashcardResponse`
verifica a conclusão da resposta, lê JSON estrito e aplica os limites do CRUD
a cada sugestão. Respostas parciais, perguntas repetidas, campos inesperados
e dados fora dos limites são rejeitados integralmente.

`FlashcardGenerationQuota` limita a instância a dez tentativas em 24 horas e
cada conta a uma por minuto. São limites locais adotados para o teste pessoal.
O HTTP 429 do provedor suspende pedidos de todas as contas pelo prazo indicado.
`FlashcardGenerationException` e `ApiExceptionHandler` expõem a falha e o
tempo de espera sem repassar o corpo do provedor. A configuração em
`application.properties` mantém a integração desativada por padrão. O backend
não faz repetição automática nem tenta modelos ou serviços pagos.

**Avaliação do provedor.** O Gemini 3.1 Flash-Lite lista entrada e saída
gratuitas no Free. O Brasil é região atendida. É necessário verificar finalidade,
idade, nível Free, faturamento desvinculado e cotas efetivas do projeto antes
do ensaio. Os limites são por projeto e modelo. Entradas e saídas podem ser
usadas na melhoria dos produtos do Google e revistas por pessoas. O
[README do backend](../backend/README.md#geração-com-gemini-free-t20) registra
as condições, as fontes oficiais, o contrato e o procedimento do ensaio.

**Validação local.** No diretório `backend/`, com
`JAVA_HOME=/home/luan/.jdks/openjdk-25.0.2`:

- `mvn -o -Dtest=GeminiFlashcardGeneratorTest test` exercitou o gerador com
  HTTP em loopback e conteúdo sintético. A suíte final incluiu expiração
  durante o corpo da resposta, chamadas simultâneas, esgotamento local e
  remoto, recuperação após espera, indisponibilidade e JSON inválido.
  A contagem de POSTs confirmou uma única chamada na disputa da mesma conta.
- `mvn -o verify` passou com **39 testes**, todos executados sem falhas.
  Foram 20 casos do gerador, 12 de integração da API e 7 de limites de
  autenticação. Pela rota, `StudyApiIntegrationTest` verificou JWT, tipos,
  tamanhos, caracteres inválidos e a mensagem de geração desativada.
  O Maven gerou o JAR executável com o prompt v1. Relatórios em
  `backend/target/surefire-reports/`. A revisão do diff e
  `git diff --check` passaram.
- O backend não tem lint configurado. A geração não altera SQL nem envolve
  transações concorrentes de banco. O registro manual offline e o Android
  não foram alterados nesta tarefa.

**Estado após a primeira validação local: implementada — validação pendente.** O ambiente não dispunha de
`GEMINI_API_KEY` de teste nem de confirmação do projeto Free autorizado. A
consulta à documentação e os testes locais tiveram custo de R$ 0. Nenhum
serviço foi publicado ou ativado. `GeminiFreeLiveIT` foi compilado e ficou
fora da suíte automática. Falta executar uma geração sintética real pela rota
autenticada e registrar o resultado antes de concluir a T20. A próxima ação
recomendada é essa validação da própria T20.

### T20 — validação real e conclusão em 2026-12-01

O proprietário confirmou o nível Free do projeto de teste e autorizou uma
geração sintética. Em `backend/`, com JDK 25.0.2 e o gerador habilitado
apenas para o processo de teste, foi executado
`mvn -o -Dt20.live=true -Dtest=GeminiFreeLiveIT test`. A opção `-o` usa as
dependências Maven locais. O backend enviou o pedido por HTTPS ao modelo
`gemini-3.1-flash-lite` com o prompt `flashcards-v1.txt`.

- A conta sintética autenticada enviou o fato “No catálogo fictício, Lumera tem
  sete luas”. A rota retornou HTTP 200 com uma lista JSON de um a três cartões
  validada pelo backend. O teste confirmou a referência a Lumera e à quantidade
  de luas. Em seguida, a consulta da coleção da mesma conta retornou HTTP 200 e
  uma lista vazia no H2 isolado.
- O Surefire registrou **1 teste executado, 0 falhas, 0 erros e 0 ignorados** em
  `backend/target/surefire-reports/TEST-com.studyapp.backend.GeminiFreeLiveIT.xml`.
  Essa evidência complementa os 39 testes locais já registrados.
- A cópia temporária da chave foi removida. O ensaio usou o projeto Free
  confirmado pelo proprietário, sem publicação, ativação de faturamento ou
  fallback pago. Nesta etapa, apenas `docs/PROGRESS.md` foi atualizado.

**T20 concluída.** A próxima tarefa recomendada é a T21, mediante aprovação.

## T21 — geração autenticada por assunto ou texto no Android

Em 2026-12-01, o usuário autorizou a T21. A T19 já oferecia o editor e a
gravação atômica no SQLite, e a T20 já fornecia a rota autenticada e a
evidência de uma geração real. O caminho da coleção ainda oferecia somente
cartões de exemplo.

- Em **Assuntos → Flashcards → Gerar flashcards**, o usuário autenticado
  informa um assunto e pode colar até 2.000 caracteres de texto. A tela
  informa o envio ao Gemini Free. O cliente envia somente os dois campos
  preenchidos no formulário, usando lista de resumos vazia para assunto
  ou uma entrada para texto. A demonstração local continua disponível.
- `StudyApp`, `AppNavigation`, `StoredFlashcardsScreen` e
  `FlashcardGenerationScreen` ligam o formulário e o editor ao repositório
  da conta ativa. O editor reutiliza a seleção, a edição e o salvamento da
  T19. O SQLite mantém os selecionados e a fila de sincronização.
- `StudyApiClient` chama `POST /api/flashcards/generate` com o token da
  sessão e valida a lista de sugestões. `RemoteFlashcardGenerator` usa a
  sessão cifrada, trata uma renovação após HTTP 401 e aplica o prazo de
  `Retry-After` após HTTP 429. `FlashcardGenerationContent` mantém a
  mensagem e a espera ao recriar a Activity. Uma resposta interrompida
  pode ser solicitada novamente pelo usuário.
- `RemoteFlashcardGenerationUiTest` e `FlashcardAndroidHttpsIT` exercitam
  a navegação do app, o contrato do Spring Boot e a coleção sincronizada
  com PostgreSQL. O gerador recebe respostas sintéticas sob controle do
  teste. O certificado é confiado apenas pela cópia descartável do APK.

### Comandos de validação

No diretório `study-app-ui-android/`, com JDK 25.0.2:

```bash
./gradlew --offline --max-workers=2 :app:assembleDebug :app:assembleDebugAndroidTest \
  :app:testDebugUnitTest :app:lintDebug :app:assembleRelease
```

Para o ensaio HTTPS, foi usado um AVD API 37 descartável e uma base PostgreSQL
18.6 nova. Em uma cópia temporária do Android, o manifesto de debug recebeu
uma configuração de rede que confia no certificado de teste apenas para
`localhost`. Os dois APKs de debug foram montados com
`-PstudyAppApiBaseUrl=https://localhost:18443`, instalados com
`adb -s "$SERIAL" install -r -g` e conectados com
`adb -s "$SERIAL" reverse tcp:18443 tcp:18443`. O backend só escutou em
loopback. O teste preparou uma conta verificada sintética e invocou a
instrumentação. No diretório `backend/`, usando um PKCS#12 para o certificado
de teste e a URL da base descartável:

```bash
mvn -o -Dt21.https=true -Dt21.emulator="$SERIAL" -Dt21.adb="$ADB" \
  -Dserver.address=127.0.0.1 -Dserver.port=18443 \
  -Dserver.ssl.key-store="file:$KEYSTORE" -Dserver.ssl.key-store-type=PKCS12 \
  -Dserver.ssl.key-store-password="$TLS_TEST_PASSWORD" \
  -Dspring.datasource.url="$TEST_DATABASE_URL" -Dspring.datasource.username="$TEST_DATABASE_USER" \
  -Dtest=FlashcardAndroidHttpsIT test
```

Para os cenários offline, o AVD ficou em modo avião, com Wi-Fi e dados móveis
desativados. O comando `adb -s "$SERIAL" shell am instrument -w -r -e class`
usou cada uma das classes listadas no resultado, com o pacote
`com.example.myapplication` e o runner
`com.example.myapplication.test/androidx.test.runner.AndroidJUnitRunner`.

### Resultados e pendência

- O ensaio HTTPS passou no Android e no Spring Boot. A primeira resposta
  truncada produziu o aviso de conexão. A nova tentativa recebeu HTTP 429
  com `Retry-After`. O botão ficou desabilitado durante a espera e recriar
  a Activity preservou o aviso. O teste verificou a lista vazia no pedido
  por assunto, o texto no segundo pedido e a identidade autenticada em ambos.
- A instrumentação editou um cartão, desmarcou uma sugestão em cada lote e
  reabriu a coleção.
  Exatamente os dois cartões escolhidos ficaram na partição da conta no
  SQLite e chegaram ao PostgreSQL 18.6, incluindo a resposta editada.
- Passaram os builds debug, de instrumentação e release sem assinatura.
  Os **11 testes unitários Android** passaram. O lint terminou com 0 erros,
  96 avisos e 2 sugestões, os mesmos totais da T19.
- Passaram os **6 testes instrumentados offline** de
  `GeneratedFlashcardsUiTest`, `GeneratedFlashcardCollectionUiTest`,
  `FlashcardOfflineUiTest` e `ManualStudyOfflineE2eTest`. Eles cobriram o editor,
  a demonstração, a criação manual de cartão e a reabertura do estudo e da
  revisão registrados offline.
- `mvn -o verify` passou com 39 testes. O teste
  `FlashcardAndroidHttpsIT` passou separadamente e executou um caso na API
  e um no emulador. Uma expressão regular inválida na primeira compilação
  do teste foi corrigida antes da execução. O teste final reduziu os logs
  HTTP para evitar registrar credenciais sintéticas.

`git diff --check` passou. As evidências estão em
`study-app-ui-android/app/build/reports/t21/` e
`backend/target/surefire-reports/`. O AVD, a instância PostgreSQL e o
servidor HTTPS temporários foram encerrados.

**Estado após o ensaio controlado: implementada — validação pendente.** A integração HTTPS e o fluxo
offline-first foram validados no ambiente isolado com respostas controladas.
A próxima ação recomendada é validar a T21 pelo Android com o Gemini Free
real, usando uma credencial de teste autorizada configurada exclusivamente
no backend. A T20 já registra uma chamada real separada e a respectiva
autorização. A T21 teve custo de R$ 0 e não publicou serviços. A T22
continua pendente de aprovação.

Em 2026-12-01, o usuário autorizou reutilizar a credencial de teste da T20
para a validação real da T21. A cópia temporária registrada na T20 já havia
sido removida, e a variável `GEMINI_API_KEY` estava ausente no ambiente
atual. O ensaio real aguarda a disponibilização da mesma credencial ao
processo local do backend.

### T21 — validação real e conclusão em 2026-12-01

O usuário disponibilizou novamente a credencial do projeto Gemini Free
autorizado. A chave foi lida como `GEMINI_API_KEY` exclusivamente no processo
de teste do backend, com `GEMINI_FREE_ENABLED=true`. O arquivo indicado ficou
com permissões `0600`.

- O ensaio usou um AVD API 37, uma conta sintética, Spring Boot em HTTPS
  local e PostgreSQL 18.6 descartável. Cópias temporárias da instrumentação
  e do teste de integração usaram o gerador real. O código de produção
  permaneceu idêntico ao já validado.
- O Android gerou pelo assunto **Órbitas**, abriu o editor e sincronizou
  um cartão selecionado. O pedido seguinte encontrou o limite por conta e
  exibiu o aviso com **Tentar novamente** desabilitado. A primeira execução
  parou na checagem da tela logo após acionar a nova tentativa.
- A execução seguinte, após mais de um minuto, preservou a mesma base e
  retomou apenas a geração por texto. O editor recebeu sugestões com
  referência a **Lumera**, do texto sintético. Fechar e abrir o app mostrou
  apenas os dois cartões escolhidos. O PostgreSQL confirmou uma linha para
  cada assunto na conta de teste.
- Passaram `./gradlew --offline --max-workers=2 -PstudyAppApiBaseUrl=https://localhost:18443 :app:assembleDebug :app:assembleDebugAndroidTest`
  e, nas cópias de teste, `mvn -B -o -Dt21.live=true -Dtest=FlashcardAndroidLiveIT test`,
  com os parâmetros de HTTPS, PostgreSQL e AVD descritos acima. O teste final
  executou **1 caso Spring Boot e 1 instrumentado**, ambos com sucesso.
  `git diff --check` passou. Evidências em
  `study-app-ui-android/app/build/reports/t21/live-https-text.txt` e
  `live-surefire.xml`. A chave está ausente dos relatórios.

**T21 concluída.** A validação usou o projeto Free autorizado, com dados
sintéticos, custo de R$ 0 e infraestrutura local descartável. A próxima
tarefa recomendada é a T22, mediante aprovação.

## T22 — e-mail transacional pessoal com Resend Free

Em 2026-12-02, o usuário autorizou implementar a T22 e condicionou o envio
real à conta e ao destinatário autorizados. As alterações preexistentes
foram preservadas. A documentação oficial confirmou a elegibilidade do
Resend Free para o ensaio pessoal, a ausência de exigência de dados de
cobrança, as cotas de 100 e-mails por dia UTC e 3.000 por mês e o limite
inicial de 10 requisições por segundo por equipe. `onboarding@resend.dev`
só entrega ao endereço associado à conta Resend. O domínio de teste e a
porta HTTPS 443 permitem o ensaio sem aquisição de domínio e são
compatíveis com as restrições de saída da hospedagem proposta. As fontes,
a retenção de conteúdo e os pré-requisitos da conta estão documentados no
[README do backend](../backend/README.md#e-mail-pessoal-com-resend-free-t22).

- `AccountEmailSender`, `AccountEmailMessage`, `SmtpAccountEmailSender` e
  `ResendAccountEmailSender` mantêm os textos e os fluxos existentes. A
  seleção em `application.properties` usa Resend exclusivamente quando
  habilitado e restringe o destinatário ao endereço de teste configurado.
  O cliente envia JSON por HTTPS, autentica no cabeçalho, limita o tamanho
  e o prazo da resposta e verifica a confirmação do provedor.
- `ResendEmailQuota`, `AuthenticationService` e `ApiExceptionHandler`
  aplicam até dez tentativas por dia UTC por instância e pausam após
  HTTP 429 do provedor. O estado fica em memória. Uma pausa estabelecida
  retorna HTTP 429 e `Retry-After` antes de consultar o endereço. A
  solicitação que encontra a falha preserva sua resposta condicional e
  reverte a emissão. O transporte não tenta outra opção de envio.
- O [ADR offline-first](architecture/0001-offline-first-and-user-data.md)
  registra a seleção de transporte e a exigência de provar acesso ao
  endereço. O Android e o fluxo de registro manual offline ficaram fora
  do diff. O backend não tem tarefa de lint configurada.

### Validação local

Em `backend/`, com JDK 25.0.2 e dados sintéticos:

- Antes da alteração, `mvn -B -o -Dtest=AuthenticationRateLimitTest test`
  passou com **7 testes** do contrato de autenticação existente.
- `mvn -B -o verify` passou com **51 testes** e gerou o JAR executável.
  `ResendAccountEmailSenderTest` usou um provedor em loopback com TLS e
  certificado descartável. Verificou cadastro, cooldown, reenvio,
  verificação, recuperação, uso único, rejeição de outro destinatário,
  falhas HTTP 403 e 503, rollback, HTTP 429, resposta incompleta, tamanho
  máximo, ausência de redirecionamento e timeout durante o corpo da
  resposta. `ResendEmailQuotaTest` cobriu reservas simultâneas, pausa por
  cota diária e mensal e retomada após o prazo.
- `./scripts/test-postgres-summary.sh ResendAccountEmailSenderTest,AuthenticationRateLimitTest`
  passou com **12 testes** em PostgreSQL 18.6 real e descartável. Confirmou
  a reversão do cadastro e a preservação do código de recuperação anterior
  quando a emissão seguinte falha. A instância temporária foi encerrada.
- O JAR iniciou em loopback com HTTPS e PostgreSQL descartável usando
  `java -jar`, configuração Resend sintética e `curl --cacert`. O cadastro
  de um endereço fora da lista retornou HTTP 201 condicional e a tentativa
  de login retornou HTTP 401. A instância local foi encerrada.
- A primeira execução focada expôs que a limpeza entre cenários tentava
  excluir a conta antes das sessões. O teste passou a usar a exclusão pelo
  repositório existente. As duas execuções finais passaram.
  `git diff --check` passou. Evidências em `backend/target/surefire-reports/`.

**Estado após os testes locais: implementada — validação pendente.** O
titular ainda preparava a conta e a chave de envio do Resend. A validação
local teve custo de R$ 0.

### Entrega real e conclusão da T22 em 2026-12-02

O titular confirmou o plano Free, a ausência de forma de pagamento e de
cobrança por excedentes, e autorizou três mensagens ao endereço salvo. A
chave de envio foi lida de um arquivo com permissão `0600` e passou ao
processo local do backend por variável de ambiente.

- O lançador temporário `bash launch.sh "$ARQUIVO_DE_CREDENCIAIS"` iniciou
  o JAR com JDK 25.0.2, HTTPS em loopback e PostgreSQL 18.6 descartável.
  `curl --cacert` confirmou a resposta HTTP 401 na rota protegida. O
  backend enviou as mensagens ao Resend por HTTPS.
- O roteiro `python3 confirm.py --iniciar` cadastrou a conta de teste
  (HTTP 201) e confirmou a rejeição do login antes da verificação (HTTP
  403). No terminal, `python3 confirm.py` confirmou o recebimento na
  caixa postal do e-mail de cadastro e dos e-mails de reenvio e de
  recuperação. Os códigos recebidos nas duas últimas mensagens concluíram
  a verificação e a redefinição de senha (HTTP 200 nas duas operações).
- A API rejeitou a reutilização dos dois códigos (HTTP 400) e a senha
  anterior (HTTP 401). O login com a nova senha criou sessão (HTTP 200).
  A evidência em `backend/target/t22/resend-free-live.log` registra apenas
  os estados HTTP e as confirmações do destinatário.
- O HTTPS local e a instância PostgreSQL foram encerrados e a base
  descartável foi removida. O ensaio teve custo de R$ 0, sem publicação
  de serviços. A fase real atualizou apenas este registro de progresso.

**T22 concluída.** A próxima tarefa recomendada é a T23, mediante aprovação.

## T23 — configuração de deploy e recuperação

Em 2026-12-02, o usuário autorizou a melhoria T23. T09, T12, T13 e T22
estavam concluídas. Durante a execução, autorizou especificamente publicar
uma instância de teste no Render Free e um PostgreSQL no Neon Free e
confirmou as duas contas sem forma de pagamento, faturamento ou recarga.
As alterações de tarefas anteriores foram preservadas.

- `render.yaml`, `backend/Dockerfile`, `backend/.dockerignore` e
  `application-render.properties` preparam um serviço Free, com deploy
  manual, imagens Java 25 fixadas por digest, JWT gerado pelo provedor e
  credenciais injetadas em execução. O perfil usa HTTPS no ingresso do
  Render, IP de origem encaminhado pelo ingresso e TLS com verificação de
  identidade no PostgreSQL direto. O heap, as threads e o pool foram
  dimensionados para o ensaio pessoal.
- `HealthController`, `SecurityConfiguration` e `StudyApiIntegrationTest`
  expõem e verificam a prontidão pública em `GET /health`. A leitura
  autenticada de dados verifica a disponibilidade efetiva do banco.
- O README do backend aponta para o [roteiro da T23](operations/T23.md),
  com variáveis, cotas, migrações Flyway V1–V5, backup cifrado,
  restauração, reinício, redeploy, acesso fora do PC e primeira chamada
  após suspensão. As migrações e o protocolo de sync existentes foram reutilizados.

### Verificações locais

| Comando ou ensaio | Resultado |
| --- | --- |
| `mvn -B -o verify` em `backend/`, com `JAVA_HOME` no JDK 25.0.2 | 52 testes aprovados e JAR executável gerado. Inclui prontidão 200/503, corpo vazio e proteção da rota de dados. |
| `./scripts/test-postgres-summary.sh 'MigrationPostgresIT,SyncConcurrencyPostgresIT,AuthenticationRateLimitTest'` | 20 testes aprovados com PostgreSQL 18.6 real. A suíte de migração verificou bancos novos, legado, rollback, dump, restauração, integridade e cursor. |
| `./scripts/test-postgres-summary.sh MigrationPostgresIT` com servidor 17.12 | 6 testes aprovados na versão principal recomendada para o Neon. O Flyway atual também executou no 18.6, com aviso de que a versão oficialmente testada vai até 17. |
| `buildah bud --isolation rootless --network host -t localhost/studyapp-t23 backend` com armazenamento temporário | Build das duas etapas a partir do Dockerfile, sem publicação da imagem. Inspeção confirmou o entrypoint e UID/GID 10001. |
| `hadolint backend/Dockerfile`, validação local de `render.yaml` contra o [esquema oficial](https://render.com/schema/render.yaml.json), `bash -n` nos blocos do roteiro e `git diff --check` | Aprovados. O projeto Maven não define lint Java. |

O ensaio com `systemd-run --user --scope -p MemoryMax=512M` e `bwrap`
executou o JRE e o JAR extraídos da imagem, como UID 10001, com sistema de
arquivos somente leitura, temporários novos por processo e perfil `render`.
O cluster PostgreSQL 18.6, o backend e as chaves de teste eram descartáveis.
A API escutou somente em loopback. Usou certificado local confiável para
HTTPS e TLS com verificação completa para JDBC. A tentativa de usar um host
diferente do nome no certificado impediu a inicialização.

A API aplicou V1–V5. Uma conta sintética autenticou e gravou estudo,
revisão e cartão. Reiniciar o banco e a API e depois substituir novamente
o processo com a mesma imagem preservou IDs, conteúdo, sessão e cursor.
Após 88 s o pool chegou a zero conexões, mesmo recebendo sondas de saúde.
As duas sequências seguintes de quatro leituras autenticadas levaram
71 ms e 53 ms no total, respectivamente. Esses tempos medem reconexão
local. A suspensão e a latência dos provedores aguardam o ensaio remoto.

Com os escritores parados, `pg_dump -Fc | gpg --symmetric` gerou o
arquivo cifrado. `createdb --template=template0` criou a base isolada e
`gpg --decrypt | pg_restore --single-transaction --no-owner --no-acl`
restaurou o conteúdo. A API reabriu a cópia, devolveu os mesmos dados e
eventos e gravou outro cartão. Só o cursor da cópia avançou. As instâncias
foram encerradas. Evidências resumidas em `backend/target/t23/`.

O primeiro Maven usou um compilador incompatível. Selecionar o JDK completo
resolveu. O build local usou Buildah rootless porque Docker estava ausente.
No ensaio HTTPS foram corrigidos o ponto de montagem temporário e a extensão
de uso da chave na CA de teste. A execução final usou verificação estrita.
O fluxo Android de registro manual offline ficou fora das alterações e seu
teste instrumentado não foi executado nesta tarefa.

**Estado: implementada — validação pendente.** Custo de R$ 0. A sessão
ainda não tinha conexão autenticada com Render ou Neon. Foram oferecidas
as conexões e a alternativa de disponibilizar credenciais em arquivo
privado fora do Git. Não houve criação de recursos nem publicação. A
próxima ação é retomar a própria T23 com esse acesso, publicar a revisão
testada e registrar HTTPS com o PC desligado, persistência após reinício
e redeploy, restauração da base remota em destino isolado e primeira
chamada após inatividade. A T24 continua pendente.

### T23 — publicação no Render Free e no Neon Free em 2026-12-02

O titular forneceu as credenciais em arquivo local privado e autorizou
publicar o código de produção na branch pública `t23-deploy`. Uma
worktree separada recebeu os arquivos necessários ao build. O comando
`git push origin HEAD:refs/heads/t23-deploy` publicou a revisão
`40f66812c50ada0b096b2b497f852b75cce2929d`. O envio preservou a
`main` e as alterações locais do Android. [Revisão publicada](https://github.com/luanb2001/study-app/commit/40f66812c50ada0b096b2b497f852b75cce2929d)

- As APIs de gerenciamento autenticaram ambas as chaves. O Neon confirmou
  a organização Free. `POST /projects` criou o projeto isolado
  `study-app-t23` com PostgreSQL 17.12 em Virgínia, compute de 0,25 CU e
  suspensão automática. O primeiro acesso usou o perfil `render` com o JAR
  em loopback, conectado ao Neon. O Flyway aplicou V1–V5 no banco vazio.
  O cliente `psql` com `PGSSLMODE=verify-full` confirmou TLS 1.3.
- `POST /services` criou uma instância Docker do tipo web em Virgínia,
  plano `free`, com deploy automático desativado, JWT gerado pelo Render,
  credenciais de banco no ambiente e sonda `/health`. Gemini e Resend
  ficaram desativados. A aplicação publicada respondeu 301 de HTTP para
  HTTPS, 200 com corpo vazio na sonda e 401 ao ler estudos sem sessão.
  Com a conta sintética, o login retornou 200 e o cadastro de um cartão
  pelo serviço público retornou 201. [API de teste](https://study-app-api-t23.onrender.com/health)
- O backup do primeiro conjunto sintético incluiu um estudo, uma revisão,
  um cartão e o histórico de sincronização. `pg_dump -Fc --no-owner --no-acl`
  alimentou o GnuPG com AES-256. A frase de recuperação ficou em arquivo
  privado separado. `createdb --template=template0` criou uma base vazia
  no mesmo projeto Neon e `pg_restore --single-transaction --exit-on-error`
  restaurou o arquivo decifrado por pipe. As contagens e resumos do
  conteúdo das 12 tabelas coincidiram. Um processo local da API leu a
  cópia com autenticação, gravou outro cartão e avançou apenas o cursor
  dessa base. A conexão dos clientes PostgreSQL usou verificação completa
  do certificado e do nome do servidor.
- `POST /services/{id}/restart` e a consulta a `/instances` confirmaram
  a substituição da instância inicial. Depois, `POST /services/{id}/deploys`
  iniciou um novo build da mesma revisão, que atingiu o estado `live`.
  A comparação autenticada após cada operação preservou um estudo, uma
  revisão, dois cartões e o mesmo histórico de sync com seu cursor.
  A janela de inatividade começou às 15h33 de Brasília.
- Após 16 minutos sem tráfego, a API de gerenciamento do Neon mostrou o
  compute em estado `idle` e o Render listou zero instâncias. A primeira
  requisição externa a `GET /health` retornou HTTP 200 com corpo vazio
  em 83,667 s. A segunda levou 0,611 s. A leitura autenticada confirmou
  os mesmos dados e cursor. O maior valor de memória amostrado naquele
  ensaio foi 183,5 MB, com limite de 512 MB na instância Free. A espera
  inicial observada supera o timeout de leitura comum de 20 s do Android.

O titular desligou o PC e mudou o Android físico para dados móveis. Entre
20h27min09s e 20h27min13s, horário de Brasília, o aparelho registrou
transporte celular, HTTP 200 em `GET /health`, na renovação do token e na
leitura autenticada de `GET /api/studies`. A resposta continha o ID do
estudo esperado. O logout retornou HTTP 200 e o script removeu os arquivos
de sessão temporários. O comando `adb shell cat` recuperou o resultado
após reconectar. O identificador de boot mudou, e o PC voltou a ligar
às 20h32min18s, depois da leitura. Evidência em
`backend/target/t23/celular.json`.

**Estado: concluída.** A validação usou uma conta sintética nas instâncias
Free do Render e do Neon, com custo de R$ 0. A T24 é a próxima tarefa,
mediante aprovação.

## T24 — release Android pessoal

Em 2026-12-02 o titular autorizou a T24. T16, T21 e T23 estavam concluídas.
O titular também autorizou ativar Resend Free e Gemini Free na API de teste
e fazer o redeploy. Confirmou os planos sem faturamento ou recarga. A consulta
à API de gerenciamento do Render confirmou o serviço existente no plano Free.

**Artefato.** `app/build/outputs/t24/study-app-1.0-personal.apk`, a partir da
árvore de trabalho local com as alterações Android anteriores. Versão 1.0
(código 1), pacote `com.example.myapplication.personal`, minSdk 26, targetSdk
37. O pacote separado preservou a instalação debug no telefone. O ajuste em
`app/build.gradle.kts` configura a URL real por padrão e valida HTTPS ao
gerar o BuildConfig de release. O manifesto dá à instalação pessoal o nome
**Study App (teste)**. A chave PKCS12 de teste permanece fora do repositório.

- SHA-256 do APK: `289bd0b3b8f0109c68deee72352aebcdfd09644c855657411827e0f1dd214729`.
- SHA-256 do certificado: `3cb0cea7df1e70730617a4527baa0bb122b03ac3847bf926af5bac9be231a797`.
- `zipalign -c -P 16 4` aprovado. `apksigner verify --verbose --print-certs`
  confirmou v2 e v3. `aapt dump badging` confirmou pacote e versão. O DEX
  contém `https://study-app-api-t23.onrender.com`. A sonda HTTPS respondeu
  HTTP 200 com corpo vazio. `adb install` e `dumpsys package` confirmaram
  o mesmo APK 1.0 (1) em um Galaxy S23 e dois emuladores independentes API 37.
- Build com JDK 25.0.2, `./gradlew --offline --no-configuration-cache
  -PstudyAppPersonalInstall=true :app:testDebugUnitTest :app:assembleDebug
  :app:assembleDebugAndroidTest :app:assembleRelease :app:lintDebug
  :app:lintRelease` aprovado. Reexecução de `:app:testDebugUnitTest --rerun`
  com 11 testes aprovados. Lint debug com 0 erros, 96 avisos e 2 sugestões.
  Lint release com 0 erros, 95 avisos e 2 sugestões. O ensaio negativo com
  `-PstudyAppApiBaseUrl=http://example.test :app:generateReleaseBuildConfig`
  falhou com a mensagem esperada de HTTPS obrigatório.
- Com `adb shell am instrument -w -r -e class`, o debug isolado passou em
  `ManualStudyOfflineE2eTest` (1 teste) e `TrialExpiryWorkerTest` (3 testes).
  As tentativas iniciais do teste manual encontraram timeout de inicialização,
  espera pela interface e o diálogo de notificações depois de limpar os dados.
  A execução final usou o emulador inicializado, modo avião e a permissão de
  notificações concedida. Verificou gravação, rollback, reabertura, SQLite,
  revisão e as duas operações na fila.
- No **release**, A iniciou offline com relógio em 01/11, salvou
  `T24-Lumera` com resumo, uma sessão e 25 minutos. Após `am force-stop` e
  reabertura, a tela mostrou um registro, o resumo e duas operações pendentes.
  O calendário exibiu a revisão em 02/11. Restaurar o relógio para 02/12 e
  reabrir ainda offline exibiu o bloqueio de fim do trial e a mensagem de
  preservação. Os relógios do telefone e de B permaneceram na data real.

[Roteiro de assinatura, instalação e aceite](operations/T24.md).

**Integrações no serviço publicado.** Em 02/12, a API do Render atualizou
individualmente as cinco variáveis de Resend e Gemini. Um redeploy da imagem
existente (`deployMode=deploy_only`) chegou a `live` na mesma revisão
`40f66812c50ada0b096b2b497f852b75cce2929d`. A sonda voltou a 200 com
corpo vazio. O cadastro pela instalação A abriu a tela de verificação.
Em 03/12 o titular informou que o código havia expirado e solicitou o
reenvio. A primeira chamada excedeu 40 s durante a retomada da instância.
A sonda levou 61,49 s e a nova chamada a `POST /api/auth/resend-verification`
retornou HTTP 200 às 09h00 de Brasília.

**Execução autenticada em 03/12.** O titular recebeu o novo código pelo
Resend. A API publicada aceitou `POST /api/auth/verify-email` com HTTP
200. A verificação após o reenvio foi feita pela API HTTPS. O cadastro,
o login nas duas instalações, o vínculo, o estudo e a geração foram
exercitados pela interface do APK.

| Caso | Resultado de execução |
| --- | --- |
| Vínculo após o fim do trial | A autenticou com a data real, preservou `T24-Lumera` e publicou o estudo e a revisão. Em B, o mesmo login recuperou o resumo original. |
| Estudo autenticado offline e sync inversa | Com ausência de rede padrão confirmada em B, a interface salvou `T24-Estudo-B` e o exibiu após reabrir. Ao reconectar B, o estudo chegou a A. `GET /api/studies` e `GET /api/reviews` mostraram dois estudos (25 e 20 min) e duas revisões (02/11 e 04/12). A segunda leitura após reabrir e sincronizar preservou IDs, conteúdo e contagens. |
| Geração real e leitura offline | Em A, o texto sintético sobre o planeta Lumera gerou uma sugestão com a resposta “O planeta Lumera possui duas luas.”. O APK salvou a seleção. `GET /api/flashcards` retornou um cartão. B o leu após sincronizar e novamente após fechar e reabrir sem rede. |
| Exclusão e fila de outra instalação | B ficou offline com um terceiro estudo e duas operações aguardando envio. Em A, o diálogo identificou o cadastro de teste. Após confirmar a senha, o APK exibiu “Conta excluída” e confirmou a limpeza local. Ao reconectar B, a sincronização levou à tela de reautenticação. Leitura e sync com o access token anterior, renovação com o refresh token anterior e login com a senha de teste retornaram HTTP 401, inclusive após B tentar sincronizar. |

**Evidências e limites.** O SHA-256 do `base.apk` instalado nos três
destinos coincidiu com o artefato assinado. As interações ponta a ponta
usaram os dois emuladores e a API pública com PostgreSQL real no Neon.
O telefone recebeu o APK ao lado da instalação debug. A T23 registra o
ensaio em dados móveis com o PC desligado. A T24 usou o PC para controlar
os emuladores. As evidências locais de build, instrumentação e respostas
sem credenciais estão em `app/build/outputs/t24/evidencias/`. A seção de
conectividade de `APP_RULES.md` agora aponta para o roteiro. Revisão dos
diffs da T24 e `git diff --check` aprovados.

**Estado: concluída.** A confirmação por e-mail, inicialmente pendente,
foi atendida em 03/12. Todos os casos solicitados na T24 foram executados.
As integrações seguem ativas no serviço de teste, em planos Free, com
orçamento de R$ 0 e sem fallback pago. A conta descartável foi excluída.
O APK está disponível para o teste pessoal do titular. Qualquer nova tarefa
depende de autorização própria.

### Revisão transversal após a T24

O titular solicitou revisar o diff aberto, incluindo arquivos novos do
Android, backend, testes, deploy e documentação. A revisão foi estática.
O estado das tarefas e os resultados de execução acima registram os
cenários já exercitados.

- **Exclusão (T16).** A limpeza local é registrada depois que o Android
  recebe HTTP 204. Se a resposta se perder depois do commit remoto, o
  Android não grava a limpeza pendente. Um novo pedido pode receber 401
  porque a conta e suas sessões já foram removidas. O ensaio da T24
  recebeu a resposta de sucesso e não cobriu essa falha parcial.
- **Camadas Android (T16, T18, T21).** A tela de conta abre SQLite,
  coordena vínculo e restaura Pomodoro. A inicialização do app também
  coordena o vínculo. O cliente no pacote remoto de conta ganhou o
  transporte de geração de flashcards. A revisão recomenda concentrar o
  vínculo na camada de dados e manter a integração de geração na feature
  de estudo, com reaproveitamento do transporte HTTP existente.
- **Camadas backend (T17, T18, T20).** O controller de flashcards conhece
  o provedor Gemini e o serviço leva status e cabeçalhos HTTP até a cota
  de geração. O sync gravou cartões pelo repositório de flashcards e
  concentrou leitura para conflito e exclusão no repositório geral de sync.
  SQL parametrizado e publicação transacional dos eventos foram preservados.
- **Convenções.** Há acessos implícitos a membro de companion object,
  nomes genéricos de dependências locais e blocos com espaçamento
  divergente. Os tipos internos pequenos localizados na revisão, como
  `Attempt`, `StrictTextDeserializer` e `ControlledGenerator`, se
  enquadram na exceção do projeto. O lint de release registrou o rótulo
  redundante na Activity.

`git status --short`, listagem de arquivos novos, inspeção do diff e
`git diff --check` foram usados na revisão. Não houve alteração funcional
nem nova execução de build ou testes. A próxima correção recomendada é
validar a perda da resposta de exclusão em ambiente isolado e tratar a
recuperação com autorização própria.

### Correções da revisão pós-T24

O titular autorizou corrigir os achados da revisão. Foram mantidos os IDs
T16, T17, T18, T20, T21 e T24 para rastrear as áreas envolvidas.

- **T16.** O Android registra um UUID de confirmação antes de pedir a
  exclusão. A migração V6 permite ao backend gravar somente o hash do
  UUID na mesma transação que apaga a conta. Ao voltar ao app ou tentar
  novamente, o cliente consulta a confirmação e retoma a limpeza local
  mesmo com as credenciais revogadas. Sem confirmação, os dados locais
  são preservados. A consulta tem limite por origem e o recibo
  no banco não contém identificadores da conta.
- **T16, T18 e T21.** `AccountDataLink` concentra o vínculo do SQLite e
  do Pomodoro. A tela de conta delega a conclusão da autenticação e a
  inicialização reaproveita o vínculo. `FlashcardApiClient` fica na
  feature de estudo e usa o mesmo transporte HTTP do cliente de conta.
- **T17, T18 e T20.** O controller delega geração ao serviço de
  flashcards. A API traduz falhas e espera de cota em status e cabeçalhos
  HTTP. As leituras para conflito e as exclusões de cartões também usam
  `FlashcardRepository`, com versões e eventos mantidos pela sincronização.
- **T24.** Foram ajustados nomes de dependências, qualificações de
  membros e espaçamento nos pontos revisados. A Activity passou a
  herdar o rótulo da aplicação.

No backend, `./scripts/test-postgres-summary.sh '*Test,AccountDeletionPostgresIT,MigrationPostgresIT,FlashcardPostgresIT'`
executou 67 testes aprovados, incluindo migrações, exclusão e sync de
cartões com PostgreSQL 18.6 real. `mvn -B -o -DskipTests package` gerou
o JAR após essa execução.

No Android, o Gradle com JDK 25.0.2 executou `:app:testDebugUnitTest`
(11 aprovados), `:app:assembleDebug`, `:app:assembleDebugAndroidTest`,
`:app:assembleRelease`, `:app:lintDebug` e `:app:lintRelease` com
`--offline --no-configuration-cache -PstudyAppPersonalInstall=true`.
Os dois relatórios de lint tiveram zero erros, com 96 avisos em debug e
95 em release. O aviso de rótulo redundante foi removido.

Em emulador API 37 descartável sem rede, `adb shell am instrument -w -r -e class`
executou seis testes aprovados. O registro manual passou com revisão D+1
e reabertura. Os três casos do worker de trial passaram. A criação e a
edição de cartão offline sobreviveram à reabertura. O teste de exclusão
derrubou a conexão antes da resposta, simulou a confirmação indisponível
e verificou que uma nova instância do fluxo recupera o mesmo recibo,
remove a sessão e limpa o estudo e a fila só após receber HTTP 204.
`git diff --check` passou.

As correções foram validadas localmente, com custo de R$ 0. A ativação
em nuvem requer publicar o backend com V6 e distribuir um APK atualizado.
O deploy e o APK assinado do ensaio anterior da T24 continuam sendo a
versão usada naquele aceite.

## T25 — usabilidade da tela de conta

Em 2026-12-07, o usuário autorizou corrigir a legibilidade da autenticação
no tema escuro e manter o endereço visível durante a verificação do código.

- `AccountScreen` agora pinta toda a área, incluindo a região atrás das barras
  do sistema, com `MaterialTheme.colorScheme.background`. Os textos e campos
  existentes já usam as cores do tema Material 3.
- No modo de verificação, o campo de e-mail continua visível como referência,
  mas fica somente leitura para evitar trocar o destinatário após o envio do
  código. Nos demais modos, continua editável.
- Arquivos: `AccountScreen.kt`, `IMPLEMENTATION_PLAN.md` e `PROGRESS.md`.
- Revisão: `git diff --check` no escopo da tarefa passou. A checagem global
  apontou espaços em branco em alterações preexistentes em `gradlew.bat`, fora
  do escopo; esse arquivo foi preservado. Nenhum build ou teste foi executado.

**Estado: implementada — validação pendente.** O diff passou na checagem de
formatação; build e validação visual em aparelho/emulador continuam pendentes.
Os outros itens da lista de melhorias precisam de escopos próprios.

## T26 — estudo e navegação

Em 2026-12-07, o usuário autorizou implementar os ajustes de cold start,
teclado, responsividade do cronômetro e comportamento de retorno/troca de telas.

- O timeout padrão de leitura HTTP passou de 20 para 120 segundos, cobrindo a
  retomada de aproximadamente 84 segundos observada na T23. A geração de
  flashcards mantém seu timeout específico de 30 segundos. A gravação de
  estudos permanece local-first e o WorkManager já tenta novamente falhas
  transitórias de sincronização.
- As telas de início e agendamento aplicam `imePadding()` ao conteúdo rolável,
  deixando a área útil acompanhar o teclado ao editar duração, intervalo e
  quantidade de sessões.
- O assunto do Pomodoro fica em uma linha com reticências no cabeçalho; o
  nome completo continua usado no registro do estudo.
- Transições entre abas principais mantêm o movimento direcional. Rotas de
  formulários e detalhes usam fade quando não há uma direção de aba estável.
  A aba correspondente aos fluxos aninhados fica selecionada, e abrir/retomar
  Pomodoro retorna a uma entrada já existente quando disponível.
- Arquivos alterados: `StudyHttpClient.kt`, `StartStudyScreen.kt`,
  `ScheduleStudyScreen.kt`, `PomodoroScreen.kt`, `AppNavigation.kt`,
  `StudyApp.kt`, `IMPLEMENTATION_PLAN.md` e `PROGRESS.md`.
- Build, testes instrumentados e validação visual não foram executados.

**Estado: implementada — validação pendente.** Necessário conferir compilação,
campos com teclado aberto em aparelho/emulador e retorno entre abas com Pomodoro
ativo. A espera de até 120 segundos continua sujeita à duração real do cold
start do provedor; uma retomada mais longa ainda dependerá da nova tentativa
automática do WorkManager.

## T27 — flashcards de demonstração com dados do estudo

Em 2026-12-16, o usuário autorizou adequar os flashcards de demonstração aos
metadados locais do estudo, eliminando o assunto fixo.

- A demonstração aberta pelo plano de revisão agora recebe o assunto escolhido
  e consulta os registros locais desse assunto para montar os resumos usados
  pelo `FlashcardGenerator`.
- Na coleção de flashcards, **Gerar cartões de exemplo** pede um assunto já
  estudado. A geração usa os resumos desse assunto e mantém os cartões no fluxo
  local de edição/salvamento. Sem histórico de estudo, a ação fica desabilitada
  e a tela explica como habilitá-la.
- O gerador local usa os resumos fornecidos; sem resumo, a resposta orienta a
  revisar as anotações do assunto escolhido. A demonstração não altera a agenda
  de revisões nem envia dados ao servidor.
- Arquivos alterados: `AppNavigation.kt`, `StoredFlashcardsScreen.kt`,
  `MockFlashcardGenerator.kt`, `strings.xml`, `APP_RULES.md`,
  `IMPLEMENTATION_PLAN.md` e `PROGRESS.md`.
- Build, testes instrumentados e validação visual não foram executados.

**Estado: implementada — validação pendente.** Revisar compilação, navegação
com assuntos contendo espaços/caracteres especiais, seleção de histórico e
conteúdo dos cartões gerados antes de concluir.

## T28 — geração com metadados estruturados de estudo

Em 2026-12-16, o usuário autorizou usar os metadados salvos no estudo para
gerar flashcards reais com o Gemini Free e revisar as sugestões antes de salvar.

- A coleção de flashcards oferece **Gerar com estudos salvos** para contas
  autenticadas. O usuário escolhe o assunto, confere os registros e confirma
  explicitamente o envio. A tela informa que o backend e o Gemini Free recebem
  data, descrição, duração e sessões; o ID local não é enviado.
- A seleção inclui até 100 registros recentes com descrição e até 8.000
  caracteres somados. Registros sem descrição ficam fora por não fornecerem
  conteúdo para fundamentar cartões; a tela informa quando há omissões.
- O Android envia `subject` e `studies[]` a
  `/api/flashcards/generate-from-studies`. Cada item contém `date`,
  `description`, `durationMinutes` e `sessionCount`. A rota valida os limites
  antes de chamar o gerador. O modelo usa as descrições como fonte factual,
  prioriza datas recentes e usa duração/sessões apenas como contexto de
  abrangência e nível de detalhe. Cotas, timeout e validação da resposta
  existentes continuam ativos.
- Após consentir, a geração usa o backend autenticado e abre o editor existente
  para revisar, editar, remover e selecionar sugestões antes da gravação SQLite.
  O formulário manual e os exemplos locais continuam disponíveis.
- Arquivos alterados: `FlashcardGenerator.kt`, `FlashcardApiClient.kt`,
  `StoredFlashcardsScreen.kt`, `StudyMetadataFlashcardGenerationScreen.kt`,
  `AppNavigation.kt`, `strings.xml`, `ApiModels.java`, `FlashcardController.java`,
  `FlashcardService.java`, `GeminiFlashcardGenerator.java`,
  `flashcards-v1.txt`, `APP_RULES.md`, `backend/README.md`,
  `IMPLEMENTATION_PLAN.md` e `PROGRESS.md`.
- A primeira execução de `mvn test` identificou que a normalização de uma
  lista ausente no DTO manual aceitava uma requisição inválida. A normalização
  foi removida e o contrato anterior voltou a rejeitar a entrada com HTTP 400.
- `JAVA_HOME=/home/luan/.jdks/openjdk-25.0.2 mvn clean test` não pôde compilar
  porque esse caminho apontava a um runtime sem `javac`. Com o JDK Temurin 25.0.5,
  `mvn clean test` concluiu: 52 testes, 0 falhas, 0 erros.
- `./gradlew --no-daemon --no-configuration-cache :app:testDebugUnitTest
  :app:assembleDebug :app:lintDebug` concluiu com JDK Temurin 25.0.5: 11 testes
  unitários, APK debug compilado e lint com 0 erros, 106 avisos e 2 dicas. A
  seleção temporária do fornecedor Temurin no arquivo do daemon Gradle foi
  restaurada após o build. A lint reportou avisos existentes em outros pontos,
  incluindo `ModifierParameter` em `AppNavigation.kt`.
- `git diff --check` passou para os arquivos do escopo.

**Estado: implementada — validação local aprovada; publicação pendente.** A API
publicada ainda precisa receber o endpoint novo antes do uso na instalação
release. A implantação não foi feita nesta tarefa.

## T29 — fixar JDK completo para o daemon Gradle

Em 2026-12-16, o usuário relatou que a falha `jlink executable ... does not
exist` voltou ao sincronizar/compilar no Android Studio. A IDE selecionava o
runtime da extensão Java do VS Code, que não contém `jlink`.

- `gradle/gradle-daemon-jvm.properties` agora fixa versão 25 e fornecedor
  `ADOPTIUM`. O Gradle provisiona o Eclipse Temurin JDK completo, com `jlink`,
  em vez de depender do JDK/JRE selecionado pela IDE.
- `APP_RULES.md` registra o requisito e a causa do erro para evitar regressões.
- Validação sem `JAVA_HOME` manual: `./gradlew --no-daemon
  --no-configuration-cache :app:testDebugUnitTest :app:assembleDebug :app:lintDebug`.
  Resultado: BUILD SUCCESSFUL; as tarefas passaram e o teste unitário, APK e
  lint já estavam atualizados pelo build completo executado anteriormente.
- A configuração temporária usada para testar o fornecedor foi restaurada;
  a propriedade agora está versionada no arquivo do daemon.

**Estado: implementada e validada.** Android Studio deve sincronizar o projeto
e baixar o JDK completo na primeira execução, com acesso à rede.

### Correção em 2026-12-19

O erro `jlink ... does not exist` voltou no Android Studio. O Java embutido na
extensão Red Hat do VS Code também é Eclipse Adoptium 25 e tem `javac`, mas não
`jlink`. Ele atendia ao critério `ADOPTIUM`, e o Android Studio reaproveitava o
daemon iniciado com ele. O critério passou a `AMAZON` (Corretto), gerado por
`updateDaemonJvm` e provisionado pelo Gradle.

Iniciar o Gradle com o Java da extensão reproduziu a falha. Depois da troca,
`:app:assembleDebug --rerun-tasks` passou nas mesmas condições, com o daemon
antigo ainda ativo. O build pela interface do Android Studio não foi executado.

## T30 — integração Notion para embasar flashcards

Em 2026-12-17, o usuário autorizou integrar anotações do Notion à geração
estruturada da T28.

- O backend usa a conexão interna do Notion por `NOTION_API_TOKEN`, restringe
  todas as rotas à conta definida em `NOTION_ALLOWED_EMAIL` e aceita versão de
  API configurável em `NOTION_API_VERSION`. Nenhum segredo é colocado no APK.
- As rotas autenticadas `POST /api/notion/pages/search` e
  `POST /api/notion/pages/preview` permitem buscar títulos, escolher até cinco
  páginas e revisar o conteúdo antes do consentimento. O backend relê as páginas
  na geração e envia títulos/texto junto aos metadados T28; IDs e links ficam
  fora do conteúdo enviado ao Gemini.
- A leitura percorre blocos filhos e limita cada página a 500 blocos, 30
  requisições de filhos, quatro níveis e 5.000 caracteres; o total por pedido
  fica limitado a 12.000 caracteres. Anexos e comentários não são importados.
- `backend/README.md` e `APP_RULES.md` documentam criação da conexão, segredo,
  compartilhamento explícito de páginas, limites, privacidade e uso no editor.
- Testes incluem cabeçalhos/extração recursiva, autorização do proprietário,
  rotas autenticadas e confirmação de que IDs das páginas não seguem ao Gemini.
- `JAVA_HOME=/home/luan/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2
  mvn clean test`: 57 testes, 0 falhas e 0 erros. A execução usa o JDK Temurin
  provisionado pelo Gradle; o `javac` escolhido pelo ambiente padrão do Maven
  não aceitava `--release 25`.
- Após o ajuste do limite de caracteres das fontes Notion, a suíte focada
  `mvn -q -Dtest=GeminiFlashcardGeneratorTest,NotionApiClientTest,NotionServiceTest
  test` passou com 24 testes e 0 falhas/erros.
- `./gradlew --no-daemon --no-configuration-cache :app:testDebugUnitTest
  :app:assembleDebug :app:lintDebug`: BUILD SUCCESSFUL; 11 testes unitários,
  APK debug montado e lint com 0 erros, 107 avisos e 3 dicas.
- `git diff --check` nos arquivos de implementação e documentação T30 passou.
- A suíte usa servidor HTTP falso para o Notion e o Gemini; não prova acesso a
  um workspace real nem geração com páginas reais.

**Estado histórico: implementação interna validada localmente, depois substituída
pela decisão OAuth registrada na T31.** Não configurar `NOTION_API_TOKEN` nem
`NOTION_ALLOWED_EMAIL` para o modelo de produto atual. Consulte a T31 e o
documento de handoff antes de continuar a integração.

## T31 — OAuth do Notion com várias contas por usuário

Em 2026-12-19, o usuário esclareceu que cada pessoa do Study App deve poder
autorizar a própria conta Notion e, depois, informou que quer conectar várias
contas/workspaces Notion e escolher qual utilizar a cada geração de flashcards.
Essa decisão substitui o token interno único e a variável de e-mail permitido
da T30.

- Foi criado `docs/AI_HANDOFF_NOTION_MULTI_ACCOUNT.md` com o contexto funcional,
  decisões, arquitetura recomendada, configuração externa, estado do workspace e
  roteiro de testes para continuação em outro chat.
- A primeira tentativa, com uma conexão por usuário, foi reescrita. A migração V7
  ainda não tinha sido publicada e agora cria `notion_connections`, com ID próprio
  e várias linhas por usuário, e `notion_oauth_states`.

### Implementação

- Backend: conexões listadas, usadas e removidas sempre por usuário autenticado e
  ID da conexão; limite de dez por conta; `state` de uso único com dez minutos;
  tokens cifrados; no máximo uma renovação por pedido, com bloqueio da linha;
  revogação no Notion somente quando nenhuma outra conta usa a autorização.
- A resposta é 404 para conexão inexistente ou alheia, 409 quando é preciso
  reconectar e 503 quando o Notion ou a configuração está indisponível.
- Android: `NotionSourceSection` lista, conecta pelo navegador, acompanha o
  resultado por consulta autenticada, escolhe a conexão, busca, mostra a prévia e
  desconecta com confirmação. Trocar a conexão limpa as páginas escolhidas.
- `StudyHttpClient` passou a aceitar pedidos sem corpo. Gerações com páginas do
  Notion usam 120 segundos de espera.
- Removidos `NotionAccessDeniedException` e `NotionServiceTest`, específicos do
  token único da T30.

### Validação em 2026-12-19

- `mvn -o clean test` com Temurin 25 e H2: 67 testes, 0 falhas. Inclui 12 casos em
  `NotionOAuthIntegrationTest`: isolamento, cancelamento, expiração, repetição,
  renovação simultânea, desconexão, limite e exclusão da conta.
- `test-postgres-summary.sh` com PostgreSQL 18: 27 testes, 0 falhas, em
  `NotionOAuthIntegrationTest`, `MigrationPostgresIT`, `AccountDeletionPostgresIT`
  e `FlashcardPostgresIT`.
- `:app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest
  :app:lintDebug`: BUILD SUCCESSFUL; 11 testes unitários; lint com 0 erros,
  108 avisos e 2 dicas.
- Testes instrumentados executados em emulador temporário com Android 37, rede
  desativada e dados limpos por classe: 70 de 71 passaram, incluindo os três de
  `NotionConnectionsUiTest`.
- A falha era de `GeneratedFlashcardCollectionUiTest`, que esperava **Gerar cartões
  de exemplo** habilitado sem estudos registrados. O teste agora registra um estudo
  e escolhe o assunto. Ele passou em nova execução isolada no emulador; as outras
  classes, exceto `NotionConnectionsUiTest`, não foram repetidas depois disso.
- `git diff --check` só aponta os finais de linha de `gradlew.bat`, alterado antes
  da T31.

### Pendências e limitações

- Nenhum workspace real foi conectado. É preciso criar a integração pública,
  cadastrar os segredos e publicar; veja `backend/README.md`.
- O link OAuth vincula o Notion à conta Study App que o criou, mesmo se outra
  pessoa o aprovar. Excluir a conta não revoga o acesso no Notion.
- O handoff informa deploy automático após push, mas `render.yaml` define
  `autoDeployTrigger: "off"`. Confirmar no painel antes de publicar.

**Estado: concluída.** O usuário publicou e confirmou a integração com uma conta
real em 2026-12-19. Múltiplas contas reais não foram verificadas.

## T32 — revisão com cartões reais e quantidade adaptada

Em 2026-12-19, o usuário relatou que a revisão abria apenas a demonstração e que
três perguntas eram poucas. Pediu geração automática ao abrir a revisão, dez
perguntas por padrão, cartões diferentes a cada revisão e quantidade ajustada à
facilidade de lembrar. As regras estão em `APP_RULES.md`.

- Backend: `cardCount` e `previousQuestions` nas rotas de geração; limite de 20
  cartões; prazo do Gemini de 45 segundos; perguntas repetidas são descartadas sem
  perder o lote. Pedidos sem `cardCount` continuam limitados a três.
- Android: `FlashcardReviewPlanner`, `FlashcardReviewLoader` e
  `FlashcardReviewScreen`; SQLite na versão 6, com avaliações e preferências por
  assunto, incluídas no vínculo e na exclusão da conta.
- Removido o teste que exigia a demonstração para contas autenticadas. A
  demonstração sem conta é coberta por `FlashcardReviewUiTest`.

### Validação em 2026-12-19

- `mvn -o clean test` com H2: 67 testes, 0 falhas.
- PostgreSQL 18, `FlashcardPostgresIT` e `MigrationPostgresIT`: 9 testes, 0 falhas.
- `:app:testDebugUnitTest`, `assembleDebug`, `assembleDebugAndroidTest` e
  `lintDebug`: aprovados; lint com 0 erros, 108 avisos e 2 dicas.
- 14 testes unitários do Android, com 0 falhas.
- Suíte instrumentada em emulador temporário com Android 37, sem rede e com dados
  limpos por classe. Na primeira execução, só `upgradingV4PreservesTheExistingQueueAndCursor`
  falhou: ele simulava o banco antigo sem remover as tabelas novas. Corrigido, passou
  ao repetir `FlashcardSyncTest`. Os testes que exigem um backend isolado são
  ignorados nessa execução.

### Limitações

- Nenhuma geração com o Gemini real foi executada nesta tarefa. A quantidade e a
  qualidade das perguntas dependem do tamanho do material.
- O servidor permite dez gerações por dia no total e uma por minuto por conta.
- Avaliações, quantidade e páginas do Notion lembradas não são sincronizadas.
- `FlashcardAndroidHttpsIT` foi atualizado e compilado, mas não executado.

## T33 — experiência da revisão com flashcards

Em 2026-12-19, após uma análise de design da versão com a T32, o usuário aprovou
as oito melhorias propostas. As regras estão em `APP_RULES.md`.

- `FlashcardReviewLoader` entrega os cartões salvos antes de gerar os demais;
  `FlashcardReviewScreen` acrescenta os novos sem mudar a ordem dos já exibidos.
  Antes, sem rede, a tela esperou cerca de dois minutos com cinco cartões salvos.
- `FlashcardSimilarity` descarta perguntas com as mesmas palavras e separa as
  relacionadas. É uma comparação por palavras: não reconhece sinônimos.
- `FlashcardReviewEntry` e `FlashcardConsentStore` pedem permissão na primeira
  geração em uma revisão, por conta e aparelho. Excluir a conta apaga a permissão.
- Confirmação ao sair, barra inferior oculta na revisão, ações fixas, progresso,
  exclusão do cartão atual e anúncios para leitor de tela.
- **Revisar este assunto** na coleção. Decisão: antes da data prevista, a conclusão
  mantém o calendário, para revisões repetidas não pularem intervalos.

### Validação em 2026-12-19

- `:app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest
  :app:lintDebug`: BUILD SUCCESSFUL; 15 testes unitários, 0 falhas; lint com 0
  erros, 110 avisos e 2 dicas.
- Suíte instrumentada completa em emulador descartável com Android 37, sem rede e
  com dados limpos por classe. Só `reviewingBeforeTheDueDateKeepsTheCalendar`, novo,
  falhou, por erro na preparação do próprio teste. Corrigido, os 9 testes de
  `FlashcardReviewUiTest` passaram; as outras classes não foram repetidas.
- Conferência visual no emulador: temas claro e escuro, fonte a 200% e paisagem.

### Limitações

- Nenhuma geração com o Gemini real foi executada.
- Os anúncios do TalkBack não foram ouvidos com o leitor ativo.
- Não há opção na interface para retirar a permissão de envio já concedida.

**Estado: implementada e validada localmente.**

## T34 — estante de livros

Em 2026-12-19 o usuário aprovou o desenho "Estante em tecido" e pediu a
implementação na branch `estante-de-livros`. As regras estão em `APP_RULES.md`.

- `ui/theme`: cores próprias nos dois temas, com todos os papéis de superfície
  usados pelos componentes (antes, diálogos caíam no roxo padrão do Material), e
  pesos da fonte Inter, que não eram aplicados.
- `ui/components`: `ClothBook`, `Bookcase` e `TextLink`. `StudyShelf` reúne as
  regras de período, etapa e divisão em prateleiras.
- `HomeScreen`: revisões pendentes como livros deitados e uma ação principal. Os
  estudos agendados continuam ali, pois é o único lugar de onde são iniciados. O
  resumo de progresso ficou só no Perfil.
- `SubjectsScreen`: livros em pé com filtro por período e busca. Saíram o
  agrupamento por dia, semana e mês e os filtros por situação.
- A revisão com flashcards grava um `study_entries` com o ID da sessão, na mesma
  transação da revisão. Sem mudança de esquema nem de backend.
- Calendário: a legenda de estudo usa a mesma cor dos marcadores. Pomodoro:
  removido um ícone que servia de espaçador e ficou visível com o tema novo.

Decisões: os pontos mostram a etapa atual do ciclo, e não revisões concluídas,
porque o intervalo de 60 dias se repete sem contagem. As cores dos livros seguem a
ordem dos assuntos, para vizinhos não repetirem; apagar um assunto pode mudá-las.

### Validação

- `:app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest
  :app:lintDebug`: aprovados; 20 testes unitários, 0 falhas; lint com 0 erros, 109
  avisos e 2 dicas.
- Suíte instrumentada em emulador descartável com Android 37, sem rede e com dados
  limpos por classe. `AccountAccessOfflineTest` não imprimiu resultado na primeira
  execução e passou ao repetir. `BookshelfUiTest` (dados do próprio teste) e
  `PomodoroFinalizationTest` (dois botões "Começar" durante a troca de tela)
  falharam, foram corrigidos e passaram. Depois das correções só foram repetidos
  esses dois e `PomodoroObservationTest`.
- Conferência visual no emulador, com dados fictícios: Início, Assuntos e
  Calendário nos dois temas; busca no tema escuro; Perfil e Pomodoro no claro;
  Início e Assuntos com fonte a 200%.

### Limitações

- Os anúncios do TalkBack não foram ouvidos, e a orientação paisagem não foi conferida.
- Com fonte a 200%, "Calendário" e "Assuntos" quebram em duas linhas na barra inferior.
- No livro em pé, nomes longos usam duas linhas; os que ainda não couberem são cortados, e o nome completo aparece ao tocar.
- Calendário, Pomodoro, Perfil e o ícone receberam só as cores novas, ou nenhuma
  mudança no caso do ícone.

### Ajustes visuais de 2026-12-20

Depois de ver as telas no emulador, o usuário aprovou cinco ajustes:

- Minha estante: cabeçalho em duas linhas. Flashcards, busca e registro viraram
  ícones com descrição, e **Tudo** entrou entre os períodos no lugar de "Ver todos".
- Livros maiores, com luz e sombra na lombada, sombra na prateleira e mais variação
  de altura e espessura. O texto passou de 11–12 para 13–15 sp. O brilho fica abaixo
  de 7% de branco para manter ao menos 4,5:1 de contraste com o dourado.
- Com poucos livros, o nome do assunto escolhido fica logo abaixo da estante.
- Início: a altura da estante acompanha a quantidade de revisões.
- Início: "Estudo livre" fica abaixo da ação principal, e "Agendar", no título de
  Estudos agendados. A seção aparece também sem agendamentos e, durante uma sessão,
  mostra os itens sem permitir iniciar outro.

Validação: `:app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest
:app:lintDebug` aprovados, com 20 testes unitários, 0 falhas, 0 erros e 109 avisos de
lint. A suíte instrumentada rodou em emulador descartável com Android 37, sem rede.
Na primeira execução, 12 classes falharam porque o aviso "Process system isn't
responding", do próprio Android, cobria o app; fechado o aviso, as 12 passaram sem
mudança de código. Conferência visual com 12 assuntos nos dois temas e com fonte a
200%, e no tema claro com nenhum e com um assunto. Continuam sem conferência o
TalkBack e a orientação paisagem.

### Livro abrindo

A pedido do usuário, `BookOpening` anima o livro tocado no Início: ele sai da pilha,
vira a capa, abre, e a página cresce até a cor da próxima tela. Depois, o mesmo efeito
entrou no **Abrir** de Minha estante. `BookOpener` guarda a posição dos livros e
`BookOpeningHost` mostra a animação nas duas telas; `AppNavigation` só navega se a
tela de origem ainda for a atual. Sem dependência nova.

Validação: 20 testes unitários, 0 falhas; lint com 0 erros e 109 avisos.
`BookshelfUiTest` (agora com voltar e abrir de novo), `ManualStudyOfflineE2eTest`,
`PomodoroFinalizationTest` e `PomodoroObservationTest` passaram com as animações do
sistema ligadas e desligadas. `ManualStudyOfflineE2eTest` falhou uma vez porque o
campo de busca, com o nome inteiro, também valia como resultado; o teste passou a
digitar o nome parcial e foi aprovado em três repetições por modo. O restante da
suíte instrumentada não foi repetido depois da animação. As mesmas quatro classes
passaram de novo, nos dois modos, após levar o efeito para a estante. Quadros
conferidos no tema escuro, com a animação desacelerada; a fluidez em aparelho real não
foi medida.

Conferência com 46 assuntos e 10 revisões pendentes, nos dois temas. Observado e ainda
não alterado: na pilha do Início, livros vizinhos podem repetir a cor, e "Mostrar mais"
não tem como recolher e empurra a ação principal para fora da tela.

### Estante por tempo

Em 2026-12-20 o usuário aprovou, em um modelo interativo, a divisão de Minha estante
por mês e por semana. As regras estão em `APP_RULES.md`.

- `StudyShelf`: blocos de cada período (`bookcases`), semanas de um mês (`weeksOf`) e o
  livro mais recente de cada assunto pendente (`pendingReviews`).
- `ShelfLayout`: tamanho dos livros e fileiras. O bloco mais cheio decide por todos.
- `TimeBookcase` e `ShelfLabels`: fileiras de meses e de semanas, legenda e textos.
- `Bookcase` ganhou a fileira de blocos e a data na madeira; `ClothBook`, a fita e os
  detalhes proporcionais à largura. Os pontos da etapa saíram do livro em pé: a etapa
  aparece no texto do livro escolhido. No Início, os livros deitados não mudaram.
- Nenhum livro vem escolhido ao entrar na tela. Sem dependência nova e sem mudança no
  banco, na sincronização ou no backend.

Validação: `:app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug`
aprovados, com 28 testes unitários, 0 falhas, 0 erros e 109 avisos de lint.
Suíte instrumentada completa em emulador descartável com Android 37, sem rede: 81
testes em 23 classes, todos aprovados na rodada final. Depois dela só saiu uma constante
sem uso e linhas longas foram quebradas, com testes unitários e build repetidos.
Na primeira execução, `AccountAccessOfflineTest` falhou porque contava com o livro já
escolhido, e `CalendarStudyOfflineE2eTest` falhou de forma intermitente, também ao
repetir: o teste achava o botão e o Android recusava o clique, porque a tela ainda
mudava. O auxiliar de clique passou a procurar de novo após uma recusa, e o teste
passou oito vezes seguidas.

Conferência visual: todos os períodos com 46 assuntos no tema escuro; Tudo, 3 meses e
mês aberto com 13 assuntos e dois anos no tema claro; Tudo, Semana e Mês com fonte a
200%; estante vazia. Não conferidos: TalkBack, paisagem e fluidez em aparelho real.

**Estado: implementada e validada localmente; commit na branch `estante-de-livros`, sem push.**

## T35 — usabilidade relatada e design system

Em 2026-12-21 o usuário enviou uma lista de melhorias e uma captura do Início, pediu
um design system e autorizou seguir sem perguntas durante a ausência. Trabalho na
branch `melhorias-e-design-system`, criada a partir de `estante-de-livros`. Sem
mudança de banco, de sincronização ou de backend.

| Ponto relatado | Causa | Correção |
|---|---|---|
| Login ilegível no tema escuro | A tela de conta fica fora de um `Surface`; texto sem cor saía preto | O tema passa a definir `LocalContentColor = onBackground`; a tela foi refeita com ícone, avisos em cartão e cores explícitas |
| E-mail visível durante o código | O campo ficava como somente leitura | Nas etapas de código (verificação e nova senha) o campo some; as mensagens de envio, que vinham do servidor em inglês, agora são textos do app em português |
| Timeout na primeira chamada após inatividade | O plano gratuito adormece a API; a primeira chamada esperava a partida do servidor | `ServerWakeUp`: o app acorda a API ao abrir e, antes de cada chamada a um endereço HTTPS sem resposta nos últimos 8 min, consulta `/health` por até 150 s antes de enviar o pedido. Pedidos que alteram dados nunca são repetidos. A tela de conta avisa após 3 s que o servidor está ligando e mostra falhas de rede em português |
| Teclado sobre os campos de tempo, intervalo e sessões | O campo pedia para aparecer antes de a tela encolher; o espaço da barra inferior era contado duas vezes | `Modifier.keepVisibleWhileTyping()` rola o campo para cima depois que o teclado abre, com folga para a validação; o `Scaffold` consome a área da barra; o registro manual ganhou `imePadding()` |
| Cronômetro instável conforme o assunto | Dígitos proporcionais mudavam a largura do tempo a cada segundo e o nome do assunto quebrava de outro jeito | `TextStyle.tabularNumbers` nos cronômetros (tela, Início, janela flutuante); assunto em até duas linhas; anel proporcional à largura (até 260 dp); tempo menor a partir de 100 min; contagem de sessões não se repete no topo |
| Voltar e trocar de tela | Tocar na aba aberta, estando no Pomodoro ou no detalhe, não voltava à aba; todas as telas sem relação de abas só esmaeciam | Tocar de novo na aba volta à raiz dela; abas usam *fade-through*, telas empilhadas entram e saem pela direita, e a abertura do livro continua só com esmaecimento |
| Demonstração de flashcards genérica | Três perguntas fixas com todos os resumos como resposta | `StudyNotesFlashcards` monta, no aparelho, cartões de definições, lacunas, estudo por data e progresso (estudos, sessões, minutos, período) a partir dos estudos do assunto |
| Espaço vazio no Início | Só havia a lista de agendados | **Sua semana** (dias estudados, dias seguidos, tempo e sessões), agendados em cartão com estado vazio e **Próximas revisões** (até três) |

Design system: `study-app-ui-android/DESIGN_SYSTEM.md` documenta princípios, papéis
de cor, tipografia, espaçamento, formas, movimento, componentes e regras de layout.
Novos componentes em `ui/components`: `SurfaceCard` (tons `RAISED` e `TONAL`),
`SectionHeader`, `StatTile` e `EmptyState` com ícone e ação. O Perfil passou a usar
`SurfaceCard` e `StatTile` nos indicadores.

### Validação

- `:app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug`:
  33 testes unitários, 0 falhas (5 novos em `StudyNotesFlashcardsTest`); lint com 0 erros
  e 110 avisos, e depois sem a string `home_next_review`, que ficou sem uso (o lint
  não foi repetido após essa remoção).
- Suíte instrumentada em emulador descartável com Android 37, sem rede, dados zerados e
  permissão de notificação concedida: das 81, 53 passaram na rodada única. Outras 22
  foram puladas por suposição, por exigirem backend local, contas T04 ou argumentos
  (`t21Https`, `t04Password`), que não estavam disponíveis. As 6 restantes
  (`CalendarStudyOfflineE2eTest`, `FlashcardOfflineUiTest`, um caso de
  `FlashcardReviewUiTest`, `GeneratedFlashcardCollectionUiTest`,
  `ManualStudyOfflineE2eTest` e `PomodoroFinalizationTest`) falharam por estado
  deixado por classes anteriores (tutorial já concluído, revisões de outro teste).
  Executadas uma a uma, cada uma em instalação limpa, as 6 classes (14 testes)
  passaram.
- Conferência visual no emulador: Início com a nova parte inferior (tema claro),
  Pomodoro com assunto longo, campos de estudo e de sessões com o teclado aberto, e
  tela de conta no tema escuro.

### Limitações

- O despertar do servidor não foi medido contra a API publicada no Render; foi
  verificado só que servidores HTTP locais e de teste não recebem a consulta prévia.
- Não conferidos: TalkBack, paisagem, fonte a 200% nas telas novas e a etapa do código
  com um backend real.
- Uma opção sem custo para eliminar o adormecimento seria um aviso periódico externo
  ao `/health` (por exemplo, GitHub Actions a cada 10 minutos). Não foi feito, pois
  depende de decisão do usuário.

### Ajuste: animação de voltar

O usuário relatou que, ao voltar, a tela "diminui e some". Causa: o `NavHost` do
navigation-compose 2.10 usa, no gesto de voltar preditivo, uma animação própria
(`scaleOut` para 70%), que o app não substituía. Três alternativas foram mostradas
numa página de comparação; o usuário escolheu a A: no gesto e no botão de voltar,
a tela empilhada desliza inteira para a direita (seguindo o dedo no gesto) e a
anterior vem de 1/10 da largura à esquerda, clareando de 60% a 100%. O livro
continua com esmaecimento. Validação: compilação e testes unitários.

Na sequência, o usuário pediu que a troca pela barra inferior voltasse a ser como
antes da T35: a aba à direita entra pela direita e a à esquerda, pela esquerda
(deslize de 250 ms com esmaecimento de 180 ms). O detalhe de um assunto conta como
aba Assuntos, como antes. Validação: compilação.

**Estado: implementada e validada localmente; commit na branch
`melhorias-e-design-system`, sem push.**

## Redesign Seixo em oliva (sem ID no plano)

Em 2026-12-21 o usuário pediu para aplicar o novo design do documento "Study App"
(Claude Docs, direção Seixo em oliva): primeiro a base do tema, depois os componentes
compartilhados, a barra inferior e todos os itens da tabela "O que vai ser
modificado". É só visual: funções, textos e fluxos ficaram iguais. Não foi preciso
uma página de opções antes do código, porque o documento já fixa a direção.
Sem mudança de banco, de sincronização ou de backend.

- **Base:** `ColorScheme` claro e escuro com os papéis do documento, sem branco puro
  (só `onPrimary`); `StudyExtraColors` por `CompositionLocal` (níveis de atividade e
  sombra da barra); Manrope variável em `res/font` (Inter removida); `StudyShapes`;
  `StudyTheme` substitui `MyApplicationTheme`; logo em vetor e ícone adaptativo com
  camada monocromática.
- **Componentes (`ui/design`):** botões (primário, secundário, discreto, redondo e
  flutuante), `HeroCard`, `StageRing`, `DueTag`, `FilterPill`, `StudyTextField`
  (rótulo acima, sem borda em repouso), `SubjectRow`, `WeekDots`, `ActivityGrid`,
  `CalendarDay`, `PomodoroFill`, `FloatingDetail`, `FloatingNavBar` e `StudyMotion`
  (movimento reduzido respeitado). `LocalInsideCard` faz campos e botões secundários
  dentro de um `SurfaceCard` usarem um tom que se destaca do cartão.
- **Telas:** barra inferior flutuante; Entrar; Início com cartão de destaque da
  próxima revisão (tocar no assunto inicia a revisão, como tocar no livro fazia);
  Pomodoro com preenchimento de progresso; Minha estante em cartões por período com
  anel de etapa; Calendário; Perfil com grade de atividade; demais telas com os
  componentes novos e espaço para a barra.
- **Removidos:** estante desenhada (`ClothBook`, `Bookcase`, `BookOpening`,
  `Bookshelf`, `ShelfLayout` e `ShelfLayoutTest`). `BookMarker` e `BOOK_STAGES`
  foram para `StudyLabels.kt`.
- **Diferenças do documento:** 4 etapas de revisão (as do app) em vez de 6; o link do
  período continua "Abrir o mês"; textos que falam em "livro" ficaram como estavam;
  a grade de atividade tem uma descrição para leitores de tela em vez de uma por dia;
  no Pomodoro ficou só o voltar do topo. `DESIGN_SYSTEM.md` ainda descreve o design
  anterior.

### Validação

- `:app:testDebugUnitTest :app:lintDebug`: 34 testes unitários, 0 falhas (inclui o
  novo `StudyThemeColorsTest`, com contraste AA dos pares de texto); lint sem erros.
- Instrumentados no emulador `emulator-5554`, rede desligada, uma classe por vez com
  `pm clear`: 24 classes e 83 testes OK. Os testes que pedem backend real foram
  pulados pelas próprias suposições. `BookshelfUiTest` foi ajustado, porque o mês
  agora lista os assuntos. `DesignScreenshotsTest` (novo) captura as telas nos dois
  temas para conferência manual.
- `connectedDebugAndroidTest` com todas as classes juntas teve 31 falhas: dados que
  ficam de uma classe para outra, avisos de "instalação limpa" e suposições de
  backend. Isoladas, só uma falha era real (tocar no assunto no Início) e foi
  corrigida. Não foi conferido se a execução conjunta já falhava antes do redesign.

Decisões em aberto do documento, respondidas pelo usuário em 2026-12-22: o contraste
dos cartões (1,1:1) está bom, o vermelho de "atrasada" (#B23A2E) fica e a paleta segue
só com o oliva, sem cor por assunto. Em aberto: o usuário achou algumas fontes grandes
demais; entre as opções apresentadas escolheu a A, aplicada no mesmo dia: diálogos e
cabeçalhos de assunto (`headlineSmall`) em 22 sp, destaques secundários (`titleLarge`),
números dos indicadores e título do aviso do Perfil em 20 sp, sequência do Perfil em
40 sp. A escala do documento não mudou. Validação: testes unitários; no emulador,
`DesignScreenshotsTest`, `BookshelfUiTest` e `FlashcardReviewUiTest` OK.

**Estado: implementado e validado localmente; sem commit.**

## T36 — Revisar flashcards por múltipla escolha

Em 2026-12-22 o usuário pediu, na branch `melhorias-fluxo-flashcards`, que os
flashcards fossem de múltipla escolha, com 4 alternativas e uma certa. Antes do
código foram mostradas quatro telas de fluxo numa página de opções (artifact
"Flashcards de múltipla escolha — opções"). O usuário escolheu a **D**, que junta
a B e a C: escolher, poder trocar, confirmar; ao acertar, "Acertei com dúvida"
(Difícil) ou "Foi fácil" (Fácil); ao errar, "Próxima" (Errei). Também decidiu que as
alternativas erradas são **geradas pelo Gemini** junto com cada cartão.

- **Backend:** `V8__flashcard_wrong_options.sql` acrescenta `wrong_options`
  (lista JSON, padrão `[]`). `SaveFlashcardRequest`, `Flashcard` e `StoredFlashcard`
  ganharam `wrongOptions`: nenhuma ou exatamente 3, cada uma com até 300
  caracteres, diferentes entre si e da resposta (sem diferenciar maiúsculas). O
  campo só aparece no JSON quando há alternativas, então cartões e payloads
  antigos continuam com o formato anterior. A sincronização aceita payload com ou
  sem `wrongOptions`. O prompt passou para `flashcards-v2.txt` e o esquema do
  Gemini exige 3 alternativas erradas; uma resposta fora das regras é recusada
  inteira, como antes.
- **Android:** banco local na versão 7 com a coluna `wrong_options` (verifica se ela
  já existe antes de criar); payload, API e carregador levam as alternativas.
  `FlashcardChoiceBuilder` embaralha as 4 opções de forma estável durante a
  revisão (semente da sessão). Cartões sem alternativas próprias usam respostas de
  outros cartões do assunto e, sem 3 diferentes, mantêm o "Revelar resposta". O
  formulário do cartão tem 3 campos opcionais de alternativa errada; as listas
  mostram as erradas. O diálogo de mudança recusada preserva as alternativas.
- **Diferença da página de opções:** não há explicação depois de confirmar, só
  "Certa!" ou "Resposta certa: X) …" (não existe um campo de explicação no cartão).
- **Acessibilidade:** a letra é só visual. O leitor de tela lê a alternativa e,
  depois de confirmar, "Alternativa certa" ou "Sua resposta, errada". Ícones de
  ✓ e ✗ marcam a certa e a errada, então não se depende só da cor.

### Validação

- Backend `mvn test`: 76 testes, 0 falhas (inclui o novo
  `savesAndSyncsWrongOptionsAndKeepsOlderCardsWithout` no H2 e os casos novos do
  `GeminiFlashcardGeneratorTest`). **Pendente:** `FlashcardPostgresIT` e a
  migração V8 no PostgreSQL real, porque não há `pg_ctl` nesta máquina (o
  script `backend/scripts/test-postgres-summary.sh` precisa dele).
- Android `:app:testDebugUnitTest :app:lintDebug`: 38 testes, 0 falhas (novo
  `FlashcardChoicesTest`); lint sem erros.
- Instrumentados no `emulator-5554`, rede desligada, uma classe por vez com
  `pm clear` e permissão de notificação concedida: `FlashcardReviewUiTest` (10,
  inclui o novo `answersMultipleChoiceQuestionsAndRatesByTheChoice`),
  `FlashcardSyncTest` (4, inclui `upgradingV6KeepsCardsAndStoresWrongOptionsInThePayload`;
  o teste com dois clientes foi pulado por exigir backend), `GeneratedFlashcardsUiTest`
  (3), `FlashcardOfflineUiTest` (1) e `GeneratedFlashcardCollectionUiTest` (1): OK.
  Sem a permissão concedida, o pedido de notificação do Android cobre a tela e
  esses testes falham. A suíte instrumentada completa não foi rodada.
- Não validado: geração real pelo Gemini Free com o prompt novo (exige a chave e
  gasta cota).

**Estado: implementado e validado localmente; sem commit.** Próximo passo
recomendado: rodar `FlashcardPostgresIT` com PostgreSQL e testar uma geração real.

## T37 — Confirmar saída e exclusão da conta

### Mudanças

- **Sair da conta:** o botão nas configurações do Perfil abre "Sair da conta?" com
  o e-mail da conta e os botões Cancelar e Sair. Só "Sair" chama a saída.
- **Excluir conta:** o diálogo explica que a conta será excluída para sempre e o
  que é apagado (estudos, revisões, flashcards e histórico, no servidor e no
  aparelho, inclusive o que não sincronizou). Pede a palavra EXCLUIR num campo
  próprio, além da senha atual que o servidor já exigia. "Excluir definitivamente"
  só fica ativo com a palavra certa (sem diferenciar maiúsculas e ignorando
  espaços nas pontas) e uma senha válida. Regra em `isDeletionWordTyped`.
- Testes instrumentados de saída (`AccountAccessOfflineTest`,
  `AccountSessionLifecycleTest`) passam a tocar em "Sair" no diálogo; o de
  exclusão digita a palavra e confere que o botão fica desativado só com a senha.

### Validação

- `:app:testDebugUnitTest :app:lintDebug :app:assembleDebugAndroidTest`: unitários
  sem falhas (novo `AccountDeletionWordTest`, 2 testes); lint sem erros e sem avisos
  novos nos arquivos alterados.
- `emulator-5554`, rede desligada: `AccountAccessOfflineTest` OK (2), incluindo a
  confirmação de saída. Em `AccountDeletionUiTest` com `-e t16RemoteFailure
  offline`, o cancelamento, o texto, o botão desativado sem a palavra e o envio
  com a palavra funcionaram; o teste falhou depois, esperando o erro de conexão,
  porque o `ServerWakeUp` (T35) tenta o servidor por até 150 s e o teste espera
  5 s. Essa falha não vinha desta tarefa e foi corrigida na T38.
- Não rodados: `AccountSessionLifecycleTest` e os casos reais de exclusão, que
  exigem o backend e a senha de teste.

**Estado: implementado e validado localmente; sem commit.**

## T38 — Mostrar logo o erro sem rede

### Mudanças

- `ServerWakeUp` confere a rede do aparelho antes de cada tentativa de acordar o
  servidor (`ConnectivityManager`, rede ativa com internet). Sem rede, desiste na
  hora com `NoNetworkException` (uma `IOException`), e as telas mostram o erro de
  conexão de sempre. Antes, tentava por até 150 s.
- Com rede, nada muda: o servidor dormindo continua sendo esperado até 150 s.
- `MainActivity` liga a verificação ao abrir. Os workers de sincronização já só
  rodam com rede (`NetworkType.CONNECTED`).

### Validação

- `:app:testDebugUnitTest :app:lintDebug :app:assembleDebugAndroidTest`: sem
  falhas; lint sem erros e sem avisos novos nos arquivos alterados.
- `emulator-5554`, rede desligada:
  `AccountDeletionUiTest#confirmationAndRemoteFailurePreserveTheSessionAndPendingChanges`
  com `-e t16RemoteFailure offline` OK (cerca de 15 s o teste inteiro);
  `AccountAccessOfflineTest` (2), `FlashcardOfflineUiTest` (1) e
  `GeneratedFlashcardsUiTest` (3) OK.
- Não rodado: o caminho com rede e servidor dormindo (exige o servidor publicado);
  o código desse caminho não mudou.

**Estado: implementado e validado localmente; sem commit.**

## T39 — Alternativas coerentes nos flashcards

Branch `t39-coesao-alternativas`, criada a partir do commit da T36 a T38.

### Problema

As alternativas erradas muitas vezes não respondiam à pergunta: numa pergunta
sobre x, três alternativas eram sobre y e a certa ficava óbvia. A causa principal
eram os cartões antigos, sem alternativas próprias, que pegavam emprestadas as
respostas de outras perguntas do assunto. O prompt também não dizia o que era
uma alternativa "do mesmo tipo".

### Mudanças

- **Sem empréstimo:** `FlashcardChoiceBuilder` usa só as alternativas do próprio
  cartão. Sem elas, o cartão segue com "Revelar resposta". As opções de uma
  pergunta ficam fixas enquanto ela está na tela, mesmo que as alternativas
  cheguem nesse meio-tempo.
- **Prompt `flashcards-v3.txt`:** as erradas precisam responder à mesma pergunta
  e ser do mesmo tipo da certa (ano com ano, causa com causa), vir de confusões
  sobre o mesmo ponto e ter tamanho e estilo parecidos. Inclui exemplos ruins e
  bons.
- **Esquema:** cada cartão traz `answerKind` (o tipo da resposta) antes de
  `answer` e `wrongOptions`, na ordem do esquema, para o modelo definir o tipo
  antes de escrever as alternativas. O campo não é salvo nem enviado ao app.
- **Descarte pelo tamanho:** cartão em que a certa tem mais que o dobro do
  tamanho da maior errada e 40 caracteres a mais é descartado, sem recusar o lote.
- **Cartões antigos:** nova rota `POST /api/flashcards/wrong-options` (prompt
  `flashcard-wrong-options-v1.txt`) recebe até 20 cartões (resposta de até 300
  caracteres) e os estudos do assunto, e devolve só os cartões que receberam 3
  alternativas válidas. Itens fora de ordem ou com pergunta diferente ficam de
  fora. A rota não salva nada. Usa o limite diário do servidor, mas tem a sua
  própria espera de 60 s por conta, para não bater com a geração da mesma
  revisão.
- **Android:** ao abrir a revisão, o carregador pede as alternativas dos cartões
  sem elas, confere-as, salva no cartão e enfileira a sincronização, então cada
  cartão pede uma única vez. Um cartão editado ou apagado no meio do pedido não
  é sobrescrito. Uma falha não aparece para o usuário: o cartão só continua com
  "Revelar resposta". O aviso de preparo virou "Preparando as perguntas. Você já
  pode começar.".

### Validação

- Backend `mvn test`: 85 testes, 0 falhas (novos: descarte pelo tamanho, rota de
  alternativas com resposta fora de ordem, repetida ou inválida, lista que não
  bate com os cartões, espera separada da geração, validação e autenticação da
  rota). Novo caso real em `GeminiFreeLiveIT`, só com `-Dt20.live=true` e chave.
- Android `:app:testDebugUnitTest :app:lintDebug :app:assembleDebugAndroidTest`:
  sem falhas; lint sem erros e sem avisos nos arquivos alterados.
- `emulator-5554`, rede desligada: `FlashcardReviewUiTest` (11, inclui o novo
  `olderCardsGetTheirOwnWrongOptionsOnceAndTheOthersKeepRevealing`),
  `FlashcardSyncTest` (4), `GeneratedFlashcardsUiTest` (3),
  `GeneratedFlashcardCollectionUiTest` (1), `FlashcardOfflineUiTest` (1) e
  `NotionConnectionsUiTest` (3): OK.
- **Pendente:** geração real pelo Gemini Free com o prompt v3 e a rota nova (não há
  chave nesta máquina): `GEMINI_FREE_ENABLED=true GEMINI_API_KEY=… mvn test
  -Dtest=GeminiFreeLiveIT -Dt20.live=true`.

### Correção depois do teste no aparelho

- **Sintoma:** ao abrir a revisão, nada de múltipla escolha, e o app saía da conta
  e pedia para entrar de novo.
- **Causa:** o app de debug usa o servidor publicado, que não tinha sido
  atualizado (`autoDeployTrigger: "off"`) e não tem a rota `wrong-options`. Num
  servidor real, uma rota inexistente vai para a página de erro, e o Spring
  Security exigia autenticação nela: a resposta virava 401. O app tomava o 401
  como sessão expirada, renovava, recebia 401 de novo e pedia login.
- **Backend:** a página de erro (`DispatcherType.ERROR`) passa a ser liberada, e
  uma rota inexistente responde 404 (ou 405 quando o caminho casa com outra rota
  sem esse método). Isso vale para qualquer rota, não só para esta. Novo
  `MissingRouteHttpTest`, com servidor numa porta aleatória: antes da correção
  falhava com 401.
- **Android:** o pedido de alternativas nunca desconecta a conta, mesmo recebendo
  401 depois de renovar a sessão; só falha, e o cartão continua com "Revelar
  resposta".
- Sem atualizar o servidor publicado, a múltipla escolha continua sem aparecer
  nos cartões antigos.
- Validação: backend `mvn test` 86 testes, 0 falhas; Android unitários, lint e
  build sem falhas.

**Estado: implementado e validado localmente; correção sem commit. Falta
publicar o backend.**

## T40 — Resumo da resposta longa na múltipla escolha

Branch `t40-resumo-resposta`, criada a partir da `main` com a T39.

### Motivo

No celular do usuário, 8 dos 10 cartões tinham alternativas. Os 2 restantes
tinham respostas de 438 e 365 caracteres, acima do limite de 300 de uma
alternativa, e por isso não eram enviados ao Gemini. O usuário pediu um resumo
de até 300 caracteres em todos esses casos.

### Mudanças

- **Backend:** migração V9 (`short_answer VARCHAR(300)`, opcional). O cartão,
  a API e o payload de sync levam `shortAnswer` só quando há um; payloads antigos
  continuam válidos. As alternativas erradas não podem repetir o resumo.
- **Rota `wrong-options`:** aceita respostas de até 2 000 caracteres. O prompt
  `flashcard-wrong-options-v2.txt` e o esquema pedem `shortAnswer` antes das
  erradas: a própria resposta quando ela cabe, ou um resumo de até 300 sem
  acrescentar nada. O servidor só guarda o resumo quando a resposta passa de 300.
  Um resumo vazio ou longo deixa o cartão de fora. O descarte por tamanho compara
  as erradas com o resumo.
- **Android:** banco local versão 8 (coluna `short_answer`). O carregador pede
  alternativas para todos os cartões sem elas, em lotes de até 10 000 caracteres
  para caber no limite do servidor junto com os estudos. Na revisão, o resumo é a
  alternativa certa; depois de confirmar, aparece "Resposta completa". O
  formulário do cartão mostra o campo "Resumo da resposta" quando a resposta
  passa de 300 caracteres. O diálogo de mudança recusada mantém o resumo, a menos
  que a resposta tenha sido editada ali, e o de conflito o mostra.
- **Teste instável corrigido:** a parte final de
  `olderCardsGetTheirOwnWrongOptionsOnceAndTheOthersKeepRevealing` dependia de
  qual cartão aparecia primeiro, e a ordem dos cartões salvos não é fixa. Agora
  ele confere as opções de cada cartão, sem depender da ordem.

### Validação

- Backend `mvn test` (JDK de `~/.jdks/openjdk-25.0.2`, porque o JDK do sistema
  ficou sem `javac`): 88 testes, 0 falhas. Novos: resumo salvo, validado e
  sincronizado, e resposta longa com resumo, sem resumo e com resumo grande na
  rota de alternativas.
- Android: unitários (novos casos em `FlashcardChoicesTest`), lint sem erros nem
  avisos novos, build.
- `emulator-5554`, rede desligada: `FlashcardReviewUiTest` (12, duas vezes;
  novo `aLongAnswerIsChosenByItsSummaryAndShownInFullAfterConfirming`),
  `FlashcardSyncTest` (4, inclui a atualização do banco com o resumo),
  `GeneratedFlashcardsUiTest` (3), `GeneratedFlashcardCollectionUiTest` (1),
  `FlashcardOfflineUiTest` (1), `NotionConnectionsUiTest` (3),
  `RejectedSyncChangeTest` (2) e `SyncConflictResolutionTest` (4): OK.
- **Pendente:** V8 e V9 num PostgreSQL real (sem `pg_ctl` nesta máquina) e um
  resumo real gerado pelo Gemini.

**Estado: implementado e validado localmente; commit `842b16b`, na `main` pelo
PR #3 (`7f1242f`). Falta publicar o backend no Render.**

## Manutenção — Preferências locais do Android Studio fora do Git

Pedido e aprovado pelo usuário em 2026-12-23. Não é tarefa do plano nem altera
código funcional.

### Mudanças

- `study-app-ui-android/.idea/workspace.xml`, `caches/deviceStreaming.xml`,
  `deploymentTargetSelector.xml` e `misc.xml` saíram do controle do Git com
  `git rm --cached` e continuam no computador. Guardavam o estado da sessão do
  IDE, o aparelho escolhido para rodar o app e o nome do JDK local
  (`jbr-25`/`corretto-25`), e mudavam sozinhos a cada uso.
- `.gitignore`: os padrões `/.idea/...` existentes valiam só para a raiz; foram
  acrescentados os caminhos de `study-app-ui-android/.idea`. Os arquivos
  compartilhados (`gradle.xml`, `codeStyles`, `runConfigurations.xml`,
  inspeções etc.) continuam versionados.
- Registro da T40 corrigido: o commit já estava na `main`.

### Validação

- `git status` sem os arquivos do IDE depois da remoção; nenhuma build
  necessária, pois só mudaram arquivos do IDE e documentação.

**Estado: concluído; commit `255a298`, na `main` pelo merge `8c6fd57`.**

## T41a e T41b — Flashcards por assunto e páginas do Notion vinculadas

Pedido em 2026-12-23 com as propostas T41a, T41b e T41c (Claude Docs). O
usuário escolheu o layout da **opção A**, uma tarefa de cada vez (T41a e T41b
juntas nesta branch, T41c depois de aprovação) e, na T41b, aceitou o limite de
5 páginas por assunto e pediu que **o vínculo acompanhe o assunto quando ele
for renomeado**. Branch `t41ab-flashcards-por-assunto`, a partir da `main`
(`8c6fd57`).

### Mudanças

**Backend**

- Flyway `V10__subject_notion_sources.sql`: tabela `subject_notion_sources`
  por conta (assunto, chave do assunto, conexão, página e título), apagada com
  a conta.
- Sincronização: novo tipo `SUBJECT_NOTION_SOURCE`, com validação dos quatro
  campos, limite de 5 páginas por assunto e identidade estável. O `subject` é
  atualizável no mesmo ID, então renomear o assunto mantém o vínculo.
- Geração pelos estudos aceita `notionPages` (até 5, de várias contas), também
  sem estudos com descrição. O texto das páginas divide o limite de 12 000
  caracteres; contas desconectadas ou que pedem reconexão são ignoradas.
- Alternativas erradas também recebem o texto das páginas vinculadas (prompt
  `flashcard-wrong-options-v3.txt`), com limite próprio para esse texto.

**Android**

- SQLite v9: tabela `subject_notion_sources` com fila de sincronização. A
  migração move a escolha antiga, que ficava só no aparelho, para vínculos
  sincronizados, e limpa as colunas antigas. As páginas migradas ficam sem
  título até serem escolhidas de novo.
- Repositório: `subjectNotionSources`, `linkNotionPage`, `unlinkNotionPage` e
  `replaceNotionPages`, que respeita o limite e preserva as páginas de outras
  contas.
- Tela Flashcards (`StoredFlashcardsScreen`): lista de assuntos com cartões,
  estudos ou páginas vinculadas, com o total para hoje, um cartão de destaque
  e o atalho "Revisar N" por assunto. Também tem o estado vazio com novo cartão
  e exemplos e, com conta, "Gerar cartões de um texto".
- Nova tela do assunto (`FlashcardSubjectScreen`): revisão, novo cartão, menu
  Gerar (estudos e páginas, colar um texto com o assunto preenchido, exemplos
  no aparelho), fontes do Notion com conta de origem, conta desconectada
  sinalizada, desvincular e "+ Vincular página", e a lista de cartões que abre
  a resposta com Editar e Excluir.
- O vínculo usa a mesma busca e prévia da geração. Só página nova pede prévia;
  as já vinculadas foram lidas quando vinculadas.
- A geração pelos estudos já abre com as páginas vinculadas e envia as das
  outras contas. A revisão e as alternativas erradas usam as páginas do
  assunto.
- Navegação: rota `flashcard_subject`; ao terminar, a revisão volta para a
  tela de onde foi aberta.

### Diferenças em relação ao protótipo

- "Revisar tudo de hoje" virou "Começar por {assunto}", porque a revisão é
  feita por assunto; o destaque informa o total e quantos assuntos têm
  revisão.
- O prazo é por assunto, não por cartão. Por isso a etiqueta do cartão é
  "Para hoje", nos cartões que a próxima revisão vai usar, e não há
  "Em N dias".
- O app ainda não tem função de renomear assunto. O vínculo foi feito para
  segui-la: o servidor já aceita o novo nome no mesmo vínculo, e o teste de
  integração cobre esse caso.

### Testes e verificações

- Backend: `mvn -q -o test` (JDK 25): 91 testes, 0 falhas. Novos testes:
  sincronização do vínculo (renomear, limite, payload inválido, desvincular e
  exclusão da conta), geração só com páginas vinculadas e limite de texto do
  Notion nas alternativas.
- Android: `:app:testDebugUnitTest` (42 testes, 0 falhas, incluindo o novo
  `FlashcardSubjectsTest`), `:app:assembleDebug`, `:app:assembleDebugAndroidTest`
  e `:app:lintDebug` (0 erros, 105 avisos e 2 dicas; três textos da tela
  antiga, sem uso, foram removidos).
- Instrumentados no emulador descartável API 37, sem rede. Novos:
  `FlashcardSubjectsUiTest` (lista e tela do assunto, com vincular e
  desvincular), migração v8→v9 em `FlashcardSyncTest`, três casos em
  `FlashcardReviewUiTest` e um em `NotionConnectionsUiTest` (páginas vinculadas
  sem nova prévia). Com dados limpos antes de cada classe passaram
  `FlashcardSubjectsUiTest` (2), `FlashcardSyncTest` (5), `FlashcardReviewUiTest`
  (15), `NotionConnectionsUiTest` (4), `FlashcardOfflineUiTest`,
  `GeneratedFlashcardCollectionUiTest`, `GeneratedFlashcardsUiTest` (3),
  `CalendarStudyOfflineE2eTest`, `ManualStudyOfflineE2eTest` e
  `PomodoroFinalizationTest`.
- Suíte completa numa só execução: 93 testes, 87 OK. As 6 falhas foram de
  estado deixado por testes anteriores (tutorial inicial já concluído, banco
  padrão já preenchido), e as 6 passaram ao repetir cada classe com os dados
  do app limpos. `RemoteFlashcardGenerationUiTest` foi pulado porque exige a
  API HTTPS local (`t21Https`). Um teste de `FlashcardSyncTest` com dois
  clientes autenticados também foi pulado, pois exige backend.
- Correção encontrada nos testes: a tabela nova passou a ser criada com
  `IF NOT EXISTS`, para a migração não falhar num banco que já a tenha.
- `git diff --check` passou.

### Pendências

- Publicar o backend no Render: `render.yaml` está com
  `autoDeployTrigger: "off"`, então o merge na `main` não publica sozinho.
  Confirmar nos eventos do Render.
- V10 num PostgreSQL real (o H2 não prova compatibilidade) e geração com
  páginas reais do Notion e o Gemini real.
- Conferir com o TalkBack e aceite visual do usuário no aparelho.

**Estado: concluído; commit `8282c8b`, na `main` pelo PR #4 (merge `3693e70`).**

## T41c — Contas do Notion no Perfil

Aprovada pelo usuário em 2026-12-23 ("pode enviar e começar a T41c"), depois
do envio da branch `t41ab-flashcards-por-assunto`. Branch
`t41c-contas-notion-perfil`, criada a partir dela porque a contagem de páginas
vem dos vínculos da T41b, que ainda não está na `main`.

### Mudanças

- Perfil → Configurações: linha "Contas do Notion" com o resumo ("1 conta
  conectada", "Nenhuma conta conectada"). Aparece só com conta logada.
- Nova tela `feature/profile/ui/NotionAccountsScreen.kt` (rota
  `notion_accounts`):
  - cada conta mostra o espaço de trabalho, o dono e "N páginas vinculadas a M
    assuntos";
  - "Conectar conta do Notion" usa o mesmo OAuth;
  - "Desconectar" pede confirmação. Quando a conta tem páginas vinculadas, a
    mensagem informa quantas deixam de ser usadas e em quantos assuntos, e que
    os cartões continuam salvos;
  - sem rede, mostra a última lista carregada na sessão, avisa e desativa
    Conectar e Desconectar.
- Geração (`NotionSourceSection`): sem Desconectar; Conectar só aparece quando
  não há conta, e com conta há um texto que indica o Perfil.
- O fluxo de autorização (abrir o navegador e aguardar a resposta) foi extraído
  para `NotionAuthorization.kt` e é usado pelas duas telas.
- O cabeçalho com botão de voltar foi para `ui/components/BackTitleHeader.kt`,
  usado nas telas de Flashcards e na de contas.
- `ConfirmActionDialog` aceita uma mensagem já montada.
- `NotionPageSourceProvider.cachedNotionConnections()`: a última lista
  carregada fica só em memória, por conta logada, e nada do Notion é gravado
  no aparelho. Por isso, se o app abrir sem rede, a lista fica vazia até a
  rede voltar.
- Backend: nenhuma mudança. Desconectar apaga só a conexão; os vínculos ficam
  e aparecem como "Conta desconectada" na tela do assunto.

### Testes e verificações

- `:app:testDebugUnitTest` (43 testes, 0 falhas; novo `NotionAccountLinksTest`),
  `:app:assembleDebug`, `:app:assembleDebugAndroidTest` e `:app:lintDebug`
  (0 erros, 105 avisos e 2 dicas).
- Emulador descartável API 37, sem rede, com dados limpos antes de cada
  classe:
  - `NotionAccountsUiTest` (3, novo): lista com contagens, conectar, cancelar e
    confirmar a desconexão, modo sem rede e a linha do Perfil com e sem conta;
  - `NotionConnectionsUiTest` (4): reescrito para conectar a primeira conta na
    geração;
  - também passaram `FlashcardSubjectsUiTest` (2), `FlashcardReviewUiTest`
    (15), `AccountAccessOfflineTest` (2), `AccountDeletionUiTest` (4) e
    `AccountSessionLifecycleTest`. Os casos desses três últimos que precisam
    de backend foram pulados.
- `DesignScreenshotsTest.captureSecondaryScreensInLightTheme` falha com dados
  limpos e passa ao repetir. Ele para na busca da tela Assuntos, onde "Redes"
  aparece no campo e no resultado. Essa tela não foi alterada nesta tarefa.

### Pendências

- Conferir com uma conta real do Notion na API publicada e com o TalkBack.
- Publicar o backend da T41b no Render, que não publica sozinho.
- Avaliar o teste de capturas instável da busca de Assuntos.

**Estado: concluída; commit `6dd6990`, na `main` pelo PR #5 (merge `8cc2c8a`).
As branches já incorporadas à `main` foram apagadas no GitHub e no computador.**

## T42 — Atualizar cartões quando a página do Notion muda

Pedido em 2026-12-23 pela proposta T42 (artifact "T42 · Atualizar cartões
quando a página do Notion muda"), com as sugestões dela para as decisões em
aberto: cartões antigos, sem origem, não são marcados; conteúdo novo da página
fica para a geração normal; sempre confirmar antes de atualizar; consultar no
máximo uma vez por hora. Para a conferência, o usuário escolheu a **opção A**
(aviso no topo e revisão em lista) entre três protótipos. Branch
`t42-atualizar-cartoes-notion`, a partir da `main` (`8cc2c8a`).

### Mudanças

- **Backend**
  - Flyway `V11__flashcard_source_page.sql`: `source_page_id VARCHAR(36)` e
    `source_edited_at TIMESTAMP WITH TIME ZONE`, opcionais. `StoredFlashcard`,
    `SaveFlashcardRequest`, o repositório e a sincronização levam os dois
    campos; só são aceitos juntos. Um payload sem eles (edição à mão) limpa a
    origem.
  - Geração: as fontes do Notion vão numeradas e o Gemini devolve
    `notionSource` (0 para os estudos). O servidor troca o número pela página
    e pela última edição; um número fora da lista tira só a origem, não o
    cartão. **Desvio do documento:** o documento pedia que o Gemini devolvesse
    o `sourcePageId`; para manter a regra da T30 (sem IDs para a IA), ele
    recebe e devolve apenas o número. Prompt `flashcards-v4.txt`.
  - `POST /api/notion/pages/status`: até 20 páginas, devolve a última edição
    de cada uma ou `available: false` (apagada, na lixeira, sem acesso, ou
    conta desconectada ou a reconectar). Lê só `GET pages/{id}`, sem texto e
    sem Gemini.
  - `POST /api/flashcards/refresh`: uma página e até 20 cartões; relê a
    página e faz uma chamada ao Gemini (prompt `flashcard-refresh-v1.txt`,
    mesmas regras de alternativas e resumo da T39/T40), que devolve manter,
    corrigir ou remover por cartão. Conta na cota diária do servidor, com
    espera própria `conta#refresh`. Correção inválida ou fora de ordem fica
    de fora, e o cartão continua como está. Nada é salvo pelo servidor.
- **Android**
  - `StudyDatabase` v10 com `source_page_id` e `source_edited_at`; o payload
    da fila leva os dois. Cartões gerados guardam a origem; o formulário de
    edição a apaga quando o conteúdo muda.
  - `FlashcardSourceCheck` (domínio) decide o estado de cada cartão: só
    cartões com origem, de páginas vinculadas ao assunto, são marcados.
    `NotionPageStatusCache` guarda em memória a data de cada página por uma
    hora; nada do Notion vai para o aparelho.
  - Tela do assunto: etiquetas "A página mudou" e "Sem acesso à página",
    aviso no topo com "Atualizar N cartões" e mensagens de cota ("Tente
    amanhã"), sem rede e sem acesso.
  - Nova `FlashcardRefreshScreen`: cada correção ou remoção com antes e
    depois e caixa "Incluir"; os que continuam certos aparecem resumidos.
    Confirmar grava tudo numa transação (`applyFlashcardRefresh`), mantendo
    id e histórico; desmarcar mantém o cartão e só tira a marca. Um cartão
    alterado depois da consulta não é mexido.
  - Design system: tom de atenção (`StudyExtraColors.attention`,
    `SurfaceTone.ATTENTION`, `DueTagKind.ATTENTION`).

### Testes e verificações

- Backend `mvn -o test`: 96 testes, 0 falhas. Novos casos: origem pelo
  número da fonte sem IDs no material, leitura da atualização (cartão fora de
  ordem ou correção que repete a resposta fica de fora), data da página sem
  ler o texto (página na lixeira ou 404 como sem acesso, 500 como falha),
  origem pela sincronização e limpa por edição à mão, validação das rotas
  novas e conta de outra pessoa lida como sem acesso.
- Android `:app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest
  :app:lintDebug`: sem falhas nem erros de lint. Novo `FlashcardSourceCheckTest`
  (marcação, lotes por página, mudanças propostas e cache de uma hora).
- Emulador descartável API 37, sem rede, dados limpos antes de cada classe:
  todas as 28 classes instrumentadas passaram, incluindo as novas
  `FlashcardRefreshUiTest` (2: marca, antes e depois, aplica só o confirmado,
  cartão à mão e sem acesso intactos; cota esgotada mantém tudo marcado) e
  `FlashcardSyncTest.upgradingV9KeepsCardsAndARefreshKeepsTheHistoryOfACorrectedCard`.
  `DesignScreenshotsTest` falhou uma vez na rodada completa (a instabilidade
  já registrada na busca de Assuntos) e passou nas duas repetições.

### Pendências

- **Gemini real:** não há `GEMINI_API_KEY` nesta máquina. O caso novo
  `GeminiFreeLiveIT.refreshesCardsAgainstTheNewTextOfAPage` fica pronto:
  `GEMINI_FREE_ENABLED=true GEMINI_API_KEY=… mvn -o test -Dtest=GeminiFreeLiveIT -Dt20.live=true`.
- **PostgreSQL real:** sem `pg_ctl` nem Docker aqui; V11 só foi testada no H2.
  Novo caso `FlashcardPostgresIT.keepsTheNotionSourceOfAGeneratedCardAcrossRestart`
  (data com milissegundos e fuso, apagada por edição à mão).
- Conferir com uma conta real do Notion e outro aparelho sincronizado, e com
  o TalkBack.
- Publicar o backend no Render (V11 e rotas novas), que não publica sozinho.

**Estado: implementada e validada localmente, na branch
`t42-atualizar-cartoes-notion`; aguarda aprovação.**

## T43 e T44 — propostas registradas

Pedido em 2026-12-23, para outro momento: opções de quantidade ao gerar
flashcards (10, 20, 30 ou todo o conteúdo) e dividir em partes uma revisão
grande, para não ficar cansativa. Ficaram no plano como T43 e T44, sem código.

- Recomendação dada: separar quanto gerar de quanto revisar de uma vez. Gerar
  bastante não é problema; o cansaço vem da sessão longa.
- Restrições consideradas: até 20 cartões por chamada ao Gemini e 10
  gerações gratuitas por dia no servidor; "Todo o conteúdo" gera por partes do
  material, com limite de 60 cartões e 3 chamadas, e mostra o custo antes.
- Opções visuais no artifact "Gerar e revisar em partes"
  (https://claude.ai/artifact/8U2vRSYwJFee6g7V1SCZP2):
  - T43: A pílulas de quantidade, **B lista com explicação e custo
    (recomendada)**, C controle deslizante;
  - T44: **A partes de 10 com pausa e limite de novos por dia
    (recomendada)**, B escolher antes de começar, C partes por tema.

Em 2026-12-23 o usuário escolheu as opções recomendadas (T43 B e T44 A) e
pediu para não implementar agora.

**Estado: propostas com opções escolhidas; não iniciadas. A implementação
aguarda o usuário pedir, depois da T42.**

## T43 — Escolher quantas perguntas gerar

Iniciada em 2026-12-23 a pedido do usuário ("comece a implementacao"), com a
opção B escolhida antes. A T44 continua não iniciada.

### Alterações

- Backend:
  - `FlashcardMaterialParts`: divide o material em até 3 partes de tamanho
    parecido (uma a cada 4 000 caracteres). Estudos ficam inteiros; páginas do
    Notion são cortadas nos títulos e, sem títulos, nas linhas. A mesma entrada
    gera sempre as mesmas partes. A quantidade de perguntas de cada parte segue
    o tamanho dela (cerca de 1 a cada 250 caracteres, de 3 a 20).
  - `NotionApiClient` marca os títulos (`heading_*`) com `## ` no texto lido.
    A prévia mostrada no app (`previewPagesToShow`) tira essas marcas; elas só
    vão para a geração.
  - `POST /api/flashcards/generate-part` (`part` 1..3, `split`): com `split`,
    gera só a parte pedida; sem `split`, usa o material inteiro de novo (a
    segunda metade de "Até 30"). A parte 1 usa a espera normal entre pedidos;
    as partes seguintes têm chave própria (`conta#partN`), então seguem sem a
    espera de 60 s, mas todas contam no limite diário de 10.
  - `GET /api/flashcards/generation-quota`: gerações que restam no dia
    (`FlashcardGenerationQuota.remaining`), 0 enquanto o Gemini avisar cota
    esgotada.
- Android:
  - `FlashcardGenerationPlan` (até 10, até 20, até 30, todo o conteúdo) e
    `FlashcardPlannedGeneration`: 10 e 20 são uma geração comum; 30 pede 20 e
    depois mais 10 com as perguntas já feitas; "todo o conteúdo" segue o número
    de partes que o servidor encontrou. Perguntas repetidas entre partes são
    descartadas; a lista de perguntas anteriores respeita o limite de 40.
  - Falha na primeira chamada falha a geração como antes. Falha numa parte
    seguinte (cota, rede) mantém os cartões já feitos: a conferência mostra o
    aviso "N de M partes geradas", com o motivo e a orientação de gerar de novo
    mais tarde.
  - Tela de geração pelos estudos e páginas: lista "Quantas perguntas" (opção
    B), em que cada opção mostra o que faz e o custo ("1 geração", "2
    gerações", "Até 3 gerações"), a linha "Restam N das 10 gerações gratuitas
    de hoje" quando o servidor responde, e um aviso quando a opção pode usar
    mais gerações do que restam. Durante a geração aparece "Gerando parte N de
    M...".
  - `RemoteFlashcardGenerator.generatePart` usa o mesmo mutex e a mesma espera
    após 429 da geração; `generationQuota` nunca encerra a sessão.
  - `MAX_PREVIOUS_QUESTIONS` passou a ser compartilhado.
- Testes: `FlashcardMaterialPartsTest` (novo), dois casos novos em
  `GeminiFlashcardGeneratorTest`, validação das rotas em
  `StudyApiIntegrationTest`, títulos e prévia em `NotionOAuthIntegrationTest`,
  `FlashcardPlannedGenerationTest` (novo, unitário) e `FlashcardPlanUiTest`
  (novo, instrumentado). `NotionConnectionsUiTest` volta ao topo antes de
  procurar a conta, porque a tela ficou mais longa e o teste falhava às vezes.

### Comandos e resultados

- Backend `JAVA_HOME=~/.jdks/openjdk-25.0.2 mvn -q -o test`: 101 testes, 0
  falhas.
- Android `./gradlew --no-configuration-cache -q :app:testDebugUnitTest
  :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug`: sem falhas.
- Emulador API 37 sem rede, dados limpos por classe: `FlashcardPlanUiTest`
  (2), `NotionConnectionsUiTest` (4, três vezes seguidas após o ajuste),
  `GeneratedFlashcardsUiTest` (3), `FlashcardReviewUiTest` (15),
  `FlashcardRefreshUiTest` (2), `FlashcardSubjectsUiTest` (2),
  `GeneratedFlashcardCollectionUiTest` (1) e `RemoteFlashcardGenerationUiTest`
  (1). A suíte instrumentada completa não foi repetida, por ser uma mudança
  restrita à geração.

### Pendências

- Gemini real não testado (sem chave nesta máquina): conferir a qualidade das
  perguntas por parte e se "todo o conteúdo" cobre uma página longa.
- O backend precisa ser publicado manualmente no Render antes de o app usar
  as rotas novas; até lá, "Até 30" e "Todo o conteúdo" falham na primeira
  chamada com a mensagem de erro de geração, e a linha da cota não aparece.
- A cota é contada em memória no servidor, como antes: reiniciar o serviço
  zera a contagem.

### Ajuste: opções conforme o conteúdo disponível

O usuário aprovou a T43 em 2026-12-23 e pediu, antes da T44, que as opções
seguissem a quantidade de informação disponível, mantendo o padrão 10, 20, 30
e tudo. Também confirmou que a revisão em partes (T44) deve aparecer só quando
a revisão é grande (proposta: acima de uns 15 cartões).

- Backend:
  - `FlashcardMaterialParts.estimatedCards`: quantas perguntas o material
    comporta (soma do que cada parte comporta, cerca de 1 a cada 250
    caracteres, no mínimo 3).
  - Parágrafo longo sem quebra de linha passa a ser cortado no fim de uma frase
    (ou num espaço), em vez de virar um bloco único.
  - `POST /api/flashcards/material-size`: estimativa e número de partes, lidos
    sem o Gemini e sem gastar cota.
  - Limite no servidor: a geração pelos estudos e páginas nunca pede ao Gemini
    mais perguntas do que o material comporta. Na segunda chamada de "Até 30",
    se a primeira já cobriu o material, o Gemini não é chamado e a cota não é
    usada.
- Android:
  - A tela consulta a estimativa quando o material está pronto para envio.
    "Até 20" só aparece ativa se o material comporta mais de 10 perguntas; "Até
    30", se comporta mais de 20. As desativadas ficam na lista com "Pouco
    conteúdo para N perguntas". "Até 10" e "Todo o conteúdo" ficam sempre
    disponíveis; "Todo o conteúdo" mostra "cerca de N perguntas" e o custo
    exato pelo número de partes. Se a opção escolhida deixa de caber, a escolha
    passa para a maior que cabe.
  - Sem rede ou sem a rota nova, nada é desativado, como antes.
- Testes: casos novos em `FlashcardMaterialPartsTest`,
  `GeminiFlashcardGeneratorTest` (limite e segunda chamada sem Gemini),
  `StudyApiIntegrationTest` (rota de estimativa),
  `FlashcardPlannedGenerationTest` (opções que cabem) e `FlashcardPlanUiTest`
  (pouco conteúdo). `sendsNotionPageTextToGeminiWithoutNotionPageIds` passou a
  esperar 3 perguntas para um material de duas frases.
- Resultados: backend 103 testes, 0 falhas; Android unitários, build, build
  dos testes instrumentados e lint sem falhas; emulador API 37 sem rede:
  `FlashcardPlanUiTest` (3), `NotionConnectionsUiTest` (4),
  `GeneratedFlashcardsUiTest` (3) e `RemoteFlashcardGenerationUiTest` (1). Na
  primeira tentativa o emulador fechou durante a inicialização; a segunda
  rodou normalmente.
- A estimativa de 250 caracteres por pergunta é uma aproximação; conferir com
  o Gemini real se as quantidades ficam boas.

**Estado: T43 aprovada; ajuste aprovado junto com a T44 em 2026-12-23. Próxima tarefa recomendada: T44 (revisão em partes só para revisões
grandes), depois da publicação do backend.**

## T44 — Continuar a revisão com mais cartões

Aprovada para início em 2026-12-23 ("Aprovo, começar T44").

### Escopo revisto

Ao ler o código, a proposta registrada (partes de 10 numa revisão grande e
limite de 15 cartões novos por dia) não se aplicava: cada revisão já tem no
máximo `cardCount` cartões, entre 5 e 20, ajustado ao desempenho
(`FlashcardReviewPlanner`), e os cartões novos já entram aos poucos. O que
faltava era poder passar por mais cartões quando se quer, depois de uma geração
grande. Apresentadas três opções; o usuário escolheu "Continuar com mais 10".

### Alterações

- `FlashcardReviewPlanner.nextPart`: até 10 cartões salvos ainda não mostrados
  nesta sessão, primeiro os nunca revisados, depois os difíceis (esquecidos
  antes dos difíceis). Vazio quando só restam cartões fáceis.
- `completeFlashcardReview(..., extraPart)` em `StudyRepository`,
  `LocalStudyRepository`, `LocalStudyDataStore` e `StudyDatabase`: uma parte
  extra grava as respostas e o estudo como sessão própria (mesma idempotência
  por `sessionId`), mantém o calendário (já era a regra da revisão antecipada)
  e não altera o tamanho da próxima revisão.
- `FlashcardReviewScreen`: cada parte tem seu `sessionId`; ao terminar uma
  parte, se houver próxima, o cartão de conclusão mostra "Continuar com mais
  N" e "Parar por hoje", com "O que ficou volta nas próximas revisões". Durante
  as partes extras o cabeçalho mostra "Flashcards · parte N". As partes extras
  não geram perguntas nem usam a cota.
- `CompletedReviewContent` aceita `onContinue` e `nextPartSize`; sem eles fica
  como antes.

### Testes e resultados

- Novo: `FlashcardReviewPlannerTest.aContinuedPartTakesUnseenCardsThenDifficultOnesNeverRepeatingThisSitting`
  e `FlashcardReviewUiTest.continuesWithMoreCardsByChoiceUntilOnlyKnownOnesAreLeft`
  (25 cartões: partes de 10, 10 e 5; sem gerar perguntas; 25 respostas; 3
  estudos; tamanho da próxima revisão definido só pela primeira parte;
  calendário da primeira parte mantido).
- Android `testDebugUnitTest`, `assembleDebug`, `assembleDebugAndroidTest` e
  `lintDebug`: sem falhas.
- Emulador API 37 sem rede, dados limpos por classe, suíte instrumentada
  completa (fechamento de T43 + T44): 28 de 28 classes OK, incluindo
  `DesignScreenshotsTest`.
- Backend não foi alterado na T44.

### Pendências

- Publicar o backend no Render (necessário para a T43; a T44 é só local).
- Gemini real e TalkBack não verificados.

**Estado: aprovada pelo usuário em 2026-12-23. Próximo passo: merge do PR #6
(T42) e um PR único com T43 + T44; depois, publicar o backend no Render.**


## Correção — Revisões e meses na grade "Sua atividade" do Perfil

Relato do usuário (2026-12-25): a revisão feita no dia não aparecia em "Sua
atividade" e o mês "dez" não estava escrito.

### Causa

- A revisão era gravada e contada (o Início mostrava "1 sessão"), mas um dia
  com uma sessão usava uma cor quase igual à de um dia vazio no tema claro
  (contraste 1,01 entre os níveis 0 e 1).
- Os meses eram escritos um sim, um não (jan, mar, …, nov), então "dez" nunca
  aparecia.

### Alterações

- `Color.kt`: novos tons dos níveis 1 a 3 da atividade nos temas claro e
  escuro; cada nível se distingue do anterior (contraste mínimo 1,25).
- `ProfileScreen.MonthLabels`: os meses são posicionados de dezembro para
  trás, medindo cada nome; um mês só fica de fora se encostar no seguinte.
  Em telas comuns aparecem os 12; o mês mais recente sempre aparece.
- Novo teste `StudyThemeColorsTest.eachActivityLevelStandsOutFromTheOneBelowInBothThemes`.

### Testes e resultados

- Android `testDebugUnitTest`, `assembleDebug`, `assembleDebugAndroidTest` e
  `lintDebug`: sem falhas.
- Emulador API 37 sem rede: `DesignScreenshotsTest#captureMainScreensInBothThemes`
  OK; nas capturas do Perfil aparecem os 12 meses e o dia com uma sessão fica
  visível nos dois temas.

**Estado: aguardando aprovação do usuário.**


## T45 — Estudar com flashcards ao começar um estudo

Pedido do usuário (2026-12-30): usar flashcards também ao iniciar um estudo,
vincular o assunto a uma página do Notion e liberar o estudo por flashcards
quando a página já tiver informações suficientes. Opções comparadas no artifact
"Estudar com flashcards"; aprovada a **opção A** (escolha na mesma tela) com as
regras propostas.

### Alterações

- `StartStudyScreen`: assunto, Fontes do Notion e a escolha Pomodoro ou
  Flashcards. O Pomodoro vem escolhido, para que o fim da conferência não mude o
  que o botão abre. Reutiliza `NotionSourcesCard` e `NotionLinkDialog` da tela
  do assunto; abre a revisão com flashcards já existente.
- `StudyMethodChoice.kt` (novo): seletor dos métodos e o que falta para liberar.
- `FlashcardStudyAvailability.kt` (novo): libera com 5 cartões salvos ou com
  material para 5 perguntas, medido por `/api/flashcards/material-size`, sem
  Gemini. Conexão do Notion perdida: mede só os estudos, como na revisão.
- `StudyDatabase.completeFlashcardReviewAndEnqueue`: assunto sem calendário tem
  a primeira revisão no dia seguinte (antes, ir bem pulava para 7 dias). Vale
  também para a primeira revisão aberta em Assuntos → Flashcards.
- O backend não mudou. Estudos agendados continuam abrindo no Pomodoro.

### Testes e resultados

- `:app:testDebugUnitTest`: 60 testes, sem falhas (4 novos em
  `FlashcardStudyCheckTest`). `assembleDebug`, `assembleDebugAndroidTest` e
  `lintDebug`: sem erros (114 avisos no projeto, nenhum nos arquivos novos nem
  em `StartStudyScreen`).
- Emulador API 37 sem rede, `adb shell am instrument`: `StartStudyUiTest` (2,
  nova) e `FlashcardSubjectsUiTest` (2) OK; `FlashcardReviewUiTest`,
  `StudyReviewIdentityTest` e `LocalStudyRepositoryAtomicityTest`: 37 OK.
- Tela conferida por captura no tema claro.

### Pendências

- Notion e Gemini reais não usados: os testes usam respostas simuladas.
- Suíte instrumentada completa, tema escuro e TalkBack não verificados.
- Depende do backend com `/material-size` (T43) publicado no Render. Sem ele, só
  os assuntos com 5 cartões salvos são liberados.

**Estado: implementada; aguardando aprovação do usuário.**

---

## T46 — Base para mais de um idioma

Pedido do usuário (2026-12-30): traduzir o app para inglês, português do Brasil
e espanhol. O trabalho foi dividido em T46 (base), T47 (traduções), T48 (escolha
do idioma) e T49 (servidor e IA). Só a T46 foi autorizada.

### Decisões

- Numeração a partir de T46, por decisão do usuário: há outras sessões em
  andamento e a T45 fica reservada.
- As datas seguem o idioma dos textos carregados (`app_language_tag`), não o do
  aparelho. Um aparelho em inglês não mostra data em inglês com tela em português.

### Alterações

- `ui/components/DateFormats.kt` (novo): `appLocale` e `dateFormatter`. As telas
  Início, Calendário, Assuntos, Perfil e de estudos deixam de fixar `pt-BR`.
- `strings.xml`: idioma, formatos de data, períodos da estante e textos dos
  cartões criados no aparelho.
- `StudyNotesFlashcards` recebe os textos por `StudyNotesTexts`;
  `ResourceStudyNotesTexts` os lê dos recursos. O reconhecimento de definições
  nos resumos continua só em português até a T47.
- Mudança visível em português: o cartão de progresso com uma única sessão diz
  "1 sessão" (antes, "1 sessões").
- `APP_RULES.md` e `IMPLEMENTATION_PLAN.md` atualizados.

### Testes e resultados

- Android `testDebugUnitTest` (56 testes), `assembleDebug`,
  `assembleDebugAndroidTest` e `lintDebug`: sem falhas.
- Emulador temporário API 37, sem rede e em inglês (`en-US`), com o app zerado
  antes de cada classe: `StudyNotesTextsTest` (novo) e `BookshelfUiTest` OK.
- `ManualStudyOfflineE2eTest`: 7 de 9 execuções OK. As duas falhas foram na
  espera pelo aviso "Salvando…", uma delas com um build em paralelo. Alternando
  com o código original sem carga, ambos passaram 6 de 6.
- `CalendarStudyOfflineE2eTest`: OK com a data em 11/01/2027. Em 30/12 falha
  igual no código original: o teste procura o dia de hoje no seletor sem
  considerar que o rótulo é diferente. Defeito do teste, não corrigido aqui.

### Pendências

- Mensagens do servidor, `AccountScreen` e `StudySyncWorker` não foram alterados:
  outra sessão mexe neles e o restante pertence à T49.
- T47 a T49.

**Estado: aprovada pelo usuário em 2026-12-30, que autorizou também T47 a T49
com commit, PR e merge de cada uma.**


## T47 — Textos em inglês e espanhol

Branch `t47-ingles-e-espanhol`, a partir da `main` com a T46.

### Alterações

- `strings.xml` nos três idiomas: `values` (inglês, padrão para os demais
  idiomas), `values-pt` (os textos que já existiam) e `values-es`.
- O app segue o idioma do aparelho. Em inglês as datas usam o mês por extenso
  ou abreviado (`Dec 7, 2026`), sem ambiguidade entre dia e mês.
- `StudyNotesFlashcards` reconhece definições em português, inglês e espanhol.
- `TranslationsTest` (novo): os três arquivos têm os mesmos textos e parâmetros.
- Os testes instrumentados que fixavam `pt-BR` seguem o idioma do aparelho.

### Testes e resultados

- `testDebugUnitTest`, `assembleDebug`, `assembleDebugAndroidTest` e
  `lintDebug`: 0 erros. O lint avisa da quantidade `many` em português e
  espanhol, que só vale para milhões e não ocorre no app.
- Emulador temporário API 37 sem rede, em inglês e com o sistema em espanhol:
  `BookshelfUiTest`, `ManualStudyOfflineE2eTest` e `CalendarStudyOfflineE2eTest`
  OK. Em inglês, também `StudyNotesTextsTest`.
- Capturas de `DesignScreenshotsTest` em inglês e espanhol conferidas: sem texto
  cortado nas telas principais.

### Pendências

- Mensagens do servidor, e-mails e flashcards do Gemini: T49.
- Branches abertas que acrescentam textos em `values/strings.xml` (como a T45)
  precisam levá-los aos três arquivos.

**Estado: concluída, com PR e merge autorizados pelo usuário em 2026-12-30.**

## T49a — Flashcards e página do Notion no idioma do usuário

Branch `t49-servidor-e-ia-no-idioma`, a partir da `main` com T46 e T47.

### Alterações

- O app envia `Accept-Language` em todas as chamadas (`StudyHttpClient`).
- `RequestLanguage` (backend) escolhe português, inglês ou espanhol. Sem o
  cabeçalho, usa português, por causa dos apps já instalados; outros idiomas
  usam inglês. O texto recebido nunca entra no prompt nem na página.
- Cartões novos saem no idioma do pedido (`flashcards-v5.txt`). Correções e
  alternativas de cartões existentes seguem o idioma do próprio cartão
  (`flashcard-refresh-v2.txt`, `flashcard-wrong-options-v4.txt`).
- A página de retorno do Notion segue o idioma do navegador.

### Testes e resultados

- `mvn test` com o JDK 25 de `~/.jdks`: 114 testes, 0 falhas. Incluem o idioma
  escolhido pelo cabeçalho, o prompt em espanhol e a página em inglês.
- `testDebugUnitTest`, `assembleDebug` e `lintDebug`: OK.
- Não executados: geração real no Gemini com os prompts novos (sem chave neste
  ambiente), testes com PostgreSQL e testes instrumentados.

### Pendências

- **T49b:** erros por código e e-mails no idioma. A branch local
  `corrigir-sincronizacao-mensagens-banco` já altera esses arquivos; fazer
  depois que ela entrar na `main`. Ela fixa a validação em `pt_BR`
  (`spring.web.locale-resolver=fixed`), o que precisa ser revisto na T49b.
- **T48:** opções visuais prontas, aguardando a escolha do usuário. Ao trocar o
  idioma no app, `Locale.getDefault()` precisa acompanhar, pois é ele que vai no
  `Accept-Language`.
- Só passa a valer depois de publicar o backend no Render.

**Estado: T49a implementada, com PR e merge autorizados pelo usuário em
2026-12-30; T49 continua aberta pela T49b.**

## T48 — Escolha do idioma no Perfil

Branch `t48-escolha-de-idioma`, a partir da `main` com T46, T47 e T49a. O usuário
escolheu a opção A (janela com lista, igual à do tema) entre três protótipos.

### Alterações

- Perfil → Configurações → Idioma: Sistema, Português (Brasil), English e
  Español. A janela continua aberta depois da troca, já no idioma novo.
- `AppLanguageStore`: no Android 13 ou mais novo a escolha fica no sistema e
  também aparece nas configurações do Android (`locales_config.xml`); antes
  disso, fica nas preferências do app.
- Notificações do Pomodoro e lembretes usam o idioma escolhido, e o
  `Accept-Language` enviado ao servidor também.
- As janelas de tema e de idioma usam o mesmo componente, que agora informa a
  opção marcada ao leitor de tela.
- `build.gradle.kts`: um App Bundle leva todos os idiomas, pois a loja
  entregaria só os do aparelho.

### Testes e resultados

- `testDebugUnitTest`, `assembleDebug`, `assembleDebugAndroidTest` e
  `lintDebug`: 0 erros.
- Emulador temporário API 37, sem rede e em espanhol: `AppLanguageUiTest` (novo),
  `BookshelfUiTest` e `ManualStudyOfflineE2eTest` OK.
- Caminho do Android 12 ou anterior: simulado na API 37 com uma alteração
  temporária, não commitada. `AppLanguageUiTest` OK; idioma mantido ao girar a
  tela, no tema escuro, ao reabrir o app e na notificação do Pomodoro.
- Não executados: aparelho ou emulador real com Android 12 ou anterior (só há
  imagem da API 37 instalada), texto do lembrete diário e a suíte
  instrumentada completa.

### Limitação

- Quem escolher o idioma no Android 12 e atualizar para o 13 volta a "Sistema" e
  precisa escolher de novo.

**Estado: concluída, com PR e merge autorizados pelo usuário em 2026-12-30.
Próxima: T49b, depois da branch `corrigir-sincronizacao-mensagens-banco`.**

---

## Correção — Sincronização silenciosa, mensagens em inglês e banco aberto

Pedido do usuário (2026-12-30), após a conferência geral do código: corrigir os
três primeiros pontos, com testes e sem limpeza de estilo.

### Alterações

- `StudySyncWorker`: resposta malformada, conflito sem detalhes e erro do SQLite
  agora mostram o aviso e são tentados de novo. Dados que esta versão não
  reconhece param a sincronização com o pedido de atualizar o app: a página é
  desfeita inteira e o cursor não avança, então nada é pulado nem perdido.
- `AccountScreen`: os erros usam textos do app conforme a etapa e o código HTTP,
  em vez do texto do servidor.
- Backend: respostas de autenticação e sincronização e os e-mails de código em
  português; mensagens de validação sempre em `pt_BR`.
- Senha errada: o servidor envia `"code": "INVALID_CREDENTIALS"` e o app compara
  esse código na exclusão da conta (aprovado pelo usuário em 2026-12-30). O texto
  "Email or password is incorrect." continua nos dois lados por enquanto: no
  servidor, para apps antigos; no app, para o servidor ainda não publicado.
  Remover depois de publicar o backend e atualizar o app do telefone.
- `StudyDatabase.shared`: uma conexão única no processo para as telas e o
  lembrete, sem abrir outra a cada troca de conta. Trabalhos curtos continuam
  com `use`; `TrialExpiryWorker` agora fecha a dele.
- `ReviewReminderReceiver`: lê o banco fora da thread principal (`goAsync`) e só
  notifica se a conta ainda for a mesma.

### Testes e resultados

- Novos: `SyncFailureTest` (5), `ReviewReminderTest` (1),
  `AccountDeletionPasswordTest` (3),
  `AccountErrorMessageTest` (2) e casos em `StudyApiIntegrationTest`.
- Backend `mvn test` com JDK 25: 105 testes, sem falhas.
- Android `testDebugUnitTest`, `assembleDebug`, `assembleDebugAndroidTest` e
  `lintDebug`: sem falhas.
- Emulador API 37 descartável, sem rede: 15 classes de sincronização, banco,
  conta, período gratuito, lembrete e Pomodoro OK. Quatro delas falharam na
  primeira execução com o aviso "System UI isn't responding" sobre a tela
  (máquina sobrecarregada) e passaram depois de reiniciar o emulador.

### Problemas e pendências

- Parte dos primeiros testes rodou por engano no emulador de outra sessão
  (`Medium_Phone_API_37.0`): os dados do app nele foram apagados.
- Não executados: suíte instrumentada completa, testes que pedem backend real
  (`RejectedSyncChangeTest`, `SyncConflictResolutionTest` e `FlashcardSyncTest`
  os ignoram sem ele), `*PostgresIT` e o envio real de e-mail.
- Os textos do backend só mudam para o usuário depois da publicação no Render.
- Fora do escopo: chamadas HTTP dentro de transação e `markAccepted` O(n²)
  (resolvidos na tarefa seguinte).

**Estado: aguardando aprovação do usuário. Próxima tarefa recomendada: publicar
o backend no Render.**

---

## Limpeza — Classes grandes, Javadocs e estilo

Pedido do usuário em 2026-12-30: resolver os pontos restantes da análise e manter
Javadoc/KDoc só onde é estritamente necessário, em inglês. A regra também foi
registrada nas instruções pessoais do usuário (`~/.claude/CLAUDE.md`).

### Alterações

- `StudyDatabase.kt` (1.769 linhas) virou uma fachada de cerca de 215 linhas com
  a mesma API. O conteúdo foi para `StudyDatabaseSchema`, `StudyTables`,
  `FlashcardTables`, `NotionSourceTable`, `SyncTables`, `AccountDataTables`,
  `StudyRows`, `LegacyPreferencesMigration` e `DatabaseTransactions`. O SQL não
  mudou, exceto a consulta nova de `markAccepted`.
- Telas divididas sem mudar o visual: `StudyApp` (`StudyWorkspace`,
  `SyncNotices`, `BottomNavigation`, `AccountStatusUi`), `AppNavigation`
  (`Routes`, `NavigationTransitions` e um arquivo por grupo de rotas), Perfil,
  Pomodoro, Calendário e Flashcards do assunto.
- `markAccepted` consulta só a pendência confirmada, sem reler a fila inteira.
- Backend: o e-mail de código é enviado fora da transação. O código anterior só é
  apagado depois do envio; se o envio falha, apaga-se o código novo e, no
  cadastro, a conta ainda não confirmada.
- Javadoc/KDoc: mantidos 30, curtos e em inglês; os demais foram removidos.
- Imports sem uso, linhas em branco, `this`, 34 textos e funções sem uso.
- `CalendarStudyOfflineE2eTest` falhava no penúltimo dia do mês, porque o
  calendário descreve o dia atual como "Today, ..."; o teste usa outra data.

### Testes e resultados

- Backend `mvn test` com JDK 25: 106 testes, sem falhas (novo: envio sem
  transação aberta e troca do código anterior).
- Android `testDebugUnitTest`, `assembleDebug`, `assembleDebugAndroidTest` e
  `lintDebug`: sem falhas.
- Emulador API 37 próprio, sem rede: as 32 classes instrumentadas. Falharam o
  teste do calendário (corrigido e repetido com sucesso) e, uma vez,
  `DesignScreenshotsTest`; esta falha intermitente também ocorre na versão
  anterior e passou nas 5 repetições seguintes.
- 15 capturas de tela antes e depois: 14 idênticas; em Configurações, só 1 pixel
  de deslocamento, da animação do painel.

### Problemas e pendências

- Não executados: testes que pedem backend real (ignorados sem ele),
  `*PostgresIT` e envio real de e-mail.
- A divisão pode conflitar com as branches da T45 e da T47, que mexem nos mesmos
  arquivos.

**Estado: aguardando aprovação do usuário. Próxima tarefa recomendada: publicar
o backend no Render.**

---

## Merge da `main` (T47, T48 e T49a) na branch de correção e limpeza

Pedido do usuário em 2026-12-31, na branch `corrigir-sincronizacao-mensagens-banco`.

### Alterações

- A escolha de idioma foi levada para os arquivos divididos: `StudyWorkspace`,
  `ProfileGraph` e `ProfileSettings` (janela única para tema e idioma).
- Os 34 textos sem uso saíram dos três idiomas, e os 8 textos novos de conta e
  sincronização entraram também em inglês e espanhol.
- `StudySyncWorker`: a mensagem de recusa segue o idioma escolhido no app também
  no Android 12 ou anterior.
- Testes: a data de `GeneratedFlashcardsUiTest` segue o idioma do aparelho.
- Configurações (aprovado pelo usuário em 2026-12-31): com a linha "Idioma", o
  painel abria pela metade e escondia "Sair" e "Excluir conta". Agora abre
  inteiro e rola quando não cabe na tela.

### Testes e resultados

- Backend `mvn clean test` com JDK 25: 117 testes, sem falhas.
- Android `testDebugUnitTest`, `assembleDebug`, `assembleDebugAndroidTest` e
  `lintDebug`: sem falhas.
- Emulador API 37 próprio, em inglês e sem rede: as 33 classes instrumentadas.
  Duas falharam na primeira execução, pela data e pelo painel acima, e passaram
  depois. Com o painel corrigido, repetidas as classes de conta, idioma e telas.
- Não executados: `*PostgresIT`, testes que pedem backend real, geração real no
  Gemini, envio real de e-mail e Android 12 ou anterior.

### Pendências

- T49b: as mensagens do servidor e os e-mails continuam só em português
  (`spring.web.locale-resolver=fixed`).

**Estado: merge concluído localmente.**

---

## Merge da T45 na branch de correção e limpeza

Pedido do usuário em 2026-12-31.

### Alterações

- As mudanças da T45 foram levadas para os arquivos divididos: `FlashcardTables`
  (primeira revisão no dia seguinte), `FlashcardSubjectNotion` e `StudyGraph`.
- Os 14 textos novos e o subtítulo da tela, que vieram só em português, entraram
  também em inglês e espanhol.
- Javadocs da T45 reduzidos ao que o código não mostra.

### Testes e resultados

- Android `testDebugUnitTest` (67 testes), `assembleDebug`,
  `assembleDebugAndroidTest` e `lintDebug`: sem falhas.
- Emulador API 37 próprio, em inglês e sem rede: as 34 classes instrumentadas,
  sem falhas.
- Começar estudo conferida por captura em inglês e espanhol, no tema escuro.
- O backend não mudou neste merge; os testes dele não foram repetidos.
- Não executados: Notion e Gemini reais e testes que pedem backend real.

**Estado: merge concluído localmente. Próxima tarefa recomendada: enviar a branch
e abrir o PR para a `main`.**

---

## T49b — Erros por código e e-mails no idioma do usuário

Branch `t49b-erros-e-emails-no-idioma`, a partir da `main` com a branch
`corrigir-sincronizacao-mensagens-banco` (PR 15, que inclui a T45), autorizada
pelo usuário em 2026-12-31.

### Alterações

- Todo erro tratado pelo servidor leva `code` (`ApiErrorCode`, `SyncRejection` e
  `GENERATION_*`). O `detail` continua em português, para os apps já instalados;
  por isso `spring.web.locale-resolver=fixed` foi mantido.
- O app não mostra mais texto vindo do servidor. A recusa de sincronização era o
  único caso: ele guarda o código e traduz ao exibir, então o aviso acompanha a
  troca de idioma. Recusas gravadas por versões anteriores, ou de um servidor sem
  códigos, usam a mensagem geral. Um aviso de envio recusado já gravado como texto
  aparece como estava até a próxima sincronização.
- E-mails de verificação e de senha em inglês, português ou espanhol, conforme o
  `Accept-Language`; sem o cabeçalho, português.

### Testes e resultados

- Backend `mvn clean test` com JDK 25: 121 testes, sem falhas (H2).
- Android `testDebugUnitTest`, `assembleDebug`, `assembleDebugAndroidTest` e
  `lintDebug`: sem falhas.
- Emulador API 37 próprio, sem rede: `SyncFailureTest`, `SyncRefusalLanguageUiTest`
  (nova), `AppLanguageUiTest`, `AccountDeletionUiTest` e
  `StudyDatabasePersistenceTest`, sem falhas. Três testes falharam na primeira
  execução porque o pedido de permissão de notificações cobria a tela; passaram
  com a permissão concedida.
- Não executados: suíte instrumentada completa, `*PostgresIT`, testes que pedem
  backend real e envio real de e-mail.

### Pendências

- Só passa a valer no servidor depois de publicar o backend no Render.

**Estado: T49b implementada; T49 concluída no código, com a publicação pendente.
Próxima tarefa recomendada: publicar o backend no Render.**

---

## Manutenção — Documentação do funcionamento atualizada

Pedido do usuário em 2027-01-01. Só documentação; nenhum código mudou.

### Alterações

- `study-app-ui-android/APP_RULES.md`: Início e Minha estante conforme o redesign;
  flashcards por assunto, geração e quantidade de perguntas, páginas e contas do
  Notion, atualização de cartões, múltipla escolha e continuação da revisão (T36 e
  T39 a T44); confirmação de saída e exclusão (T37); erro sem rede (T38); tema;
  endereço da API nos builds debug e release.
- `docs/SYSTEM_DESIGN.md` e `.html`: funcionalidades, dados, rotas, limites da IA,
  Notion, migrações até a V11 e variáveis. O ensaio de hospedagem de dezembro de
  2026 foi mantido como registro.

### Verificação

- Textos conferidos com o código do app e do backend. O HTML foi gerado do Markdown
  e tem o mesmo conteúdo. Nenhum build ou teste foi executado.

**Estado: concluído. Próxima tarefa recomendada: publicar o
backend no Render.**

---

## T50 — Explicar por que a resposta está certa ou errada

Pedido e aprovado pelo usuário em 2027-01-01, com a opção B do artifact
"Explicação da resposta". Nova funcionalidade, na branch `t50-explicacao-da-resposta`.

### Alterações

- Backend: campo `explanations` no cartão (motivo da certa e das três erradas, na
  ordem de `wrongOptions`), no CRUD, na sincronização e na migração V12. Os prompts
  de geração (v6), alternativas erradas (v5) e atualização (v3) pedem os motivos na
  mesma chamada. Motivos incompletos ou inválidos não descartam o cartão.
- A saída do Gemini passou de 8.192 para 16.384 tokens e o prazo de 45 para 60
  segundos, porque a resposta ficou maior.
- Android: SQLite v11; o motivo acompanha a alternativa embaralhada e abre dentro
  dela. Com motivos, o painel de baixo só aparece para a resposta completa de cartões
  com resumo. Cartões antigos continuam como estavam; um cartão antigo sem
  alternativas recebe os motivos quando o Gemini criar as alternativas dele.
- Editar pergunta, resposta ou alternativas apaga os motivos; mudar só o assunto os
  mantém. Um cartão corrigido pelo Notion nunca fica com os motivos antigos.
- Textos em português, inglês e espanhol.

### Testes e resultados

- Backend `mvn -o test` com JDK 25: 123 testes, sem falhas (H2).
- Android `testDebugUnitTest` (71), `assembleDebug`, `assembleDebugAndroidTest` e
  `lintDebug`: sem falhas.
- Emulador temporário, sem rede, com sete classes de flashcards e banco (38 testes),
  incluindo a migração da v10 e o teste novo da tela. Na execução conjunta, três
  falharam por dados deixados entre as classes: `FlashcardOfflineUiTest`,
  `GeneratedFlashcardCollectionUiTest` e
  `signedOutDemoWithoutSavedCardsKeepsTheReviewUnchanged`. Os três passaram isolados,
  com os dados do app limpos.
- Não executados: Gemini real, V12 em PostgreSQL (`*PostgresIT`), sincronização com
  backend real e suíte instrumentada completa.

### Pendências

- Publicar o backend no Render antes de instalar o app novo. Até lá, nenhum cartão
  recebe explicação.
- Conferir com o Gemini real a qualidade dos motivos e se uma geração de 20 cartões
  cabe no limite de tokens e no prazo.

**Estado: T50 implementada; faltam a validação com Gemini real e PostgreSQL e a
publicação. Próxima tarefa recomendada: publicar o backend no Render.**

## T51 — Gerar cartões a partir de uma foto

Registrada no plano em 2027-01-01 a pedido do usuário, depois da avaliação de um
vídeo sobre divulgação de apps que mostrava um leitor de livros pela câmera. Só o
registro foi aprovado; nenhum código foi alterado e nenhum teste foi executado.

Antes de implementar: terminar a T50, testar o reconhecimento de texto com fotos
reais (livro impresso e letra de mão), conferir a biblioteca e mostrar opções visuais.

**Estado: T51 pendente, aguardando aprovação para implementar. A próxima tarefa
recomendada continua sendo publicar o backend da T50 no Render.**
