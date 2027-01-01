# Plano de implementação — Study App

Atualizado em 2026-12-16 (America/Sao_Paulo).

## Uso deste documento

Leia este plano junto com [PROGRESS.md](PROGRESS.md) antes de implementar.
Os IDs T01–T24 preservam as 24 tarefas da análise inicial. A alteração aprovada
de preservação do trial é registrada separadamente como E01, sem renumerá-las.
O status real de execução e as evidências ficam exclusivamente no progresso.
Nenhuma linha deste plano constitui aprovação para iniciar uma implementação.

## Requisitos e decisões de produto

- Android Kotlin/Jetpack Compose com backend Java/Spring Boot e PostgreSQL.
- Manter arquitetura offline-first e SQLite como fonte imediata da interface;
  servidor autenticado como registro sincronizado privado por conta.
- Trial local de 30 dias. No vencimento, preservar registros, fila e progresso,
  pausar Pomodoro e exigir autenticação para continuar. Permitir vínculo posterior.
  O fluxo atual bloqueia o acesso pela tela de conta; leitura independente não
  foi implementada como funcionalidade adicional.
- Primeiro lançamento pessoal, para o proprietário testar o sistema completo.
- Custo mensal máximo R$ 0, incluindo infraestrutura e IA. Não adotar planos
  pagos, cobranças por excedente ou fallback pago para contornar cotas gratuitas.
- Backend, banco e geração real de flashcards devem funcionar na nuvem sem o
  computador pessoal. Android é distribuído como APK para os testes pessoais.
- Avaliar Gemini Free primeiro. Prever adaptação futura a provedores por chave
  de API, sem codificar segredos no aplicativo/repositório.
- Não presumir que login/assinatura ChatGPT ou Claude disponibilize créditos de
  API. Benefícios específicos precisam de verificação oficial no momento do uso.
- Reutilizar `StudyRepository`, `FlashcardGenerator`, `AccountEmailSender`, a
  infraestrutura de autenticação e o protocolo de sincronização existentes.

## Prioridades e critérios gerais

**P0:** risco imediato de perda de dados/falha no fluxo principal.
**P1:** necessário para integração confiável ou publicação pessoal.
**P2:** melhoria incremental, sem anteceder os bloqueios de integridade.
Complexidade baixa/média/alta é estimativa técnica, não prazo fechado.

Tipos: **C** correção; **M** melhoria; **N** nova funcionalidade.

Estados no progresso: `pendente`, `em andamento`, `implementada — validação
pendente`, `concluída` ou `bloqueada` (com motivo). Para concluir, atender aos
critérios específicos, executar verificações pertinentes, revisar a alteração
e registrar evidências. Aprovação para próxima tarefa é separada da conclusão.

## Tarefas em ordem recomendada

