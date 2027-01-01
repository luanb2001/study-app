# Study App Backend

API REST independente para o app Study App, implementada com **Java 25 LTS**,
Spring Boot 3.5, JDBC e PostgreSQL.

## Requisitos e execução

- JDK 25
- Maven 3.8+
- Docker Compose (para iniciar o PostgreSQL local)

```bash
docker compose up -d
export JWT_SECRET="$(openssl rand -base64 32)"
mvn spring-boot:run
```

A API fica disponível em `http://localhost:8080`. No emulador Android, use
`http://10.0.2.2:8080`. Execute os testes com `mvn test`. O volume
`studyapp-postgres` mantém os dados entre reinicializações; `docker compose down`
para o banco sem apagar o volume.

Execute os comandos acima dentro de `backend/`. O backend lê `DATABASE_URL`,
`DATABASE_USERNAME` e `DATABASE_PASSWORD`; por padrão, conecta ao PostgreSQL
local iniciado pelo Compose. O Flyway migra um banco vazio durante a inicialização. Os testes
executados por `mvn test` usam H2 em memória.

Para preparar ou validar o serviço remoto de teste, siga o
[roteiro de publicação, saúde e restauração da T23](../docs/operations/T23.md).

### Regressão do resumo mensal no PostgreSQL (T05)

Com JDK 25, Maven, Bash, OpenSSL e os binários de servidor PostgreSQL 17
(`initdb`, `pg_ctl`, `postgres`) no `PATH`, execute como usuário comum em
`backend/`:

```bash
./scripts/test-postgres-summary.sh
```

O script cria uma instância PostgreSQL em diretório temporário, com senha
gerada para a execução e acesso por `127.0.0.1`. O Maven executa apenas
`StudySummaryPostgresIT`, que inicializa o schema da aplicação nessa instância.
Ao sair, inclusive se o teste falhar, o script para o servidor e remove o
diretório. Os relatórios ficam em `target/surefire-reports/`. Se a porta
sorteada já estiver ocupada, repita o comando ou defina `T05_POSTGRES_PORT`
com uma porta local livre.

A suíte confere o endpoint autenticado e os totais na passagem de dezembro
para janeiro, de janeiro para fevereiro e de fevereiro bissexto para março.
Também cobre o mesmo mês em anos distintos e o total zero para uma conta
sem registros no período.

### Chaves de assunto e migração (T06)

REST e sincronização calculam `subject_key` a partir de `subject` com
`trim().toLowerCase(Locale.ROOT)`. A conta fica em `user_id`. Acentos,
pontuação e espaços internos fazem parte do nome. O ID determinístico de uma
nova revisão continua usando a conta e a chave normalizada.

Ao atualizar um banco existente, faça backup e encerre as instâncias da versão
anterior antes de iniciar a atualizada (ver o procedimento T13 abaixo). Quando
a migração T06 ainda está pendente, o backend recalcula
as chaves dos estudos e das revisões a partir da grafia armazenada. As colunas
de chave comportam 240 caracteres para acomodar a expansão Unicode de um
assunto de 120 caracteres. O PostgreSQL confirma a migração e sua marca em
`data_migrations` na mesma transação. Se dois IDs de revisão da mesma conta
convergirem para a mesma chave, a inicialização aponta uma revisão envolvida e a
transação é revertida. Nesse caso, reconcilie as identidades e o histórico de
sincronização da conta antes de tentar novamente.

Com os pré-requisitos do teste T05, execute a regressão T06 em PostgreSQL
temporário a partir de `backend/`:

```bash
./scripts/test-postgres-summary.sh SubjectKeyPostgresIT
```

### Concorrência da sincronização (T09)

As escritas REST e os lotes de upload bloqueiam a linha da conta em
`app_users` antes de consultar a versão ou calcular a próxima revisão. O
bloqueio dura até o fim da transação que grava os dados e publica os eventos.
Assim, todos os escritores da conta atribuem números de sequência na ordem
em que podem confirmar. Contas distintas podem gravar em paralelo.

Um download consulta até 501 eventos confirmados da conta, entrega até 500
e informa em `hasMore` se encontrou o próximo. O cursor identifica o último
evento entregue e se mantém quando a página está vazia. Um reenvio idêntico
recebe a versão original da operação, inclusive após uma exclusão posterior.
Reutilizar o mesmo `changeId` para conteúdo diferente retorna HTTP 400.

Para reproduzir as disputas entre conexões com PostgreSQL temporário,
execute em `backend/` com os pré-requisitos da T05.

```bash
./scripts/test-postgres-summary.sh SyncConcurrencyPostgresIT
```

## Endpoints

