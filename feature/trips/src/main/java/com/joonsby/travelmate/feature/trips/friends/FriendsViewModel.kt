package com.joonsby.travelmate.feature.trips.friends

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.joonsby.travelmate.core.data.SessionManager
import com.joonsby.travelmate.core.data.SessionState
import com.joonsby.travelmate.core.data.SocialRepository
import com.joonsby.travelmate.core.model.AuthUser
import com.joonsby.travelmate.core.model.FriendLinkClaim
import com.joonsby.travelmate.core.model.FriendOverview
import com.joonsby.travelmate.feature.trips.userFacingMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 친구 화면의 상태와 동작 (iOS FriendsViewModel) */
@HiltViewModel
class FriendsViewModel @Inject constructor(
    private val repository: SocialRepository,
    session: SessionManager,
    private val badge: FriendBadge,
) : ViewModel() {
    sealed interface Action {
        data object Send : Action
        data class Accept(val requestId: String) : Action
        data class RemoveRequest(val requestId: String) : Action
        data class RemoveFriend(val userId: String) : Action
        /** 즐겨찾기 추가(true) / 해제(false) */
        data class SetFavorite(val userId: String, val favorite: Boolean) : Action
    }

    var overview by mutableStateOf<FriendOverview?>(null)
        private set
    var isBusy by mutableStateOf(false)
        private set
    var errorMessage by mutableStateOf<String?>(null)
        private set

    /** 처리 결과 토스트 (예: "친구 요청을 보냈어요") */
    var toast by mutableStateOf<String?>(null)
    var codeInput by mutableStateOf("")
        private set

    /** 로그인한 나 */
    val user: StateFlow<AuthUser?> = session.state
        .map { (it as? SessionState.SignedIn)?.user }
        .stateIn(viewModelScope, SharingStarted.Eagerly, (session.state.value as? SessionState.SignedIn)?.user)

    init {
        // 신고·차단으로 차단 목록이 바뀌면 친구 목록을 다시 불러온다.
        viewModelScope.launch { repository.blockListChanged.collect { load() } }
    }

    val normalizedCode: String get() = codeInput.trim().uppercase()
    val canSend: Boolean get() = !isBusy && CodePattern.matches(normalizedCode)

    /** 공백·하이픈을 지우고 대문자 12자로 맞춘다. (예: "abcd-efgh-ijkl" 붙여넣기) */
    fun updateCode(value: String) {
        codeInput = sanitize(value)
    }

    suspend fun load() {
        if (isBusy) return
        isBusy = true
        errorMessage = null
        try {
            refresh()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            errorMessage = message(e)
        } finally {
            isBusy = false
        }
    }

    fun launch(action: Action) {
        viewModelScope.launch { perform(action) }
    }

    suspend fun perform(action: Action) {
        if (isBusy) return
        if (action is Action.Send && !canSend) return
        isBusy = true
        errorMessage = null
        val code = normalizedCode
        val favoriteName = (action as? Action.SetFavorite)?.let { a -> overview?.friends?.firstOrNull { it.id == a.userId }?.nickname }
        // 받은 요청을 지우면 거절, 보낸 요청을 지우면 취소다.
        val rejectsIncoming = (action as? Action.RemoveRequest)?.let { a -> overview?.incoming?.any { it.id == a.requestId } } ?: false
        // 즐겨찾기는 서버 응답을 기다리지 않고 바로 바꾼다. (실패하면 되돌린다)
        val previous = overview
        if (action is Action.SetFavorite) {
            overview = previous?.copy(friends = previous.friends.map { if (it.id == action.userId) it.copy(favorite = action.favorite) else it })
        }
        try {
            when (action) {
                Action.Send -> repository.sendRequest(code)
                is Action.Accept -> repository.accept(action.requestId)
                is Action.RemoveRequest -> repository.removeRequest(action.requestId)
                is Action.RemoveFriend -> repository.removeFriend(action.userId)
                is Action.SetFavorite -> repository.setFavorite(action.userId, action.favorite)
            }
            toast = when (action) {
                Action.Send -> {
                    codeInput = ""
                    "친구 요청을 보냈어요"
                }
                is Action.Accept -> "친구 요청을 수락했어요"
                is Action.RemoveRequest -> if (rejectsIncoming) "친구 요청을 거절했어요" else "친구 요청을 취소했어요"
                is Action.RemoveFriend -> "친구를 삭제했어요"
                is Action.SetFavorite -> {
                    val who = favoriteName?.let { "${it}님을 " }.orEmpty()
                    if (action.favorite) "${who}즐겨찾기에 추가했어요" else "${who}즐겨찾기에서 뺐어요"
                }
            }
            try {
                refresh()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                errorMessage = "처리는 완료했지만 목록을 갱신하지 못했습니다. 당겨서 새로고침해 주세요."
            }
        } catch (e: CancellationException) {
            if (action is Action.SetFavorite) overview = previous
            throw e
        } catch (e: Exception) {
            if (action is Action.SetFavorite) overview = previous
            errorMessage = message(e)
        } finally {
            isBusy = false
        }
    }

    /**
     * 친구 초대 링크로 들어옴: 링크를 보낸 사람의 친구 요청을 받는다. 이미 친구가 됐으면 토스트로 알리고 null.
     * 수락을 물어야 하면(requested) 그 결과를 돌려준다.
     */
    suspend fun claimInvite(code: String): FriendLinkClaim? {
        if (code == overview?.code) {
            toast = "내 친구 코드예요. 친구에게 링크를 보내 주세요."
            return null
        }
        try {
            val claim = repository.claimFriendLink(code)
            try {
                refresh()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
            when (claim.status) {
                "accepted" -> toast = "${claim.user.nickname}님과 친구가 됐어요"
                "friends" -> toast = "이미 ${claim.user.nickname}님과 친구예요"
                else -> return claim
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            errorMessage = message(e)
        }
        return null
    }

    private suspend fun refresh() {
        val fresh = repository.overview()
        overview = fresh
        badge.update(fresh)
    }

    private fun message(error: Throwable) = userFacingMessage(error, "친구 정보를 처리하지 못했습니다. 다시 시도해 주세요.")

    companion object {
        private val CodePattern = Regex("^[A-F0-9]{12}$")

        fun sanitize(value: String): String = value.uppercase().filter { !it.isWhitespace() && it != '-' }.take(12)

        /** "ABCDEF123456" → "ABCD EF12 3456" (표시용) */
        fun grouped(code: String): String = code.chunked(4).joinToString(" ")
    }
}
