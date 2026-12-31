# Design system do Study App

Referência visual do app Android. Ela descreve o que já está no código, em
`ui/theme` (tokens) e `ui/components` (componentes). Antes de criar um estilo
numa tela, procure aqui o token ou o componente correspondente.

## Princípios

1. **Calmo e legível.** Fundo neutro, poucas cores e texto com bom contraste nos
   dois temas. A cor de destaque fica para a estante de livros e para o estado
   (atraso, sucesso).
2. **Uma ação principal por tela.** Ela usa `Button` com largura total; as demais
   usam `TextButton`, `TextLink` ou `OutlinedButton`.
3. **Sem espaço morto.** Uma lista vazia mostra `EmptyState` com o próximo passo,
   e a tela usa o espaço para informação útil, como o resumo da semana no Início.
4. **Funciona com fonte ampliada e com teclado aberto.** Textos quebram linha em vez
   de cortar, números de cronômetro têm largura fixa e campos ficam visíveis ao
   digitar.

## Tokens

### Cores (`ui/theme/Color.kt`, `Theme.kt`)

Use sempre o papel do `MaterialTheme.colorScheme`, nunca a constante direta.

| Papel | Uso | Claro | Escuro |
|---|---|---|---|
| `background` / `onBackground` | Fundo das páginas e texto sobre ele | `#F4F5F6` / `#17191C` | `#0E0F11` / `#F2F2F0` |
| `surface` / `onSurface` | Cartões elevados e campos | `#FFFFFF` / `#17191C` | `#17181B` / `#F2F2F0` |
| `surfaceVariant` / `onSurfaceVariant` | Cartões tonais, avisos, texto secundário | `#E4E7E9` / `#5A6067` | `#222428` / `#A5A8AD` |
| `primary` / `onPrimary` | Ação principal, seleção, dias estudados | `#24282D` / `#FFFFFF` | `#F3ECD9` / `#17181A` |
| `tertiary` e `tertiaryContainer` | Revisão atrasada | `#9A3412` | `#FFAB8A` |
| `outline` / `outlineVariant` | Bordas de campos e divisórias | `#7D838A` / `#D9DCDF` | `#7B7F86` / `#292B2F` |
| `error` | Validação e falhas | padrão Material 3 | padrão Material 3 |

`SuccessGreen` marca só o anel do Pomodoro em estudo. A estante tem paleta
própria em `ui/theme/Bookshelf.kt` (`MaterialTheme.bookshelf` e `BookCloths`);
as cores dos livros só distinguem assuntos e não têm significado.

O tema define `LocalContentColor = onBackground`. Assim, um `Text` sem cor fora
de um `Surface`, como na tela de conta, continua legível no tema escuro. Mesmo
assim, informe a cor quando o texto estiver sobre `surface` ou `surfaceVariant`.

### Tipografia (`ui/theme/Type.kt`)

Fonte Inter variável, em todos os estilos.

| Estilo | Tamanho | Uso |
|---|---|---|
| `displayLarge` / `displayMedium` | 32 / 28 sp | Cronômetro (o médio a partir de 100 min) |
| `displaySmall` | 24 sp | Tempo na sessão ativa do Início |
| `headlineMedium` | 24 sp | Título da página |
| `titleMedium` | 18 sp | Título de cartão, valor de estatística |
| `titleSmall` | 16 sp | Título de seção (`SectionHeader`), botão principal |
| `bodyLarge` / `bodyMedium` | 16 / 14 sp | Texto corrido e itens de lista |
| `bodySmall` | 12 sp | Datas e metadados |
| `labelLarge` / `labelMedium` | 14 / 12 sp | Links de texto, rótulos de estatística |

Números que mudam a cada segundo usam `style.tabularNumbers` (dígitos com a mesma
largura). Sem isso, o texto ao lado do cronômetro muda de quebra a cada segundo.

### Espaçamento (`ui/theme/Spacing.kt`)

Acesse por `MaterialTheme.spacing`. Escala de 4 dp:

| Token | Valor | Uso |
|---|---|---|
| `extraSmall` | 4 dp | Entre ícone e texto curto |
| `small` | 8 dp | Dentro de componentes pequenos, entre cartões vizinhos |
| `medium` | 12 dp | Entre campos, itens de lista |
| `large` | 16 dp | Margem lateral das páginas, padding dos cartões |
| `extraLarge` | 24 dp | Entre seções |
| `huge` | 32 dp | Respiro em telas centradas, como a de conta |

