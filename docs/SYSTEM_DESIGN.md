# Study App — Funcionamento, arquitetura e hospedagem

Funcionalidades, arquitetura e contratos atualizados em 1º de janeiro de 2027, revisão `7365942`. A seção 7 registra o ensaio de hospedagem de dezembro de 2026 e mantém os dados daquela data.

## 1. Objetivo e cenário de uso

O Study App é um aplicativo Android em português, inglês e espanhol para planejar estudos, cronometrar sessões Pomodoro, registrar o que foi estudado, revisar assuntos e criar flashcards. A primeira implantação atende **uma pessoa**, que instala um APK assinado no próprio aparelho. Uma mesma conta pode ser usada em várias instalações. O servidor suporta contas separadas, cada uma com seus próprios dados.

O objetivo da hospedagem é colocar **API Java, PostgreSQL persistente, e-mail transacional e geração real de flashcards** ao alcance do APK por HTTPS, com o computador pessoal desligado. O orçamento mensal máximo é **R$ 0**, inclusive para IA, e-mail, armazenamento e tráfego. O cenário exclui habilitar faturamento, recarga automática, excedente pago e depender de créditos promocionais que expiram.

Para esta avaliação, **funcionar 100%** significa cobrir todos os fluxos do produto, incluindo cadastro com e-mail real, recuperação de senha, sincronização, exclusão de conta e geração real, dentro das cotas disponíveis. Disponibilidade e tempo de resposta são critérios próprios. A proposta precisa dizer o que acontece depois de um período ocioso, qual atraso o usuário pode perceber e como a aplicação se comporta quando algum limite é atingido. O app já foi usado ponta a ponta em planos gratuitos. A latência observada na retomada da API pública pode fazer a primeira chamada do APK expirar.

## 2. Funcionalidades e dependência de rede

