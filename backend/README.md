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
| `POST` | `/api/flashcards/generate` | Gera cartões com base nos resumos fornecidos |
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
O gerador atual é determinístico/de demonstração e deve ser substituído por integração
com um serviço de geração antes de ser usado como IA.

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
de código por conta. Configure entrega SMTP com `SMTP_HOST`, `SMTP_PORT`,
`SMTP_USERNAME`, `SMTP_PASSWORD`, `SMTP_AUTH`, `SMTP_STARTTLS` e `SMTP_FROM`.
Cadastro e solicitações de código retornam uma mensagem condicional. Se o
SMTP falhar, o backend reverte a emissão e registra um aviso sem incluir o
endereço, o código ou as credenciais. Use credenciais de aplicação SMTP e
TLS em produção.

### Exclusão de conta (T15)

`DELETE /api/account` exige o JWT de acesso e um corpo JSON com o campo
`password` contendo a senha atual. O servidor obtém o proprietário do JWT,
confere a senha com BCrypt e bloqueia a linha da conta até o fim da transação.
O HTTP 204 confirma a exclusão da conta, dos estudos, agendamentos, revisões,
histórico e metadados de sincronização, códigos de ação e refresh tokens de
todas as sessões. Uma falha no banco reverte a operação inteira.

Após a confirmação, requisições com o JWT antigo recebem HTTP 401, inclusive
o reenvio de uma fila offline. Um upload já autenticado que aguardava o
bloqueio da conta recebe HTTP 404 ao retomar. Um novo cadastro com o mesmo
e-mail exige nova verificação, recebe outro ID e começa com histórico vazio.
Os contadores temporários de tentativas por e-mail e IP seguem a janela da
T12, inclusive para endereços sem cadastro. A limpeza do SQLite no aparelho
pertence à T16.

Para reproduzir a regressão com contas sintéticas e PostgreSQL temporário, execute em `backend/`.

```bash
./scripts/test-postgres-summary.sh AccountDeletionPostgresIT
```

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
