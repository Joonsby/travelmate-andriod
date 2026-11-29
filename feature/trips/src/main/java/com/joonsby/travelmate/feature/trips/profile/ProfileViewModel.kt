package com.joonsby.travelmate.feature.trips.profile

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.joonsby.travelmate.core.data.PayoutRepository
import com.joonsby.travelmate.core.data.SessionManager
import com.joonsby.travelmate.core.data.SessionState
import com.joonsby.travelmate.core.data.SocialRepository
import com.joonsby.travelmate.core.model.AuthUser
import com.joonsby.travelmate.core.model.PayoutMethod
import com.joonsby.travelmate.core.model.ProfileChange
import com.joonsby.travelmate.core.network.ApiError
import com.joonsby.travelmate.core.network.AuthApi
import com.joonsby.travelmate.core.network.apiCall
import com.joonsby.travelmate.feature.trips.userFacingMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 내 정보 탭의 상태와 동작 (iOS ProfileView + MyPayoutModel) */
@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val session: SessionManager,
    private val social: SocialRepository,
    private val payouts: PayoutRepository,
    private val authApi: AuthApi,
) : ViewModel() {
    /** 로그인한 내 정보 (로그아웃 상태면 null) */
    val user: StateFlow<AuthUser?> = session.state
        .map { (it as? SessionState.SignedIn)?.user }
        .stateIn(viewModelScope, SharingStarted.Eagerly, (session.state.value as? SessionState.SignedIn)?.user)

    var payout by mutableStateOf<PayoutMethod?>(null)
        private set
    var payoutLoaded by mutableStateOf(false)
        private set
    var friendCode by mutableStateOf<String?>(null)
        private set
    var isUploadingPhoto by mutableStateOf(false)
        private set
    var isLoadingPhoto by mutableStateOf(false)
        private set
    var photoError by mutableStateOf<String?>(null)
        private set

    /** 자르기·확대 편집 중인 사진 (앨범에서 고른 사진, 또는 지금 프로필 사진) */
    var editingPhoto by mutableStateOf<Bitmap?>(null)
        private set

    init {
        viewModelScope.launch { refreshProfile() }
        viewModelScope.launch { loadFriendCode() }
        viewModelScope.launch { loadPayout() }
    }

    /** 프로필·정산 계좌를 다시 불러온다 (당겨서 새로고침, 앱으로 돌아왔을 때) */
    suspend fun refresh() {
        refreshProfile()
        loadPayout()
    }

    private suspend fun refreshProfile() {
        if (session.state.value !is SessionState.SignedIn) return
        try {
            session.replaceUser(apiCall { authApi.me() })
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // 못 받아도 지금 정보를 그대로 보여 준다.
        }
    }

    suspend fun loadPayout() {
        try {
            payout = payouts.myPayout()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
        payoutLoaded = true
    }

    /** 내 친구 코드 (한 번 받아 두면 다시 받지 않는다. 실패하면 코드 칸 없이 보여 준다) */
    suspend fun loadFriendCode() {
        if (friendCode != null) return
        try {
            friendCode = social.overview().code
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }

    fun clearPhotoError() {
        photoError = null
    }

    /** 앨범에서 고른 사진을 편집 화면에 연다 */
    fun startEditing(bitmap: Bitmap) {
        photoError = null
        editingPhoto = bitmap
    }

    fun stopEditing() {
        editingPhoto = null
    }

    /** 앨범 사진을 읽지 못했을 때 */
    fun showPhotoError(message: String) {
        photoError = message
    }

    /** 지금 프로필 사진을 받아 자르기·확대 화면을 연다. (올린 사진 안에서 다시 맞춘다) */
    fun editCurrentPhoto(context: Context) {
        val url = user.value?.profileImageUrl ?: return
        if (isLoadingPhoto) return
        viewModelScope.launch {
            isLoadingPhoto = true
            photoError = null
            try {
                editingPhoto = ProfilePhotoLoader.fromUrl(context, url)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                photoError = "프로필 사진을 불러오지 못했어요. 잠시 후 다시 시도해 주세요."
            } finally {
                isLoadingPhoto = false
            }
        }
    }

    /** 프로필 사진 바꾸기(잘라 낸 JPEG) / 지우기(null) */
    fun savePhoto(jpeg: ByteArray?) {
        viewModelScope.launch {
            isUploadingPhoto = true
            photoError = null
            try {
                social.setProfileImage(jpeg)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                photoError = userFacingMessage(e, "프로필 사진을 바꾸지 못했어요.")
            } finally {
                isUploadingPhoto = false
            }
        }
    }
}

/** 닉네임·이메일·상태 메시지 수정 화면의 상태와 저장 (iOS ProfileFieldEditView) */
@HiltViewModel
class ProfileFieldEditViewModel @Inject constructor(
    private val session: SessionManager,
    private val social: SocialRepository,
) : ViewModel() {
    val user: AuthUser? get() = (session.state.value as? SessionState.SignedIn)?.user

    var isSaving by mutableStateOf(false)
        private set
    var errorMessage by mutableStateOf<String?>(null)
        private set
    var serverFieldError by mutableStateOf<String?>(null)
        private set

    fun clearServerFieldError() {
        serverFieldError = null
    }

    fun save(field: ProfileField, change: ProfileChange, onSaved: () -> Unit) {
        if (isSaving) return
        viewModelScope.launch {
            isSaving = true
            errorMessage = null
            try {
                social.updateProfile(change)
                onSaved()
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiError.Server) {
                serverFieldError = e.fieldErrors[field.serverKey]
                if (serverFieldError == null) errorMessage = e.serverMessage ?: e.userMessage
            } catch (e: ApiError) {
                errorMessage = e.userMessage
            } catch (_: Exception) {
                errorMessage = "저장하지 못했습니다. 잠시 후 다시 시도해 주세요."
            } finally {
                isSaving = false
            }
        }
    }
}
