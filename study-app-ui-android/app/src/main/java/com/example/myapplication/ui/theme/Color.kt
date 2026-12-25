package com.example.myapplication.ui.theme

import androidx.compose.ui.graphics.Color

/*
 * Paleta Seixo em oliva. São os 13 papéis do design system, cada um com um valor
 * para o tema claro e outro para o escuro. Use os papéis do MaterialTheme.colorScheme
 * (ou MaterialTheme.studyColors), nunca estas constantes direto numa tela.
 *
 * O tema claro não tem branco puro: o branco só aparece como texto sobre o destaque.
 */

// Tema claro
internal val SeixoLightBackground = Color(0xFFECECE5)          // fundo
internal val SeixoLightSurface = Color(0xFFF8F8F3)             // superfície
internal val SeixoLightSurface2 = Color(0xFFEFEFE8)            // superfície 2
internal val SeixoLightText = Color(0xFF22241A)                // texto
internal val SeixoLightText2 = Color(0xFF5B5E4D)               // texto 2
internal val SeixoLightLine = Color(0xFFDCDCD2)                // linha
internal val SeixoLightAccent = Color(0xFF5E6A2E)              // destaque
internal val SeixoLightOnAccent = Color(0xFFFFFFFF)            // sobre destaque
internal val SeixoLightSoft = Color(0xFFE4E7D2)                // tom suave
internal val SeixoLightOnSoft = Color(0xFF2A300F)              // sobre tom suave
internal val SeixoLightOverdue = Color(0xFFB23A2E)             // atrasada
internal val SeixoLightOverdueContainer = Color(0xFFF8E1DD)    // fundo de atrasada
internal val SeixoLightAttention = Color(0xFF8A5A00)            // pede atenção, sem ser erro
internal val SeixoLightAttentionContainer = Color(0xFFFBEBC8)   // fundo de atenção

// Tema escuro
internal val SeixoDarkBackground = Color(0xFF121310)
internal val SeixoDarkSurface = Color(0xFF1C1D18)
internal val SeixoDarkSurface2 = Color(0xFF262721)
internal val SeixoDarkText = Color(0xFFE9EAE2)
internal val SeixoDarkText2 = Color(0xFFA3A597)
internal val SeixoDarkLine = Color(0xFF30312A)
internal val SeixoDarkAccent = Color(0xFFCBD58F)
internal val SeixoDarkOnAccent = Color(0xFF2A300F)
internal val SeixoDarkSoft = Color(0xFF2C301C)
internal val SeixoDarkOnSoft = Color(0xFFE8EDC9)
internal val SeixoDarkOverdue = Color(0xFFF2A497)
internal val SeixoDarkOverdueContainer = Color(0xFF4A2420)
internal val SeixoDarkAttention = Color(0xFFF3C97A)
internal val SeixoDarkAttentionContainer = Color(0xFF3D2E10)

// Atividade do Perfil, do nível 0 ao 4. Cada nível se distingue do anterior: um dia com uma só sessão
// não pode parecer um dia vazio.
internal val SeixoLightActivity = listOf(
    Color(0xFFE2E2DA),
    Color(0xFFC5CF94),
    Color(0xFFA3AF6A),
    Color(0xFF7E8A4A),
    Color(0xFF5E6A2E)
)
internal val SeixoDarkActivity = listOf(
    Color(0xFF22231E),
    Color(0xFF3A4221),
    Color(0xFF5B6531),
    Color(0xFF8C9750),
    Color(0xFFCBD58F)
)

// Sombra dos elementos que flutuam (barra de navegação, detalhe da estante, Agendar)
internal val SeixoLightShadow = Color(0xFF14281C).copy(alpha = 0.10f)
internal val SeixoDarkShadow = Color.Black.copy(alpha = 0.50f)

/*
 * Cores do visual anterior, ainda usadas por telas que só serão redesenhadas nas
 * próximas etapas (Pomodoro e Calendário). Saem quando essas telas forem refeitas.
 */
@Deprecated("Visual anterior. Use MaterialTheme.colorScheme.primary ao refazer a tela.")
val SuccessGreen = Color(0xFF22C55E)

@Deprecated("Visual anterior. Use os papéis do design system ao refazer a tela.")
val AttentionAmber = Color(0xFFF59E0B)
