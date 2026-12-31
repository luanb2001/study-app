# Regras e funcionamento do Study App

Este documento descreve o comportamento implementado no aplicativo Android no estado atual do código. É uma referência das regras reais do produto, não uma especificação de funcionalidades futuras.

## Convenções de código

- Separe blocos de controle (`if`, `for`, `do`/`while` e `switch`/`when`) e
  pipelines de `Stream` com uma linha em branco antes e depois do bloco ou da
  expressão completa. Não quebre expressões condicionais usadas como argumento
  ou valor de outra expressão.
- Extraia métodos privados para dar nomes a etapas não triviais e reduzir
  repetição. Extraia classes utilitárias sem estado compartilhado quando isso
  deixar a responsabilidade mais clara.
- Não declare classes dentro de outras classes, exceto quando o tipo for
  pequeno e pertencer conceitualmente apenas à classe externa (por exemplo,
  um estado interno que não faça sentido reutilizar).
- Dê a dependências nomes derivados do tipo injetado: `studyDataRepository`,
  `authenticationService`, `localStudyDataStore`. Evite nomes genéricos como
  `repository`, `service` ou `store`.
- Use `this` para acessar campos e propriedades da própria instância e ao chamar
  seus métodos privados. Use `super` para acessar membros herdados e para chamar
  a implementação do pai quando ela também precisar ser executada; não o use
  para substituir uma implementação.
- Nos argumentos padrão do construtor, use os parâmetros diretamente, pois a
  instância ainda não está disponível nesse ponto.

## Organização dos pacotes

- Organize o código por feature e, dentro dela, por responsabilidade. Não
  misture telas, contratos, persistência e implementações de demonstração no
  mesmo pacote.
- Use `domain/model` para entidades e estados de domínio e
  `domain/repository` para contratos consumidos pelas telas.
- Use `data/local` para SQLite e preferências, `data/remote` para clientes HTTP,
  `data/sync` para sincronização e seus modelos de transporte, e `data/mock`
  para implementações e dados de demonstração.
- Use `ui` para telas e componentes pertencentes a uma feature. Componentes
  visuais compartilhados ficam em `ui/components`; navegação fica em
  `navigation`.
- Mantenha integrações específicas do Android, como receivers, workers e
  services, junto à camada `data` da feature responsável.

## 1. Visão geral

O Study App ajuda a organizar assuntos, executar sessões Pomodoro, registrar estudos, planejar estudos futuros, acompanhar revisões espaçadas e consultar o progresso.

- O aplicativo é Android nativo, construído com Kotlin e Jetpack Compose.
- O app segue o idioma do aparelho em português, espanhol e inglês; os demais idiomas usam inglês. Em Perfil → Configurações → Idioma é possível fixar um dos três. No Android 13 ou mais novo quem guarda a escolha é o sistema; antes disso, o app (`AppLanguageStore`). Textos lidos fora das telas, como em notificações, usam `AppLanguageStore.localizedContext`. Todo texto novo entra nos três arquivos: `values/strings.xml` (inglês, padrão), `values-pt` e `values-es`; o teste `TranslationsTest` confere. Conteúdo do usuário não é traduzido. O app não mostra texto vindo do servidor: traduz o `code` do erro, e guarda o código, não o texto. Datas usam `dateFormatter` e `appLocale` (`ui/components/DateFormats.kt`), com o formato em `strings.xml`; não fixe idioma nem texto visível no código.
- A navegação principal contém **Início**, **Calendário**, **Assuntos** e **Perfil**.
- Cores, tipografia, espaçamentos, componentes e transições seguem o [design system](DESIGN_SYSTEM.md).
- Nos formulários, ao tocar num campo, a tela rola para mantê-lo visível acima do teclado, com espaço para a mensagem de validação.
- O app pode ser usado sem conta nos primeiros 30 dias. Estudos, agendamentos e
  revisões ficam no SQLite local e não são enviados à API durante esse período.
  Criar uma conta ou entrar vincula os registros e a sessão Pomodoro local desse
  aparelho à conta; os registros de estudo iniciam a sincronização. Depois do
  prazo, é obrigatório autenticar para continuar. Dados ainda não vinculados são
  preservados e o Pomodoro é pausado sem perder o progresso, permitindo o vínculo
  posterior à conta.
- A sincronização é offline-first; conflitos de versão são apresentados para escolha explícita entre a versão do servidor e a do dispositivo. Consulte o [ADR 0001](../docs/architecture/0001-offline-first-and-user-data.md).
- A tela de onboarding aparece na primeira utilização. Sua conclusão ou opção **Pular** é salva localmente.
- Histórico, agendamentos, revisões e resumo usam apenas dados da partição local em uso. Os exemplos desses registros ficam no código de testes.