| Método | Rota | Descrição |
| --- | --- | --- |
| `DELETE` | `/api/account` | Exclui a conta autenticada após confirmar a senha atual |
| `GET` | `/api/studies` | Lista registros de estudo |
| `GET` | `/api/subjects/{subject}/studies` | Histórico de um assunto |
| `POST` | `/api/studies` | Registra estudo (`?isReview=true` conclui revisão Pomodoro) |
| `DELETE` | `/api/studies/{studyId}` | Exclui registro e a revisão se não houver mais estudos do assunto |
| `GET` | `/api/studies/scheduled` | Lista agendamentos |
| `POST` | `/api/studies/scheduled` | Cria agendamento |
| `DELETE` | `/api/studies/scheduled/{scheduledStudyId}` | Cancela agendamento |
| `GET` | `/api/studies/summary` | Sequência de dias, horas do mês e assuntos |
| `GET` | `/api/reviews?dueOnOrBefore=AAAA-MM-DD` | Lista revisões, opcionalmente vencidas até a data |
| `PUT` | `/api/reviews/{reviewId}` | Reagenda revisão para hoje ou depois |
| `POST` | `/api/reviews/{reviewId}/complete` | Conclui revisão Pomodoro e registra estudo |
| `POST` | `/api/flashcards` | Cria um cartão e retorna HTTP 201 com `Location` |
| `GET` | `/api/flashcards?subject=Java` | Lista os cartões da conta, com filtro opcional de assunto |
| `GET` | `/api/flashcards/{id}` | Consulta um cartão pelo UUID |
| `PUT` | `/api/flashcards/{id}` | Substitui assunto, pergunta e resposta do cartão |
| `DELETE` | `/api/flashcards/{id}` | Exclui o cartão e retorna HTTP 204 |
| `POST` | `/api/flashcards/generate` | Gera cartões com base nos resumos fornecidos |
| `POST` | `/api/flashcards/generate-from-studies` | Gera cartões com metadados estruturados de estudos da conta |
| `GET` | `/api/notion/connections` | Lista as conexões Notion da conta, sem tokens |
| `DELETE` | `/api/notion/connections/{connectionId}` | Desconecta uma conexão própria e retorna HTTP 204 |
| `POST` | `/api/notion/oauth/authorize` | Inicia o OAuth e retorna `authorizationUrl` e `state` |
| `GET` | `/api/notion/oauth/callback` | Retorno público do Notion, protegido por `state` de uso único |
| `GET` | `/api/notion/oauth/status?state=...` | Resultado da autorização iniciada pela própria conta |
| `POST` | `/api/notion/pages/search` | Busca páginas na conexão escolhida (`connectionId`, `query`) |
| `POST` | `/api/notion/pages/preview` | Prévia de até cinco páginas da conexão (`connectionId`, `pageIds`) |
| `POST` | `/api/reviews/{reviewId}/flashcards/complete` | Atualiza revisão com dificuldade `AGAIN`, `HARD` ou `EASY` |
| `POST` | `/api/auth/register` | Cria conta pendente e envia código de verificação |
| `POST` | `/api/auth/login` | Autentica e retorna token de acesso |
| `POST` | `/api/auth/verify-email` | Verifica e-mail com código de uso único e cria sessão |
| `POST` | `/api/auth/resend-verification` | Reenvia código de verificação |
| `POST` | `/api/auth/password/forgot` | Solicita código de recuperação sem revelar se a conta existe |
| `POST` | `/api/auth/password/reset` | Redefine senha com código de uso único |
| `POST` | `/api/auth/refresh` | Rotaciona o refresh token e retorna nova sessão |
| `POST` | `/api/auth/logout` | Revoga o refresh token da sessão |
| `POST` | `/api/sync` | Envia alterações pendentes e recebe alterações desde o cursor |

`POST /api/flashcards/generate` recebe `{"subject":"Java","studySummaries":["Resumo"]}`.
Uma lista vazia permite gerar pelo assunto. A resposta é uma lista de sugestões
com `question` e `answer`. Veja a configuração e os limites da T20 abaixo.

`POST /api/flashcards/generate-from-studies` recebe o assunto e até 100 registros
com `date`, `description`, `durationMinutes` e `sessionCount`. As descrições
podem somar até 8.000 caracteres. O ID local do estudo não é aceito nem enviado
ao provedor. A data orienta a prioridade de conteúdo recente; duração e sessões
ajudam a calibrar abrangência e detalhe. A resposta usa o mesmo formato de
sugestões para o editor do Android.

As duas rotas de geração aceitam `cardCount`, de 1 a 20, e `previousQuestions`,
com até 40 perguntas de até 500 caracteres que não devem ser repetidas. O
aplicativo pede dez cartões por padrão. Sem `cardCount`, o servidor gera até três,
porque versões antigas do aplicativo rejeitam listas maiores. O resultado pode ter
menos cartões quando o material é curto.

Para usar páginas do Notion, o pedido inclui também `notionConnectionId` e
`notionPageIds`. Páginas sem conexão resultam em HTTP 400.

