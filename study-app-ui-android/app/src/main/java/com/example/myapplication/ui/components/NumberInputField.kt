package com.example.myapplication.ui.components

import com.example.myapplication.ui.design.LocalInsideCard
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import com.example.myapplication.ui.design.StudyTextField

@Composable
fun NumberInputField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isError: Boolean = false,
    supportingText: String? = null,
    onSurface: Boolean = LocalInsideCard.current
) {
    StudyTextField(
        value = value,
        onValueChange = { input ->
            if (enabled && input.all(Char::isDigit)) onValueChange(input)
        },
        label = label,
        modifier = modifier,
        fieldModifier = Modifier.keepVisibleWhileTyping(),
        enabled = enabled,
        isError = isError,
        supportingText = supportingText,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        onSurface = onSurface
    )
}