## 2. Onboarding e navegação

O onboarding apresenta cinco temas: organização dos assuntos, foco com Pomodoro, revisões, planejamento e acompanhamento de progresso. É possível avançar, voltar, deslizar entre etapas ou pular. Ao terminar, o aplicativo salva a conclusão.

Na primeira abertura após concluir o onboarding, o Android pode solicitar permissão para notificações (Android 13 ou superior). A navegação inferior permite alternar entre as quatro telas principais; o detalhe de um assunto mantém **Assuntos** selecionado. Tocar de novo na aba já selecionada, estando numa tela aberta a partir dela (por exemplo, o Pomodoro aberto pelo Início ou o detalhe de um assunto), volta à tela principal da aba. Na troca de aba, a tela nova desliza na ordem da barra inferior: uma aba à direita entra pela direita e uma à esquerda entra pela esquerda; telas empilhadas entram pela direita e, ao voltar (botão ou gesto), deslizam inteiras para a direita acompanhando o dedo, revelando a tela anterior; ao abrir um livro, a tela seguinte só aparece por esmaecimento.

Além das telas principais, os fluxos de navegação incluem iniciar estudo, registrar estudo realizado, agendar estudo e executar/retomar uma sessão Pomodoro.

## 3. Assuntos e registros de estudo

Um assunto é identificado pelo seu nome. Nas buscas do repositório, a comparação é indiferente a maiúsculas/minúsculas; o nome digitado nos formulários é salvo sem espaços nas extremidades. O histórico é formado pelos registros de estudo, não por um cadastro separado de assuntos.

### Registrar um estudo já realizado

O registro manual exige:

- assunto preenchido, com até 120 caracteres;
- resumo opcional, com até 2.000 caracteres;
- data igual ou anterior a hoje;
- número de sessões inteiro maior que zero;
- duração total de 1 a 1.440 minutos.

A data inicial é hoje, mas pode ser alterada para qualquer data passada ou hoje. Ao salvar, o registro entra no histórico e inicia uma revisão para o dia seguinte à data informada. O registro manual não é tratado como conclusão de uma revisão; se já havia calendário de revisão para aquele assunto, o próximo registro manual reinicia o ciclo no primeiro intervalo.

Durante a gravação local, o formulário indica progresso e bloqueia envios
repetidos. Se a gravação falhar, os campos continuam disponíveis para tentar
novamente. O retorno à tela anterior acontece após a confirmação do SQLite.
A interface mostra a quantidade de alterações na fila. Durante o trial, elas
ficam no dispositivo até o vínculo com uma conta. Depois do vínculo, a
interface indica o envio em andamento, as falhas com nova tentativa automática
e oferece nova tentativa manual quando o envio termina com erro recuperável
pelo usuário.

### Livro abrindo

Tocar em um livro pendente no Início, ou em **Revisar**, mostra o livro abrindo por cerca de 0,65 segundo e leva à escolha de como revisar. **Abrir**, em Minha estante, faz o mesmo e leva ao detalhe do assunto. Se o livro não estiver na tela, ela abre direto. Voltar durante a animação cancela a abertura. Com as animações do sistema desligadas, a tela abre direto.

### Minha estante e histórico por assunto

A tela **Assuntos** mostra **Minha estante**: cada assunto estudado é um livro em pé, guardado no mês ou na semana em que foi estudado. O livro aparece em todos os meses ou semanas com estudo, com o tempo daquele bloco.

- A estante tem blocos fixos, em ordem de data, com o nome do período e a quantidade de assuntos na madeira. Blocos sem estudo continuam no lugar, vazios.
  - **Tudo**: uma estante por ano, de janeiro a dezembro, com o ano mais novo em cima. O ano atual aparece sempre; os outros, só se tiverem estudos. É o estado inicial.
  - **Ano**: os últimos 12 meses, contando o atual. **6 meses** e **3 meses** seguem a mesma regra.
  - **Mês**: as últimas 4 semanas, de 7 dias cada, terminando hoje. **Semana**: os últimos 7 dias.
