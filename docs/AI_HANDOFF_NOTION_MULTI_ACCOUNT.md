# Contexto para outro chat de IA — Study App e Notion com várias contas

Atualizado em 2026-12-19. Este documento reúne as decisões do usuário e o
estado conhecido do trabalho para que outro chat possa continuar sem depender
do histórico da conversa.

## Pedido mais recente

Cada usuário do Study App precisa poder conectar **várias contas/workspaces do
Notion** usando a autorização oficial do Notion. Na geração de flashcards, o
usuário deve escolher qual conexão Notion será usada. A busca, a prévia e a
leitura para geração devem ficar vinculadas a essa escolha.

Uma conexão OAuth por conta Study App não é suficiente: o mesmo usuário deve
poder manter mais de uma conexão Notion ativa. O fluxo de geração deve indicar
qual conexão selecionada será usada; não se deve inferir a conta Notion pelo
e-mail da conta Study App.

## Contexto do produto e escolhas já feitas

- O projeto é um aplicativo Android nativo em Kotlin/Jetpack Compose, com API
  Java/Spring Boot e PostgreSQL. No Android, SQLite atende a interface e mantém
  o uso offline; a sincronização remota é autenticada por conta.
- O projeto é para teste pessoal e o orçamento definido é R$ 0/mês. Não habilitar
  faturamento, recursos pagos, recarga automática ou fallback pago.
- A API é hospedada remotamente e o usuário informa que o deploy é automático
  após commit/push segundo o pipeline já configurado. Configurações secretas
  devem ser cadastradas no ambiente do serviço de backend e não em arquivos do
  repositório ou no APK.
- O JDK do Gradle está fixado em Eclipse Adoptium 25 para não depender do JRE
  selecionado pela extensão Java do VS Code, que causava `jlink ... does not
  exist`.
- Leia `AGENTS.md`, `docs/IMPLEMENTATION_PLAN.md`, `docs/PROGRESS.md`,
  `study-app-ui-android/APP_RULES.md`, `backend/README.md`,
  `.github/copilot-instructions.md` e o ADR
  `docs/architecture/0001-offline-first-and-user-data.md` antes de alterar o
  projeto. Preserve as alterações locais existentes.

## Funcionalidades conversadas

### Usabilidade de estudo e navegação

O usuário listou como melhorias desejadas:

- corrigir contraste/legibilidade da tela de login no tema escuro;
- manter o e-mail visível e bloqueado durante a etapa de código de verificação;
- tolerar o cold start do backend depois de inatividade, inclusive ao sincronizar
  ou salvar um estudo;
- evitar que o teclado cubra campos de duração, intervalo e número de sessões;
- impedir que nomes longos de assunto deformem o cabeçalho do cronômetro;
- manter comportamento previsível ao usar voltar, alternar abas/telas e retomar o
  Pomodoro;
- adequar a demonstração de flashcards ao assunto e aos metadados do estudo, em
  vez de usar assunto fixo.

Esses itens foram registrados como T25, T26 e T27 no plano. Consulte o progresso
atual para ver o estado de validação de cada um.

### Flashcards com estudos salvos

O usuário aprovou uma geração fundamentada nos dados salvos de cada estudo. O
formato estruturado inclui assunto e registros com data, descrição, duração e
quantidade de sessões. O ID interno do estudo não vai para a IA.

- As descrições são a fonte factual; o modelo não deve inventar fatos.
- A data ajuda a priorizar conteúdo recente. Duração e sessões são contexto para
  abrangência/detalhe, não fatos do assunto.
- O Android mostra os estudos e pede consentimento antes de enviar o conteúdo ao
  backend e Gemini Free.
- Sugestões devem abrir no editor existente para revisar, editar, excluir e
  selecionar antes de salvar localmente.
- Limites registrados: até 100 estudos recentes e 8.000 caracteres de descrição.
- A rota existente é `POST /api/flashcards/generate-from-studies`.
- O prompt está em `backend/src/main/resources/prompts/flashcards-v1.txt`.
- Não alterar o fluxo local/offline de demonstração nem o armazenamento dos
  cartões ao implementar a seleção de conexões Notion.

### Uso de anotações Notion

O usuário primeiro decidiu integrar uma conexão interna, mas depois esclareceu
que cada pessoa deve autorizar a própria conta Notion. Agora confirmou que quer
também várias contas Notion vinculadas simultaneamente e escolher uma na hora
de gerar os cartões. Essa decisão **substitui** o modelo de token interno único
e e-mail permitido.

