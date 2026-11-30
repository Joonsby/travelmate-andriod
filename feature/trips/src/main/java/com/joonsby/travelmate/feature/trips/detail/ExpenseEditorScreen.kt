package com.joonsby.travelmate.feature.trips.detail

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.joonsby.travelmate.core.designsystem.TMAlert
import com.joonsby.travelmate.core.designsystem.TMAvatar
import com.joonsby.travelmate.core.designsystem.TMBanner
import com.joonsby.travelmate.core.designsystem.TMBannerStyle
import com.joonsby.travelmate.core.designsystem.TMButton
import com.joonsby.travelmate.core.designsystem.TMDropdownMenu
import com.joonsby.travelmate.core.designsystem.TMMenuItem
import com.joonsby.travelmate.core.designsystem.TMRadius
import com.joonsby.travelmate.core.designsystem.TMSegment
import com.joonsby.travelmate.core.designsystem.TMSegmentedControl
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTextField
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.designsystem.TMTopBar
import com.joonsby.travelmate.core.designsystem.tmScreenBackground
import com.joonsby.travelmate.core.model.AmountInput
import com.joonsby.travelmate.core.model.Expense
import com.joonsby.travelmate.core.model.ExpenseCategory
import com.joonsby.travelmate.core.model.guess
import com.joonsby.travelmate.core.model.ExpenseDraft
import com.joonsby.travelmate.core.model.ExpenseSplit
import com.joonsby.travelmate.core.model.TMCurrency
import com.joonsby.travelmate.core.model.TripDates
import com.joonsby.travelmate.core.model.wonText
import com.joonsby.travelmate.feature.trips.LocalTripsEnvironment
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 경비 추가·수정 (iOS ExpenseEditorView). 두 단계:
 * 1단계 금액(숫자 자판)·분류·내용 → 2단계 나눌 사람·각자 금액·결제한 사람·날짜.
 * editing 이 있으면 고칠 때라 2단계부터 보여 준다.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ExpenseEditorScreen(viewModel: TripDetailViewModel, editing: Expense?, onDone: () -> Unit) {
    val repository = LocalTripsEnvironment.current.repository
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    val haptics = LocalHapticFeedback.current
    val members = viewModel.members
    val me = viewModel.currentUserId
    val today = TripDates.format(LocalDate.now())
    val defaultDay = if (today in viewModel.days) today else viewModel.days.firstOrNull() ?: today

    var title by remember { mutableStateOf(editing?.title.orEmpty()) }
    var amountText by remember { mutableStateOf(editing?.let { AmountInput.grouped(it.amount.toString()) }.orEmpty()) }
    var category by remember { mutableStateOf(editing?.expenseCategory ?: ExpenseCategory.Food) }
    var paidBy by remember { mutableStateOf(editing?.paidBy ?: me) }
    var hasDate by remember { mutableStateOf(editing?.let { it.spentOn != null } ?: true) }
    var spentOn by remember { mutableStateOf(editing?.spentOn ?: defaultDay) }
    // 해외 여행이면 그 나라 통화로 시작한다. 저장한 외화 경비는 그때의 환율을 그대로 둔다.
    var currency by remember {
        mutableStateOf(if (editing != null) (if (editing.isForeign) TMCurrency.find(editing.currency) else TMCurrency.won) else TMCurrency.suggested(viewModel.trip.destination))
    }
    var foreignText by remember { mutableStateOf(editing?.originalAmount?.let { AmountInput.grouped(AmountInput.plain(it), allowsDecimal = true, maxIntegerDigits = 12) }.orEmpty()) }
    var fetchedRate by remember { mutableStateOf<Double?>(null) }
    var rateError by remember { mutableStateOf<String?>(null) }
    var manualRateText by remember { mutableStateOf(editing?.exchangeRate?.let { AmountInput.plain(it) }.orEmpty()) }
    var editsRate by remember { mutableStateOf(editing?.isForeign == true) }
    var split by remember { mutableStateOf(restoredSplit(editing, members.map { it.id })) }
    var isCustom by remember { mutableStateOf(split.hasFixed) }
    var step by remember { mutableStateOf(if (editing != null) 1 else 0) }
    var focusedShare by remember { mutableStateOf<String?>(null) }
    var shareText by remember { mutableStateOf("") }
    var titleFocused by remember { mutableStateOf(false) }
    val titleRequester = remember { FocusRequester() }
    var isSaving by remember { mutableStateOf(false) }
    var confirmsDelete by remember { mutableStateOf(false) }
    var moreOpen by remember { mutableStateOf(false) }
    var currencyListOpen by remember { mutableStateOf(false) }
    // 영수증으로 채우기
    val context = androidx.compose.ui.platform.LocalContext.current
    var isReadingReceipt by remember { mutableStateOf(false) }
    var receiptNotice by remember { mutableStateOf<String?>(null) }
    var receiptCameraPath by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    var currencyMenuOpen by remember { mutableStateOf(false) }

    val foreignAmount = AmountInput.number(foreignText)?.takeIf { it > 0 }
    val rate = (if (editsRate) manualRateText.toDoubleOrNull()?.takeIf { it > 0 } else null) ?: fetchedRate
    val amount = amountText.filter { it.isDigit() }.toIntOrNull()
    /** 정산에 쓰는 원화 금액. 외화면 환율로 바꾼 값 */
    val wonAmount: Int? = if (currency.isWon) amount else if (foreignAmount != null && rate != null) maxOf(1, (foreignAmount * rate).roundToInt()) else null
    val trimmedTitle = title.trim()
    val canSave = wonAmount != null && !isSaving && !viewModel.isBusy && trimmedTitle.isNotEmpty() && trimmedTitle.length <= 50 &&
        wonAmount in 1..1_000_000_000 && split.issue == null && viewModel.member(paidBy) != null

    // 금액·통화가 바뀌면 직접 정한 금액은 두고 나머지를 다시 나눈다.
    val basis: Pair<Long, Int> = if (currency.isWon) (amount ?: 0).toLong() to 1 else {
        val value = foreignAmount ?: 0.0
        val scale = ExpenseSplit.scale(currency, value)
        ExpenseSplit.minor(value, scale) to scale
    }
    LaunchedEffect(basis) { split = split.update(basis.first, basis.second) }
    // 외화면 오늘 환율을 받아 온다. 못 받으면 직접 입력하게 한다.
    LaunchedEffect(currency.code) {
        if (currency.isWon || fetchedRate != null) return@LaunchedEffect
        try {
            val code = currency.code
            val result = repository.exchangeRate(code)
            if (code == currency.code) fetchedRate = result.rate
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            rateError = "환율을 불러오지 못했어요. 직접 입력해 주세요."
            editsRate = true
        }
    }

    fun shareLabel(minor: Long) = if (currency.isWon) minor.toInt().wonText else currency.format(minor.toDouble() / split.scale)
    fun shareInput(minor: Long) = if (split.scale == 1) AmountInput.grouped(minor.toString())
    else AmountInput.grouped(AmountInput.plain(minor.toDouble() / split.scale), allowsDecimal = true, maxIntegerDigits = 12)

    fun applyAmount(raw: String) {
        if (currency.isWon) {
            val grouped = AmountInput.grouped(raw, maxIntegerDigits = 10)
            if ((grouped.filter { it.isDigit() }.toLongOrNull() ?: 0) > 1_000_000_000) return
            amountText = if (grouped == "0") "" else grouped
        } else {
            foreignText = AmountInput.grouped(raw, allowsDecimal = currency.fractionDigits > 0, maxIntegerDigits = 12, maxFractionDigits = currency.fractionDigits)
        }
    }

    fun press(key: String) {
        focus.clearFocus()
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        var raw = (if (currency.isWon) amountText else foreignText).replace(",", "")
        when (key) {
            "⌫" -> if (raw.isNotEmpty()) raw = raw.dropLast(1)
            "00" -> { if (raw.isEmpty() || raw == "0") return; raw += "00" }
            "." -> { if (raw.contains('.')) return; raw += if (raw.isEmpty()) "0." else "." }
            else -> raw += key
        }
        applyAmount(raw)
    }

    fun switchCurrency(next: TMCurrency) {
        if (next == currency) return
        // 원 ↔ 외화로 바꿀 때 입력한 숫자는 그대로 옮긴다.
        if (next.isWon) foreignAmount?.let { amountText = AmountInput.grouped(it.roundToInt().toString()) }
        else if (currency.isWon) amount?.let { foreignText = AmountInput.grouped(it.toString()) }
        fetchedRate = null
        rateError = null
        manualRateText = ""
        editsRate = false
        // 통화가 바뀌면 직접 정한 금액의 단위가 달라지므로 균등 분배로 되돌린다.
        focusedShare = null
        split = split.resetEvenly()
        currency = next
    }

    fun readReceipt(uri: android.net.Uri, cleanup: () -> Unit = {}) {
        scope.launch {
            isReadingReceipt = true
            receiptNotice = null
            val reading = try { ReceiptScanner.read(context, uri) } finally { cleanup() }
            isReadingReceipt = false
            if (reading.isEmpty) {
                receiptNotice = "영수증에서 글자를 읽지 못했어요. 밝은 곳에서 영수증 전체가 보이게 다시 찍어 주세요."
                return@launch
            }
            val filled = mutableListOf<String>()
            reading.amount?.let { value ->
                if (currency.isWon) {
                    val won = Math.round(value).toInt()
                    amountText = AmountInput.grouped(won.toString())
                    filled += "%,d원".format(won)
                } else {
                    foreignText = AmountInput.grouped(AmountInput.plain(value), allowsDecimal = true, maxIntegerDigits = 12)
                    filled += currency.format(value)
                }
            }
            reading.merchant?.let { merchant ->
                if (trimmedTitle.isEmpty()) {
                    title = merchant
                    filled += "‘" + merchant + "’"
                    ExpenseCategory.guess(merchant)?.let { category = it }
                }
            }
            reading.date?.let { date ->
                if (date in viewModel.days) {
                    hasDate = true
                    spentOn = date
                    filled += TripDates.dayLabel(date)
                }
            }
            receiptNotice = if (filled.isEmpty()) "금액을 찾지 못했어요. 직접 입력해 주세요."
            else "영수증에서 " + filled.joinToString(" · ") + "을 읽었어요. 맞는지 확인해 주세요."
        }
    }
    val receiptAlbum = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) readReceipt(uri)
    }
    val receiptCamera = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.TakePicture()) { saved ->
        val path = receiptCameraPath ?: return@rememberLauncherForActivityResult
        receiptCameraPath = null
        val file = java.io.File(path)
        if (saved && file.exists() && file.length() > 0) readReceipt(android.net.Uri.fromFile(file)) { file.delete() } else file.delete()
    }
    val hasCamera = remember { context.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_CAMERA_ANY) }

    fun goToPeople() {
        // 내용이 비었으면 내용 칸으로 커서를 옮긴다 (iOS 와 같음)
        if (trimmedTitle.isEmpty()) { titleRequester.requestFocus(); return }
        focus.clearFocus()
        step = 1
    }

    fun save() {
        val won = wonAmount ?: return
        if (!canSave) return
        focusedShare = null
        isSaving = true
        val amounts = split.amounts
        val draft = ExpenseDraft(
            title = trimmedTitle, amount = won, category = category, paidBy = paidBy, spentOn = if (hasDate) spentOn else null,
            shares = split.participants.map { ExpenseDraft.ShareInput(it, split.isFixed(it), (amounts[it] ?: 0).toDouble() / split.scale) },
            currency = currency.code,
            originalAmount = if (currency.isWon) null else foreignAmount,
            exchangeRate = if (currency.isWon) null else rate,
            updatedAt = editing?.updatedAt,
        )
        scope.launch {
            val ok = viewModel.saveExpense(draft, editing?.id)
            isSaving = false
            if (ok || viewModel.needsAccount) onDone()
        }
    }

    // 2단계의 뒤로는 화면을 닫지 않고 1단계로 돌아간다.
    BackHandler(step == 1) { focusedShare = null; step = 0 }
    BackHandler(isSaving) {}

    Column(Modifier.fillMaxSize().tmScreenBackground().imePadding()) {
        TMTopBar(
            if (step == 0) (if (editing != null) "경비 수정" else "경비 추가") else "누구와 나눌까요?",
            onBack = { if (step == 1) { focusedShare = null; step = 0 } else onDone() },
        ) {
            if (step == 0) {
                Box {
                    Box(
                        Modifier.size(44.dp).clip(CircleShape).clickable(enabled = !isSaving && !isReadingReceipt, onClickLabel = "더 보기: 영수증, 통화") { moreOpen = true },
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Rounded.MoreHoriz, "더 보기", tint = TMTheme.colors.textPrimary) }
                    // ⋯ : 영수증으로 채우기 · 통화 바꾸기 (iOS 와 같은 구성)
                    // 「통화 바꾸기」는 같은 메뉴 안에서 하위 메뉴로 펼친다 (iOS 중첩 Menu)
                    TMDropdownMenu(
                        moreOpen, { moreOpen = false; currencyListOpen = false },
                        if (currencyListOpen) buildList {
                            add(TMMenuItem("‹ 통화 바꾸기", keepsOpen = true) { currencyListOpen = false })
                            TMCurrency.ordered(viewModel.trip.destination).forEachIndexed { index, item ->
                                add(TMMenuItem("${item.code} · ${item.name}", icon = if (item == currency) Icons.Rounded.Check else null, dividerBefore = index == 0) {
                                    moreOpen = false; currencyListOpen = false; switchCurrency(item)
                                })
                            }
                        } else buildList {
                            if (hasCamera) add(TMMenuItem("영수증 찍기", Icons.Rounded.PhotoCamera) {
                                moreOpen = false
                                val file = com.joonsby.travelmate.feature.trips.chat.AttachmentFileProvider.newFile(context, "receipt-" + java.util.UUID.randomUUID() + ".jpg")
                                receiptCameraPath = file.path
                                runCatching { receiptCamera.launch(com.joonsby.travelmate.feature.trips.chat.AttachmentFileProvider.uriFor(context, file)) }
                                    .onFailure { receiptCameraPath = null }
                            })
                            add(TMMenuItem("앨범에서 고르기", Icons.Rounded.PhotoLibrary) {
                                moreOpen = false
                                runCatching { receiptAlbum.launch(androidx.activity.result.PickVisualMediaRequest(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                            })
                            add(TMMenuItem("통화 바꾸기 (" + currency.code + ")", Icons.Rounded.CurrencyExchange, dividerBefore = true, keepsOpen = true) { currencyListOpen = true })
                        },
                    )
                }
            }
        }
        AnimatedContent(
            step, Modifier.weight(1f), label = "step",
            transitionSpec = {
                if (targetState > initialState) slideInHorizontally { it } togetherWith slideOutHorizontally { -it }
                else slideInHorizontally { -it } togetherWith slideOutHorizontally { it }
            },
        ) { current ->
            if (current == 0) {
                // 1단계: 금액
                Column(Modifier.fillMaxSize()) {
                    CategoryChips(category) { category = it }
                    Column(
                        Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = TMSpacing.screen, vertical = TMSpacing.md),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(TMSpacing.xs, Alignment.CenterVertically),
                    ) {
                        Text("얼마를 썼나요?", style = TMTheme.type.headline, color = TMTheme.colors.textSecondary)
                        val text = if (currency.isWon) amountText else foreignText
                        Text(
                            "${text.ifEmpty { "0" }}${if (currency.isWon) "원" else " ${currency.code}"}",
                            style = TextStyle(fontSize = 44.sp, fontWeight = FontWeight.Bold), maxLines = 1,
                            color = if (text.isEmpty()) TMTheme.colors.textTertiary else TMTheme.colors.textPrimary,
                            modifier = Modifier.semantics { contentDescription = "금액 ${text.ifEmpty { "0" }} ${if (currency.isWon) "원" else currency.name}" },
                        )
                        // 외화일 때만 통화·환율을 보인다. (원화는 오른쪽 위 ⋯ 에서 통화를 바꾼다)
                        if (!currency.isWon) {
                            Box {
                                Row(
                                    Modifier.height(34.dp).clip(CircleShape).background(TMTheme.colors.brand.copy(alpha = 0.12f))
                                        .clickable(onClickLabel = "통화 ${currency.name}, 바꾸기") { currencyMenuOpen = true }.padding(horizontal = TMSpacing.sm),
                                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(currency.code, style = TMTheme.type.subheadline.copy(fontWeight = FontWeight.Bold), color = TMTheme.colors.brand)
                                    Icon(Icons.Rounded.UnfoldMore, null, tint = TMTheme.colors.brand, modifier = Modifier.size(14.dp))
                                }
                                TMDropdownMenu(
                                    currencyMenuOpen, { currencyMenuOpen = false },
                                    TMCurrency.ordered(viewModel.trip.destination).map { item ->
                                        TMMenuItem("${item.code} · ${item.name}", icon = if (item == currency) Icons.Rounded.Check else null) { switchCurrency(item) }
                                    },
                                )
                            }
                            RateRow(currency, rate, editsRate, rateError, manualRateText, wonAmount, { manualRateText = it }) {
                                editsRate = !editsRate
                                if (editsRate && manualRateText.isEmpty()) fetchedRate?.let { manualRateText = AmountInput.plain(Math.round(it * 100) / 100.0) }
                            }
                        }
                        // 내용: 금액 아래 작은 회색 알약
                        BasicTextField(
                            title, { title = it },
                            Modifier.focusRequester(titleRequester).padding(top = TMSpacing.xxs).widthIn(min = 150.dp, max = 260.dp).heightIn(min = 36.dp)
                                .clip(CircleShape).background(TMTheme.colors.surfaceMuted)
                                .border(1.5.dp, if (titleFocused) TMTheme.colors.brand else Color.Transparent, CircleShape)
                                .onFocusChanged { titleFocused = it.isFocused }.padding(horizontal = TMSpacing.md, vertical = 8.dp),
                            textStyle = TMTheme.type.body.copy(color = TMTheme.colors.textPrimary, textAlign = TextAlign.Center),
                            singleLine = true, cursorBrush = SolidColor(TMTheme.colors.brand),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            keyboardActions = KeyboardActions(onNext = { if (wonAmount != null && trimmedTitle.isNotEmpty()) goToPeople() else focus.clearFocus() }),
                            decorationBox = { inner ->
                                Box(contentAlignment = Alignment.Center) {
                                    if (title.isEmpty()) Text("어디에 썼나요?", style = TMTheme.type.body, color = TMTheme.colors.textTertiary)
                                    inner()
                                }
                            },
                        )
                        if (isReadingReceipt) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
                                androidx.compose.material3.CircularProgressIndicator(Modifier.size(14.dp), color = TMTheme.colors.textTertiary, strokeWidth = 1.5.dp)
                                Text("영수증 읽는 중…", style = TMTheme.type.footnote, color = TMTheme.colors.textSecondary)
                            }
                        }
                        receiptNotice?.let { Text(it, style = TMTheme.type.footnote, color = TMTheme.colors.textSecondary, textAlign = TextAlign.Center) }
                    }
                    // 내용을 적는 동안(글자 자판이 올라옴)은 숫자 자판을 접는다.
                    AnimatedVisibility(!titleFocused) {
                        Column(Modifier.padding(horizontal = TMSpacing.screen)) {
                            if (currency.isWon) QuickAdds { step -> applyAmount(((amount ?: 0) + step).toString()) }
                            Keypad(decimal = !currency.isWon && currency.fractionDigits > 0, onKey = ::press, onClear = { applyAmount("") })
                        }
                    }
                    TMButton(
                        when {
                            !currency.isWon && foreignAmount != null && rate == null -> "환율을 기다리는 중…"
                            wonAmount == null -> "금액을 입력해 주세요"
                            trimmedTitle.isEmpty() -> "어디에 썼는지 적어 주세요"
                            else -> "다음 · 나눌 사람 고르기"
                        },
                        ::goToPeople, Modifier.navigationBarsPadding().padding(start = TMSpacing.screen, end = TMSpacing.screen, bottom = TMSpacing.xs),
                        enabled = wonAmount != null && wonAmount <= 1_000_000_000,
                    )
                }
            } else {
                // 2단계: 나눌 사람
                Column(Modifier.fillMaxSize()) {
                    Column(
                        Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = TMSpacing.screen, vertical = TMSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(TMSpacing.lg),
                    ) {
                        // 위쪽 요약: 누르면 1단계로 돌아가 고친다.
                        Column(
                            Modifier.fillMaxWidth().clickable(onClickLabel = "금액과 내용 고치기") { focusedShare = null; step = 0 },
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(if (trimmedTitle.isEmpty()) category.title else "$trimmedTitle · ${category.title}", style = TMTheme.type.footnote, color = TMTheme.colors.textSecondary, maxLines = 1)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    if (currency.isWon) (amount ?: 0).wonText else currency.format(foreignAmount ?: 0.0),
                                    style = TextStyle(fontSize = 30.sp, fontWeight = FontWeight.Bold), color = TMTheme.colors.textPrimary, maxLines = 1,
                                )
                                Icon(Icons.Rounded.Edit, null, tint = TMTheme.colors.textTertiary, modifier = Modifier.size(16.dp))
                            }
                            if (!currency.isWon && wonAmount != null) Text("약 ${wonAmount.wonText}", style = TMTheme.type.footnote, color = TMTheme.colors.textSecondary)
                        }
                        TMSegmentedControl(listOf(TMSegment("똑같이"), TMSegment("금액 직접")), if (isCustom) 1 else 0, { index ->
                            isCustom = index == 1
                            // 똑같이로 바꾸면 직접 정한 금액을 모두 푼다.
                            if (!isCustom) { focusedShare = null; split = split.resetEvenly() }
                        })
                        Column(verticalArrangement = Arrangement.spacedBy(TMSpacing.xxs)) {
                            members.forEach { member ->
                                val id = member.id
                                val selected = split.isIncluded(id)
                                val fixed = split.isFixed(id)
                                Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
                                    Row(
                                        Modifier.weight(1f).clickable(role = Role.Checkbox, onClickLabel = "${viewModel.displayName(id)} 정산 참여") { split = split.toggle(id) }
                                            .semantics { this.selected = selected },
                                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
                                    ) {
                                        Icon(
                                            if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null,
                                            tint = if (selected) TMTheme.colors.brand else TMTheme.colors.textTertiary, modifier = Modifier.size(24.dp),
                                        )
                                        Box(Modifier.alpha(if (selected) 1f else 0.5f)) { TMAvatar(member.nickname, imageUrl = member.profileImageUrl, size = 36.dp) }
                                        Text(
                                            viewModel.displayName(id), style = TMTheme.type.body.copy(fontWeight = FontWeight.Medium), maxLines = 1,
                                            color = if (selected) TMTheme.colors.textPrimary else TMTheme.colors.textTertiary, modifier = Modifier.weight(1f, fill = false),
                                        )
                                        if (id == paidBy) {
                                            Text(
                                                "결제", style = TMTheme.type.caption.copy(fontWeight = FontWeight.Bold), color = TMTheme.colors.brandSecondary,
                                                modifier = Modifier.clip(CircleShape).background(TMTheme.colors.brandSecondary.copy(alpha = 0.12f)).padding(horizontal = 6.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                    if (selected) {
                                        if (isCustom && fixed) {
                                            Icon(
                                                Icons.AutoMirrored.Rounded.Undo, "${viewModel.displayName(id)} 똑같이 나누기로 되돌리기", tint = TMTheme.colors.textTertiary,
                                                modifier = Modifier.size(28.dp).clip(CircleShape).clickable { focusedShare = null; split = split.unfix(id) }.padding(4.dp),
                                            )
                                        }
                                        ShareAmount(
                                            label = shareLabel(split.amount(id)), custom = isCustom, fixed = fixed, editing = focusedShare == id,
                                            text = if (focusedShare == id) shareText else if (fixed) shareLabel(split.amount(id)) else "",
                                            decimal = split.scale > 1,
                                            onFocus = { focused ->
                                                if (focused) { focusedShare = id; shareText = if (split.isFixed(id)) shareInput(split.amount(id)) else "" }
                                                else if (focusedShare == id) focusedShare = null
                                            },
                                        ) { text ->
                                            val allowed = AmountInput.grouped(text, allowsDecimal = split.scale > 1, maxIntegerDigits = 12)
                                            shareText = allowed
                                            split = split.setAmount(ExpenseSplit.minor(AmountInput.number(allowed) ?: 0.0, split.scale), id)
                                        }
                                    } else {
                                        Text("빠짐", style = TMTheme.type.footnote, color = TMTheme.colors.textTertiary, textAlign = TextAlign.End, modifier = Modifier.width(132.dp))
                                    }
                                }
                            }
                            SplitStatus(split, paidBy, viewModel, ::shareLabel)
                        }
                        HorizontalDivider(color = TMTheme.colors.border)
                        Column {
                            var payerOpen by remember { mutableStateOf(false) }
                            var dateOpen by remember { mutableStateOf(false) }
                            Box {
                                SettingRow("결제한 사람", viewModel.displayName(paidBy)) { payerOpen = true }
                                TMDropdownMenu(payerOpen, { payerOpen = false }, members.map { m -> TMMenuItem(viewModel.displayName(m.id), icon = if (m.id == paidBy) Icons.Rounded.Check else null) { paidBy = m.id } })
                            }
                            Box {
                                val dateText = if (!hasDate) "날짜 없음" else viewModel.days.indexOf(spentOn).takeIf { it >= 0 }
                                    ?.let { "${it + 1}일차 · ${TripDates.dayLabel(spentOn)}" } ?: TripDates.dayLabel(spentOn)
                                SettingRow("날짜", dateText) { dateOpen = true }
                                TMDropdownMenu(
                                    dateOpen, { dateOpen = false },
                                    viewModel.days.mapIndexed { index, day ->
                                        TMMenuItem("${index + 1}일차 · ${TripDates.dayLabel(day)}", icon = if (hasDate && day == spentOn) Icons.Rounded.Check else null) { hasDate = true; spentOn = day }
                                    } + (if (spentOn.isNotEmpty() && spentOn !in viewModel.days) listOf(
                                        // 여행 기간 밖의 날짜로 저장된 경비는 그 날짜도 고를 수 있게 둔다
                                        TMMenuItem(TripDates.dayLabel(spentOn), icon = if (hasDate) Icons.Rounded.Check else null) { hasDate = true },
                                    ) else emptyList()) + TMMenuItem("날짜 없음", icon = if (!hasDate) Icons.Rounded.Check else null) { hasDate = false },
                                )
                            }
                        }
                        viewModel.errorMessage?.let { TMBanner(TMBannerStyle.Error, it) }
                        if (editing != null) {
                            if (viewModel.canDelete(editing)) {
                                Row(
                                    Modifier.fillMaxWidth().heightIn(min = 44.dp).clickable(enabled = !isSaving && !viewModel.isBusy, role = Role.Button) { confirmsDelete = true },
                                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Rounded.Delete, null, tint = TMTheme.colors.danger, modifier = Modifier.size(18.dp))
                                    Text(" 경비 삭제", style = TMTheme.type.subheadline.copy(fontWeight = FontWeight.SemiBold), color = TMTheme.colors.danger)
                                }
                            } else {
                                Text(viewModel.deleteRestriction(editing), style = TMTheme.type.footnote, color = TMTheme.colors.textTertiary, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }
                    TMButton(
                        if (editing != null) "저장" else "경비 추가", ::save,
                        Modifier.background(TMTheme.colors.background).navigationBarsPadding().padding(horizontal = TMSpacing.screen, vertical = TMSpacing.xs),
                        loading = isSaving, enabled = canSave,
                    )
                }
            }
        }
    }
    if (confirmsDelete && editing != null) {
        TMAlert(
            "경비를 삭제할까요?", "‘${editing.title}’ ${editing.amount.wonText}이 정산에서 빠져요.", "삭제",
            onConfirm = { scope.launch { if (viewModel.deleteExpense(editing)) onDone() } }, onDismiss = { confirmsDelete = false }, destructive = true,
        )
    }
}

/** 저장된 부담액을 경비 통화 기준으로 되살린다. 직접 정한 금액은 고정된 채로 불러온다. 새 경비면 모두 골라 똑같이. */
private fun restoredSplit(expense: Expense?, memberIds: List<String>): ExpenseSplit {
    if (expense == null) return ExpenseSplit(memberIds)
    val original = expense.originalAmount
    if (expense.isForeign && original != null) {
        val scale = ExpenseSplit.scale(TMCurrency.find(expense.currency), original)
        // 외화 기준 부담액이 없는 예전 경비는 자동 배분으로 본다.
        val shares = expense.shares.map { Triple(it.userId, it.originalAmount?.let { v -> ExpenseSplit.minor(v, scale) } ?: 0L, it.isFixed && it.originalAmount != null) }
        return ExpenseSplit.restoring(memberIds, shares, ExpenseSplit.minor(original, scale), scale)
    }
    return ExpenseSplit.restoring(memberIds, expense.shares.map { Triple(it.userId, it.amount.toLong(), it.isFixed) }, expense.amount.toLong(), 1)
}

/** 가로로 미는 분류 칩 */
@Composable
private fun CategoryChips(selected: ExpenseCategory, onSelect: (ExpenseCategory) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = TMSpacing.screen, vertical = TMSpacing.xs),
        horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs),
    ) {
        ExpenseCategory.entries.forEach { item ->
            val on = item == selected
            Row(
                Modifier.height(38.dp).clip(CircleShape).background(if (on) TMTheme.colors.brand else TMTheme.colors.surface)
                    .then(if (on) Modifier else Modifier.border(1.dp, TMTheme.colors.border, CircleShape))
                    .clickable(role = Role.RadioButton) { onSelect(item) }.semantics { this.selected = on }.padding(horizontal = TMSpacing.sm),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val tint = if (on) TMTheme.colors.onBrand else TMTheme.colors.textPrimary
                Icon(item.icon, null, tint = tint, modifier = Modifier.size(16.dp))
                Text(item.title, style = TMTheme.type.subheadline.copy(fontWeight = FontWeight.SemiBold), color = tint, maxLines = 1)
            }
        }
    }
}