### Integração opcional com Notion para flashcards

Cada conta do Study App pode autorizar até dez contas ou workspaces do Notion
por OAuth e escolhe uma conexão em cada geração. O servidor localiza a conexão
pelo usuário autenticado e pelo ID; uma conexão de outra conta responde HTTP 404.

| Variável | Uso |
| --- | --- |
| `NOTION_OAUTH_CLIENT_ID` | Client ID da integração OAuth pública. |
| `NOTION_OAUTH_CLIENT_SECRET` | Client secret. Nunca coloque no Android, Git ou logs. |
| `NOTION_OAUTH_REDIRECT_URI` | URL HTTPS do callback, idêntica à cadastrada no Notion. |
| `NOTION_TOKEN_ENCRYPTION_KEY` | 32 bytes aleatórios em Base64, por exemplo de `openssl rand -base64 32`. |
| `NOTION_API_VERSION` | Cabeçalho `Notion-Version`; padrão `2026-12-01`. |

Para habilitar:

1. No portal de desenvolvedores do Notion, crie uma integração OAuth **pública**,
   instalável em qualquer workspace e somente com leitura de conteúdo e as
   informações de usuário necessárias para identificar a conexão.
2. Cadastre como redirect URI o endereço da API usado pelo aplicativo seguido de
   `/api/notion/oauth/callback`. O build atual usa
   `https://study-app-api-4rkr.onrender.com/api/notion/oauth/callback`.
3. Cadastre as variáveis no ambiente do serviço de hospedagem.

Guarde a chave de criptografia como segredo estável. Trocá-la impede a leitura
dos tokens salvos e exige que os usuários conectem novamente. Sem essa
configuração, iniciar a autorização responde HTTP 503 e a geração com os estudos
continua disponível. `NOTION_API_TOKEN` e `NOTION_ALLOWED_EMAIL` não são usados.

O `state` expira em dez minutos, é de uso único e só seu hash é armazenado. O
aplicativo consulta o resultado em `/oauth/status`; código e tokens não passam
pelo Android. Access e refresh tokens ficam cifrados com AES-GCM. Um HTTP 401 do
Notion provoca no máximo uma renovação, protegida contra uso simultâneo. Quando
a renovação é recusada, a API responde HTTP 409 e o usuário precisa reconectar.
Autorizar de novo o mesmo acesso atualiza a conexão existente.

Desconectar remove os tokens locais e tenta revogá-los no Notion, exceto quando
outra conta do Study App usa a mesma autorização. Excluir a conta do Study App
apaga suas conexões, mas não revoga o acesso no Notion; isso pode ser feito nas
configurações do próprio Notion. Estudos e flashcards salvos não são afetados
por uma desconexão.

Limitação: o link de autorização vincula o Notion à conta do Study App que o
criou. Quem abrir e aprovar um link recebido de outra pessoa concede a ela acesso
às páginas escolhidas. Autorize somente links abertos pelo próprio aplicativo.

Na geração Android, pesquise títulos (a busca vazia lista páginas acessíveis),
selecione até cinco páginas e confira a prévia antes de autorizar a geração.
O backend volta a buscar o conteúdo no momento da geração, extrai blocos de
texto recursivamente e limita cada página a 500 blocos, 30 chamadas de filhos,
quatro níveis e 5.000 caracteres, com 12.000 caracteres somados por pedido.
Páginas podem ser truncadas; arquivos anexos, transcrição de imagens e
comentários não são importados. A pesquisa retorna até 50 páginas por chamada.

Ao Gemini são enviados os títulos e textos, além dos metadados dos estudos que o
usuário já autorizou. Títulos servem para contexto, não como fonte de fatos.
Tokens, URLs e IDs de conexões e páginas não são enviados.

Os vencimentos são 1, 7, 21 e 60 dias. Para flashcards, `AGAIN` reinicia em 1 dia,
`HARD` mantém o intervalo e `EASY` avança de etapa; a conclusão não cria registro de
estudo fictício. Assuntos são comparados sem diferenciar maiúsculas/minúsculas.

Todas as rotas, exceto `/api/auth/**`, exigem `Authorization: Bearer <token>`.
Senhas têm no mínimo 8 caracteres e são armazenadas com BCrypt. O access token
JWT expira em 15 minutos. O refresh token opaco dura 30 dias, é armazenado como
hash SHA-256 e rotacionado a cada uso. O logout aceita inclusive um token
anterior à rotação e revoga os sucessores daquele login. Os demais logins da
conta continuam independentes. Redefinir a senha revoga os refresh tokens de
toda a conta. Para validar a disputa entre renovação e logout em duas
transações PostgreSQL, execute `./scripts/test-postgres-summary.sh RefreshLogoutPostgresIT`
em `backend/` com os pré-requisitos da T05.
Perder o refresh token exige autenticação novamente.
Contas criadas antes da implantação deste fluxo ficam não verificadas até o
usuário pedir um novo código e concluir a verificação.