### Formas (`Theme.kt`)

`extraSmall` 4, `small` 8, `medium` 12, `large` 16 e `extraLarge` 24 dp. Cartões
usam `large`; avisos e chips, `medium`; botões seguem o padrão Material (pílula).

### Movimento (`navigation/NavigationTransitions.kt`)

| Situação | Transição |
|---|---|
| Troca de aba | Desliza na ordem da barra inferior: aba à direita entra pela direita, aba à esquerda entra pela esquerda (250 ms, com esmaecimento de 180 ms). O detalhe de um assunto conta como aba Assuntos |
| Tela empilhada (formulários, Pomodoro, flashcards) | Entra pela direita (1/5 da largura) em 260 ms. Ao voltar, a tela inteira desliza para a direita e revela a anterior, que vem de 1/10 à esquerda e clareia de 60% a 100% |
| Gesto de voltar do Android | O mesmo deslize, acompanhando o dedo; substitui o padrão da biblioteca, que encolhia a tela para 70% |
| Livro abrindo (Início → revisão, Estante → assunto) | Só *fade* de 180 ms, porque a página do livro já cobre a tela |

Tocar de novo na aba aberta volta à raiz dela (por exemplo, do Pomodoro ao Início).
Com as animações do sistema desligadas, o Compose pula as transições.

## Componentes (`ui/components`)

| Componente | Quando usar |
|---|---|
| `SurfaceCard(tone = RAISED \| TONAL, onClick?)` | Todo cartão. `RAISED` (branco) para conteúdo e formulários; `TONAL` (cinza) para resumos e avisos. Já aplica forma, cor e padding de 16 dp. |
| `SectionHeader(title, actionLabel?, onAction?)` | Título de seção com ação de texto opcional, com 48 dp de altura mínima. |
| `StatTile(value, label, icon?)` | Número com rótulo em resumos (Início e Perfil). |
| `EmptyState(message, icon?, actionLabel?, onAction?)` | Lista vazia. Diga o que falta e, se houver, ofereça a ação. |
| `TextLink` | Ação secundária só em texto, alinhada à margem. |
| `NumberInputField` | Campo numérico. Já mantém o campo visível com o teclado aberto. |
| `Modifier.keepVisibleWhileTyping()` | Em outros `OutlinedTextField` de formulários com rolagem. |
| `LocalSaveAction` / `LocalSaveFeedback` | Botão de salvar com progresso, falha e nova tentativa. |
| `ConfirmActionDialog` | Confirmação de ações destrutivas. |
| `Bookcase`, `ClothBook`, `BookOpening` | Estante, livros e a animação de abrir um livro. |

## Regras de layout

- **Página:** `Column` com `verticalScroll`, margem horizontal `large` e título
  `headlineMedium`. Telas com campos aplicam `imePadding()` **antes** de
  `verticalScroll`. O `Scaffold` principal consome a área da barra inferior
  (`consumeWindowInsets`), para que o espaço do teclado não seja contado duas vezes.
- **Formulários:** campos com `fillMaxWidth()` e `keepVisibleWhileTyping()`;
  botão principal no fim, com altura mínima de 52 dp.
- **Toque:** alvos de pelo menos 48 dp (`TextLink`, `SectionHeader` e ícones já
  garantem isso).
- **Textos longos:** nomes de assunto usam até duas linhas com reticências, nunca
  uma linha que empurre outro elemento.
- **Acessibilidade:** títulos de seção usam `semantics { heading() }`; mensagens que
  aparecem depois de uma ação usam `liveRegion`; elementos gráficos (semana,
  anéis) ganham uma descrição em texto.
- **Textos da interface** ficam em `res/values/strings.xml`, em português,
  sem mensagens técnicas ou em inglês vindas do servidor.

## Checklist para uma tela nova

1. Cores só por `MaterialTheme.colorScheme` ou `MaterialTheme.bookshelf`.
2. Espaços por `MaterialTheme.spacing`; nenhum `dp` solto para espaçamento.
3. Cartões com `SurfaceCard`, seções com `SectionHeader`, vazio com `EmptyState`.
4. Conferir nos temas claro e escuro, com fonte a 200% e com o teclado aberto.