| Área | Comportamento | Dependência de rede |
| --- | --- | --- |
| Primeiro uso | Onboarding com opção de pular. Período de 30 dias sem conta, contado desde o primeiro uso. | Durante o trial, registros e fila ficam no aparelho. |
| Início | Destaque com a revisão mais atrasada ou a sessão Pomodoro em andamento, lista das demais revisões pendentes, resumo da semana, agendamentos e próximas revisões. | Calculados com os dados locais. |
| Registro de estudo | Registra assunto, data, número de sessões, duração e resumo opcional. **Minha estante** agrupa os assuntos por mês ou semana, com filtros de período e busca. O detalhe do assunto mostra resumo, histórico e revisões, e permite excluir registros. | Gravação e leitura locais. Alterações são sincronizadas quando há conta e rede. |
| Começar estudo | Escolha do assunto, das páginas do Notion dele e do método, Pomodoro ou flashcards. Flashcards exige cinco cartões salvos ou material para pelo menos cinco perguntas. | Pomodoro e cartões salvos funcionam offline. Medir o material e vincular páginas exigem conta e rede. |
| Planejamento e calendário | Agenda estudos com data e configuração de sessões. O calendário mensal mostra estudos, agendamentos e revisões, com ações de cancelamento e reagendamento. | Operações locais, com sincronização posterior. |
| Pomodoro | Configuração inicial de 25 minutos de estudo, 5 de intervalo e 4 sessões. Tem pausa, retomada, notificação contínua e janela picture-in-picture, conforme suporte do Android. Ao finalizar, registra o estudo e atualiza a revisão. | O cronômetro e a sessão ativa pertencem ao aparelho. O estudo finalizado é sincronizável. |
| Revisão espaçada | Um calendário de revisão por assunto. Intervalos de 1, 7, 21 e 60 dias. A revisão por Pomodoro avança a etapa. Na revisão por flashcards, o resultado avança, mantém ou reinicia a etapa. O registro manual inicia ou reinicia a sequência em 1 dia. | Cálculo e reagendamento locais, com sincronização posterior. |
| Revisão com flashcards | Múltipla escolha com quatro alternativas. Depois de confirmar, explica por que a alternativa está certa ou errada, quando o cartão tem explicações. Sem alternativas válidas, o app revela a resposta. A revisão tem de 5 a 20 perguntas, conforme o desempenho, e pode continuar com até dez cartões salvos por vez. Cada revisão entra no histórico. | Cartões salvos funcionam offline. Perguntas e alternativas novas exigem conta, rede e permissão do usuário. |
| Lembretes | O Android agenda um lembrete diário para as 7h com revisões e agendamentos que merecem atenção. A entrega depende da permissão de notificação e das políticas de energia do aparelho. | Alarme local do Android. |
| Perfil | Indicadores de estudo e calendário anual de atividade por número de sessões. Configurações de tema, idioma, notificações, contas do Notion e ações de conta. | Indicadores locais. Contas do Notion e ações que consultam o servidor exigem rede. |
| Coleção de flashcards | Cartões organizados por assunto, com criação, edição, exclusão e alternativas opcionais. Há também geração de cartões no aparelho a partir das anotações. Sem conta e sem cartões salvos, a revisão vira uma demonstração que mantém o calendário intacto. | Coleção e geração no aparelho disponíveis offline. A coleção é sincronizável. |
| Geração real de flashcards | Uma conta autenticada gera sugestões pelos estudos e páginas do Notion do assunto ou por um texto colado. Pelos estudos e páginas, escolhe até 10, 20 ou 30 perguntas ou todo o conteúdo. O usuário revisa, edita, remove ou desmarca cartões e salva os selecionados. | A geração exige API e provedor de IA. Cartões já salvos podem ser usados offline. |
| Páginas do Notion | Até dez contas do Notion por usuário e cinco páginas por assunto. Quando uma página muda, o app sinaliza os cartões gerados dela e propõe manter, corrigir ou remover, com conferência antes de salvar. | Exige conta e rede. O vínculo das páginas é sincronizado. |
| Conta | Cadastro, verificação de e-mail, login, reenvio de código, redefinição de senha, logout com confirmação e exclusão definitiva, que pede a palavra EXCLUIR e a senha atual. | Cadastro, verificação, login, recuperação e exclusão exigem API. O envio de códigos depende do provedor de e-mail. A revogação pendente de um logout local pode ser enviada quando a rede voltar. |

Assuntos são identificados por nome dentro da conta. Comparações tratam diferenças de maiúsculas e minúsculas, e o histórico é derivado dos registros de estudo. O assunto aceita até 120 caracteres. O registro manual aceita resumo de até 2.000 caracteres e de 1 a 1.440 minutos. Gravações de estudo e revisões confirmadas ficam visíveis na interface mesmo sem internet.

O app segue o idioma do aparelho ou o escolhido no Perfil. Flashcards gerados e e-mails usam o mesmo idioma. Os erros da API trazem um código que o app traduz. As regras completas estão em `study-app-ui-android/APP_RULES.md`.

## 3. Arquitetura do sistema

O monorepo contém um **cliente Android nativo** e um **backend Spring Boot implantado como uma única aplicação HTTP**. O SQLite é a fonte imediata da interface. Depois que o aparelho é vinculado a uma conta, o PostgreSQL passa a manter a cópia remota compartilhada entre as instalações autenticadas. E-mail, IA e Notion são integrações chamadas pelo backend.

```text
Android A (Compose, SQLite, fila, WorkManager) --+
                                                 +-- HTTPS/JSON -- Spring Boot
Android B (Compose, SQLite, fila, WorkManager) --+                      |
                                                  +--------------------+-----------------+----------------+
                                                  |                    |                 |                |
                                           PostgreSQL via JDBC   E-mail HTTPS/SMTP   Gemini HTTPS   Notion HTTPS
```