/** +5천 · +1만 · +5만 · +10만 */
@Composable
private fun QuickAdds(onAdd: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
        listOf(5_000, 10_000, 50_000, 100_000).forEach { step ->
            Box(
                Modifier.weight(1f).heightIn(min = 34.dp).clip(CircleShape).background(TMTheme.colors.surface)
                    .border(1.dp, TMTheme.colors.border, CircleShape).clickable(role = Role.Button) { onAdd(step) },
                contentAlignment = Alignment.Center,
            ) { Text(if (step < 10_000) "+${step / 1_000}천" else "+${step / 10_000}만", style = TMTheme.type.footnote.copy(fontWeight = FontWeight.SemiBold), color = TMTheme.colors.textPrimary) }
        }
    }
}

/** 숫자 자판. 소수점이 있는 통화는 00 자리에 점을 둔다. 지우개를 길게 누르면 모두 지운다. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Keypad(decimal: Boolean, onKey: (String) -> Unit, onClear: () -> Unit) {
    val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", if (decimal) "." else "00", "0", "⌫")
    Column(Modifier.padding(vertical = TMSpacing.xxs)) {
        keys.chunked(3).forEach { row ->
            Row {
                row.forEach { key ->
                    Box(
                        Modifier.weight(1f).heightIn(min = 60.dp).clip(RoundedCornerShape(TMRadius.md))
                            .combinedClickable(onClick = { onKey(key) }, onLongClick = { if (key == "⌫") onClear() }, onClickLabel = if (key == "⌫") "지우기" else key),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (key == "⌫") Icon(Icons.AutoMirrored.Rounded.Backspace, "지우기", tint = TMTheme.colors.textPrimary, modifier = Modifier.size(24.dp))
                        else Text(key, style = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.SemiBold), color = TMTheme.colors.textPrimary)
                    }
                }
            }
        }
    }
}

/** 환율과 원화로 바꾼 금액. 받아 온 환율 대신 직접 넣을 수도 있다. */
@Composable
private fun RateRow(
    currency: TMCurrency, rate: Double?, editsRate: Boolean, rateError: String?, manualRateText: String, wonAmount: Int?,
    onManualRate: (String) -> Unit, onToggle: () -> Unit,
) {
    val colors = TMTheme.colors
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(TMRadius.md)).background(colors.surfaceMuted.copy(alpha = 0.6f)).padding(TMSpacing.sm),
        verticalArrangement = Arrangement.spacedBy(TMSpacing.xs),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
            Icon(Icons.Rounded.SwapHoriz, null, tint = colors.brandSecondary, modifier = Modifier.size(16.dp))
            when {
                rate != null -> {
                    Text("1 ${currency.code} = ${"%,.4f".format(rate).trimEnd('0').trimEnd('.')}원", style = TMTheme.type.footnote.copy(fontWeight = FontWeight.SemiBold), color = colors.textPrimary)
                    Text(if (editsRate) "직접 입력" else "오늘 환율", style = TMTheme.type.caption, color = colors.textTertiary)
                }
                rateError != null -> Text(rateError, style = TMTheme.type.footnote, color = colors.danger, modifier = Modifier.weight(1f, fill = false))
                else -> {
                    CircularProgressIndicator(Modifier.size(12.dp), color = colors.brand, strokeWidth = 1.5.dp)
                    Text("환율을 불러오는 중", style = TMTheme.type.footnote, color = colors.textSecondary)
                }
            }
            Box(Modifier.weight(1f))
            Text(
                if (editsRate) "오늘 환율로" else "환율 직접 입력", style = TMTheme.type.caption.copy(fontWeight = FontWeight.SemiBold), color = colors.brand,
                modifier = Modifier.clickable(role = Role.Button, onClick = onToggle).padding(4.dp),
            )
        }
        if (editsRate) {
            TMTextField(
                "환율 (1 ${currency.code}당 원)", manualRateText, { onManualRate(it.filter { c -> c.isDigit() || c == '.' }) }, placeholder = "예: 9.2", icon = Icons.Rounded.Edit,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            )
        }
        wonAmount?.let { Text("정산 금액 약 ${it.wonText}", style = TMTheme.type.subheadline.copy(fontWeight = FontWeight.Bold), color = colors.brand) }
    }
}

