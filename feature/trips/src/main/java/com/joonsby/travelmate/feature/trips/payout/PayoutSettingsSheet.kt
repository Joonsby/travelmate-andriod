package com.joonsby.travelmate.feature.trips.payout

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.joonsby.travelmate.core.designsystem.TMBanner
import com.joonsby.travelmate.core.designsystem.TMBannerStyle
import com.joonsby.travelmate.core.designsystem.TMButton
import com.joonsby.travelmate.core.designsystem.TMClearTextButton
import com.joonsby.travelmate.core.designsystem.TMLoading
import com.joonsby.travelmate.core.designsystem.TMRadius
import com.joonsby.travelmate.core.designsystem.TMSheet
import com.joonsby.travelmate.core.designsystem.TMSheetHeader
import com.joonsby.travelmate.core.designsystem.TMSheetHeight
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTextField
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.model.BankDirectory
import kotlinx.coroutines.delay
import java.util.UUID

/**
 * 계좌 등록 시트: 정산 받을 은행·계좌번호·예금주. 같은 여행 멤버에게만 보인다. (iOS PayoutSettingsView)
 * reason 이 있으면 맨 위에 보여 주고, 저장에 성공하면 onSaved 를 부른 뒤 닫는다.
 */
@Composable
fun PayoutSettingsSheet(reason: String?, onDismiss: () -> Unit, onSaved: () -> Unit) {
    // 시트를 열 때마다 새 상태로 시작한다.
    val instance = rememberSaveable { UUID.randomUUID().toString() }
    val viewModel: PayoutViewModel = hiltViewModel(key = "payout-$instance")
    val colors = TMTheme.colors
    val type = TMTheme.type
    val draft = viewModel.draft
    val accountFocus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    var choosesBank by remember { mutableStateOf(false) }
    var focusAfterPick by remember { mutableStateOf(0) }

    // 처음 등록할 때는 계좌번호 칸부터 입력한다. (번호 → 은행 순서)
    LaunchedEffect(viewModel.hasLoaded) {
        if (viewModel.hasLoaded && viewModel.draft.accountNumber.isEmpty()) {
            delay(400)
            runCatching { accountFocus.requestFocus() }
        }
    }
    // 은행을 고르면 바로 계좌번호를 입력한다.
    LaunchedEffect(focusAfterPick) {
        if (focusAfterPick > 0 && viewModel.draft.accountNumber.isEmpty()) {
            delay(450)
            runCatching { accountFocus.requestFocus() }
        }
    }

    TMSheet(onDismiss = onDismiss, height = TMSheetHeight.Full, dismissible = !viewModel.isSaving) {
        TMSheetHeader(title = "계좌 등록", leading = "취소" to onDismiss)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).wrapContentWidth().widthIn(max = 640.dp).fillMaxWidth()
                    .padding(horizontal = TMSpacing.screen, vertical = TMSpacing.lg),
                verticalArrangement = Arrangement.spacedBy(TMSpacing.xl),
            ) {
                if (reason != null) {
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(TMRadius.md)).background(colors.highlight.copy(alpha = 0.12f))
                            .padding(TMSpacing.md),
                        horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs),
                    ) {
                        Icon(Icons.Rounded.Error, null, tint = colors.highlight, modifier = Modifier.size(20.dp))
                        Text(reason, style = type.subheadline.copy(fontWeight = FontWeight.SemiBold), color = colors.textPrimary)
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
                    Text("정산 받을 계좌를\n알려 주세요", style = type.title, color = colors.textPrimary)
                    Text("같은 여행 멤버에게만 보여요", style = type.subheadline, color = colors.textSecondary)
                }

                // 계좌번호부터 입력하고, 번호를 보고 추천한 은행을 바로 아래에서 고른다.
                Column(verticalArrangement = Arrangement.spacedBy(TMSpacing.lg)) {
                    Column(verticalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
                        AccountField(viewModel, accountFocus)
                        BankSuggestions(viewModel.suggestedBanks) { viewModel.selectBank(it) }
                    }
                    BankField(draft.bankName) {
                        focusManager.clearFocus()
                        choosesBank = true
                    }
                    // 예금주는 꼭 받는다. 송금할 때 받는 사람 이름과 맞춰 볼 수 있게.
                    TMTextField(
                        "예금주", draft.accountHolder, viewModel::onHolderChange,
                        placeholder = "예: 김민지", helper = "통장에 적힌 이름 그대로 적어 주세요",
                    )
                }

                viewModel.errorMessage?.let { TMBanner(TMBannerStyle.Error, it) }
            }
            if (!viewModel.hasLoaded) TMLoading(modifier = Modifier.align(Alignment.Center))
        }
        // 저장 버튼은 시트 아래에 붙어 있고, 키보드가 올라오면 키보드 바로 위로 올라간다.
        Box(
            Modifier.fillMaxWidth().background(colors.background).navigationBarsPadding()
                .padding(horizontal = TMSpacing.screen, vertical = TMSpacing.sm),
            contentAlignment = Alignment.Center,
        ) {
            TMButton(
                "저장",
                onClick = { viewModel.save { onSaved(); onDismiss() } },
                modifier = Modifier.widthIn(max = 640.dp),
                loading = viewModel.isSaving,
                enabled = viewModel.canSave,
            )
        }
    }

    if (choosesBank) {
        BankPickerSheet(
            selection = draft.bankName,
            onDismiss = { choosesBank = false },
            onPick = {
                viewModel.selectBank(it)
                focusAfterPick++
            },
        )
    }
}