- O bloco mais cheio define a quantidade de fileiras e o tamanho dos livros de toda a estante. Os livros diminuem até um mínimo; depois disso, a estante cresce.
- Em **Tudo**, **Ano**, **6 meses** e **3 meses**, tocar em qualquer ponto de um mês com estudos abre aquele mês dividido em quatro semanas: 1–7, 8–14, 15–21 e 22 até o fim. **Voltar** retorna ao período anterior.
- No mês aberto, em **Mês** e em **Semana**, tocar em um livro mostra nome, tempo de estudo no bloco, próxima revisão e etapa do ciclo. **Abrir** leva ao detalhe do assunto.
- Nessas três visões, uma fita marca os assuntos com revisão para hoje ou, em outra cor, atrasada. Ela fica só no livro mais recente de cada assunto, e a legenda acima da estante diz quantos são.
- A largura do livro cresce com os minutos estudados no bloco, até um limite. A altura varia só pela aparência.
- As cores seguem a ordem dos assuntos e não têm significado.
- No topo, os ícones abrem a coleção de flashcards, a busca, que lista todos os assuntos em ordem alfabética, e o registro de estudo.

O detalhe do assunto mostra os registros do mais recente para o mais antigo, com data, descrição, sessões e duração. Um registro pode ser apagado após confirmação. A exclusão é permanente no histórico local. Se era o último registro daquele assunto, o calendário de revisão do assunto também é removido; se ainda houver outros registros, a revisão é mantida.

### Começar estudo

- Em **Começar estudo** ficam o assunto, as **Fontes do Notion** dele e a escolha entre **Pomodoro** e **Flashcards**. O Pomodoro vem escolhido, e seus campos de tempo só aparecem com ele.
- As páginas podem ser vinculadas a um assunto ainda sem estudos. O vínculo é o mesmo da tela do assunto em **Flashcards**, com o limite de cinco páginas, e vale para as próximas revisões.
- **Flashcards** é liberado quando o assunto tem pelo menos cinco cartões salvos, mesmo sem rede ou sem conta, ou quando os resumos de estudos e as páginas rendem pelo menos cinco perguntas, cerca de 1.000 caracteres. A medida é feita no servidor, sem usar o Gemini nem a cota. Sem isso, a opção fica desativada e a tela diz o que falta, com **Conferir de novo**.
- O estudo com flashcards segue as regras da revisão com flashcards, descritas na seção 5, inclusive a permissão antes de gerar perguntas.
- Os estudos agendados continuam abrindo no Pomodoro.

## 4. Pomodoro

Uma sessão Pomodoro possui um assunto, duração de estudo, duração de intervalo e quantidade de sessões. Os valores padrão são **25 minutos**, **5 minutos** e **4 sessões**.

### Validação e execução

- As durações de estudo e intervalo devem ser números inteiros de 1 a 1.440 minutos.
- A quantidade de sessões deve ser um inteiro maior que zero.
- O total de minutos de estudo da configuração precisa caber no limite de 1.440 minutos por registro.
- A configuração fica bloqueada enquanto há uma sessão ativa ou pausada. **Resetar** descarta a sessão e libera a configuração.
- Só pode haver uma sessão Pomodoro global por vez. As ações para iniciar estudo ficam indisponíveis enquanto outra sessão estiver ativa; se uma navegação tentar iniciar outra, o aplicativo abre a sessão já existente.
- A contagem usa o relógio monotônico do Android e continua sendo gerida por um serviço em primeiro plano, inclusive quando a tela do app não está aberta.
- A tela Início, o cronômetro e a janela flutuante acompanham a mesma sessão da conta ou do período sem conta. O app aguarda a leitura inicial antes de liberar a navegação e oferece **Tentar novamente** se a leitura falhar.
- Início, cronômetro e janela flutuante mostram a mesma sessão do dispositivo ou da conta em uso. Ao abrir o app, a navegação aguarda a leitura da sessão. Se essa leitura falhar, a tela oferece **Tentar novamente**.
- O usuário pode pausar, retomar, resetar ou sair da tela. Sair da tela não encerra a sessão.
- O nome do assunto ocupa até duas linhas acima do cronômetro. Os dígitos do tempo têm largura fixa, e o anel acompanha a largura da tela, até 260 dp. A partir de 100 minutos, o tempo usa um tamanho menor para caber no anel.
- Ao mudar entre estudo e intervalo, o dispositivo vibra. O temporizador também é apresentado em uma notificação contínua.

### Ciclo e conclusão

Cada sessão de estudo concluída soma sua duração e uma sessão ao total. Entre sessões há um intervalo; depois da última sessão não é iniciado um intervalo final. Ao concluir o ciclo, o aplicativo mostra os minutos estudados, permite adicionar outra sequência de sessões e oferece um resumo opcional.