## Comportamento esperado para múltiplas contas Notion

1. Uma conta autenticada no Study App pode iniciar quantos vínculos Notion forem
   permitidos pelo produto, cada um passando pelo OAuth do Notion.
2. A autorização identifica o workspace/usuário Notion e quais páginas foram
   selecionadas no consentimento do Notion. O app mostra conexões distinguíveis
   (por exemplo, nome do workspace e identidade Notion disponível) para o usuário.
3. O usuário escolhe **uma conexão Notion** para cada geração, pesquisa páginas
   acessíveis por ela, escolhe até cinco e confere a prévia antes do consentimento
   final para envio ao Gemini.
4. A requisição de geração inclui uma identidade opaca da conexão escolhida e os
   IDs das páginas. O servidor confere que essa conexão pertence à conta Study
   App autenticada e usa o token daquela conexão para buscar as páginas. Nunca
   aceite `userId` como autoridade vindo do Android.
5. IDs de conexão/página, URLs e tokens não devem ser incluídos no material
   enviado ao Gemini. O modelo recebe apenas título/texto das páginas e os
   metadados de estudo previamente autorizados.
6. Deve ser possível desconectar uma conta Notion específica sem desconectar as
   outras. Remover/revogar uma conexão não pode apagar estudos nem flashcards já
   salvos.
7. Contas diferentes do Study App não podem consultar, pré-visualizar, usar ou
   desconectar conexões Notion umas das outras. Se o mesmo Notion for conectado
   por duas contas Study App, cada autorização/token continua isolado.
8. Tratar cancelamento/recusa no Notion, estado OAuth expirado/repetido, falha
   de rede, refresh token inválido, conexão desconectada pelo Notion e ausência
   de conexão com mensagens claras e opção de tentar novamente.

## Orientação técnica para a implementação

Usar uma integração OAuth pública do Notion, com client ID/secret no backend.
Não distribuir o client secret ou tokens Notion no Android. O fluxo OAuth usa o
callback HTTPS do backend, valida `state` aleatório de uso único vinculado ao
usuário autenticado e troca o código pelo servidor. Guardar access token e
refresh token criptografados em repouso; a chave de criptografia fica no segredo
do ambiente do backend, é estável entre deploys e não pode ser regenerada sem
recriptografar os registros. Implementar refresh com rotação do refresh token.

O esquema de conexões precisa suportar várias linhas por usuário Study App:
use um ID estável da conexão OAuth como chave primária e `user_id` como chave
estrangeira indexada. Não use `user_id` sozinho como PK. Guardar metadados
seguros para diferenciar vínculos, como workspace ID/nome e dados de proprietário
que o OAuth realmente retornar. Evite expor tokens em DTOs, logs, exceções ou
respostas HTTP.

A integração atual de páginas recebe o token como argumento nas chamadas
Notion API. Refatorar para que cada pesquisa/prévia carregue o token pela
combinação autenticada `(user_id, connection_id)`. Ao receber 401, fazer no
máximo um refresh e repetir a chamada; concorrência de refresh deve evitar
sobrescrever tokens rotacionados. A operação de busca, prévia e geração precisa
ter limites de páginas, blocos, profundidade, requisições e caracteres.

O Android deve incluir a escolha de conexão dentro do fluxo de geração T28:
listar conexões, conectar nova conta, selecionar uma, listar páginas dessa
conexão, conferir texto e consentir. Uma tentativa OAuth pode abrir o navegador
ou Custom Tab e retornar por callback web/deep link ou por polling autenticado;
escolher o fluxo mais simples que funcione com a hospedagem HTTPS e o app atual,
sem expor o code/token no app além do estritamente necessário.

### Rotas indicativas (ajustar às convenções existentes)

- Listar conexões da conta: `GET /api/notion/connections`.
- Iniciar autorização OAuth: `POST /api/notion/oauth/authorize`.
- Callback HTTPS público, protegido pelo `state`: `GET /api/notion/oauth/callback`.
- Consultar resultado OAuth pelo usuário/estado: `GET /api/notion/oauth/status`.
- Remover uma conexão própria: `DELETE /api/notion/connections/{connectionId}`.
- Buscar páginas na conexão escolhida: `POST /api/notion/pages/search` com
  `connectionId` e query.
- Pré-visualizar páginas: `POST /api/notion/pages/preview` com `connectionId`
  e até cinco page IDs.