O segredo JWT é obrigatório. Gere um valor aleatório com pelo menos 32 bytes e
configure-o em `JWT_SECRET` antes de iniciar o backend. Configure a conexão JDBC
usando `DATABASE_URL`, `DATABASE_USERNAME` e `DATABASE_PASSWORD`. O arquivo
`compose.yaml` contém credenciais locais apenas para desenvolvimento; use
credenciais fortes e um serviço PostgreSQL gerenciado em produção.

Verificação de e-mail e recuperação usam códigos numéricos de seis dígitos,
armazenados como hashes BCrypt, válidos por 15 minutos e limitados a cinco
tentativas. Há um intervalo mínimo de 60 segundos entre emissões do mesmo tipo
de código por conta. Cadastro e solicitações de código retornam uma mensagem
condicional. Se o envio falhar, o backend reverte a emissão. Os avisos do
backend omitem endereço, código e credenciais.

### E-mail pessoal com Resend Free (T22)

Em 2026-12-02, a documentação do Resend listava um plano Free permanente,
sem exigir dados de cobrança, com 100 e-mails transacionais por dia UTC e
3.000 por mês, contando mensagens enviadas e recebidas. O limite inicial da
API é de 10 requisições por segundo compartilhadas pela equipe. O titular
deve ter mais de 18 anos e os destinatários devem consentir com o envio.
Antes de ativar, confirme o plano Free da equipe, as cotas disponíveis e a
ausência de forma de pagamento e de cobrança por excedentes.
[Preços](https://resend.com/pricing) ·
[Cotas e limites](https://resend.com/docs/knowledge-base/account-quotas-and-limits) ·
[Termos do Resend](https://resend.com/legal/terms-of-service)

O `AccountEmailSender` usa `POST https://api.resend.com/emails` com o
remetente `Study App <onboarding@resend.dev>`. Esse domínio de teste só
entrega ao endereço associado à conta Resend. O teste pessoal dispensa
domínio próprio. Para outros destinatários, a Resend exige verificação de
um domínio próprio e mudança de remetente. O Render Free bloqueia a saída
nas portas SMTP 25, 465 e 587. A API de envio usa HTTPS na porta 443.
[API de envio](https://resend.com/docs/api-reference/emails/send-email) ·
[Restrição do domínio de teste](https://resend.com/docs/knowledge-base/403-error-resend-dev-domain) ·
[Portas de saída do Render](https://render.com/articles/can-i-send-email-over-smtp-from-render)

| Variável do backend | Configuração |
| --- | --- |
| `RESEND_FREE_ENABLED` | `true` seleciona exclusivamente o Resend. O padrão `false` seleciona o transporte SMTP existente. |
| `RESEND_API_KEY` | Chave da equipe de teste com permissão **Sending access**. Injete pelo ambiente do processo do backend. |
| `RESEND_TEST_RECIPIENT` | Único endereço autorizado, igual ao e-mail associado à conta Resend. |

Chave ou destinatário ausente ou inválido impedem a inicialização com
Resend habilitado. Ao selecionar SMTP, use `SMTP_HOST`, `SMTP_PORT`,
`SMTP_USERNAME`, `SMTP_PASSWORD`, `SMTP_AUTH`, `SMTP_STARTTLS` e `SMTP_FROM`.
O envio via Resend inclui destinatário, remetente, assunto e texto com o
código temporário. O serviço informa retenção de conteúdo e logs por 30 dias
no Free, com armazenamento nos EUA.
[Permissões da chave](https://resend.com/changelog/new-api-key-permissions) ·
[Segurança e retenção](https://resend.com/security)

A instância admite até dez tentativas de envio por dia UTC para o teste
pessoal. O contador é mantido em memória. Em caso de HTTP 429 do provedor,
o envio também é pausado. A cota diária pausa até a virada UTC e respeita
uma espera maior indicada no `Retry-After`. A cota mensal usa 24 horas
quando a API não informa prazo. O limite por segundo usa 60 segundos
nesse caso. Pedidos posteriores de códigos recebem HTTP 429 com mensagem
e `Retry-After` antes da consulta à conta. O pedido que encontrou a falha
mantém a resposta condicional e reverte a emissão. Códigos válidos já
emitidos podem ser consumidos normalmente. O envio tem prazo total de
cinco segundos. Cada operação usa uma chave de idempotência e executa um
único pedido, sem fallback para SMTP ou opção paga. Um ID do provedor
confirma a aceitação do pedido e a entrega é confirmada na caixa postal.
[Erros de envio do Resend](https://resend.com/docs/api-reference/errors)

#### Verificação da T22

Em `backend/`, execute `mvn -o verify` para a suíte local e o build. Com os
pré-requisitos da T05, execute também a regressão com PostgreSQL descartável.

```bash
./scripts/test-postgres-summary.sh ResendAccountEmailSenderTest,AuthenticationRateLimitTest
```

Para o ensaio real, use uma instância local acessível somente por loopback,
uma base de teste limpa e a chave e o destinatário autorizados pelo titular.
Injete as três variáveis no ambiente do backend. A partir da API local ou
da tela de conta apontada para esse backend, execute estas etapas.

1. Cadastre o e-mail com uma senha exclusiva do teste. Confirme a chegada do
   primeiro código na caixa postal e a rejeição do login antes da verificação.
2. Após pelo menos 60 segundos, solicite o reenvio. Confirme a chegada da
   segunda mensagem e use esse código para verificar a conta.
3. Solicite a recuperação de senha. Confirme a chegada da terceira mensagem,
   redefina a senha com o código recebido e verifique o login com a nova senha.

Registre somente os estados de entrega e das respostas da API. Descarte a
base de teste depois do ensaio.

### Erros e idioma (T49b)

Todo erro tratado traz `code`, estável, que o app traduz. O `detail` fica em
português para os apps instalados antes dos códigos. Um código já publicado não
muda de nome. Os e-mails de verificação e de senha seguem o `Accept-Language`
(português, inglês ou espanhol; sem o cabeçalho, português).

### Exclusão de conta (T15)

`DELETE /api/account` exige o JWT de acesso e um corpo JSON com o campo
`password` contendo a senha atual. O servidor obtém o proprietário do JWT,
confere a senha com BCrypt e bloqueia a linha da conta até o fim da transação.
O HTTP 204 confirma a exclusão da conta, dos estudos, agendamentos, revisões, flashcards,
histórico e metadados de sincronização, códigos de ação e refresh tokens de
todas as sessões. Uma falha no banco reverte a operação inteira. A senha errada
recebe HTTP 401 com `"code": "INVALID_CREDENTIALS"`; um 401 sem esse código indica
sessão inválida.

Após a confirmação, requisições com o JWT antigo recebem HTTP 401, inclusive
o reenvio de uma fila offline. Um upload já autenticado que aguardava o
bloqueio da conta recebe HTTP 404 ao retomar. Um novo cadastro com o mesmo
e-mail exige nova verificação, recebe outro ID e começa com histórico vazio.
Os contadores temporários de tentativas por e-mail e IP seguem a janela da
T12, inclusive para endereços sem cadastro. A limpeza do SQLite no aparelho
pertence à T16.

O Android pode enviar `receiptId`, um UUID aleatório, ao solicitar a
exclusão. A migração V6 permite gravar o hash desse valor na mesma transação
que exclui a conta. Se a resposta se perder, `POST /api/account/deletion-status`
aceita o UUID no corpo e devolve HTTP 204 quando há confirmação ou HTTP 404
quando ela está indisponível. A consulta é limitada por origem e o registro
contém somente o hash, sem vínculo com conta, e-mail ou sessões. O recibo
continua consultável após a revogação das credenciais. A limpeza local só
começa após confirmação. Clientes que omitem `receiptId` continuam
recebendo HTTP 204 no fluxo original.

Para reproduzir a regressão com contas sintéticas e PostgreSQL temporário, execute em `backend/`.

```bash
./scripts/test-postgres-summary.sh AccountDeletionPostgresIT
```

### Flashcards persistentes (T17)

As rotas exigem JWT de acesso. A conta autenticada define o proprietário.
O servidor gera o UUID na criação. Consultas, edições e exclusões de um UUID
ausente ou de outra conta retornam HTTP 404.

`POST` e `PUT` recebem, por exemplo,
`{"subject":"Java","question":"O que é um record?","answer":"Um tipo de dado imutável em seus componentes."}`
e retornam o cartão com os mesmos campos e o UUID em `id`. Os três campos
são obrigatórios e aceitam até 120, 500 e 2.000 unidades UTF-16,
respectivamente. O servidor remove espaços externos e rejeita texto em
branco ou com caractere nulo. O filtro `subject` ignora espaços externos
e diferenças entre maiúsculas e minúsculas, preservando os acentos.

A migração V4 cria a tabela e o vínculo obrigatório à conta. Excluir a conta
remove seus cartões na mesma transação. A geração retorna sugestões para revisão.
Para persistir um cartão, use o `POST` do CRUD.

Para verificar o CRUD com duas contas sintéticas e reinício do servidor HTTP
sobre o mesmo PostgreSQL descartável, execute em `backend/`:

```bash
./scripts/test-postgres-summary.sh 'FlashcardPostgresIT,MigrationPostgresIT,AccountDeletionPostgresIT'
```

### Sincronização de cartões (T18)

O Android envia `FLASHCARD` para `POST /api/sync` com um UUID estável em
`entityId`. O payload de `UPSERT` contém assunto (`subject`), pergunta
(`question`) e resposta (`answer`). `DELETE` usa o mesmo ID e omite o
payload. Ambos seguem o cursor, a versão base e o reenvio idempotente da conta.
O CRUD REST publica alterações no mesmo histórico dentro da transação de escrita.
A V5 publica os cartões existentes da V4 com versão 1 para os clientes que já
possuíam um cursor. Uma edição de cartão excluído retorna conflito com a
operação `DELETE`, inclusive se tentar reutilizar a versão da exclusão.

### Geração com Gemini Free (T20)

A rota autenticada usa o modelo estável `gemini-3.1-flash-lite` por HTTPS.
Encaminha o assunto e os resumos ou metadados estruturados presentes no pedido,
junto com as instruções de `src/main/resources/prompts/flashcards-v1.txt`. A conta do JWT serve para
o controle local de frequência. Nenhum histórico é consultado e as sugestões
só são persistidas se o cliente usar o CRUD.

**Elegibilidade e dados.** Consulta em 2026-12-01. O Brasil está na lista de
regiões atendidas. Os termos exigem idade mínima de 18 anos e finalidade de
desenvolvimento profissional ou empresarial. Eles também restringem aplicativos
dirigidos a menores ou que provavelmente sejam acessados por menores. No EEE,
Suíça e Reino Unido, a distribuição a usuários exige serviços pagos. O teste
pessoal do proprietário requer confirmação de que seu uso e projeto se enquadram
nessas condições. Alguns projetos Free exigem verificação. [Regiões](https://ai.google.dev/gemini-api/docs/available-regions) · [Termos](https://ai.google.dev/gemini-api/terms) · [Verificação](https://ai.google.dev/gemini-api/docs/verification)

No serviço gratuito no Brasil, o Google pode usar entradas e saídas para melhorar
produtos, inclusive com revisão humana. Use material sintético no ensaio e
mantenha informações pessoais, sensíveis e confidenciais fora do pedido.
[Tratamento de dados](https://ai.google.dev/gemini-api/terms#data-use-unpaid)

**Custo e acesso.** A tabela do modelo inclui entrada e saída gratuitas no Free.
Os limites de requisições por minuto e por dia e de tokens de entrada por minuto
dependem do projeto e do modelo. São compartilhados entre as chaves do projeto.
A cota diária do Google reinicia à meia-noite do horário do Pacífico. Consulte
os valores ativos no AI Studio da conta de teste. [Preços do modelo](https://ai.google.dev/gemini-api/docs/pricing#gemini-3.1-flash-lite) · [Cotas](https://ai.google.dev/gemini-api/docs/rate-limits) · [Limites ativos](https://aistudio.google.com/rate-limit)

O gerador inicia desativado. Para o ensaio autorizado, confirme no AI Studio
que o projeto de teste está no nível **Free**, com cota disponível, sem conta
de faturamento vinculada, recarga ou pré-pagamento. O nome do modelo e a chave
não comprovam o nível do projeto. Forneça `GEMINI_API_KEY` como segredo do
processo do backend e defina `GEMINI_FREE_ENABLED=true` apenas após essa
confirmação. O código usa um único modelo, sem ferramentas externas, troca de
chave ou fallback. [Faturamento](https://ai.google.dev/gemini-api/docs/billing) · [Chaves de API](https://ai.google.dev/gemini-api/docs/api-key)

**Contrato e limites locais.** O assunto aceita até 120 unidades UTF-16 e a
lista, até 100 resumos de 2.000 unidades cada, totalizando até 8.000 nos resumos.
A resposta deve conter de um cartão até `cardCount`. Perguntas repetidas são descartadas. O backend
exige JSON no esquema solicitado, valida os campos pelos mesmos critérios do
CRUD e rejeita a resposta inteira se estiver inválida, truncada ou bloqueada.
As explicações das alternativas (`explanations`) são a exceção: se vierem incompletas
ou inválidas, o cartão é mantido sem elas.
A requisição limita a saída a 16.384 tokens e aceita até 64 KiB de resposta.

| Situação | Resposta da API |
| --- | --- |
| Entrada inválida ou falta de autenticação | 400 ou 401, respectivamente |
| Geração desativada ou chave ausente | 503 |
| Repetição em menos de 60 segundos pela mesma conta ou 10 tentativas por instância nas últimas 24 horas | 429 com `Retry-After` |
| Cota esgotada no Gemini | 429 com mensagem e `Retry-After`. O bloqueio vale para toda a instância pelo prazo do provedor ou por 60 segundos se ele não indicar um prazo válido. |
| Prazo de 60 segundos excedido, inclusive durante a leitura do corpo | 504 |
| Falha de comunicação, outro erro do provedor ou resposta inválida | 502 |

Cada tentativa admitida consome o limite local, inclusive em caso de timeout.
Uma nova tentativa depende de outro pedido explícito. Os contadores locais
ficam em memória e reiniciam com o processo, como na T12. O Google continua
aplicando as cotas do projeto entre reinícios e instâncias.

**Validação.** Em `backend/`, `mvn verify` executa a suíte local com HTTP em
loopback, chave sintética e dados de teste. Para uma única geração real, depois
de obter acesso autorizado e configurar o ambiente acima, execute
`mvn -Dt20.live=true -Dtest=GeminiFreeLiveIT test`. Esse teste exercita a rota
com JWT de uma conta sintética em H2 isolado. Envia um fato fictício sobre as
luas de Lumera, verifica a referência ao fato na resposta e confere que a
coleção continua vazia. Registre no progresso data, modelo, versão do prompt e
resultado do Surefire. Preserve a chave e o JWT fora de logs e documentos.

### Limites de autenticação (T12)

A API conta solicitações válidas por operação em janelas de 15 minutos.
O e-mail informado é normalizado e contado mesmo quando a conta ainda
não existe. Na renovação, o limite por conta é aplicado após validar o
refresh token. O limite por IP da conexão também abrange tokens inválidos.

| Operação | Por conta | Por IP |
| --- | ---: | ---: |
| Cadastro | 3 | 20 |
| Login e exclusão de conta, cada um | 8 | 60 |
| Reenvio de verificação e solicitação de recuperação, cada um | 5 | 30 |
| Confirmação de e-mail e redefinição de senha, cada uma | 15 | 60 |
| Renovação | 30 | 120 |
| Logout | — | 120 |

Ao exceder um limite, a API retorna HTTP 429 com `Retry-After` em segundos.
Uma tentativa bloqueada não prolonga a janela. A verificação e a recuperação
continuam com cinco tentativas por código, expiração de 15 minutos e intervalo
mínimo de 60 segundos para reenvio, inclusive após esgotar as tentativas.

Os contadores têm capacidade limitada, ficam na memória de cada instância
e são reiniciados junto com ela. A API usa o IP da conexão e ignora os
cabeçalhos de encaminhamento do cliente por padrão. Em hospedagem com proxy,
configure o encaminhamento confiável da plataforma antes de usar o IP
original. Com a configuração padrão, clientes atrás do mesmo proxy dividem
o limite por origem.

Em `backend/`, execute `mvn verify` para a suíte com H2. Com os
pré-requisitos da T05, use este comando para repetir os testes com PostgreSQL.

```bash
./scripts/test-postgres-summary.sh AuthenticationRateLimitTest
```

O endpoint `/api/sync` usa versões por registro, alterações idempotentes,
cursor incremental e tombstones para exclusões. Uma divergência de versão
retorna HTTP 409 com o estado atual do servidor; o app Android apresenta os
dois estados para o usuário escolher. O cliente não envia o identificador do
proprietário: o backend deriva a conta do token.

Os campos de estudo aceitam assunto de até 120 caracteres, descrição opcional
de até 2.000 caracteres e duração total de 1 a 1.440 minutos. A criação direta
e o sync usam as mesmas validações de tamanho. Quando uma operação específica
do lote é inválida, o sync responde HTTP 400 com `changeId` e `detail`.
A transação é revertida, e o Android mantém o lote pendente para correção ou
descarte explícito do envio antes de retomá-lo.
Com os pré-requisitos da T05, execute
`./scripts/test-postgres-summary.sh InvalidSyncChangePostgresIT` para testar
os limites e a retomada do lote em PostgreSQL temporário.

Agendamentos enviados por `/api/sync` preservam a data original mesmo quando
chegam depois dela. A criação direta em `POST /api/studies/scheduled` exige uma
data válida de hoje em diante. Com os pré-requisitos do teste T05, execute
`./scripts/test-postgres-summary.sh ScheduledStudySyncPostgresIT` para validar
os dois caminhos em PostgreSQL temporário.

## Migrações e restauração em PostgreSQL (T13)

O Flyway registra as versões aplicadas em `flyway_schema_history`. V1 incorpora
o último esquema anterior ao versionamento. V2 remove **somente** estudos,
agendamentos e revisões com `user_id IS NULL`, conforme a decisão sobre os
órfãos do backend. Ela também remove a unicidade global de assunto das revisões
e consulta a marca da T06 antes de normalizar as chaves. A remoção dos órfãos
é irreversível no banco migrado.

V3 exige uma conta existente nas oito tabelas com proprietário. Cada revisão
tem assunto único dentro da conta. Um evento de sincronização referencia a
versão da entidade da mesma conta, e uma operação aplicada referencia seu
evento pelo par `(user_id, change_id)`. O histórico continua válido após a
exclusão da entidade. Referências inválidas com proprietário preenchido,
eventos ambíguos ou revisões em colisão interrompem a atualização. O PostgreSQL
reverte o grupo de migrações pendentes. Investigue a inconsistência na cópia e
reconcilie os dados antes de repetir. Mudanças futuras devem ter nova versão.

### Primeira atualização de uma instalação legada

1. Encerre os escritores da versão anterior. Com `PGHOST`, `PGPORT`, `PGUSER`
   e a autenticação do cliente PostgreSQL configurados, confirme o servidor e o
   banco de origem. Faça um backup em diretório privado e restaure em um banco
   novo. O exemplo usa a origem `studyapp` e um nome livre para a cópia.

   ```bash
   umask 077
   backup_dir=$(mktemp -d "$HOME/studyapp-backup.XXXXXXXX")
   pg_dump --dbname=studyapp --format=custom --file="$backup_dir/antes.dump" &&
     createdb --template=template0 studyapp_t13_copia &&
     pg_restore --exit-on-error --single-transaction --dbname=studyapp_t13_copia "$backup_dir/antes.dump"
   ```

2. Confira na cópia as contagens por proprietário e o total de órfãos nas três
   tabelas de estudo. Aponte `DATABASE_URL` para a URL **JDBC da cópia**,
   configure as credenciais e o segredo JWT e inicie o JAR com a opção abaixo.
   Ela autoriza adotar o esquema existente a partir da versão 0. A configuração
   padrão recusa um banco preenchido sem histórico Flyway.

   ```bash
   java -jar target/study-app-backend-0.1.0-SNAPSHOT.jar --spring.flyway.baseline-on-migrate=true
   ```

3. Confira o histórico de versões, os totais por conta, os dados de autenticação
   e o cursor da sincronização. Por exemplo, compare o resultado da consulta
   de contagem abaixo antes e depois da migração. Consulte o histórico após a
   atualização. Repita a contagem para `scheduled_studies` e
   `review_schedules`. A contagem de cada conta deve ser preservada, e a linha
   com proprietário nulo deve desaparecer. Após validar a cópia, use o mesmo
   procedimento na instalação que será atualizada. Guarde o dump anterior para
   recuperação. Nos reinícios seguintes use o comando normal, sem a opção de adoção.

   ```sql
   SELECT user_id, COUNT(*) FROM study_entries GROUP BY user_id ORDER BY user_id;
   SELECT version, description, success FROM flyway_schema_history ORDER BY installed_rank;
   ```

Para repetir o ensaio automatizado com dados sintéticos, use os pré-requisitos
da T05 e os clientes `pg_dump` e `pg_restore` compatíveis no `PATH`.
O teste cria bancos descartáveis no cluster temporário, migra uma cópia
restaurada do legado e restaura o backup já migrado em outro banco vazio.
Confere as linhas das duas contas, as restrições, os tombstones e o avanço do
cursor depois da restauração.

```bash
./scripts/test-postgres-summary.sh 'MigrationPostgresIT,SubjectKeyPostgresIT'
```

## Direção arquitetural

O backend recebe dados depois que o usuário vincula uma conta ao aparelho. O
período inicial de 30 dias é local, sem envio de registros ou do identificador
do dispositivo. Após o vínculo, o backend é o registro persistente
compartilhado entre dispositivos; a identidade do proprietário vem da
autenticação, nunca de um `userId` informado pelo cliente. Veja o
[ADR 0001](../docs/architecture/0001-offline-first-and-user-data.md).

## Camadas

Os controllers traduzem HTTP para chamadas de serviço. Os services coordenam
casos de uso, regras de negócio e transações; não executam SQL nem acessam
`JdbcTemplate` diretamente. A persistência JDBC e o mapeamento das consultas
ficam nos repositories do pacote `repository`. Ao adicionar acesso a dados,
crie ou estenda um repository e injete-o no service responsável.

## Convenções de código

- Separe blocos de controle (`if`, `for`, `do`/`while` e `switch`) e pipelines
  de `Stream` com uma linha em branco antes e depois do bloco ou da expressão
  completa. Preserve juntas expressões condicionais e chamadas encadeadas.
- Extraia métodos privados para nomear etapas não triviais e reduzir repetição.
  Crie classes utilitárias sem estado compartilhado quando isso deixar a
  responsabilidade mais clara.
- Evite classes internas; mantenha-as apenas quando forem pequenas e fizerem
  sentido exclusivo dentro da classe externa.
- Nomeie dependências pelo tipo: `studyDataRepository`,
  `authenticationRepository`, `studyService`. Evite nomes genéricos como
  `repository` ou `service`.
- Use `this` para acessar campos da própria instância e nas chamadas a métodos
  privados. Use `super` para acessar membros herdados e executar a
  implementação do pai quando ela também for necessária.
- Em argumentos padrão do construtor, use os próprios parâmetros: a instância
  ainda não está disponível durante essa avaliação.
