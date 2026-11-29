package com.joonsby.travelmate.feature.trips.settings

import androidx.compose.runtime.staticCompositionLocalOf

/** 홈 화면(내 여행·채팅·친구·내 정보) 오른쪽 위 버튼이 할 일. 로그인한 탭 화면이 내려 준다. */
data class HomeActions(
    val onCreateTrip: () -> Unit = {},
    val onOpenNotifications: () -> Unit = {},
    val onOpenSettings: () -> Unit = {},
)

val LocalHomeActions = staticCompositionLocalOf { HomeActions() }
