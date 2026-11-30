package com.joonsby.travelmate.feature.trips.list

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.joonsby.travelmate.core.data.TripChange
import com.joonsby.travelmate.core.data.TripChangeBus
import com.joonsby.travelmate.core.data.TripRepository
import com.joonsby.travelmate.core.designsystem.SwipeAction
import com.joonsby.travelmate.core.designsystem.SwipeActionsRow
import com.joonsby.travelmate.core.designsystem.TMActionSheet
import com.joonsby.travelmate.core.designsystem.TMAlert
import com.joonsby.travelmate.core.designsystem.TMButton
import com.joonsby.travelmate.core.designsystem.TMButtonKind
import com.joonsby.travelmate.core.designsystem.TMEmptyState
import com.joonsby.travelmate.core.designsystem.TMLoading
import com.joonsby.travelmate.core.designsystem.TMMenuItem
import com.joonsby.travelmate.core.designsystem.TMNotice
import com.joonsby.travelmate.core.designsystem.TMRadius
import com.joonsby.travelmate.core.designsystem.TMRefreshBox
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTextButton
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.designsystem.TMTopBar
import com.joonsby.travelmate.core.designsystem.tmCard
import com.joonsby.travelmate.core.designsystem.tmScreenBackground
import com.joonsby.travelmate.core.designsystem.tmShadow
import com.joonsby.travelmate.core.designsystem.tmTap
import com.joonsby.travelmate.core.model.Trip
import com.joonsby.travelmate.core.model.purgeNote
import com.joonsby.travelmate.feature.trips.PastTripRow
import com.joonsby.travelmate.feature.trips.ReloadOnForeground
import com.joonsby.travelmate.feature.trips.ReloadOnTripChange
import com.joonsby.travelmate.feature.trips.userFacingMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 휴지통: 내가 삭제한 여행. 30일 동안 두었다가 서버가 완전히 지운다. */
@HiltViewModel
class TripTrashViewModel @Inject constructor(
    private val repository: TripRepository,
    private val changes: TripChangeBus,
) : ViewModel() {
    var trips by mutableStateOf<List<Trip>?>(null)
        private set
    var loadError by mutableStateOf<String?>(null)
        private set
    var isBusy by mutableStateOf(false)
        private set
    var actionError by mutableStateOf<String?>(null)

    init {
        viewModelScope.launch { load() }
    }

    suspend fun load() {
        try {
            trips = repository.trash()
            loadError = null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (trips == null) loadError = userFacingMessage(e, "휴지통을 불러오지 못했어요.")
        }
    }

    fun restore(targets: List<Trip>, done: () -> Unit) = performEach(targets, "되살리지", done) { repository.restore(it.id) }

    fun deletePermanently(targets: List<Trip>, done: () -> Unit) = performEach(targets, "삭제하지", done) { repository.deletePermanently(it.id) }

    /** 고른 여행마다 차례로 요청한다. 된 것은 목록에서 빼고, 안 된 것이 있으면 알린다. */
    private fun performEach(targets: List<Trip>, verb: String, done: () -> Unit, request: suspend (Trip) -> Unit) {
        viewModelScope.launch {
            isBusy = true
            val succeeded = mutableSetOf<String>()
            var lastError: Exception? = null
            for (trip in targets) {
                try {
                    request(trip)
                    succeeded += trip.id
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    lastError = e
                }
            }
            trips = trips?.filterNot { it.id in succeeded }
            isBusy = false
            lastError?.let {
                actionError = if (targets.size == 1) userFacingMessage(it, "여행을 $verb 못했어요.")
                else "여행 ${targets.size - succeeded.size}개를 $verb 못했어요. 잠시 후 다시 시도해 주세요."
            }
            // 내 여행 목록·휴지통 수가 바뀌었으니 다시 불러오게 한다.
            if (succeeded.isNotEmpty()) changes.post(TripChange(null, TripChange.Scope.Trip))
            done()
        }
    }
}

