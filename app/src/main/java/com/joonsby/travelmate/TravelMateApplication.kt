package com.joonsby.travelmate

import android.app.Application
import android.os.Handler
import android.os.Looper
import com.joonsby.travelmate.core.data.AppLifecycle
import com.joonsby.travelmate.core.network.ApiConfig
import com.joonsby.travelmate.feature.auth.AuthConfig
import com.joonsby.travelmate.feature.trips.TripFeatureConfig
import com.joonsby.travelmate.feature.trips.detail.warmTravelMaps
import com.kakao.sdk.common.KakaoSdk
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.HiltAndroidApp
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject
import javax.inject.Singleton

@HiltAndroidApp
class TravelMateApplication : Application() {
    @Inject lateinit var appLifecycle: AppLifecycle
    @Inject lateinit var push: com.joonsby.travelmate.push.PushManager

    override fun onCreate() {
        super.onCreate()
        KakaoSdk.init(this, BuildConfig.KAKAO_NATIVE_APP_KEY)
        // 로그인 상태·앱 앞/뒤 전환에 맞춰 실시간 연결을 켜고 끈다.
        appLifecycle.install()
        // 푸시 (Firebase 키가 있을 때만 켜진다)
        push.install()
        if (BuildConfig.MAPS_ENABLED) {
            Handler(Looper.getMainLooper()).postDelayed({ warmTravelMaps(this) }, 1_500L)
        }
    }
}

/** BuildConfig 값으로 만드는 설정 (서버 주소, 로그인 클라이언트 ID) */
@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides @Singleton
    fun apiConfig() = ApiConfig(BuildConfig.API_BASE_URL)

    @Provides @Singleton
    fun authConfig() = AuthConfig(googleWebClientId = BuildConfig.GOOGLE_WEB_CLIENT_ID)

    @Provides @Singleton
    fun tripFeatureConfig() = TripFeatureConfig(mapsEnabled = BuildConfig.MAPS_ENABLED, showsDeveloperHints = BuildConfig.DEBUG)
}
