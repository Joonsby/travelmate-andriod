plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

// 공개돼도 되는 값들 (클라이언트 ID·앱 키). 비밀값은 여기 두지 않는다.
val kakaoNativeAppKey = "8497a352c443adafdc49eba8e1317b13"
val googleWebClientId = "740283544468-k2q3sgeomh7rrh72olofdokl9rv52pd2.apps.googleusercontent.com"
// 구글 지도 Android 키 (패키지명·SHA-1 로 제한해 발급). 저장소에 올리지 않고 local.properties 의 travelmate.mapsApiKey 나 -P 로 넣는다.
// 없으면 지도 자리에 "지도를 불러올 수 없어요" 를 보여 준다.
val mapsApiKey: String = providers.gradleProperty("travelmate.mapsApiKey").orNull
    ?: rootProject.file("local.properties").takeIf { it.exists() }?.readLines()
        ?.firstOrNull { it.startsWith("travelmate.mapsApiKey=") }?.substringAfter("=")?.trim()
    ?: ""
// 로컬 서버로 시험할 때: ./gradlew installDebug -Ptravelmate.apiBaseUrl=http://10.0.2.2:3000/api
val apiBaseUrl = providers.gradleProperty("travelmate.apiBaseUrl")
    .getOrElse("https://api-travelmate.fit-plate.com/api")

android {
    namespace = "com.joonsby.travelmate"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.joonsby.travelmate"
        minSdk = 28
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"

        buildConfigField("String", "API_BASE_URL", "\"$apiBaseUrl\"")
        buildConfigField("String", "KAKAO_NATIVE_APP_KEY", "\"$kakaoNativeAppKey\"")
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"$googleWebClientId\"")
        buildConfigField("Boolean", "MAPS_ENABLED", mapsApiKey.isNotEmpty().toString())
        manifestPlaceholders["kakaoScheme"] = "kakao$kakaoNativeAppKey"
        manifestPlaceholders["mapsApiKey"] = mapsApiKey
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(project(":core:data"))
    implementation(project(":core:designsystem"))
    implementation(project(":feature:auth"))
    implementation(project(":feature:trips"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.kakao.user)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
}