| Componente | Tecnologia e responsabilidade |
| --- | --- |
| Android | Kotlin, Jetpack Compose, Material 3 e Navigation Compose. Android mínimo API 26, SDK alvo e de compilação 37. Build pelo Gradle com JDK 25. Banco local com `SQLiteOpenHelper`. |
| Trabalho em segundo plano | WorkManager para sincronização, revogação pendente de sessão e verificação de fim do trial. Serviço em primeiro plano para o Pomodoro e alarmes Android para lembretes. |
| API | Java 25, Spring Boot 3.5.6, Spring MVC, Spring Security e Bean Validation. JSON sobre HTTPS. Maven gera o JAR executável. |
| Persistência remota | PostgreSQL com JDBC/`JdbcTemplate`, pool HikariCP e migrações Flyway. PostgreSQL 17 foi usado no ensaio remoto e PostgreSQL 18.6 nos testes locais mais recentes. H2 é usado em parte dos testes. |
| Distribuição | O APK **Study App** é instalado diretamente e tem o identificador `com.example.myapplication.personal`. A API está configurada no build de release. |
| Hospedagem | O backend pode rodar como JAR ou contêiner. A implantação ensaiada usa imagem Docker em duas etapas, JRE 25 e usuário sem privilégios. A persistência fica no PostgreSQL externo. |

### Organização do código

No Android, a organização é por funcionalidade. `ui` contém telas Compose. `domain` define modelos e contratos. `data/local` atende persistência e repositórios, `data/remote` contém clientes HTTP e `data/sync` contém o worker e o protocolo. `StudyRepository` é o contrato usado pelas telas de estudo. `AccountDataLink` reúne o vínculo dos dados e da sessão Pomodoro. `FlashcardApiClient` e o cliente de conta usam o transporte HTTP compartilhado.

No backend, controllers traduzem HTTP, services coordenam regras e transações, e repositories executam SQL parametrizado e mapeiam resultados. `SyncService` coordena sincronização, `AuthenticationService` cuida de conta e sessões, `FlashcardService` coordena cartões e geração, `NotionOAuthService` e `NotionService` cuidam das conexões e da leitura de páginas, e `AccountEmailSender` abstrai a entrega de e-mail. PostgreSQL é a dependência persistente. O desenho atual usa a fila do Android e o log no banco, dispensando broker de mensagens, Redis, armazenamento de arquivos e frontend web para o uso pessoal.

## 4. Dados, trial e sincronização

### Partições e ciclo de vida

| Local | Dados |
| --- | --- |
| SQLite do Android | Estudos, agendamentos, revisões, flashcards, vínculos com páginas do Notion, avaliações e quantidade de perguntas por assunto, fila de mutações, cursor, versões, conflitos e alterações rejeitadas. Avaliações e quantidade de perguntas ficam só no aparelho. A instalação também importa dados do formato JSON legado quando aplicável. |
| Preferências locais | Estado do trial, tema e idioma, permissão para gerar perguntas, sessão Pomodoro por partição e estado de autenticação cifrado pelo Keystore. A sessão Pomodoro em andamento fica neste aparelho. |
| PostgreSQL | Contas, metadados de verificação e recuperação, refresh tokens em hash, estudos, agendamentos, revisões, flashcards, vínculos com páginas do Notion, conexões do Notion com tokens cifrados, versões, alterações aplicadas, histórico incremental e recibos de exclusão em hash. |

1. **Sem conta:** o app cria uma partição local usando o Android ID escopado ou um UUID de contingência. A identidade da instalação fica no aparelho. A interface grava em SQLite, e os registros do trial permanecem locais.
2. **Fim dos 30 dias:** o app preserva registros e fila, pausa o Pomodoro com seu progresso salvo e abre a tela de conta para continuar. A regra é baseada no relógio e no armazenamento local, que podem ser afetados pela reinstalação ou mudança de horário.
3. **Primeiro vínculo:** após autenticar, o app move a partição da instalação para a conta em uma transação SQLite e reconstrói a fila a partir do estado atual. O cronômetro acompanha a partição local da conta. Outras instalações passam a recuperar os registros conforme chegam ao servidor.
4. **Uso autenticado:** a interface continua lendo e gravando no SQLite. Um estudo novo, sua revisão e os respectivos itens da fila podem ser confirmados juntos. A finalização de um Pomodoro agendado só remove o agendamento quando o registro e a atualização da revisão são confirmados.