@Composable
fun TripTrashScreen(viewModel: TripTrashViewModel, onBack: () -> Unit) {
    var openRowId by remember { mutableStateOf<String?>(null) }
    var selected by remember { mutableStateOf<Trip?>(null) }
    var deleting by remember { mutableStateOf<List<Trip>?>(null) }
    var isSelecting by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(setOf<String>()) }
    val trips = viewModel.trips
    fun setSelecting(value: Boolean) {
        isSelecting = value
        selectedIds = emptySet()
        openRowId = null
    }
    ReloadOnForeground { viewModel.load() }
    ReloadOnTripChange(null, setOf(TripChange.Scope.Trip)) { viewModel.load() }
    LaunchedEffect(trips?.isEmpty()) { if (trips?.isEmpty() == true && isSelecting) setSelecting(false) }

    Column(Modifier.fillMaxSize().tmScreenBackground()) {
        TMTopBar("휴지통", onBack) {
            if (!trips.isNullOrEmpty()) TMTextButton(if (isSelecting) "완료" else "선택", { setSelecting(!isSelecting) }, enabled = !viewModel.isBusy)
        }
        Box(Modifier.weight(1f)) {
            when {
                trips != null -> TMRefreshBox(onRefresh = { viewModel.load() }) {
                    Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).wrapContentWidth().widthIn(max = 640.dp).padding(horizontal = TMSpacing.screen, vertical = TMSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(TMSpacing.sm),
                    ) {
                        if (trips.isEmpty()) {
                            TMEmptyState(
                                Icons.Rounded.DeleteOutline, "휴지통이 비어 있어요",
                                "삭제한 여행은 30일 동안 여기에 보관돼요.\n그동안은 언제든 되살릴 수 있어요.",
                                modifier = Modifier.padding(top = TMSpacing.xxxl),
                            )
                        } else {
                            if (isSelecting) {
                                SelectionHeader(selectedIds, trips.map { it.id }.toSet(), { selectedIds = it }, onCancel = { setSelecting(false) })
                            } else {
                                Text(
                                    "삭제한 여행은 30일 동안 보관했다가 완전히 삭제해요. 그 전에는 되살릴 수 있어요.",
                                    style = TMTheme.type.footnote, color = TMTheme.colors.textSecondary, modifier = Modifier.padding(horizontal = TMSpacing.xxs),
                                )
                            }
                            trips.forEach { trip ->
                                val checked = trip.id in selectedIds
                                SwipeActionsRow(
                                    trip.id, openRowId, { openRowId = it },
                                    listOf(
                                        SwipeAction("되살리기", Icons.AutoMirrored.Rounded.Undo, TMTheme.colors.brand) { viewModel.restore(listOf(trip)) {} },
                                        SwipeAction("완전히 삭제", Icons.Rounded.Delete, TMTheme.colors.danger) { deleting = listOf(trip) },
                                    ),
                                    enabled = !isSelecting && !viewModel.isBusy,
                                ) {
                                    PastTripRow(
                                        trip,
                                        Modifier
                                            .tmCard(padding = TMSpacing.xs)
                                            .then(if (isSelecting && checked) Modifier.border(2.dp, TMTheme.colors.brand, RoundedCornerShape(TMRadius.lg)) else Modifier)
                                            .tmTap {
                                                when {
                                                    isSelecting -> selectedIds = if (checked) selectedIds - trip.id else selectedIds + trip.id
                                                    openRowId != null -> openRowId = null
                                                    else -> selected = trip
                                                }
                                            },
                                        note = trip.purgeNote(),
                                        isSelected = if (isSelecting) checked else null,
                                    )
                                }
                            }
                        }
                    }
                }
                viewModel.loadError != null -> Column(Modifier.fillMaxSize().padding(top = TMSpacing.xxxl), horizontalAlignment = Alignment.CenterHorizontally) {
                    val scope = androidx.compose.runtime.rememberCoroutineScope()
                    TMEmptyState(Icons.Rounded.WifiOff, "휴지통을 불러오지 못했어요", viewModel.loadError.orEmpty(), tint = TMTheme.colors.highlight) {
                        TMButton("다시 시도", onClick = { scope.launch { viewModel.load() } }, kind = TMButtonKind.Secondary, icon = Icons.Rounded.Refresh, fullWidth = false)
                    }
                }
                else -> TMLoading(modifier = Modifier.fillMaxSize())
            }
        }
        AnimatedVisibility(isSelecting) {
            val chosen = trips.orEmpty().filter { it.id in selectedIds }
            Row(
                Modifier.fillMaxWidth().background(TMTheme.colors.surface).navigationBarsPadding()
                    .padding(horizontal = TMSpacing.screen, vertical = TMSpacing.sm),
                horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
            ) {
                val enabled = chosen.isNotEmpty() && !viewModel.isBusy
                TMButton(if (chosen.isEmpty()) "되살리기" else "${chosen.size}개 되살리기", { viewModel.restore(chosen) { setSelecting(false) } },
                    Modifier.weight(1f), kind = TMButtonKind.Secondary, icon = Icons.AutoMirrored.Rounded.Undo, enabled = enabled)
                TMButton(if (chosen.isEmpty()) "완전히 삭제" else "${chosen.size}개 완전히 삭제", { deleting = chosen },
                    Modifier.weight(1f), kind = TMButtonKind.Destructive, icon = Icons.Rounded.Delete, enabled = enabled)
            }
        }
    }

    selected?.let { trip ->
        TMActionSheet(
            title = trip.title,
            message = "휴지통에 있는 여행이에요",
            onDismiss = { selected = null },
            actions = listOf(
                TMMenuItem("되살리기", Icons.AutoMirrored.Rounded.Undo, subtitle = "내 여행 목록으로 돌려놓아요") { viewModel.restore(listOf(trip)) {} },
                TMMenuItem("완전히 삭제", Icons.Rounded.Delete, destructive = true, subtitle = "일정·경비·채팅이 모두 지워져요") { deleting = listOf(trip) },
            ),
        )
    }
    deleting?.let { targets ->
        TMAlert(
            title = if (targets.size == 1) "완전히 삭제할까요?" else "여행 ${targets.size}개를 완전히 삭제할까요?",
            message = if (targets.size == 1) "‘${targets[0].title}’의 일정·경비·채팅이 모두 지워지고 되살릴 수 없어요."
            else "여행 ${targets.size}개의 일정·경비·채팅이 모두 지워지고 되살릴 수 없어요.",
            confirmText = "삭제",
            destructive = true,
            onConfirm = { viewModel.deletePermanently(targets) { if (isSelecting) setSelecting(false) } },
            onDismiss = { deleting = null },
        )
    }
    viewModel.actionError?.let { TMNotice("할 수 없었어요", it) { viewModel.actionError = null } }
}

