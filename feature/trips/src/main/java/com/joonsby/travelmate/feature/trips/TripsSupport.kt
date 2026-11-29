package com.joonsby.travelmate.feature.trips

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.joonsby.travelmate.core.data.PlaceRepository
import com.joonsby.travelmate.core.data.SessionManager
import com.joonsby.travelmate.core.data.SessionState
import com.joonsby.travelmate.core.data.TripChange
import com.joonsby.travelmate.core.data.TripChangeBus
import com.joonsby.travelmate.core.data.TripRepository
import com.joonsby.travelmate.core.network.ApiError
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 앱 모듈이 넣어 주는 설정 */
data class TripFeatureConfig(
    /** 구글 지도 Android 키가 있는지. 없으면 지도 자리에 안내를 보여 준다. */
    val mapsEnabled: Boolean,
    /** 디버그 빌드에서만 개발자용 안내(지도 키 없음 등)를 보여 준다. */
    val showsDeveloperHints: Boolean = false,
)

/** 화면에 보여 줄 오류 문구: 서버가 보낸 문구가 있으면 그것, 아니면 fallback (iOS userFacingMessage) */
fun userFacingMessage(error: Throwable, fallback: String = "요청을 처리하지 못했습니다. 잠시 후 다시 시도해 주세요."): String = when (error) {
    is ApiError.Server -> error.serverMessage ?: error.userMessage
    is ApiError -> error.userMessage
    else -> fallback
}

val Throwable.statusCode: Int? get() = (this as? ApiError.Server)?.statusCode

fun SessionManager.currentUserId(): String = (state.value as? SessionState.SignedIn)?.user?.id.orEmpty()

/** 여행 화면들이 함께 쓰는 것 (변경 신호, 표지 사진, 설정) */
@HiltViewModel
class TripsHostViewModel @Inject constructor(
    val changes: TripChangeBus,
    val places: PlaceRepository,
    val repository: TripRepository,
    val config: TripFeatureConfig,
) : ViewModel() {
    val environment = TripsEnvironment(changes, places, repository, config)
}

class TripsEnvironment(val changes: TripChangeBus, val places: PlaceRepository, val repository: TripRepository, val config: TripFeatureConfig)

val LocalTripsEnvironment = staticCompositionLocalOf<TripsEnvironment> { error("TripsEnvironment 가 없습니다") }

/**
 * 멤버가 이 여행을 바꾸면(실시간 신호) 다시 불러온다. 화면이 보이는 동안이면 바로, 안 보이면 다시 보일 때 한 번.
 * tripId 가 null 이면 모든 여행의 신호를 받는다 (내 여행 목록).
 */
@Composable
fun ReloadOnTripChange(tripId: String?, scopes: Set<TripChange.Scope>, action: suspend () -> Unit) {
    val bus = LocalTripsEnvironment.current.changes
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val currentAction by rememberUpdatedState(action)
    var pending by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(bus, tripId, scopes) {
        bus.changes.collect { change ->
            if (!change.affects(tripId, scopes)) return@collect
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) currentAction() else pending = true
        }
    }
    LifecycleResumeEffect(pending) {
        if (pending) {
            pending = false
            scope.launch { currentAction() }
        }
        onPauseOrDispose {}
    }
}

/** 앱으로 돌아오면(백그라운드 → 포그라운드) 다시 불러온다. */
@Composable
fun ReloadOnForeground(action: suspend () -> Unit) {
    val currentAction by rememberUpdatedState(action)
    val scope = rememberCoroutineScope()
    androidx.compose.runtime.DisposableEffect(Unit) {
        val lifecycle = ProcessLifecycleOwner.get().lifecycle
        var wentBackground = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> wentBackground = true
                Lifecycle.Event.ON_START -> if (wentBackground) {
                    wentBackground = false
                    scope.launch { currentAction() }
                }
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
}

/** 구글 지도 길찾기. 목적지만 정하면 출발지는 지금 위치가 된다. */
fun googleDirectionsUrl(latitude: Double, longitude: Double, placeId: String? = null): String =
    Uri.parse("https://www.google.com/maps/dir/").buildUpon()
        .appendQueryParameter("api", "1")
        .appendQueryParameter("destination", "$latitude,$longitude")
        .apply { if (placeId != null) appendQueryParameter("destination_place_id", placeId) }
        .build().toString()

/** 구글 지도 검색 주소. 주소가 있으면 "이름 + 주소" 글자로, 없으면 좌표로 찾는다. (iOS googleMapsURL) */
fun googleMapsUrl(name: String?, address: String?, latitude: Double, longitude: Double): String {
    val text = listOfNotNull(name, address).map { it.trim() }.filter { it.isNotEmpty() }
    val query = if (!address.isNullOrEmpty()) text.joinToString(" ") else "$latitude,$longitude"
    return Uri.parse("https://www.google.com/maps/search/").buildUpon()
        .appendQueryParameter("api", "1")
        .appendQueryParameter("query", query)
        .build().toString()
}

/** 주소를 연다. 구글 지도 앱이 있으면 앱으로, 없으면 브라우저로 열린다. */
fun Context.openUrl(url: String) {
    runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

/** 다른 앱으로 글 공유 (카카오톡 등) */
fun Context.shareText(text: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    runCatching { startActivity(Intent.createChooser(send, "공유하기").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

/** 아래 '내 여행' 탭의 배지: 받은 여행 초대 수 + 여행들의 정산에서 내가 할 일 수 */
@javax.inject.Singleton
class TripTabBadge @Inject constructor(private val repository: TripRepository) {
    val count = kotlinx.coroutines.flow.MutableStateFlow(0)

    /** 여행들의 정산에서 내가 보내거나 확인할 송금 수 (여행 목록을 받을 때 갱신) */
    val settlementTodos = kotlinx.coroutines.flow.MutableStateFlow(0)

    /** 받은 초대 수를 다시 받는다. 실패하면 그대로 둔다. */
    suspend fun refresh() {
        runCatching { repository.myInvitations() }.onSuccess { count.value = it.size }
    }
}

/**
 * 이 화면이 떠 있는 동안 상태 표시줄 아이콘 색을 바꾼다. 화면을 떠나면 원래 색으로 되돌린다.
 * dark = true 면 어두운 아이콘(밝은 배경용), false 면 흰 아이콘(사진 위).
 */
@Composable
fun StatusBarIcons(dark: Boolean) {
    val view = androidx.compose.ui.platform.LocalView.current
    if (view.isInEditMode) return
    // 전체 화면 Dialog 안이면 Dialog 창, 아니면 Activity 창
    val window = remember(view) {
        (view.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window ?: run {
            var c: Context? = view.context
            while (c is android.content.ContextWrapper && c !is android.app.Activity) c = c.baseContext
            (c as? android.app.Activity)?.window
        }
    } ?: return
    val controller = remember(window) { androidx.core.view.WindowCompat.getInsetsController(window, view) }
    androidx.compose.runtime.DisposableEffect(controller) {
        val before = controller.isAppearanceLightStatusBars
        onDispose { controller.isAppearanceLightStatusBars = before }
    }
    androidx.compose.runtime.DisposableEffect(controller, dark) {
        controller.isAppearanceLightStatusBars = dark
        onDispose {}
    }
}