**Adicionar mais sessões** inicia outra sequência quando seus minutos, somados
aos já concluídos, cabem no limite de 1.440. **Finalizar estudo** registra a
data de hoje, a duração total, a quantidade de sessões e o resumo opcional
de até 2.000 caracteres. Se uma sessão criada em versão anterior tiver assunto
ou duração fora dos limites, o usuário informa os valores a registrar na
finalização. Os valores originais da sessão são preservados até salvar.

Resetar antes de finalizar descarta o progresso ainda não registrado. Estudos parcialmente concluídos não são salvos automaticamente no histórico.

### Sessão retomada e origem

O estado do Pomodoro (inclusive fase, tempo restante, totais acumulados e origem) é salvo separadamente dos registros de estudo e restaurado ao reabrir o aplicativo. Antes da conta ele pertence à partição do aparelho; ao autenticar, é movido para a partição local da conta e permanece associado a ela ao sair. Ele não é sincronizado com outros aparelhos porque usa o relógio monotônico do dispositivo. Uma falha na finalização preserva a sessão e permite tentar novamente. Durante a gravação, a tela mostra “Salvando estudo…” e bloqueia alterações no resumo e novas finalizações. A sessão só é limpa após a confirmação no SQLite.

- Um estudo livre não é marcado como revisão.
- Uma revisão iniciada pelo plano da tela **Início** é marcada como revisão.
- Um estudo iniciado a partir de um agendamento conserva o identificador do agendamento. O registro do estudo, a atualização da revisão, a remoção do agendamento e os eventos de sincronização são confirmados na mesma transação. Resetar ou deixar de finalizar não remove o agendamento.

## 5. Revisão espaçada

Cada assunto com estudo registrado tem, no máximo, um calendário de revisão. A primeira revisão vence **1 dia após a data do registro**. Quando uma revisão é concluída em um Pomodoro iniciado pelo plano de revisões do **Início**, o próximo vencimento é calculado a partir da data do novo registro:

| Etapa | Intervalo após o estudo/revisão registrada |
|---|---:|
| Primeira revisão | 1 dia |
| Segunda revisão concluída | 7 dias |
| Terceira revisão concluída | 21 dias |
| Revisões seguintes | 60 dias |

O intervalo de 60 dias se repete indefinidamente. Ao concluir uma revisão, o aplicativo avança no intervalo da agenda existente. Para um assunto sem agenda anterior, ou para um registro não marcado como revisão, a agenda volta ao intervalo inicial de 1 dia.

Uma revisão está pendente quando sua data é hoje ou anterior. Datas anteriores a hoje são exibidas como atrasadas; revisões vencendo hoje são exibidas como revisão do dia. O plano da tela **Início** ordena as revisões pela data de vencimento.

Em **Assuntos → Flashcards**, é possível criar, consultar, editar e apagar
cartões manualmente, inclusive offline. O SQLite mantém o cartão e a alteração
pendente na mesma transação. No vínculo do trial, a conta recebe os cartões
atuais. Ao sincronizar dois dispositivos, edições concorrentes permitem escolher
uma versão. Quando o servidor já excluiu o cartão, a resolução aplica a exclusão.

Com uma conta autenticada, **Gerar flashcards** aceita um assunto de até
120 caracteres e um texto opcional de até 2.000 caracteres. O app envia
somente o assunto e o texto informado à API HTTPS. A tela informa que o
backend usa o Gemini Free e que o conteúdo pode ser usado pelo Google para
melhorar seus produtos. Falhas de conexão permitem nova tentativa. Ao
receber HTTP 429, a tela aguarda o prazo de `Retry-After` para habilitá-la.
**Gerar com estudos salvos** permite escolher um assunto e conferir os
registros que serão enviados antes de confirmar. Cada registro inclui data,
descrição, duração e quantidade de sessões; o ID local não é enviado. São
incluídos até 100 estudos recentes com descrição, limitados a 8.000 caracteres
de conteúdo. A geração usa Gemini Free e abre as sugestões no editor existente.
**Gerar cartões das anotações** continua disponível offline e pede um assunto com
estudos registrados. Os cartões são montados no aparelho, sem IA, a partir dos
estudos desse assunto: frases como "X é Y", "X: Y" ou "X significa Y" viram a
pergunta sobre X; outras frases com cinco ou mais palavras viram uma lacuna com a
palavra mais específica escondida; cada estudo com resumo gera uma pergunta sobre
o que foi estudado naquela data; e um cartão resume quantos estudos, sessões e
minutos o assunto teve e em que período. Sem resumos suficientes, completam-se
três cartões de reflexão sobre o assunto. Sem histórico, a ação fica desabilitada.