/** 고르는 중 머리줄: 왼쪽 전체 선택, 가운데 고른 개수, 오른쪽 취소 */
@Composable
fun SelectionHeader(selectedIds: Set<String>, allIds: Set<String>, onChange: (Set<String>) -> Unit, onCancel: () -> Unit, emptyText: String = "여행을 고르세요") {
    Box(
        Modifier.fillMaxWidth().heightIn(min = 44.dp).tmShadow(RoundedCornerShape(TMRadius.md)).clip(RoundedCornerShape(TMRadius.md))
            .background(TMTheme.colors.surface).padding(horizontal = TMSpacing.xs),
    ) {
        TMTextButton(if (selectedIds == allIds) "전체 해제" else "전체 선택", { onChange(if (selectedIds == allIds) emptySet() else allIds) }, Modifier.align(Alignment.CenterStart), bold = true)
        Text(
            if (selectedIds.isEmpty()) emptyText else "${selectedIds.size}개 선택됨",
            style = TMTheme.type.subheadline.copy(fontWeight = FontWeight.SemiBold),
            color = TMTheme.colors.textPrimary,
            modifier = Modifier.align(Alignment.Center),
        )
        TMTextButton("취소", onCancel, Modifier.align(Alignment.CenterEnd), bold = true)
    }
}
