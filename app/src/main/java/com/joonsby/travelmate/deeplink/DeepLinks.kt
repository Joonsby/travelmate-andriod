package com.joonsby.travelmate.deeplink

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.net.URI
import javax.inject.Inject
import javax.inject.Singleton

/** 앱 밖에서 들어온 초대 링크 (iOS InviteLink · TripInviteLinkParser) */
sealed interface DeepLink {
    /** 친구 초대: 대문자 16진수 12자리 */
    data class FriendInvite(val code: String) : DeepLink
    /** 여행 초대: 대문자 6자리 */
    data class TripInvite(val code: String) : DeepLink

    companion object {
        const val HOST = "api-travelmate.fit-plate.com"
        private val friendCode = Regex("^[A-F0-9]{12}$")
        private val tripCode = Regex("^[A-HJ-NP-Z2-9]{6}$")

        /**
         * - https://api-travelmate.fit-plate.com/invite/<친구 코드> · travelmate://invite/<친구 코드>
         * - https://api-travelmate.fit-plate.com/trip-invite/<여행 코드> · travelmate://trip-invite/<여행 코드>
         */
        fun parse(url: String): DeepLink? {
            val uri = runCatching { URI(url) }.getOrNull() ?: return null
            val parts = uri.path.orEmpty().split('/').filter { it.isNotEmpty() }
            val (kind, raw) = when (uri.scheme?.lowercase()) {
                "https" -> {
                    if (uri.host?.lowercase() != HOST || parts.size != 2) return null
                    parts[0] to parts[1]
                }
                "travelmate" -> (uri.host?.lowercase() ?: return null) to (parts.firstOrNull() ?: return null)
                else -> return null
            }
            return when (kind) {
                "invite" -> raw.uppercase().takeIf(friendCode::matches)?.let(::FriendInvite)
                "trip-invite" -> raw.uppercase().filter { !it.isWhitespace() && it != '-' }.takeIf(tripCode::matches)?.let(::TripInvite)
                else -> null
            }
        }
    }
}

/**
 * 링크로 받아 아직 열지 않은 초대. 로그인 전에 받았으면 로그인한 뒤에 연다.
 * 가입하는 동안 앱이 꺼져도 잊지 않게 기기에 저장해 둔다 (iOS DeepLinkCenter).
 */
@Singleton
class DeepLinkCenter @Inject constructor(@ApplicationContext private val context: Context) {
    private val prefs = context.getSharedPreferences("deep_links", Context.MODE_PRIVATE)

    private val _friendCode = MutableStateFlow(prefs.getString(FRIEND_KEY, null))
    val pendingFriendCode: StateFlow<String?> = _friendCode.asStateFlow()

    private val _tripInviteCode = MutableStateFlow(prefs.getString(TRIP_KEY, null))
    val pendingTripInviteCode: StateFlow<String?> = _tripInviteCode.asStateFlow()

    /** 링크면 받아 두고 true */
    fun receive(url: String): Boolean = when (val link = DeepLink.parse(url)) {
        is DeepLink.FriendInvite -> { setFriendCode(link.code); true }
        is DeepLink.TripInvite -> { setTripInviteCode(link.code); true }
        null -> false
    }

    fun setFriendCode(code: String?) {
        prefs.edit().apply { if (code == null) remove(FRIEND_KEY) else putString(FRIEND_KEY, code) }.apply()
        _friendCode.value = code
    }

    fun setTripInviteCode(code: String?) {
        prefs.edit().apply { if (code == null) remove(TRIP_KEY) else putString(TRIP_KEY, code) }.apply()
        _tripInviteCode.value = code
    }

    /** 설치하고 처음 열 때 한 번: 초대 페이지가 클립보드에 넣어 둔 여행·친구 초대 링크를 읽는다 (iOS checkClipboardOnFirstLaunch). 창에 포커스가 있을 때 부른다 */
    fun checkClipboardOnFirstLaunch() {
        if (prefs.getBoolean(CHECKED_CLIPBOARD_KEY, false)) return
        prefs.edit().putBoolean(CHECKED_CLIPBOARD_KEY, true).apply()
        if (_tripInviteCode.value != null || _friendCode.value != null) return
        val clipboard = context.getSystemService(android.content.ClipboardManager::class.java) ?: return
        val description = clipboard.primaryClipDescription ?: return
        if (!description.hasMimeType(android.content.ClipDescription.MIMETYPE_TEXT_PLAIN) &&
            !description.hasMimeType(android.content.ClipDescription.MIMETYPE_TEXT_URILIST)) return
        val text = runCatching { clipboard.primaryClip?.getItemAt(0)?.text?.toString()?.trim() }.getOrNull() ?: return
        receive(text)
    }

    private companion object {
        const val CHECKED_CLIPBOARD_KEY = "checkedInstallClipboard"
        const val FRIEND_KEY = "pendingFriendCode"
        const val TRIP_KEY = "pendingTripInviteCode"
    }
}