| ID | Tipo | Prioridade | Entrega | Complexidade | Dependências | Critérios de conclusão |
|---|---|---|---|---|---|---|
| T01 | C | P0 | Corrigir inserção/atualização no SQLite | Média | — | Salvar repetidamente estudos/agendamentos e atualizar revisões sem erro de unicidade, sem duplicar ou apagar registros; testes de persistência e reabertura. |
| T02 | C | P0 | Tornar entidade, revisão e fila uma operação atômica | Média | T01 | Falha simulada não deixa dados/fila divergentes; sucesso confirma todos; interface reflete o resultado persistido. |
| T03 | C | P0 | Finalizar Pomodoro somente após salvar | Média | T02 | Falha mantém progresso recuperável; repetição não duplica estudo; agendamento só é removido com sucesso da finalização. |
| T04 | C | P1 | Separar demonstração e garantir IDs estáveis | Média | T01 | Mocks não afetam contas reais nem regras de produção; revisão mantém identidade por conta/assunto após reabrir e entre dispositivos. |
| T05 | C/M | P1 | Corrigir resumo mensal e testar PostgreSQL real | Média | — | Resumo funciona no PostgreSQL configurado, inclusive limites de mês/ano; teste com banco real e procedimento reproduzível. |
| T06 | C | P1 | Padronizar chaves de assunto e migrar dados | Média | T05 | REST e sync consultam os mesmos registros; contagem/exclusão coerentes; migração de valores antigos preserva dados e respeita limites das colunas. |
| T07 | C | P1 | Aceitar sincronização tardia de agendamentos | Baixa | T05 | Agendamento válido quando criado offline sincroniza depois da data sem bloquear o lote; criação corrente mantém validações. |
| T08 | C | P1 | Alinhar limites Android/API e tratar fila inválida | Média | T02, T07 | Assunto, descrição, duração acumulada e demais limites coerentes; operação inválida identificável e corrigível/descartável explicitamente, sem perda silenciosa. |
| T09 | C | P1 | Proteger versões e cursor contra concorrência | Alta | T05, T06 | Testes PostgreSQL simultâneos demonstram ausência de sobrescrita silenciosa e de eventos perdidos por ordem de confirmação; repetição idempotente e paginação corretas. |
| T10 | C | P1 | Atualizar e resolver conflitos na interface | Média | T02, T09 | Conflito recém-criado aparece sem reiniciar; escolhas servidor/local funcionam e retomam fila; versões e exclusões permanecem consistentes. |
| T11 | C | P1 | Coordenar refresh, logout, troca de conta e recuperação | Alta | T02 | Renovação em voo não restaura sessão encerrada/trocada; revogação pendente tratada; sessão cifrada inválida pede login preservando estudos; testes de corrida/isolamento. |
| T12 | M | P1 | Limitar abuso da autenticação | Média | T05 | Limites por conta/origem, respostas claras e testes de excesso/recuperação; preservar proteções dos códigos e não expor existência da conta indevidamente. |
| T13 | M | P1 | Versionar migrações e fortalecer integridade | Média | T06 | Banco novo e existente atualizam por migrações reproduzíveis; proprietário/relacionamentos protegidos; dados legados tratados segundo decisão existente; validar restauração. |
| T14 | M | P2 | Tirar operações de dados da UI e exibir sincronização | Média | T02, T10, T11 | Operações de dados fora da thread principal; estado observável, carregamento/erro, pendências e nova tentativa; preservar navegação e uso offline. Implementar em incrementos revisáveis. |
| T15 | N | P1 | Excluir conta no backend | Alta | T11, T13 | Excluir dados associados, tokens e metadados; credenciais antigas não permitem acesso/recriação por fila antiga; exclusão isolada e transacional, testada. |
| T16 | N | P1 | Excluir conta pelo Android | Média | T15 | Confirmação clara, tratamento de erro/reautenticação e limpeza correspondente; falha remota não informa sucesso; operações antigas não ressuscitam a conta/dados. |
| T17 | N | P1 | Modelo persistente e CRUD de flashcards no backend | Média | T13 | Cartões com identidade, proprietário e assunto; criar/listar/editar/excluir persiste após reinício; validações e isolamento em todas as operações. |
| T18 | N | P1 | Persistir e sincronizar flashcards no Android | Alta | T09, T17 | SQLite e fila suportam cartões; leitura/edição offline e reabertura; sincronização entre dispositivos, conflitos e exclusões com testes. |
| T19 | N | P1 | Editor e revisão antes de salvar cartões gerados | Média | T18 | Revisar/editar/excluir/selecionar cartões; salvar somente os escolhidos; cancelar não persiste; estados vazio/erro/carregamento e avaliação atual preservados. |
| T20 | N | P1 | Gerador real no backend com cotas | Alta | T12, T17 | Integração real avaliada com Gemini Free, prompt versionado e JSON validado; limites, timeout, repetição e cotas; chave protegida; cota esgotada não aciona opção paga; evidência de geração real. |
| T21 | N | P1 | Ligar geração Android por assunto/texto | Média | T19, T20 | Entrada por assunto ou texto chega ao backend HTTPS; cartões reais revisáveis e persistentes; erros de rede/cota e nova tentativa tratados. |
| T22 | M/N | P1 | Entrega de e-mail compatível com hospedagem gratuita | Média | Escolha de provedor gratuito | Reutilizar `AccountEmailSender`; cadastro/verificação/recuperação entregues realmente ao e-mail pessoal por HTTPS, sem bypass; testar falhas e limites. |
| T23 | M | P1 | Deploy, HTTPS, segredos, saúde e backup | Média | T09, T12, T13, T22 | Backend e PostgreSQL remotos acessíveis sem PC; reinício/redeploy preservam dados; migrações, saúde e restauração verificadas; memória/cold start tratados e sem cobrança habilitada. |
| T24 | M | P1 | Release Android e validação ponta a ponta | Média | T23; T16, T21 para o escopo completo | API HTTPS obrigatória, APK assinado/configurado e instalado; validar conta, trial, estudo, sync, exclusão e IA reais na nuvem; testes/lint/build e roteiro reproduzível. |
| T25 | M | P2 | Melhorias de usabilidade na tela de conta | Baixa | — | Tela de autenticação legível nos temas claro/escuro; durante a verificação, o e-mail de destino continua visível e não pode ser alterado acidentalmente. |
| T26 | M | P1 | Melhorias no fluxo de estudo e navegação | Média | — | Primeira chamada após inatividade tolera cold start medido mantendo a gravação local e as novas tentativas; teclado não cobre os campos; assunto longo não altera o cabeçalho do cronômetro; navegação por abas, voltar e retomar Pomodoro mantêm seleção e pilha coerentes. |
| T27 | M | P2 | Usar os dados do estudo nos flashcards de demonstração | Baixa | — | Fluxos de demonstração recebem o assunto selecionado e resumos locais daquele assunto; não usam mais assunto fixo; a geração permanece local e não altera a agenda de revisões. |
| T28 | M/N | P1 | Gerar flashcards com metadados estruturados do estudo | Média | T19, T20, T21 | Com consentimento explícito, enviar assunto e registros selecionados (data, descrição, duração e sessões, sem ID) ao Gemini Free; prompt fundamenta respostas nas descrições, usa os outros campos como contexto, respeita limites/cotas e abre sugestões no editor para revisão e gravação. |
| T29 | M | P1 | Fixar um JDK completo para o daemon Gradle | Baixa | — | O build provisiona JDK 25 completo e reproduzível pelo Gradle, incluindo `jlink`; executar testes, montagem e lint sem depender do runtime selecionado pela IDE. |
| T30 | M/N | P2 | Integrar páginas compartilhadas do Notion à geração de flashcards | Média | T28 | Conexão interna com token somente no backend e acesso limitado à conta proprietária; busca, seleção e prévia consentida; texto de páginas compartilhadas alimenta a geração sem IDs/URLs para a IA; limites e testes cobrem a integração. |
| T31 | M/N | P1 | OAuth do Notion com várias conexões por usuário e escolha por geração | Alta | T28, T30 | Cada conta Study App pode autorizar várias contas/workspaces Notion por OAuth; tokens são cifrados e renovados no backend; listagem, escolha, busca, prévia, geração e desconexão são isoladas por proprietário e conexão; usuário escolhe a conexão por geração; consentimento e limites preservados; testes backend/Android cobrem isolamento e ciclo OAuth. |
| T32 | M | P1 | Revisar com cartões reais gerados e quantidade adaptada | Média | T18, T28, T31 | A revisão usa cartões salvos e gera os que faltam ao abrir, com dez perguntas por padrão; perguntas mudam entre revisões; a quantidade varia de 5 a 20 conforme as avaliações; a conclusão atualiza o calendário uma única vez; falhas permitem revisar com cartões salvos. |
| T33 | M | P1 | Melhorar a experiência da revisão com flashcards | Média | T32 | A revisão começa pelos cartões salvos enquanto gera os demais; sair com respostas pede confirmação; ações ficam fixas e legíveis com fonte ampliada; o envio ao Gemini pede permissão na primeira vez; perguntas repetidas são descartadas e as relacionadas, separadas; a coleção permite revisar um assunto sem adiantar o calendário. |
| T34 | M | P1 | Redesenhar Início e Assuntos como estante de livros | Média | T33 | Temas claro e escuro próprios; Início mostra as revisões pendentes como livros deitados; Minha estante mostra os assuntos em blocos por mês ou por semana, na última semana, mês, 3 meses, 6 meses, ano ou em todos os anos; a revisão com flashcards concluída entra uma única vez no histórico com o tempo gasto; textos legíveis com fonte ampliada. |
| T35 | C/M | P1 | Corrigir usabilidade relatada e consolidar o design system | Média | T34 | Login legível no tema escuro e sem e-mail na etapa do código; primeira chamada após inatividade do servidor não falha por timeout nem repete pedidos; campos de formulário visíveis com o teclado; cronômetro estável com assunto longo; voltar e trocar de aba previsíveis; demonstração de flashcards baseada nos estudos do assunto; Início sem área vazia; design system documentado e usado nas telas alteradas; testes unitários, lint e suíte instrumentada aprovados. |
| T36 | M/N | P1 | Revisar flashcards por múltipla escolha | Média | T33, T35 | Cada pergunta mostra 4 alternativas com uma certa; o Gemini gera a resposta certa e 3 erradas por cartão, validadas no backend e no app; cartões antigos usam respostas de outros cartões do assunto e, sem 3 diferentes, mantêm o revelar resposta; escolher, trocar e confirmar; acerto pergunta "Acertei com dúvida" (Difícil) ou "Foi fácil", erro conta como Errei; alternativas persistem e sincronizam sem quebrar cartões antigos; testes backend, unitários e instrumentados da revisão. |
| T37 | C | P1 | Confirmar saída e exclusão da conta | Baixa | T35 | Sair da conta pede uma confirmação; excluir explica o que será apagado e só libera o botão com a palavra EXCLUIR digitada e a senha atual; testes unitários e instrumentados de conta. |
| T38 | C | P1 | Mostrar logo o erro sem rede | Baixa | T35 | Sem rede no aparelho, o app não espera o servidor acordar e mostra o erro de conexão em segundos; com rede, a espera pelo servidor dormindo continua igual; testes de conta e flashcards sem rede aprovados. |
| T39 | M | P1 | Alternativas coerentes nos flashcards | Média | T36 | Alternativas erradas respondem à mesma pergunta e são do mesmo tipo da certa; cartões antigos não pegam respostas de outras perguntas e recebem alternativas próprias pelo Gemini uma única vez, salvas e sincronizadas; sem alternativas válidas, revelar resposta; cartões cuja correta se entrega pelo tamanho são descartados; testes backend, unitários e instrumentados de flashcards. |
| T40 | M | P1 | Resumo da resposta longa na múltipla escolha | Média | T39 | Cartões com resposta acima de 300 caracteres recebem do Gemini um resumo de até 300, usado como alternativa certa; depois de confirmar, a resposta completa aparece; o resumo é salvo, sincronizado e editável no formulário; sem resumo, revelar resposta; testes backend, unitários e instrumentados de flashcards e sync. |
| T41a | M | P1 | Flashcards organizados por assunto | Média | T40 | A tela Flashcards lista os assuntos (cartões, estudos ou páginas vinculadas) com o que vence hoje e atalho para revisar; cada assunto tem tela própria com revisão, novo cartão, menu Gerar (dos estudos e páginas, colar um texto, exemplos no aparelho), fontes do Notion e lista de cartões que abre a resposta com Editar e Excluir; layout da opção A aprovada; testes unitários e instrumentados das duas telas. |
| T41b | M/N | P1 | Páginas do Notion vinculadas ao assunto | Média | T31, T41a | Até 5 páginas por assunto, de uma ou várias contas Notion, guardadas no SQLite e sincronizadas (`SUBJECT_NOTION_SOURCE`, Flyway V10); a geração e as alternativas erradas usam o texto delas, também sem estudos com descrição; o vínculo tem identidade estável e segue o assunto se ele for renomeado; conta desconectada é sinalizada e ignorada na geração; migração v9 move a escolha antiga do aparelho; testes backend, unitários e instrumentados. |
| T41c | M | P1 | Contas do Notion no Perfil | Média | T31, T41b | Perfil → Configurações ganha "Contas do Notion" (só com conta logada), com o resumo de contas; a tela lista cada conta com as páginas e assuntos vinculados, conecta pelo mesmo OAuth e desconecta com confirmação que informa o efeito; sem rede, mostra a última lista carregada e desativa as ações; na geração, conectar fica só para a primeira conta e desconectar sai de lá; testes unitários e instrumentados de Perfil e Notion. |
| T42 | M/N | P1 | Atualizar cartões quando a página do Notion muda | Alta | T41b | Cartão gerado guarda a página de origem e a última edição dela (Flyway V11, SQLite v10, sincronizados); o Gemini indica a fonte pelo número, sem IDs; a tela do assunto consulta no máximo uma vez por hora a data das páginas (`/api/notion/pages/status`, sem Gemini), marca "A página mudou" ou "Sem acesso à página" e oferece "Atualizar N cartões"; uma chamada por página (`/api/flashcards/refresh`) propõe manter, corrigir ou remover; a conferência mostra antes e depois e só salva o confirmado, mantendo id e histórico; cartão editado à mão nunca é marcado; cota esgotada ou sem rede não perde nada; testes backend, unitários e instrumentados; Gemini real e PostgreSQL quando disponíveis. |
| T43 | M/N | P2 | Escolher quantas perguntas gerar | Média | T41b | Na geração pelos estudos e páginas, o usuário escolhe "Até 10", "Até 20", "Até 30" (duas chamadas) ou "Todo o conteúdo" (material dividido pelos títulos da página ou pelos estudos, uma chamada por parte, até 60 cartões e no máximo 3 chamadas); cada opção mostra quantas gerações gratuitas do dia usa; se a cota acabar no meio, os cartões já gerados são mantidos para conferir e o restante fica para depois; sem custo novo (R$ 0); testes backend, unitários e instrumentados. Opções visuais no artifact "Gerar e revisar em partes"; escolhida a opção B (lista com explicação e custo); aprovada em 2026-12-23. Ajuste: as opções seguem a quantidade de conteúdo (estimativa no servidor sem Gemini; 20 e 30 desativadas quando o material não comporta; o servidor nunca pede mais perguntas do que o material comporta). |
| T44 | M | P2 | Continuar a revisão com mais cartões | Média | T43 | Escopo revisto em 2026-12-23 após ler o código: cada revisão já tem no máximo 5 a 20 cartões (tamanho que se ajusta ao desempenho) e os cartões novos já entram aos poucos, então partes de uma revisão grande e limite de novos por dia não se aplicam. Escolhido pelo usuário: no fim da revisão, "Continuar com mais N" (até 10 cartões salvos ainda não mostrados nesta sessão, nunca vistos primeiro e depois difíceis) e "Parar por hoje"; cada parte é gravada como revisão própria (histórico, estudo e idempotência), mantém o calendário da primeira e não muda o tamanho da próxima revisão; nenhuma pergunta é gerada para as partes extras; testes unitários e instrumentados. Aprovada em 2026-12-23. |
| T45 | N | P1 | Estudar com flashcards ao começar um estudo | Média | T41b, T43 | Em Começar estudo, vincular páginas do Notion ao assunto, inclusive novo, e escolher entre Pomodoro e Flashcards; Flashcards só é liberado com material para pelo menos 5 perguntas (medido no servidor, sem Gemini) ou 5 cartões salvos, e a tela diz o que falta; o primeiro estudo do assunto marca a revisão para o dia seguinte; sem custo novo (R$ 0); testes unitários e instrumentados. Opções visuais no artifact "Estudar com flashcards"; escolhida a opção A (escolha na mesma tela) em 2026-12-30. |
| T46 | M | P2 | Base para mais de um idioma | Média | — | Datas, meses e dias da semana seguem o idioma dos textos do app (`app_language_tag`), com formatos em `strings.xml`; textos dos cartões criados no aparelho saem do código; em português nada muda; testes unitários e instrumentados da parte mexida. Aprovada em 2026-12-30. Numeração a partir de T46 por decisão do usuário, porque há outras sessões em andamento. |
| T47 | N | P2 | Textos em inglês e espanhol | Média | T46 | `strings.xml` em inglês, português do Brasil e espanhol, com plurais e formatos de data; inglês proposto como padrão para os demais idiomas; reconhecimento de definições nos resumos em inglês e espanhol; telas conferidas com textos mais longos. Aprovada em 2026-12-30. |
| T48 | N | P2 | Escolha do idioma no Perfil | Média | T47 | Perfil → Configurações permite seguir o sistema ou escolher português, inglês ou espanhol, inclusive em Android anterior ao 13; opções visuais antes do código. Aprovada em 2026-12-30. |
| T49 | N | P2 | Servidor e IA no idioma do usuário | Alta | T47 | Erros identificados por código e traduzidos no app; e-mails, página de retorno do Notion e flashcards do Gemini no idioma escolhido; conteúdo já criado não é traduzido; exige publicar o backend. Aprovada em 2026-12-30. Dividida em T49a (flashcards e página do Notion) e T49b (erros e e-mails); as duas implementadas, falta publicar o backend. |
| T50 | N | P2 | Explicar por que a resposta está certa ou errada | Média | T39, T42 | O Gemini escreve um motivo para cada alternativa na mesma chamada que cria o cartão (geração, alternativas erradas e atualização pelo Notion), sem gerações a mais (R$ 0); os motivos são salvos e sincronizados (Flyway V12, SQLite v11); na revisão, o motivo da certa e o da escolhida abrem dentro da alternativa e as outras abrem ao toque; cartões sem motivos continuam como antes; editar pergunta, resposta ou alternativas apaga os motivos; motivos inválidos não descartam o cartão; testes backend, unitários e instrumentados; Gemini real e PostgreSQL quando disponíveis; exige publicar o backend. Opções visuais no artifact "Explicação da resposta"; escolhida a opção B (dentro da alternativa) em 2027-01-01. |
| T51 | N | P2 | Gerar cartões a partir de uma foto | Média | T21, T28 | Na geração por texto, o usuário tira uma foto ou escolhe uma imagem de caderno ou livro; o texto é reconhecido no aparelho, sem enviar a foto ao servidor e sem custo (R$ 0); o texto reconhecido é mostrado para correção antes de gerar e respeita o limite atual de 8.000 caracteres; a geração, o consentimento e a revisão dos cartões são os que já existem; foto sem texto legível, permissão negada e cancelamento têm mensagem clara; a foto não fica guardada pelo app. Antes do código: testar o reconhecimento com fotos reais de livro impresso e de letra de mão para decidir se a letra de mão entra no escopo, conferir a biblioteca (custo, licença, tamanho no APK e uso sem rede) e apresentar opções visuais. Registrada em 2027-01-01 a pedido do usuário; implementação ainda não aprovada. |