### Protocolo de sincronização

- O WorkManager agenda trabalhos com restrição de rede por conta. O app agenda sincronização em situações como abertura ou vínculo e após alterações locais. O worker usa `POST /api/sync` para enviar até **100** operações e receber até **500** eventos por página.
- Cada alteração identifica a entidade, a operação (`UPSERT` ou `DELETE`), a versão base e um identificador de envio. IDs de entidades são estáveis. Novas revisões usam um ID derivado da conta e da chave do assunto. O identificador de envio permite confirmar uma repetição idêntica sem duplicar a escrita.
- A API usa a identidade autenticada para buscar e alterar dados. Escritas da mesma conta são serializadas no PostgreSQL para manter coerentes a versão da entidade e a ordem de confirmação dos eventos. Mutações via REST e via sincronização publicam eventos no mesmo histórico. Versões, mudanças e confirmações são gravadas na transação correspondente.
- A resposta informa as operações aceitas, eventos desde o cursor anterior, o próximo cursor e se ainda há páginas. O Android aplica a página e os metadados localmente. Exclusões propagam marcadores chamados *tombstones*, que carregam a versão da exclusão para os outros aparelhos.
- Uma divergência de versão retorna HTTP 409. O app pode aplicar a versão do servidor ou reenviar a alteração local com a versão base atualizada. A fila aguarda a decisão. Uma alteração inválida fica identificada para correção ou descarte explícito. Erros de rede preservam a fila e permitem nova tentativa.

O resultado é consistência eventual entre aparelhos. Uma alteração local fica disponível no momento da gravação. A outra instalação a vê depois do envio e do próximo download incremental. Preservar dados em uma mudança de hospedagem inclui preservar **IDs, contas, versões, cursores e histórico de sync**, além das tabelas de negócio.

## 5. Contratos HTTP e segurança

| Grupo | Rotas principais e comportamento |
| --- | --- |
| Disponibilidade | `GET /health` é público, responde com corpo vazio e indica prontidão do Spring. Uma leitura autenticada separada verifica o acesso ao banco. |
| Autenticação | `POST /api/auth/register`, `/login`, `/verify-email`, `/resend-verification`, `/password/forgot`, `/password/reset`, `/refresh` e `/logout`. Os sufixos usam o prefixo `/api/auth`. |
| Estudos e revisão | `/api/studies`, `/api/studies/scheduled`, `/api/studies/summary`, `/api/subjects/{subject}/studies` e `/api/reviews`. |
| Cartões | CRUD em `/api/flashcards`. Geração em `/generate` e `/generate-from-studies`, e em partes em `/generate-part`. `/wrong-options` cria alternativas, `/refresh` revê cartões de uma página alterada, `/material-size` estima as perguntas que o material comporta e `/generation-quota` informa as gerações restantes. As sugestões só são salvas por uma ação própria no app. |
| Notion | `/api/notion/oauth/authorize`, `/oauth/callback` e `/oauth/status` para conectar, `/connections` para listar e desconectar, e `/pages/search`, `/pages/preview` e `/pages/status` para as páginas. |
| Sincronização | `POST /api/sync` recebe cursor e alterações pendentes e devolve confirmações e eventos incrementais. |
| Exclusão | `DELETE /api/account` exige sessão e senha atual. `POST /api/account/deletion-status` verifica o recibo aleatório, com limite de frequência por origem, inclusive depois da revogação da sessão. |

Todo erro tratado traz um `code` estável, que o app traduz. O `detail` continua em português para versões antigas do app.

