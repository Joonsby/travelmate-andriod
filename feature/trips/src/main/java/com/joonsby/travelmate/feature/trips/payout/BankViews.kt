package com.joonsby.travelmate.feature.trips.payout

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.joonsby.travelmate.core.designsystem.TMClearTextButton
import com.joonsby.travelmate.core.designsystem.TMRadius
import com.joonsby.travelmate.core.designsystem.TMSegment
import com.joonsby.travelmate.core.designsystem.TMSegmentedControl
import com.joonsby.travelmate.core.designsystem.TMSheet
import com.joonsby.travelmate.core.designsystem.TMSheetHeader
import com.joonsby.travelmate.core.designsystem.TMSheetHeight
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.designsystem.tmColor
import com.joonsby.travelmate.core.model.BankDirectory

/** 은행 배지: 로고가 있으면 로고, 없으면 기관명 앞 두 글자. plain 이면 흰 동그라미·테두리 없이 로고만 (은행 고르기 격자) */
@Composable
fun BankBadge(name: String, modifier: Modifier = Modifier, size: Dp = 36.dp, plain: Boolean = false) {
    val logo = BankDirectory.logo(name)
    var failed by remember(logo) { mutableStateOf(false) }
    if (logo != null && !failed) {
        val model = "file:///android_asset/${logo.asset}"
        val base = modifier.size(size).clearAndSetSemantics {}
        val shaped = when {
            plain -> if (logo.fills) base.clip(CircleShape) else base
            else -> base.clip(CircleShape).background(Color.White).border(0.5.dp, TMTheme.colors.border, CircleShape)
        }
        AsyncImage(
            model = model,
            contentDescription = null,
            contentScale = if (logo.fills && !plain) ContentScale.Crop else ContentScale.Fit,
            onError = { failed = true },
            modifier = shaped.then(if (logo.fills) Modifier else Modifier.padding(size * 0.14f)),
        )
    } else {
        val dark = TMTheme.colors.isDark
        Box(
            modifier
                .size(size)
                .clip(CircleShape)
                .background(tmColor(if (dark) 0x333D4B else 0xF2F4F6))
                .border(0.5.dp, TMTheme.colors.border, CircleShape)
                .clearAndSetSemantics {},
            contentAlignment = Alignment.Center,
        ) {
            Text(
                BankDirectory.fallbackText(name),
                style = TMTheme.type.caption.copy(fontSize = (size.value * 0.32f).sp, fontWeight = FontWeight.Bold, lineHeight = (size.value * 0.36f).sp),
                color = tmColor(if (dark) 0xE5E8EB else 0x333D4B),
                maxLines = 1,
                overflow = TextOverflow.Clip,
                modifier = Modifier.padding(horizontal = size * 0.08f),
            )
        }
    }
}

/** 은행 고르기 시트: 이름 검색, 은행·증권사 탭, 은행 배지 격자. 고르면 onPick 을 부르고 닫힌다. */
@Composable
fun BankPickerSheet(selection: String, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    val colors = TMTheme.colors
    val type = TMTheme.type
    var query by remember { mutableStateOf("") }
    var tab by remember { mutableIntStateOf(if (selection in BankDirectory.securities) 1 else 0) }
    val focus = remember { FocusRequester() }
    val trimmed = query.trim()
    val names = when {
        trimmed.isNotEmpty() -> BankDirectory.search(trimmed)
        tab == 0 -> BankDirectory.banks
        else -> BankDirectory.securities
    }

    TMSheet(onDismiss = onDismiss, height = TMSheetHeight.Full) {
        TMSheetHeader(title = "은행 선택", leading = "닫기" to onDismiss)
        Column(
            Modifier.fillMaxWidth().padding(start = TMSpacing.screen, end = TMSpacing.screen, top = TMSpacing.xs, bottom = TMSpacing.md),
            verticalArrangement = Arrangement.spacedBy(TMSpacing.md),
        ) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 44.dp).clip(RoundedCornerShape(TMRadius.md)).background(colors.surfaceMuted)
                    .padding(horizontal = TMSpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs),
            ) {
                Icon(Icons.Rounded.Search, null, tint = colors.textTertiary)
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.weight(1f).focusRequester(focus),
                    textStyle = type.body.copy(color = colors.textPrimary),
                    singleLine = true,
                    cursorBrush = SolidColor(colors.brand),
                    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
                    decorationBox = { inner ->
                        if (query.isEmpty()) Text("은행 이름 검색", style = type.body, color = colors.textTertiary)
                        inner()
                    },
                )
                if (query.isNotEmpty()) {
                    TMClearTextButton(onClick = { query = ""; focus.requestFocus() }, height = 36.dp)
                }
            }
            if (trimmed.isEmpty()) {
                TMSegmentedControl(listOf(TMSegment("은행"), TMSegment("증권사")), tab, { tab = it })
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier.weight(1f).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs),
            verticalArrangement = Arrangement.spacedBy(TMSpacing.xs),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = TMSpacing.screen, vertical = TMSpacing.xs),
        ) {
            if (names.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        "찾는 은행이 없어요", style = type.subheadline, color = colors.textSecondary, textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = TMSpacing.xl),
                    )
                }
            }
            items(names, key = { it }) { name ->
                val isSelected = name == selection
                val shape = RoundedCornerShape(TMRadius.md)
                Column(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 82.dp)
                        .clip(shape)
                        .background(colors.surfaceMuted)
                        .border(2.dp, if (isSelected) colors.brand else Color.Transparent, shape)
                        .clickable(role = Role.Button) { onPick(name); onDismiss() }
                        .semantics(mergeDescendants = true) { contentDescription = name; selected = isSelected }
                        .padding(horizontal = TMSpacing.xxs, vertical = TMSpacing.sm),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(TMSpacing.xs, Alignment.CenterVertically),
                ) {
                    BankBadge(name, size = 30.dp, plain = true)
                    Text(
                        BankDirectory.gridLabel(name),
                        style = type.footnote.copy(fontWeight = FontWeight.Medium),
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                // 상표권·비제휴 안내
                Text(
                    "각 로고의 상표권은 해당 금융기관에 있어요. 여행짜자는 금융기관과 제휴하지 않았고, 계좌 연결이나 송금은 하지 않아요.",
                    style = type.caption, color = colors.textTertiary, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = TMSpacing.md),
                )
            }
        }
    }
}