Na geração a partir de estudos, o usuário também pode usar anotações do Notion.
Ele conecta até dez contas ou workspaces pela autorização oficial, no navegador,
e escolhe uma conexão para cada geração. A lista mostra o workspace e o
proprietário informado pelo Notion. Quando há uma única conexão, ela já aparece
escolhida. A busca é pelo título e mostra só páginas liberadas na autorização.

O usuário seleciona até cinco páginas e precisa conferir o texto antes de
confirmar. Trocar de conexão limpa as páginas escolhidas; mudar a seleção exige
nova prévia. O backend relê as páginas e envia apenas títulos e textos ao Gemini.
Os tokens do Notion ficam cifrados no servidor e não chegam ao Android. O
conteúdo pode ser truncado; anexos, comentários e texto de imagens não são
importados. A tela explica que o conteúdo revisado seguirá ao Google Gemini Free.

Cancelamento, prazo expirado, falha de rede e acesso encerrado pelo Notion têm
mensagens próprias e permitem tentar ou conectar novamente. **Desconectar** pede
confirmação e remove somente a conexão indicada; estudos, flashcards e as outras
conexões permanecem.

Os cartões gerados começam selecionados no editor. É possível editar a
pergunta e a resposta, desmarcar ou remover cada cartão. **Salvar
selecionados** adiciona os cartões escolhidos e suas alterações pendentes
em uma única transação SQLite. Cancelar descarta o rascunho e preserva a
coleção.

Ao abrir uma revisão pelo **Início**, o usuário escolhe entre Pomodoro (25/5 minutos, quatro sessões) e flashcards.

A revisão com flashcards monta os cartões ao abrir, sem passar pelo editor:

1. Cartões avaliados por último como **Errei** ou **Difícil** voltam primeiro, em até metade da revisão.
2. Em seguida entram os cartões salvos do assunto que ainda não foram revisados.
3. O que faltar é gerado pelo Gemini Free com as descrições dos estudos, evitando as perguntas já salvas. Os cartões novos entram na coleção.
4. Se a geração falhar ou vier incompleta, cartões salvos avaliados como **Fácil** completam a revisão, começando pelos menos recentes. Um aviso informa a falha.

A revisão começa pelos cartões dos passos 1 e 2 enquanto as perguntas novas são geradas; elas entram depois deles. Se os cartões disponíveis acabarem antes, é possível esperar ou tocar em **Continuar sem perguntas novas**. As perguntas geradas depois disso ficam na coleção.

Uma pergunta gerada com praticamente as mesmas palavras de outra já salva é descartada. Perguntas relacionadas continuam na revisão, mas o app evita mostrá-las em sequência. A comparação é feita no aparelho, pelas palavras relevantes. Também é possível apagar o cartão atual durante a revisão.

Na primeira vez em que a conta for gerar perguntas em uma revisão neste aparelho, o app explica quais dados são enviados e pede permissão. Sem ela, a revisão usa só os cartões salvos, e o app pergunta de novo na próxima vez. A permissão é apagada com a exclusão da conta.

A primeira revisão de cada assunto tem dez perguntas. Ao terminar, a quantidade da próxima aumenta em duas quando pelo menos um terço foi **Errei** ou metade foi **Errei** ou **Difícil**. Ela diminui em duas quando pelo menos 80% foi **Fácil**. O intervalo é de 5 a 20.

O mesmo critério define o calendário: um terço de **Errei** volta ao primeiro intervalo, metade de **Errei** ou **Difícil** mantém o intervalo e os demais casos avançam. Num assunto ainda sem calendário, a primeira revisão fica para o dia seguinte, qualquer que seja o resultado. A conclusão é gravada uma única vez, com as avaliações, a quantidade, a revisão e o registro de estudo na mesma transação. Sair antes do fim pede confirmação quando há respostas, não altera o calendário, e os cartões gerados ficam para a próxima vez. A barra inferior fica oculta durante a revisão.

Em **Assuntos → Flashcards**, **Revisar este assunto** abre a mesma revisão. Antes da data prevista, ela salva as avaliações e a quantidade, mas mantém a data e o intervalo do calendário.

Toda revisão com flashcards concluída entra no histórico como uma sessão, sem resumo, e conta nos dias seguidos e nas horas do mês. O tempo soma a permanência em cada cartão, com limite de três minutos por cartão, arredondada para minutos, com mínimo de um. Por não ter resumo, o registro não é enviado como material ao gerar perguntas.

As páginas do Notion autorizadas em **Gerar com estudos salvos** são lembradas por assunto neste aparelho e relidas nas revisões seguintes. Se a conexão não existir mais, a geração usa só os estudos. **Como seus dados são usados**, na tela de escolha, informa quais dados são enviados. Avaliações, quantidade e páginas lembradas ficam no aparelho e não são sincronizadas.