T05 e T22 têm dependências independentes de parte da cadeia local, mas o trabalho
continua sendo uma tarefa aprovada por vez. T14 pode ser repartida em subtarefas
durante seu planejamento, sem transformá-la em reescrita geral.

## Ajuste já aprovado fora da lista original

**E01 — preservar dados ao fim do trial (C/M, P0).** Substituir limpeza automática
por bloqueio e pausa, preservar todas as tabelas locais e permitir vínculo
posterior. Critérios: expiração durante uso, ao abrir e por worker não apagam
dados; sessão preserva progresso; conta autenticada não é pausada pelo vencimento;
mensagem explica o bloqueio. Ver estado e evidências em PROGRESS.md.

## Proposta de nuvem com custo zero — ainda não implantada

- Render Free para Spring Boot; Neon Free para PostgreSQL; Gemini Free para IA.
- Para testes apenas no próprio e-mail, avaliar Resend via HTTPS usando o domínio
  de teste do serviço, sujeito à restrição de destinatário.
- Sem PC ligado, mas com cold start e cotas; não prometer backend sempre pronto
  ou geração ilimitada. Tratar esgotamento como indisponibilidade temporária.
- Não usar banco gratuito temporário do Render como armazenamento permanente.
- APK direto no aparelho para teste pessoal; não depender de publicação paga.
- Contas, disponibilidade regional, elegibilidade, limites e regras precisam ser
  verificados no momento da implantação. Não são contratações já aprovadas nem
  garantias permanentes de gratuidade. Não habilitar billing/recarga automática.