/** 오른쪽 금액 칸. 똑같이: 글자만 / 금액 직접: 밑줄 입력 칸 (직접 정한 금액은 진하게) */
@Composable
private fun ShareAmount(
    label: String, custom: Boolean, fixed: Boolean, editing: Boolean, text: String, decimal: Boolean,
    onFocus: (Boolean) -> Unit, onChange: (String) -> Unit,
) {
    val colors = TMTheme.colors
    val requester = remember { FocusRequester() }
    Column(Modifier.width(132.dp), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (custom) {
            BasicTextField(
                text, onChange,
                Modifier.fillMaxWidth().focusRequester(requester).onFocusChanged { onFocus(it.isFocused) },
                textStyle = TMTheme.type.body.copy(
                    fontWeight = if (fixed) FontWeight.Bold else FontWeight.Normal, color = if (fixed) colors.brand else colors.textPrimary, textAlign = TextAlign.End,
                ),
                singleLine = true, cursorBrush = SolidColor(colors.brand),
                keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number, imeAction = ImeAction.Done),
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterEnd) {
                        if (text.isEmpty()) Text(label, style = TMTheme.type.body, color = colors.textSecondary, textAlign = TextAlign.End)
                        inner()
                    }
                },
            )
            Box(Modifier.fillMaxWidth().height(if (editing) 2.dp else 1.dp).background(if (editing || fixed) colors.brand else colors.border))
        } else {
            Text(label, style = TMTheme.type.body.copy(fontWeight = FontWeight.SemiBold), color = colors.textPrimary, maxLines = 1)
            Box(Modifier.fillMaxWidth().height(1.dp).background(colors.border))
        }
    }
}