Sem conta, a revisão usa os cartões salvos do assunto. Se não houver nenhum, o app abre os flashcards das anotações, montados como em **Gerar cartões das anotações** (até dez cartões), que não alteram o calendário nem o histórico.

Cada cartão mostra primeiro a pergunta; depois de revelar a resposta, o usuário avalia com **Errei**, **Difícil** ou **Fácil**.

Para criar uma revisão, o app calcula o ID pela conta e pelo assunto, ignorando espaços nas extremidades e diferenças entre maiúsculas e minúsculas. Quando já existe uma revisão para o assunto na conta, o app reaproveita o ID salvo.

No **Calendário**, uma revisão pode ser reagendada para hoje ou uma data futura. Reagendar altera a data de vencimento, sem alterar o índice do intervalo.

## 6. Agendamentos de estudo

Um agendamento contém data, assunto, quantidade de sessões, minutos de estudo por sessão e minutos de intervalo. Os padrões são 25/5 minutos e 4 sessões.

- A data deve ser hoje ou futura.
- O assunto deve ser preenchido, com até 120 caracteres. Pode ser digitado ou escolhido entre os assuntos encontrados no histórico e nos agendamentos.
- Estudo e intervalo devem ser inteiros de 1 a 1.440 minutos; a quantidade de sessões deve ser maior que zero.
- Não há limite superior definido para a quantidade de sessões.
- É possível criar mais de um agendamento para o mesmo assunto ou dia.

Os agendamentos ficam visíveis no **Calendário**. Na tela **Início**, aparecem os de hoje ou de datas futuras, ordenados por data e assunto. A notificação diária considera agendamentos com data de hoje ou anterior. Um agendamento pode ser cancelado no Calendário após confirmação.

O formulário mostra o progresso da gravação e volta à tela anterior quando o
SQLite confirma o agendamento. Se houver falha, os campos ficam preenchidos
para uma nova tentativa.

Iniciar um estudo agendado carrega sua configuração no Pomodoro e oculta esse item do plano enquanto a sessão associada está ativa. Ele só é removido definitivamente após concluir e registrar a sessão.

## 7. Calendário

O Calendário abre no mês atual e seleciona hoje. É possível navegar entre meses pelos botões ou por gesto horizontal; ao trocar de mês, o dia selecionado é mantido quando possível, limitado ao último dia do mês. Não há restrição de navegação para meses passados ou futuros.

Os dias podem conter registros de estudo, agendamentos e revisões. Selecionar um dia apresenta todos os registros, agendamentos e revisões daquela data. Registros podem ser apagados após confirmação; agendamentos podem ser cancelados após confirmação; revisões podem ser reagendadas para hoje ou depois.

Os diálogos de exclusão, cancelamento e reagendamento indicam progresso e
permitem tentar novamente após uma falha. A grade e o painel do dia refletem
a alteração após a confirmação no SQLite. A fila de sincronização é atualizada
na mesma transação.

Quando há vários itens em um dia, a grade do mês mostra marcadores resumidos; o painel do dia selecionado apresenta os itens. Um contorno destaca hoje e outro destaca a seleção.

## 8. Início e indicadores de progresso

A tela **Início** mostra as revisões pendentes como livros deitados, com a mais atrasada no topo. Aparecem quatro; **Mostrar mais** exibe as demais. Tocar em um livro, ou no botão principal para o primeiro deles, abre a revisão. Sem revisões pendentes, o botão principal começa um estudo livre.

Abaixo ficam **Estudo livre**; **Sua semana**, com os dias de segunda a domingo em que houve estudo, os dias seguidos, o tempo e as sessões da semana; os **Estudos agendados** para hoje ou depois, com **Agendar**, ou uma mensagem quando não há nenhum; e até três **Próximas revisões** depois de hoje, com a data. Com uma sessão Pomodoro aberta, ela aparece acima dos livros, e as ações para começar outro estudo ficam indisponíveis.

O resumo de progresso fica no **Perfil** e apresenta:

- **Dias seguidos**: sequência de datas com pelo menos um registro, contando a partir de hoje se houve estudo hoje ou, na ausência dele, a partir de ontem. Se nenhuma dessas datas tiver estudo, o valor é zero.
- **Este mês**: soma dos minutos registrados no mês e ano atuais, convertida para horas inteiras por divisão por 60 (a fração de hora é descartada).
- **Assuntos**: quantidade de nomes distintos, ignorando diferenças entre maiúsculas e minúsculas.