- Geração estruturada: incluir o `connectionId` e page IDs na requisição da
  rota existente; verificar propriedade antes de consultar qualquer página.

Os nomes/verbos finais devem seguir os padrões do backend. Rotas de dados devem
exigir JWT. Apenas o callback OAuth deve ser público; `state` é imprevisível,
curto, vinculado a usuário, expirável e de uso único.

## Configuração externa esperada

Depois de implementar e testar, criar uma integração **OAuth pública** no portal
de desenvolvedores Notion, em vez de usar o token interno da tela mostrada antes.
Configurar instalação em qualquer workspace, callback HTTPS exato publicado no
backend e somente as capacidades mínimas de leitura necessárias. O consentimento
OAuth do Notion permite ao usuário selecionar as páginas que compartilha com a
integração. O usuário precisa autorizar o app em cada conta/workspace que quer
conectar.

Variáveis previstas no backend:

- `NOTION_OAUTH_CLIENT_ID`;
- `NOTION_OAUTH_CLIENT_SECRET`;
- `NOTION_OAUTH_REDIRECT_URI` (idêntico ao callback cadastrado no portal);
- `NOTION_TOKEN_ENCRYPTION_KEY` (32 bytes codificados em Base64; gerar e guardar
  como segredo estável do backend);
- `NOTION_API_VERSION` (usar a versão atual documentada pelo Notion).

Não configurar `NOTION_API_TOKEN` nem `NOTION_ALLOWED_EMAIL` no modelo final.
Como o usuário indica deploy automático ao comitar/enviar alterações, secrets
devem ser cadastrados no serviço de hospedagem antes/depois do deploy, sem
commitar valores. Não publicar efetivamente nem alterar credenciais externas
sem autorização específica para essas ações.

## Estado do trabalho no workspace na última atualização

A T31 está implementada no backend e no Android e foi validada localmente com um
Notion falso. Evidências, limitações e pendências estão na seção T31 de
[PROGRESS.md](PROGRESS.md). Faltam a integração OAuth pública, os segredos, a
publicação e o teste com workspace real.

Não descartar alterações preexistentes T27–T30, JDK/Gradle T29, arquivos de IDE,
crash logs ou documentação. O `git status --short` inclui vários arquivos do
usuário e alterações anteriores; revisar diffs antes de limpar/formatar qualquer
coisa.

## Validação necessária antes de declarar concluído

- Teste de migração H2 e PostgreSQL para várias conexões por usuário e cascade ao
  excluir conta.
- Testes de OAuth state: vínculo ao usuário, expiração, cancelamento, replay,
  callback inválido e isolamento entre duas contas Study App.
- Testes de criptografia/autorização: tokens cifrados no DB, chave ausente/inválida,
  refresh rotacionado e desconexão/revogação.
- Testes Notion com dois tokens fake/workspaces: cada busca, prévia e geração usa
  exatamente a conexão selecionada; impedir ID pertencente a conexão alheia.
- Teste do pedido ao Gemini confirmando ausência de token, IDs e URLs e presença
  somente dos títulos/conteúdos consentidos e dos metadados de estudo.
- Android: conexão de várias contas, seleção por geração, cancelamento OAuth,
  voltar/trocar telas, loading/erro/retry, confirmação textual e disconnect de
  apenas uma conexão. Teste unitário/Compose conforme a arquitetura disponível.
- Backend: `JAVA_HOME=/home/luan/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2
  mvn clean test`.
- Android em `study-app-ui-android/`:
  `./gradlew --no-daemon --no-configuration-cache :app:testDebugUnitTest
  :app:assembleDebug :app:lintDebug`.
- `git diff --check` e inspeção final dos diffs. Registrar limitações e que
  workspace real só foi validado se um OAuth real for executado.

## Referências oficiais Notion

- [Visão geral de autorização](https://developers.notion.com/guides/authorization/overview): diferencia conexão interna e OAuth; indica public integration, authorization URL, state, callback e consentimento por usuário.
- [Criar token OAuth](https://developers.notion.com/reference/create-a-token): troca do authorization code por access/refresh token via Basic Auth no backend.
- [Refresh token](https://developers.notion.com/reference/refresh-a-token): renova access e refresh tokens.
- [Revogar token](https://developers.notion.com/reference/revoke-token): endpoint OAuth para revogação.
- [Buscar páginas](https://developers.notion.com/reference/post-search) e [ler blocos filhos](https://developers.notion.com/reference/get-block-children).