/** 계좌번호 칸: 숫자만 저장하고 화면에는 은행별로 하이픈을 넣어 보여 준다. */
@Composable
private fun AccountField(viewModel: PayoutViewModel, focus: FocusRequester) {
    val colors = TMTheme.colors
    val type = TMTheme.type
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val number = viewModel.draft.accountNumber
    val shape = RoundedCornerShape(TMRadius.md)
    Column(verticalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
        FieldLabel("계좌번호")
        Row(
            Modifier.fillMaxWidth().heightIn(min = 54.dp).clip(shape).background(colors.surfaceMuted)
                .border(1.5.dp, if (focused) colors.brand else Color.Transparent, shape)
                .padding(horizontal = TMSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
        ) {
            val textStyle = if (number.isEmpty()) type.body else type.body.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold)
            BasicTextField(
                value = viewModel.accountInput,
                onValueChange = viewModel::onAccountInput,
                modifier = Modifier.weight(1f).focusRequester(focus),
                textStyle = textStyle.copy(color = colors.textPrimary),
                singleLine = true,
                cursorBrush = SolidColor(colors.brand),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, autoCorrectEnabled = false),
                interactionSource = interaction,
                decorationBox = { inner ->
                    if (viewModel.accountInput.text.isEmpty()) Text("숫자만 입력하거나 붙여 넣어 주세요", style = type.body, color = colors.textTertiary)
                    inner()
                },
            )
            if (focused && number.isNotEmpty()) {
                TMClearTextButton(onClick = {
                    viewModel.clearAccount()
                    runCatching { focus.requestFocus() }
                })
            }
        }
        val notice = viewModel.pasteNotice
        if (notice != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.xxs)) {
                Icon(Icons.Rounded.CheckCircle, null, tint = colors.success, modifier = Modifier.size(14.dp))
                Text(notice, style = type.caption, color = colors.success)
            }
        } else if (number.isNotEmpty() && !viewModel.accountIsValid && !focused) {
            val range = BankDirectory.accountDigits
            Text("계좌번호는 숫자 ${range.first}~${range.last}자리로 입력해 주세요.", style = type.caption, color = colors.danger)
        }
    }
}

/** 계좌번호로 추천한 은행 버튼. 누르면 그 은행으로 정한다. (자동으로 고르지 않는다) */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BankSuggestions(banks: List<String>, onPick: (String) -> Unit) {
    val colors = TMTheme.colors
    val type = TMTheme.type
    AnimatedVisibility(banks.isNotEmpty(), enter = fadeIn(), exit = fadeOut()) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs),
            verticalArrangement = Arrangement.spacedBy(TMSpacing.xs),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text("이 은행인가요?", style = type.footnote, color = colors.textSecondary)
            banks.forEach { bank ->
                Row(
                    Modifier.heightIn(min = 36.dp).clip(RoundedCornerShape(TMRadius.sm)).background(colors.surfaceMuted)
                        .clickable(role = Role.Button) { onPick(bank) }
                        .semantics(mergeDescendants = true) { contentDescription = "${bank}로 정하기" }
                        .padding(start = 6.dp, end = TMSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    BankBadge(bank, size = 20.dp)
                    Text(
                        BankDirectory.shortName(bank), style = type.subheadline.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary, maxLines = 1,
                    )
                }
            }
        }
    }
}

/** 은행 칸: 누르면 은행 선택 시트가 올라온다. */
@Composable
private fun BankField(bankName: String, onClick: () -> Unit) {
    val colors = TMTheme.colors
    val type = TMTheme.type
    Column(verticalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
        FieldLabel("은행")
        Row(
            Modifier.fillMaxWidth().heightIn(min = 54.dp).clip(RoundedCornerShape(TMRadius.md)).background(colors.surfaceMuted)
                .clickable(role = Role.Button, onClick = onClick)
                .semantics(mergeDescendants = true) { contentDescription = if (bankName.isEmpty()) "은행 고르기" else "은행 $bankName, 바꾸기" }
                .padding(horizontal = TMSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
        ) {
            if (bankName.isEmpty()) {
                Text("은행 선택", style = type.body, color = colors.textTertiary)
            } else {
                BankBadge(bankName, size = 28.dp)
                Text(bankName, style = type.body, color = colors.textPrimary)
            }
            Spacer(Modifier.weight(1f))
            Icon(Icons.Rounded.KeyboardArrowDown, null, tint = colors.textTertiary)
        }
    }
}

@Composable
private fun FieldLabel(title: String) {
    Text(title, style = TMTheme.type.footnote.copy(fontWeight = FontWeight.SemiBold), color = TMTheme.colors.textSecondary)
}
