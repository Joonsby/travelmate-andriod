package com.joonsby.travelmate.core.network

import kotlinx.serialization.Serializable
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path

/** 푸시 알림 받을 기기 등록 */
interface DeviceApi {
    @POST("me/devices") suspend fun registerDevice(@Body body: DeviceBody): Response<Unit>

    /** 로그아웃 직전 토큰으로 지운다 (기기에서는 이미 토큰을 지운 뒤라 직접 붙인다). token 은 URL 인코딩해서 넘긴다 */
    @DELETE("me/devices/{token}")
    suspend fun unregisterDevice(@Path("token", encoded = true) encodedToken: String, @Header("Authorization") authorization: String): Response<Unit>
}

/** 업데이트 안내 설정. 토큰·오프라인 저장 없이 기본 클라이언트로 부른다 (오프라인 표시에 끼어들지 않게) */
interface AppConfigApi {
    @GET("app-config") suspend fun appConfig(): AppConfig
}

@Serializable
data class DeviceBody(val token: String, val platform: String)  // 기본값을 두면 직렬화에서 빠진다 (encodeDefaults=false)

/** GET /api/app-config. android 가 없으면 안내하지 않는다 */
@Serializable
data class AppConfig(val android: Platform? = null) {
    @Serializable
    data class Platform(
        val minimumVersion: String,
        val latestVersion: String,
        val message: String? = null,
        val storeUrl: String? = null,
    )
}
