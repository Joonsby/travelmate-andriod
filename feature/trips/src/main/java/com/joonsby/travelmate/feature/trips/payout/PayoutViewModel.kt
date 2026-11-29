package com.joonsby.travelmate.feature.trips.payout

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.joonsby.travelmate.core.data.PayoutRepository
import com.joonsby.travelmate.core.model.BankDirectory
import com.joonsby.travelmate.core.model.PayoutDraft
import com.joonsby.travelmate.feature.trips.userFacingMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 계좌 등록 시트의 상태와 동작 (iOS PayoutSettingsView) */
@HiltViewModel
class PayoutViewModel @Inject constructor(private val repository: PayoutRepository) : ViewModel() {
    var draft by mutableStateOf(PayoutDraft.Empty)
        private set
    var hasLoaded by mutableStateOf(false)
        private set
    var isSaving by mutableStateOf(false)
        private set
    var errorMessage by mutableStateOf<String?>(null)
        private set

    /** 붙여 넣은 글에서 은행과 번호를 찾았을 때 보여 주는 안내 */
    var pasteNotice by mutableStateOf<String?>(null)
        private set

    /** 계좌번호 칸에 보이는 글 (하이픈으로 나눈 모양). draft 에는 숫자만 담는다. */
    var accountInput by mutableStateOf(TextFieldValue(""))
        private set

    val accountIsValid: Boolean get() = draft.accountNumber.length in BankDirectory.accountDigits
    val canSave: Boolean
        get() = hasLoaded && !isSaving && draft.bankName.isNotBlank() && accountIsValid && draft.accountHolder.isNotBlank()

    /** 계좌번호로 추천하는 은행 (은행을 아직 고르지 않았을 때만) */
    val suggestedBanks: List<String>
        get() = if (draft.bankName.isEmpty()) BankDirectory.suggestedBanks(draft.accountNumber) else emptyList()

    init {
        viewModelScope.launch { load() }
    }

    private suspend fun load() {
        if (hasLoaded) return
        try {
            val payout = repository.myPayout()
            draft = PayoutDraft(
                tossId = payout.tossId.orEmpty(),
                kakaoPayLink = payout.kakaoPayLink.orEmpty(),
                // 예전에 직접 입력한 은행 이름은 목록의 이름으로 맞춘다.
                bankName = payout.bankName?.let { BankDirectory.canonicalName(it) ?: it }.orEmpty(),
                // 예전에 - 를 넣어 저장한 계좌번호도 숫자만으로 맞춘다.
                accountNumber = BankDirectory.digits(payout.accountNumber.orEmpty()),
                accountHolder = payout.accountHolder.orEmpty(),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // 불러오지 못하면 빈 칸으로 시작한다. (iOS 와 같음)
        }
        syncAccountInput()
        hasLoaded = true
    }

    /** 칸의 글을 은행별 나눈 모양으로 맞추고 커서를 끝에 둔다. */
    private fun syncAccountInput() {
        val formatted = BankDirectory.displayNumber(draft.accountNumber, draft.bankName, partial = true)
        if (accountInput.text != formatted || accountInput.selection != TextRange(formatted.length)) {
            accountInput = TextFieldValue(formatted, TextRange(formatted.length))
        }
    }

    /** 계좌번호 칸 입력: 은행 이름이 섞이면 붙여 넣은 글로 보고 은행·번호를 함께 채운다. 아니면 숫자만 남긴다. */
    fun onAccountInput(value: TextFieldValue) {
        val text = value.text
        // 글자는 그대로이고 커서만 옮긴 경우
        if (text == accountInput.text) {
            accountInput = value
            return
        }
        val max = BankDirectory.accountDigits.last
        if (text.any { it.isLetter() }) {
            val pasted = BankDirectory.parsePasted(text)
            if (pasted.bank != null && pasted.bank in BankDirectory.allNames) draft = draft.copy(bankName = pasted.bank!!)
            draft = draft.copy(accountNumber = pasted.number.orEmpty().take(max))
            pasteNotice = when {
                pasted.bank != null && pasted.number != null -> "붙여 넣은 글에서 은행과 계좌번호를 찾았어요"
                pasted.number != null -> "붙여 넣은 글에서 계좌번호를 찾았어요"
                else -> null
            }
        } else {
            val digits = BankDirectory.digits(text).take(max)
            // 여러 자리가 한꺼번에 들어오면(붙여 넣기) 안내를 지우지 않는다.
            val old = draft.accountNumber.length
            if (digits.length < old || digits.length == old + 1) pasteNotice = null
            draft = draft.copy(accountNumber = digits)
        }
        syncAccountInput()
    }

    fun clearAccount() {
        draft = draft.copy(accountNumber = "")
        pasteNotice = null
        syncAccountInput()
    }

    fun selectBank(name: String) {
        draft = draft.copy(bankName = name)
        syncAccountInput()
    }

    fun onHolderChange(value: String) {
        draft = draft.copy(accountHolder = value)
    }

    /** 저장에 성공하면 onSuccess 를 부른다. */
    fun save(onSuccess: () -> Unit) {
        if (!canSave) return
        isSaving = true
        errorMessage = null
        val toSave = draft
        viewModelScope.launch {
            try {
                repository.saveMyPayout(toSave)
                onSuccess()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errorMessage = userFacingMessage(e, "저장하지 못했어요. 잠시 후 다시 시도해 주세요.")
            } finally {
                isSaving = false
            }
        }
    }
}