## 9. Perfil e atividade anual

O Perfil apresenta um calendário anual de atividade. Cada dia soma a quantidade de sessões informada nos registros daquele dia e ano — não o número de registros nem os minutos.

- A intensidade indica zero, 1, 2–4 ou 5 ou mais sessões.
- O ano atual é exibido inicialmente; é possível consultar anos anteriores.
- Não é possível avançar para um ano futuro.
- O total anual corresponde à soma de sessões registradas naquele ano.

## 10. Lembretes e notificações

O aplicativo agenda um lembrete diário para **07:00**, usando o alarme do Android. Ele é reagendado para o dia seguinte após ser disparado e após reinicialização do aparelho, alteração do horário ou mudança de fuso horário.

O lembrete lista revisões com vencimento hoje ou anterior e agendamentos com data hoje ou anterior. Se não houver nenhum item, a notificação existente é cancelada. No Android 13 ou superior, sem permissão de notificações, o alarme ainda é reagendado, mas a notificação não é exibida.

O cronômetro Pomodoro usa uma notificação contínua separada, que indica a fase e o estado/contagem da sessão. Os lembretes são alarmes do Android não configurados como alarmes exatos; portanto, o horário de entrega pode depender das políticas de energia do sistema.

## 11. Persistência e limites atuais

Estudos, agendamentos, revisões, versões de sincronização, conflitos e fila de
alterações são armazenados em SQLite. Na primeira inicialização após a
atualização, estudos, agendamentos e revisões do armazenamento JSON anterior
são importados. O identificador local usa o Android ID, disponível sem
permissão de telefone e limitado ao escopo do app/assinatura/usuário; se não
estiver disponível, é gerado um UUID local. Ele não é enviado ao backend. A
partição local por aparelho mantém dados isolados antes da conta.

Quando a API identifica uma alteração inválida, o app exibe o item e mantém o
lote na fila. Corrigir atualiza o envio selecionado e retoma a sincronização.
Descartar exige confirmação e remove apenas o envio selecionado. O registro
fica no dispositivo e pode receber futuras alterações do servidor.

O período começa no primeiro uso e dura 30 dias corridos. Durante o período,
alterações são apenas locais; ao criar conta ou entrar, o app move os registros
da partição deste aparelho para a conta e gera operações de sincronização a
partir do estado atual. A sessão Pomodoro em andamento também passa para a
partição local da conta. Um trabalho do Android verifica o vencimento, e o app
também verifica o prazo ao abrir e enquanto estiver em uso. Sem conta no
vencimento, estudos, agendamentos, revisões, fila, versões e conflitos permanecem
salvos. O Pomodoro é pausado com seu progresso preservado. A tela de conta informa
que os dados foram preservados e bloqueia o uso até concluir cadastro/verificação
ou entrar em uma conta. A autenticação posterior ao prazo vincula os registros e
a sessão pausada normalmente; o vencimento não apaga dados locais.

Ao abrir o app, a navegação aguarda a leitura da sessão de conta em segundo
plano. Se a leitura falhar, **Tentar novamente** consulta o estado salvo. Uma
troca de conta abre o Início do novo proprietário. Ao tocar em **Sair da
conta**, o app indica o andamento e confere se a sessão ainda é a mesma. Uma
falha permite repetir a saída. A saída confirmada volta ao trial se estiver
vigente ou à tela de autenticação se o prazo tiver vencido.

Em **Perfil → Configurações → Excluir conta**, a confirmação informa a perda
dos dados pendentes e exige a senha atual. O Android tenta renovar um token
de acesso vencido. Se a renovação for recusada, é necessário entrar novamente.
A exclusão exige conexão e só começa a limpeza local após o servidor retornar
HTTP 204. A limpeza encerra a sessão da conta, cancela sua sincronização e
remove estudos, agendamentos, revisões, fila, metadados e Pomodoro do aparelho.
Se ela falhar, pode ser retomada ao abrir o app ou pela opção **Tentar
novamente**. A confirmação de sucesso aparece quando a limpeza termina.

A sessão da conta, incluindo o refresh token, é cifrada com AES-GCM usando uma
chave do Android Keystore e excluída das regras de backup/transferência. O
access token expira em 15 minutos e o app renova a sessão em segundo plano com
rotação do refresh token, válido por 30 dias. Ao sair ou entrar com outra sessão,
o app guarda a revogação pendente cifrada. O WorkManager tenta enviá-la quando
houver rede e repete a tentativa em caso de falha de comunicação. Uma resposta
de renovação atrasada só pode atualizar a sessão que iniciou o pedido.
Se o app perder a chave da sessão ou detectar conteúdo cifrado inválido, pede
novo login. Ao entrar novamente na mesma conta, os estudos e a fila continuam
disponíveis no SQLite. A sessão Pomodoro continua
armazenada na partição local da conta, mas não é sincronizada com outros
aparelhos. A demonstração de flashcards funciona separadamente. O app não implementa compartilhamento
entre contas.
Sessões gravadas por versões anteriores, sem refresh token, exigem novo login;
contas antigas também devem concluir a verificação de e-mail.

