# Instruções para agentes — Study App

## Retomada obrigatória

Antes de iniciar qualquer tarefa:

1. Leia `docs/IMPLEMENTATION_PLAN.md` e `docs/PROGRESS.md`.
2. Consulte `git status --short` e os diffs relevantes. Preserve alterações
   existentes do usuário; não atribua a si mudanças anteriores.
3. Leia o código envolvido antes de propor criar ou substituir estruturas.
4. Consulte `study-app-ui-android/APP_RULES.md`, `backend/README.md`,
   `.github/copilot-instructions.md` e o ADR
   `docs/architecture/0001-offline-first-and-user-data.md`, conforme o escopo.
5. Identifique a tarefa pelo ID estável do plano e confirme se há autorização
   na conversa. Planejamento e recomendação não significam aprovação.

Os documentos são referências de continuidade, não prova de que o código está
correto ou de que testes passaram. Confira as evidências. Instruções explícitas
do usuário prevalecem; registre decisões novas sem apagar o histórico relevante.

## Requisitos definidos

- Android nativo Kotlin/Jetpack Compose e backend Java/Spring Boot.
- Arquitetura offline-first: SQLite atende a interface; a sincronização
  autenticada mantém o registro remoto privado por conta.
- Após 30 dias sem conta, preservar dados e progresso do Pomodoro, bloquear
  novas operações até autenticação e permitir vínculo posterior. O fluxo atual
  exige login na tela de conta para voltar a usar o app; não há modo de leitura
  separado implementado. Nunca restaurar a exclusão automática por vencimento.
- Primeiro lançamento para testes pessoais do proprietário.
- Orçamento mensal máximo de **R$ 0**. Não contratar recursos pagos, habilitar
  faturamento, recarga automática ou fallback pago. Cotas gratuitas devem
  interromper a operação com mensagem clara ao esgotarem.
- Objetivo: backend, PostgreSQL e geração real de flashcards na nuvem, sem
  depender do computador pessoal ligado. O frontend continua instalado como
  aplicativo Android e deve usar a API HTTPS publicada.
- Avaliar Gemini Free. Provedores configuráveis por chave de API são uma
  evolução futura. Não presumir créditos de API por assinatura ChatGPT/Claude;
  verificar regras e eventuais benefícios oficiais na etapa de integração.

## Desenvolvimento e aprovação

- Execute uma tarefa aprovada por vez. Explique o escopo antes de editar.
- Ao terminar, relate o resultado e aguarde aprovação antes da próxima tarefa.
  A autorização existente na conversa pode dispensar repetir uma pergunta.
- Diferencie correção, melhoria e nova funcionalidade.
- Reutilize componentes, serviços, contratos e regras existentes. Preserve
  funcionalidades e não modifique arquivos fora do escopo sem necessidade clara.
- Prefira soluções simples, seguras e de baixo custo. Não reescreva o projeto,
  troque tecnologias ou acrescente dependências sem benefício demonstrável.
- Não misture preparação de deploy com publicação efetiva: credenciais,
  contas externas e decisões ainda pendentes devem ser resolvidas na etapa certa.
- Em tarefas apenas documentais, não altere código funcional nem execute
  instalações ou builds desnecessários.

## Organização e convenções preservadas

Estas regras consolidam as instruções existentes; mantenha os documentos de
origem e aplique também as orientações específicas da área alterada.

- Android: organizar por feature e responsabilidade (`ui`, `domain/model`,
  `domain/repository`, `data/local`, `data/remote`, `data/sync`, `data/mock`).
  Componentes visuais compartilhados em `ui/components`; navegação em `navigation`.
- Workers, receivers e services Android pertencem à camada de dados da feature.
- Backend: controllers traduzem HTTP; services coordenam regras e transações;
  SQL, `JdbcTemplate` e mapeamento ficam em repositories.
- Separe blocos `if`, `for`, `forEach`, `do`/`while`, `switch`/`when` e pipelines
  de Stream com uma linha em branco antes e depois do bloco/expressão completo.
  Preserve `} else {` e `} else if (...) {` juntos; não separe condição e chave.
  Preserve expressões condicionais usadas como argumento ou valor.
- Extraia métodos privados para nomear etapas não triviais e reduzir repetição.
  Utilitários sem estado só quando melhorarem claramente a responsabilidade.
- Evite classes internas, exceto tipos pequenos exclusivos da classe externa.
- Nomeie dependências pelo tipo (`studyDataRepository`, `authenticationService`),
  evitando nomes genéricos como `repository` ou `service`.
- Use `this` ao acessar membros próprios; `super` para membros/implementações
  herdados quando necessário. Argumentos padrão de construtor usam parâmetros,
  pois a instância ainda não está disponível.

## Segurança e dados

- Proprietário dos dados vem da autenticação no servidor, nunca de um `userId`
  aceito como autoridade do cliente. Valide leitura, alteração e exclusão por conta.
- Preserve BCrypt, validações, expiração/rotação de sessão e armazenamento
  cifrado com Android Keystore. Não registre senhas, tokens ou chaves em logs.
- Segredos não entram no Git nem no APK. Chaves do serviço ficam no backend;
  futuras chaves pessoais exigem fluxo seguro e armazenamento cifrado.
- Use HTTPS em produção e conexão segura ao banco. SQL deve ser parametrizado.
- Alterações de dados e fila local devem ser atômicas. Preserve identidade
  estável, idempotência, versões, cursor e propagação de exclusões.
- Não confunda preservação do trial com a limpeza legada de órfãos do backend:
  esta última já é uma decisão documentada, destrutiva e exige cuidado em migrações.
- Para IA: validar entradas e respostas, limitar tamanho/quantidade, controlar
  repetição, timeout e cotas. Informar limites e tratamento de dados do provedor.

## Testes e evidências

- Acrescente testes adequados ao risco da mudança, com cenários de regressão
  reais. Evite testes triviais que apenas repetem a implementação.
- Execute build, testes e verificações pertinentes; revise bugs, segurança e
  regressões antes de encerrar. Não ampliar/repetir verificações sem motivo.
- Android: tarefas disponíveis incluem `:app:testDebugUnitTest`,
  `:app:assembleDebug`, `:app:assembleDebugAndroidTest`, `:app:lintDebug` e
  `:app:connectedDebugAndroidTest` (requer aparelho/emulador).
- Backend: Maven (`mvn test`/`mvn verify`), quando pertinente. H2 não comprova
  compatibilidade com PostgreSQL; cenários de SQL/concorrência exigem banco real.
- Não trate teste instrumentado compilado como executado. Não declare backend,
  nuvem ou IA validados apenas porque existem arquivos ou mocks.
- Registre comando, resultado, limitações e evidência disponível. Se uma
  verificação necessária estiver pendente, deixe isso explícito no status.
- Não marque uma tarefa como concluída sem implementação e validação dos seus
  critérios; use os estados definidos no plano.

## Comunicação e registro

- Comunique em português, de forma clara, objetiva e com termos explicados
  quando necessário. Apresente opções e recomende uma com justificativa.
- Pergunte apenas decisões não respondidas pelo código ou pela conversa.
- Atualize `docs/PROGRESS.md` ao concluir cada tarefa com: alterações, arquivos,
  comandos/testes e resultados, problemas encontrados, pendências e próxima
  tarefa recomendada. Registre também decisões e aprovações relevantes.
- Use os IDs do plano para evitar renumeração e relatos contraditórios.
- Ao retomar em outra conversa, parta desses registros e inspecione somente o
  código necessário; não refaça toda a análise nem carregue relatórios extensos
  sem necessidade. Resuma evidências, sem colar logs ou dados sensíveis.
