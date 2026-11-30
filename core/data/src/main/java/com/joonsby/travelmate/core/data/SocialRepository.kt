package com.joonsby.travelmate.core.data

import com.joonsby.travelmate.core.model.BlockedUser
import com.joonsby.travelmate.core.model.Friend
import com.joonsby.travelmate.core.model.FriendLinkClaim
import com.joonsby.travelmate.core.model.FriendOverview
import com.joonsby.travelmate.core.model.ProfileChange
import com.joonsby.travelmate.core.model.ReportReason
import com.joonsby.travelmate.core.model.ReportTarget
import com.joonsby.travelmate.core.network.ApiConfig
import com.joonsby.travelmate.core.network.FriendCodeBody
import com.joonsby.travelmate.core.network.ReportBody
import com.joonsby.travelmate.core.network.SocialApi
import com.joonsby.travelmate.core.network.apiCall
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import javax.inject.Inject
import javax.inject.Singleton

/** 친구·신고·차단·내 프로필 */
@Singleton
class SocialRepository @Inject constructor(
    private val api: SocialApi,
    private val config: ApiConfig,
    private val session: SessionManager,
) {
    private val _blockListChanged = MutableSharedFlow<Unit>(extraBufferCapacity = 4)

    /** 차단 목록이 바뀌었다 (채팅·친구 화면이 다시 불러온다) */
    val blockListChanged: SharedFlow<Unit> = _blockListChanged.asSharedFlow()

    private val _friendsChanged = MutableSharedFlow<Unit>(extraBufferCapacity = 4)

    /** 친구 목록·요청이 바뀌었다 (탭 배지가 다시 센다) */
    val friendsChanged: SharedFlow<Unit> = _friendsChanged.asSharedFlow()

    private fun Friend.absolute() = copy(profileImageUrl = config.resolve(profileImageUrl))

    // 친구

    suspend fun overview(): FriendOverview = apiCall {
        val o = api.friends()
        o.copy(
            friends = o.friends.map { it.absolute() },
            incoming = o.incoming.map { it.copy(user = it.user.absolute()) },
            outgoing = o.outgoing.map { it.copy(user = it.user.absolute()) },
        )
    }

    suspend fun sendRequest(code: String) = mutate { api.sendRequest(FriendCodeBody(code)).requireSuccess() }
    suspend fun accept(requestId: String) = mutate { api.accept(requestId).requireSuccess() }
    suspend fun removeRequest(requestId: String) = mutate { api.removeRequest(requestId).requireSuccess() }
    suspend fun removeFriend(userId: String) = mutate { api.removeFriend(userId).requireSuccess() }
    suspend fun setFavorite(userId: String, favorite: Boolean) =
        apiCall { (if (favorite) api.addFavorite(userId) else api.removeFavorite(userId)).requireSuccess() }

    suspend fun claimFriendLink(code: String): FriendLinkClaim =
        mutate { api.claimInviteLink(code).let { it.copy(user = it.user.absolute()) } }

    private suspend fun <T> mutate(block: suspend () -> T): T = apiCall(block).also { _friendsChanged.tryEmit(Unit) }

    // 신고·차단

    suspend fun report(target: ReportTarget, reason: ReportReason, detail: String?) {
        val trimmed = detail?.trim()?.takeIf { it.isNotEmpty() }
        val body = when (target) {
            is ReportTarget.Message -> ReportBody(messageId = target.id, reason = reason.serverName, detail = trimmed)
            is ReportTarget.User -> ReportBody(userId = target.user.id, reason = reason.serverName, detail = trimmed)
        }
        apiCall { api.report(body) }
    }

    suspend fun blockedUsers(): List<BlockedUser> = apiCall { api.blockedUsers().map { it.copy(profileImageUrl = config.resolve(it.profileImageUrl)) } }

    suspend fun block(userId: String) {
        apiCall { api.block(userId).requireSuccess() }
        _blockListChanged.tryEmit(Unit)
        _friendsChanged.tryEmit(Unit)
    }

    suspend fun unblock(userId: String) {
        apiCall { api.unblock(userId).requireSuccess() }
        _blockListChanged.tryEmit(Unit)
        _friendsChanged.tryEmit(Unit)
    }

    // 내 프로필 (성공하면 화면의 회원 정보도 바로 바꾼다)

    suspend fun updateProfile(change: ProfileChange) {
        val body = buildJsonObject {
            when (change) {
                is ProfileChange.Nickname -> put("nickname", JsonPrimitive(change.value))
                is ProfileChange.Email -> put("email", change.value?.let(::JsonPrimitive) ?: JsonNull)
                is ProfileChange.StatusMessage -> put("statusMessage", change.value?.let(::JsonPrimitive) ?: JsonNull)
            }
        }
        session.replaceUser(apiCall { api.updateProfile(body) })
    }

    /** 프로필 사진 바꾸기(JPEG) / 지우기(null) */
    suspend fun setProfileImage(jpeg: ByteArray?) {
        val user = apiCall {
            if (jpeg != null) api.setProfileImage(jpeg.toRequestBody("image/jpeg".toMediaType())) else api.clearProfileImage()
        }
        session.replaceUser(user)
    }

    // 알림 설정·알림함

    /** 알림 설정의 «앱 아이콘에 숫자 표시» (설정을 받거나 저장할 때 맞춘다) */
    val showsIconBadge = kotlinx.coroutines.flow.MutableStateFlow(true)
    suspend fun notificationSettings() = apiCall { api.notificationSettings() }.also { showsIconBadge.value = it.badge }
    suspend fun saveNotificationSettings(settings: com.joonsby.travelmate.core.model.NotificationSettings) =
        apiCall { api.saveNotificationSettings(settings) }.also { showsIconBadge.value = it.badge }
    suspend fun inbox() = apiCall { api.inbox() }.let { page ->
        page.copy(notifications = page.notifications.map { n -> n.copy(actor = n.actor?.let { it.copy(profileImageUrl = config.resolve(it.profileImageUrl)) }) })
    }
    suspend fun markInboxRead(id: String) = apiCall { api.markInboxRead(id) }.unreadCount
    suspend fun markInboxAllRead() = apiCall { api.markInboxAllRead() }.unreadCount
    suspend fun deleteInbox(id: String) = apiCall { api.deleteInbox(id) }.unreadCount
}