/** 합계 확인과 저장을 막는 이유 */
@Composable
private fun SplitStatus(split: ExpenseSplit, paidBy: String, viewModel: TripDetailViewModel, label: (Long) -> String) {
    val colors = TMTheme.colors
    Column(Modifier.padding(top = TMSpacing.xs), verticalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
        val message = when (val issue = split.issue) {
            ExpenseSplit.Issue.NoParticipants -> "함께 낼 사람을 한 명 이상 골라 주세요."
            is ExpenseSplit.Issue.FixedExceedsTotal -> "직접 정한 금액이 총액보다 ${label(issue.over)} 많아요."
            is ExpenseSplit.Issue.TotalMismatch -> "합계가 총액보다 ${label(abs(issue.diff))} ${if (issue.diff > 0) "적어요" else "많아요"}. 한 명을 되돌리거나 금액을 맞춰 주세요."
            null -> null
        }
        message?.let {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Rounded.Error, null, tint = colors.danger, modifier = Modifier.padding(top = 2.dp).size(14.dp))
                Text(it, style = TMTheme.type.footnote, color = colors.danger)
            }
        }
        if (!split.isIncluded(paidBy) && split.participants.isNotEmpty()) {
            Text("결제한 ${viewModel.displayName(paidBy)}은(는) 이 경비를 부담하지 않고, 고른 사람들이 나눠 내요.", style = TMTheme.type.footnote, color = colors.textSecondary)
        }
    }
}

@Composable
private fun SettingRow(title: String, value: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs),
    ) {
        Text(title, style = TMTheme.type.body, color = TMTheme.colors.textSecondary, maxLines = 1)
        Box(Modifier.weight(1f))
        Text(value, style = TMTheme.type.body.copy(fontWeight = FontWeight.Medium), color = TMTheme.colors.textPrimary, maxLines = 1)
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = TMTheme.colors.textTertiary, modifier = Modifier.size(18.dp))
    }
}