Cadastro exige verificação do e-mail por código; a tela de conta também permite
reenviar o código e recuperar a senha com um código enviado ao endereço
cadastrado. Enquanto o usuário digita o código, o campo de e-mail não aparece;
para trocar o endereço, ele volta para **Entrar**. As confirmações de envio e de
senha alterada são mostradas no idioma do app. A senha pode ser exibida pelo
ícone do campo.

A API publicada no plano gratuito adormece após um período sem uso, e a primeira
chamada espera o servidor iniciar. Ao abrir ou voltar ao app, ele consulta
`/health` em segundo plano para acordar o servidor. Antes de qualquer chamada,
se o servidor não respondeu nos últimos 8 minutos, o app consulta `/health`
repetidamente, por até 150 segundos, e só então envia o pedido. Assim, um pedido
que altera dados não é repetido. Se o servidor não acordar nesse prazo, o pedido
não é enviado e a tela informa a falha de conexão. Na tela de conta, depois de 3
segundos de espera, o app avisa que o servidor está ligando. A consulta prévia
só vale para endereços HTTPS; servidores locais e de teste não a recebem. Códigos expiram em 15 minutos. Esquecer ou perder o refresh token
exige novo login.

Ao atingir o limite de autenticação, o app pede que o usuário aguarde antes
de tentar de novo. Se o limite atingir uma renovação em segundo plano, o
WorkManager tenta outra vez e preserva a sessão local e a fila de estudos.

O endereço da API em debug é `http://10.0.2.2:8080` (emulador Android).
O release usa a API de teste publicada em `https://study-app-api-t23.onrender.com`.
A propriedade Gradle `studyAppApiBaseUrl` permite configurar outra URL HTTPS.
O [roteiro da T24](../docs/operations/T24.md) descreve a assinatura e a
instalação da edição pessoal **Study App**. O manifesto permite HTTP
sem TLS apenas no build debug. A identidade e
o início do período ficam em preferências excluídas de backup, assim como o
banco local para evitar levar dados vinculados a outro aparelho. Limpar dados
ou reinstalar pode reiniciar o período; o prazo local não é uma prova
antifraude, pois pode ser afetado por alterações no relógio ou reinstalação.

## 12. Arquitetura de dados implementada

Antes de criar conta, o SQLite atende à interface e o backend não recebe
registros. Depois do vínculo, o backend autenticado é o registro persistente
por conta e sincroniza dispositivos da mesma pessoa. O protocolo usa fila
local, versões por registro, cursor incremental, operações idempotentes e
tombstones. Quando o servidor detecta uma divergência de versão, o app mostra
um aviso na tela aberta e pausa a fila da conta até a escolha. Manter o servidor
aplica a versão recebida, inclusive exclusões. Manter o dispositivo reenvia a
última alteração local com um novo identificador e a versão do servidor como
base. A escolha preserva os outros itens da fila e solicita a retomada. Tanto a
resolução de conflitos quanto a correção ou o descarte de itens rejeitados
mostram o progresso ao gravar no dispositivo. Em caso de falha local, o
diálogo permanece aberto para outra tentativa.
Páginas antigas do histórico conservam as versões já conhecidas.
Consulte o racional e as consequências no
[ADR 0001](../docs/architecture/0001-offline-first-and-user-data.md).

## 13. Configuração técnica do aplicativo

- O daemon Gradle usa JDK 25 Amazon Corretto definido em
  `gradle/gradle-daemon-jvm.properties`. No primeiro build, o Gradle pode baixar
  essa distribuição. Não configure o Gradle para usar um runtime/JRE sem `jlink`;
  isso causa falha ao transformar os módulos do Android SDK.
- `applicationId`: `com.example.myapplication`
- Versão declarada: `1.0.1` (`versionCode` 2)
- Android mínimo: API 26
- SDK alvo e de compilação: API 37
- Interface: Jetpack Compose com Material 3
- Permissões declaradas: vibração, notificações, recebimento de inicialização do dispositivo, serviço em primeiro plano e tipo especial de serviço em primeiro plano.