O access token é um JWT de **15 minutos**. O refresh token opaco dura **30 dias**, é armazenado no servidor como hash e gira a cada renovação. No Android, a sessão é cifrada com AES-GCM e chave do Android Keystore. O backend usa BCrypt para senhas e códigos de ação. Os códigos de e-mail têm seis dígitos, expiram em **15 minutos** e têm limites de tentativas e reenvios. Controles por conta e origem reduzem abuso da autenticação. O proxy da hospedagem precisa fornecer um IP confiável se ele for usado para esses controles.

A identidade do proprietário vem da autenticação do servidor. Contas distintas têm dados privados. Ao excluir uma conta, a transação apaga seus dados, sessões e histórico de sincronização. O Android guarda um UUID antes de fazer o pedido. O servidor grava apenas seu hash na transação de exclusão. Se a resposta se perder, o app recupera a confirmação usando esse UUID e então conclui a limpeza local. Uma instalação que ainda carrega a sessão antiga perde acesso ao voltar à rede.

## 6. Integrações externas

### E-mail transacional

O e-mail entrega os códigos de cadastro, verificação e recuperação. O ensaio usou **Resend Free por HTTPS**, com o remetente de teste do provedor. Essa configuração entrega para **um único endereço autorizado**, associado à conta Resend. Isso cobre o piloto individual. Para convidar outros usuários, a proposta precisa prever um domínio verificado ou outro serviço que entregue aos destinatários pretendidos, dentro do orçamento. O backend também oferece transporte SMTP selecionável. Nesse caso, a hospedagem precisa liberar as portas e o provedor escolhido precisa aceitar o remetente.

### Flashcards com IA

A integração usa **Gemini Free**, modelo `gemini-3.1-flash-lite`, com chave no backend e prompts versionados. O usuário pode gerar por um assunto de até 120 caracteres com texto opcional de até 2.000, ou pelos estudos do assunto (até 100 registros e 8.000 caracteres) com até cinco páginas do Notion. O backend envia ao provedor só esse material, as perguntas que não devem ser repetidas e as instruções do prompt. Ele valida o JSON e aceita até **20 cartões por chamada**, cada um com três alternativas erradas. Respostas longas recebem também um resumo para a múltipla escolha.

O servidor estima cerca de uma pergunta a cada 250 caracteres e nunca pede mais do que o material comporta. **Todo o conteúdo** divide o material em até três partes. Criar alternativas para cartões antigos e rever cartões de uma página alterada também usam o Gemini.

O backend aplica intervalo de 60 segundos por conta para cada tipo de pedido e até **10 chamadas por instância em 24 horas**, somadas todas as contas e tipos, além da cota do Google. As partes de uma mesma geração seguem sem essa espera. Cota esgotada produz HTTP 429, com indicação de espera no `Retry-After`. A chamada ao Gemini tem prazo de 60 segundos, e o app espera até 120 segundos pela resposta da API. A chave fica no serviço, e a geração usa apenas o provedor configurado. Os contadores locais de e-mail, IA e limitação de autenticação ficam na memória do processo. Reinícios e réplicas afetam esses contadores. As cotas externas continuam sendo aplicadas pelos fornecedores.

No piloto, a geração real foi validada com conteúdo sintético. A proposta de hospedagem deve verificar os termos aplicáveis à região e ao público, quais dados o provedor gratuito pode reutilizar, a disponibilidade do modelo e as cotas do projeto. O APK informa ao usuário que o conteúdo enviado ao Gemini Free pode ser usado para melhorar produtos do Google.

### Anotações do Notion

Cada usuário conecta até dez contas ou workspaces por OAuth, só com leitura. Os tokens ficam cifrados com AES-GCM no servidor e não passam pelo Android. O backend lê até 5.000 caracteres por página e 12.000 por pedido, e envia ao Gemini apenas títulos e textos. Anexos, comentários e texto de imagens ficam de fora. Sem as variáveis `NOTION_*`, a conexão fica indisponível e a geração pelos estudos continua funcionando.

