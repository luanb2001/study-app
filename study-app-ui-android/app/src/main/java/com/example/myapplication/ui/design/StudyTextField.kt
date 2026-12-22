package com.example.myapplication.ui.design

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.myapplication.ui.theme.StudyFieldShape
import com.example.myapplication.ui.theme.StudyTextStyles

/**
 * Campo de texto preenchido, sem borda: superfície com cantos de 18 dp e rótulo de
 * 12 sp em cima. Com foco ganha um anel de 2 dp em destaque; com erro, o anel e a
 * mensagem embaixo ficam na cor de atrasada.
 *
 * O rótulo visível fica fora do leitor de tela; o campo leva o mesmo texto como
 * descrição, então é lido (e achado nos testes) pelo nome. [modifier] vai no bloco
 * todo, e [fieldModifier] só no campo, para foco e rolagem.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    isError: Boolean = false,
    supportingText: String? = null,
    placeholder: String? = null,
    singleLine: Boolean = false,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    onSurface: Boolean = LocalInsideCard.current,
    fieldModifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    // Dentro de um cartão o campo usa superfície 2, para não sumir no cartão.
    val container = if (onSurface) colors.surfaceContainerHigh else colors.surfaceContainer

    Column(modifier) {
        if (label != null) {
            Text(
                text = label,
                modifier = Modifier.padding(start = 4.dp, bottom = 6.dp).clearAndSetSemantics {},
                style = StudyTextStyles.label,
                color = if (isError) colors.error else colors.onSurfaceVariant
            )
        }

        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = fieldModifier.fillMaxWidth().semantics { if (label != null) this.contentDescription = label },
            enabled = enabled,
            readOnly = readOnly,
            textStyle = StudyTextStyles.body,
            placeholder = placeholder?.let { text -> { Text(text, style = StudyTextStyles.body) } },
            leadingIcon = leadingIcon,
            trailingIcon = trailingIcon,
            supportingText = supportingText?.let { text -> { Text(text, style = StudyTextStyles.secondary) } },
            isError = isError,
            visualTransformation = visualTransformation,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            singleLine = singleLine,
            maxLines = maxLines,
            minLines = minLines,
            shape = StudyFieldShape,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = container,
                unfocusedContainerColor = container,
                disabledContainerColor = container.copy(alpha = 0.6f),
                errorContainerColor = container,
                // Sem borda em repouso; o anel de 2 dp aparece com foco ou erro.
                focusedBorderColor = colors.primary,
                unfocusedBorderColor = Color.Transparent,
                disabledBorderColor = Color.Transparent,
                errorBorderColor = colors.error,
                errorSupportingTextColor = colors.error,
                unfocusedSupportingTextColor = colors.onSurfaceVariant,
                focusedSupportingTextColor = colors.onSurfaceVariant,
                cursorColor = colors.primary,
                errorCursorColor = colors.error
            )
        )
    }
}