- Gemini Free pode usar conteúdo para melhorar produtos; verificar termos e
  informar o usuário antes da integração real.

Referências consultadas na discussão de 2026-11-15 (revalidar antes de usar):
[Render Free](https://render.com/docs/free), [Neon](https://neon.com/pricing),
[Gemini billing](https://ai.google.dev/gemini-api/docs/billing),
[Gemini pricing](https://ai.google.dev/gemini-api/docs/pricing),
[Resend: restrição de destinatário](https://resend.com/docs/knowledge-base/403-error-resend-dev-domain),
[OpenAI: faturamento separado](https://help.openai.com/en/articles/9039756-managing-billing-for-chatgpt-and-the-api-platform),
[Claude: API e plano de chat](https://support.claude.com/en/articles/9876003-why-is-claude-api-usage-billed-separately-from-my-paid-claude-plan).

## Evolução futura de IA

Configurar provedores por chave pessoal é requisito futuro, sem implementação
ou ID T01–T24 concluído por antecipação. Antes de executar, planejar e aprovar
uma tarefa própria para cadastro seguro da chave, seleção de provedor/modelo,
armazenamento cifrado, revogação e limites. Login no chat não substitui chave de
API. Créditos eventualmente incluídos em planos precisam de confirmação e não
justificam gasto adicional. Importação manual de cartões gerados num chat gratuito
foi apresentada como alternativa, não foi escolhida nem implementada.

## Principais cuidados

Preservar alterações existentes; migrar chaves sem perda; testar concorrência
em PostgreSQL; impedir ressurreição após exclusão; preservar histórico/fila em
falhas; respeitar isolamento por conta e cotas. Não substituir SQLite/JDBC ou
outras tecnologias sem demonstrar benefício. O diagnóstico estático inicial
identificou problemas; reproduzi-los na tarefa correspondente antes de corrigir.