## 7. Implantação ensaiada e estado da versão

| Item | Evidência registrada |
| --- | --- |
| Composição | Render Free para a API Docker, Neon Free para PostgreSQL 17, Resend Free para e-mail e Gemini Free para geração real. |
| API e banco | TLS público, leitura autenticada, reinício, novo deploy e persistência verificados. Um dump cifrado por `pg_dump` foi restaurado em uma base isolada, com conferência de dados e cursor. |
| Uso sem o computador | Uma leitura autenticada foi concluída pelo Android físico em dados móveis com o computador desligado. |
| Aceite do APK | Versão 1.0, código 1, assinada e instalada em um telefone e dois emuladores. O aceite remoto em 03/12 usou os dois emuladores, com trial, vínculo, estudos offline, sync em ambos os sentidos, flashcards reais e exclusão. A confirmação do e-mail reenviado foi feita pela API HTTPS. Cadastro e login foram exercitados pela interface do APK. |
| Retomada após inatividade | Após 16 minutos sem tráfego, a primeira sonda HTTP após inatividade respondeu em **83,7 s**, e a segunda em **0,6 s** no mesmo ensaio. Em outra retomada, a sonda levou **61,5 s**. O cliente comum tem timeout de conexão de **10 s** e de leitura de **20 s**. |
| Recursos observados | Na amostragem do ensaio, o processo atingiu **183,5 MB** em uma instância de **512 MB**. A imagem limita o heap a **240 MiB** e usa GC serial. O perfil Render usa até **24 threads** de requisição e pool máximo de **4 conexões** PostgreSQL. São dados do ensaio, sem extrapolação para múltiplos usuários. |
| Revisão posterior | A revisão do código acrescentou a V6 e a recuperação da exclusão quando a resposta se perde. Passaram **67 testes de backend** no conjunto executado com PostgreSQL real e **6 testes instrumentados Android**, além de **11 testes unitários Android**. O registro de progresso indica que a API publicada e o APK assinado do aceite ainda correspondem à versão anterior a essas correções. |

Depois do ensaio, o app passou a consultar `/health` ao abrir e antes de chamadas quando o servidor está ocioso, por até 150 segundos, e só então envia o pedido uma única vez. Sem rede no aparelho, o erro aparece logo. O timeout de leitura do cliente passou para 120 segundos. O build atual usa `https://study-app-api-4rkr.onrender.com`. O registro de progresso indica que a última atualização do backend, com erros por código e e-mails no idioma do usuário, ainda precisa ser publicada.

O perfil `render` está configurado para o ingresso desse serviço. O processo escuta em `0.0.0.0` na porta `PORT`, com fallback 10000. O perfil usa o cabeçalho `CF-Connecting-IP` pelo mecanismo de proxy do Tomcat. Em outro host, configure a porta, a cadeia de proxies confiáveis e o JDBC de acordo com a topologia escolhida. A conexão PostgreSQL do ensaio usa endpoint direto e TLS com `sslmode=verify-full`.

## 8. Requisitos para outro ambiente gratuito

