package com.joonsby.travelmate.core.data

import com.joonsby.travelmate.core.model.PayoutDraft
import com.joonsby.travelmate.core.model.PayoutMethod
import com.joonsby.travelmate.core.network.ApiError
import com.joonsby.travelmate.core.network.PayoutApi
import com.joonsby.travelmate.core.network.apiCall
import javax.inject.Inject
import javax.inject.Singleton

/** 정산 받을 계좌 API. 실패는 모두 [ApiError] 로 던진다. */
@Singleton
class PayoutRepository @Inject constructor(private val api: PayoutApi) {
    suspend fun myPayout(): PayoutMethod = apiCall { api.myPayout() }
    suspend fun saveMyPayout(draft: PayoutDraft): PayoutMethod = apiCall { api.saveMyPayout(draft) }
    suspend fun tripPayouts(tripId: String): List<PayoutMethod> = apiCall { api.tripPayouts(tripId) }
}
