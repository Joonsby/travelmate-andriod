package com.joonsby.travelmate.core.network

import com.joonsby.travelmate.core.model.PayoutDraft
import com.joonsby.travelmate.core.model.PayoutMethod
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PUT
import retrofit2.http.Path

/** 정산 받을 계좌 (`/api/me/payout`, `/api/trips/{id}/payout-methods`) */
interface PayoutApi {
    /** 내 계좌. 등록하지 않았으면 값이 모두 null 인 객체 */
    @GET("me/payout") suspend fun myPayout(): PayoutMethod

    /** 내 계좌 저장. 빈 값은 지운다 */
    @PUT("me/payout") suspend fun saveMyPayout(@Body draft: PayoutDraft): PayoutMethod

    /** 여행 멤버들의 계좌 (등록한 사람만) */
    @GET("trips/{id}/payout-methods") suspend fun tripPayouts(@Path("id") tripId: String): List<PayoutMethod>
}