| Requisito | Condição a conferir |
| --- | --- |
| Runtime Java | Executar o contêiner existente ou JAR em Java 25. Aceitar porta configurável e manter memória suficiente para JVM, threads, pool e build. |
| Entrada HTTPS | URL pública estável, certificado válido e encaminhamento compatível com os métodos da API, incluindo `DELETE` com corpo. O release aceita outra URL HTTPS via `-PstudyAppApiBaseUrl=...`. |
| PostgreSQL persistente | Sobreviver a reinício e troca da imagem. Deve permitir JDBC com TLS, execução do Flyway e restauração de backup. Avaliar armazenamento, conexões e tráfego. |
| Integrações de saída | Acesso ao provedor de IA e ao serviço de e-mail escolhido por HTTPS ou, no caso de SMTP, pelas portas exigidas. |
| Segredos | Variáveis no ambiente de execução, com `JWT_SECRET` estável entre deploys, credenciais do banco e chaves dos fornecedores. Chave de assinatura do APK conservada separadamente. |
| Continuidade | Limites claros de CPU, memória, suspensão, tráfego, armazenamento, builds e retenção. Indicar tempo de retomada e compatibilidade com os timeouts do APK. |
| Custo | R$ 0 recorrente para todos os componentes. Confirmar disponibilidade no Brasil quando aplicável, exigência de cartão, necessidade de domínio, comportamento no fim da cota e ausência de cobrança ou fallback pago. |
| Operação | Logs sem credenciais, sonda pública, teste autenticado, backup cifrado e restauração isolada. O ambiente inteiro deve funcionar com o computador pessoal desligado. |

O Spring Boot aplica o esquema com Flyway no startup. A sequência V1–V12 cobre esquema inicial, limpeza autorizada dos órfãos legados e normalização, integridade por conta, inclusão de flashcards, publicação dos cartões no histórico de sincronização, recibos de exclusão, conexões do Notion, alternativas e resumo dos cartões, páginas vinculadas ao assunto, página de origem do cartão e explicações das alternativas. Para migrar um banco existente, restaure primeiro uma cópia isolada, valide o esquema e os fluxos de conta e sync, e preserve o backup original para retorno. A V2 remove registros legados sem proprietário. A restauração de um snapshot anterior também deve considerar escritas e revogações de sessão que ocorreram depois do dump.

Variáveis úteis para reproduzir a implantação, sem valores secretos:

| Componente | Configuração |
| --- | --- |
| API | `JWT_SECRET`. O perfil base lê `DATABASE_URL`, `DATABASE_USERNAME` e `DATABASE_PASSWORD`. O perfil `render` monta a URL a partir de `DATABASE_HOST` e `DATABASE_NAME`, além do usuário e da senha. |
| Resend | `RESEND_FREE_ENABLED`, `RESEND_API_KEY` e `RESEND_TEST_RECIPIENT`. |
| SMTP | `SMTP_HOST`, `SMTP_PORT`, `SMTP_USERNAME`, `SMTP_PASSWORD`, `SMTP_FROM`, `SMTP_AUTH` e `SMTP_STARTTLS`. |
| Gemini | `GEMINI_FREE_ENABLED` e `GEMINI_API_KEY`. |
| Notion | `NOTION_OAUTH_CLIENT_ID`, `NOTION_OAUTH_CLIENT_SECRET`, `NOTION_OAUTH_REDIRECT_URI`, `NOTION_TOKEN_ENCRYPTION_KEY` e, opcionalmente, `NOTION_API_VERSION`. A chave de cifra deve ser estável entre deploys. |
| Android | `-PstudyAppPersonalInstall=true` para a instalação pessoal e `-PstudyAppApiBaseUrl=...` para configurar o destino. Para uma atualização sobre o APK existente, mantenha o pacote e a assinatura e aumente o código da versão. |

### Retomada depois de inatividade

A retomada após inatividade tem impacto direto no cadastro, no login, na exclusão e na geração de cartões. A fila protege alterações locais e a sincronização pode tentar novamente quando a conexão voltar. Operações interativas exigem que o usuário consiga concluir a ação com retorno compreensível. Uma alternativa deve explicar como mede o tempo até a primeira resposta depois de um intervalo ocioso e quais ajustes seriam necessários no Android ou na API. Para pedidos que mudam estado, preserve o reenvio idempotente onde ele já existe e trate a confirmação de operações cujo resultado ficou incerto.

### Mudança de hospedagem

