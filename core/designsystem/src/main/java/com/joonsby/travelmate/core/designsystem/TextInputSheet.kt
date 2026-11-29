package com.joonsby.travelmate.core.designsystem

import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp

/** 글자 하나를 입력받는 작은 바텀시트 (이름 바꾸기 등). 열리면 바로 입력할 수 있다. (iOS TMTextInputSheet) */
@Composable
fun TMTextInputSheet(
    title: String,
    initial: String,
    onDismiss: () -> Unit,
    placeholder: String = "",
    confirmText: String = "저장",
    maxLength: Int = 40,
    onConfirm: (String) -> Unit,
) {
    var value by remember { mutableStateOf(TextFieldValue(initial, TextRange(initial.length))) }
    var focused by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val trimmed = value.text.trim()
    fun confirm() {
        if (trimmed.isEmpty()) return
        onConfirm(trimmed)
        onDismiss()
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
    TMSheet(onDismiss = onDismiss, height = TMSheetHeight.Wrap) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(start = TMSpacing.screen, end = TMSpacing.screen, top = TMSpacing.md, bottom = TMSpacing.md),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(TMSpacing.lg),
        ) {
            Text(title, style = TMTheme.type.title, color = TMTheme.colors.textPrimary)
            Row(
                Modifier.fillMaxWidth().heightIn(min = 54.dp).background(TMTheme.colors.surfaceMuted, RoundedCornerShape(TMRadius.md))
                    .border(1.5.dp, if (focused) TMTheme.colors.brand else Color.Transparent, RoundedCornerShape(TMRadius.md))
                    .padding(horizontal = TMSpacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicTextField(
                    value, { value = if (it.text.length > maxLength) it.copy(text = it.text.take(maxLength)) else it },
                    Modifier.weight(1f).focusRequester(focus).onFocusChanged { focused = it.isFocused },
                    textStyle = TMTheme.type.body.copy(color = TMTheme.colors.textPrimary),
                    singleLine = true,
                    cursorBrush = SolidColor(TMTheme.colors.brand),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { confirm() }),
                    decorationBox = { inner ->
                        if (value.text.isEmpty()) Text(placeholder, style = TMTheme.type.body, color = TMTheme.colors.textTertiary)
                        inner()
                    },
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
                TMButton("취소", onDismiss, Modifier.weight(1f), kind = TMButtonKind.Secondary)
                TMButton(confirmText, ::confirm, Modifier.weight(1f), enabled = trimmed.isNotEmpty())
            }
        }
    }
}