Para uma instalação nova, prepare o PostgreSQL vazio, injete os segredos, suba a API com HTTPS e deixe o Flyway aplicar o esquema. Para migrar um ambiente em uso, coordene a parada das escritas antes do dump final e valide a restauração antes de aceitar tráfego no destino. Manter a URL pública facilita a continuidade das instalações existentes. Se a URL mudar, publique a API antes de distribuir o APK apontado para o novo destino e defina quando a API anterior deixará de aceitar escritas, para evitar dois históricos divergentes.

## 9. Roteiro mínimo de aceite da hospedagem

1. Com o computador desligado, abrir o APK em dados móveis. Verificar disponibilidade por HTTPS a partir de um serviço em repouso e medir a primeira e a segunda chamadas. Exercitar login e uma leitura autenticada.
2. Cadastrar uma conta descartável no endereço autorizado. Receber e usar códigos reais de verificação, reenvio e recuperação. Confirmar que é possível voltar a entrar depois de redefinir a senha.
3. Salvar um estudo no trial offline, fechar e reabrir. Verificar a preservação após o vencimento em um emulador descartável e vincular a instalação à conta. Confirmar no calendário a revisão e no segundo dispositivo o mesmo estudo.
4. Adicionar um estudo e editar um cartão sem rede na segunda instalação. Reconectar, sincronizar e verificar em ambas. Repetir o envio para conferir que os registros não duplicaram.
5. Gerar cartões reais com um texto sintético, editar e salvar somente os selecionados. Confirmar a sincronização e a leitura offline. Validar a resposta amigável a limite de cota ou indisponibilidade.
6. Reiniciar e republicar a API. Confirmar que os dados persistiram e testar a restauração em uma base isolada. Verificar a versão do esquema antes de trazer tráfego para a instância atualizada.
7. Excluir apenas a conta descartável com uma fila pendente em outra instalação. Confirmar que a conta e os dados não voltam após reconectar. Validar também a interrupção da conexão após o commit remoto e a recuperação da confirmação.
8. Conferir as cotas de todos os serviços no painel, o gasto efetivo de R$ 0 e o comportamento ao atingir limites. Registrar a data dos testes e os links oficiais das condições do plano.

## 10. Pedido de avaliação para terceiros

> Com base nesta arquitetura, proponha até três combinações de serviços para hospedar API, PostgreSQL, e-mail e IA a R$ 0 para uma pessoa, com o computador desligado. Priorize uma opção que reutilize Java 25, PostgreSQL, Flyway e o protocolo de sincronização. Compare as alternativas com o arranjo Render Free, Neon Free, Resend Free e Gemini Free que já passou pelo piloto.
>
> Para cada alternativa, informe os planos e regiões disponíveis, data de consulta e links oficiais. Explique cotas, suspensão após inatividade, latência esperada, memória, política de cobrança, necessidade de cartão ou domínio, persistência, backup e restauração. Confirme como o cadastro e a recuperação entregariam e-mail ao destinatário e como a geração real funcionaria dentro da cota sem fallback pago.
>
> Indique uma opção para o piloto de uma pessoa e diga o que muda para aceitar outros destinatários. Descreva as mudanças necessárias no código ou na configuração, a ordem de deploy, como migrar preservando o histórico de sync e como validar todos os fluxos no APK. Se algum requisito ficar sem cobertura, identifique qual e em que condição ele falha.

## 11. Referências no repositório

Este arquivo é autocontido. Para quem tiver acesso ao repositório, os materiais abaixo detalham as regras, as rotas e os ensaios.

- [Regras e fluxos do Android](../study-app-ui-android/APP_RULES.md)
- [ADR sobre dados offline-first e isolamento por conta](architecture/0001-offline-first-and-user-data.md)
- [Backend, endpoints, integrações e migrações](../backend/README.md)
- [Dockerfile da API](../backend/Dockerfile) e [configuração do Render](../render.yaml)
- [Roteiro de publicação e restauração](operations/T23.md) e [roteiro de release pessoal](operations/T24.md)
- [Plano de implementação](IMPLEMENTATION_PLAN.md) e [registro de execução, testes e pendências](PROGRESS.md)
