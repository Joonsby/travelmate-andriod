import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

// 공개돼도 되는 값들 (클라이언트 ID·앱 키). 비밀값은 여기 두지 않는다.
val kakaoNativeAppKey = "8497a352c443adafdc49eba8e1317b13"
val googleWebClientId = "740283544468-k2q3sgeomh7rrh72olofdokl9rv52pd2.apps.googleusercontent.com"
// local.properties 의 travelmate.<이름> (또는 -Ptravelmate.<이름>=...) 을 읽는다. 없으면 ""
fun localProperty(name: String): String = providers.gradleProperty("travelmate.$name").orNull
    ?: rootProject.file("local.properties").takeIf { it.exists() }?.readLines()
        ?.firstOrNull { it.startsWith("travelmate.$name=") }?.substringAfter("=")?.trim()
    ?: ""
// 구글 지도 Android 키 (패키지명·SHA-1 로 제한해 발급). 저장소에 올리지 않고 local.properties 의 travelmate.mapsApiKey 나 -P 로 넣는다.
// 없으면 지도 자리에 "지도를 불러올 수 없어요" 를 보여 준다.
val mapsApiKey: String = localProperty("mapsApiKey")
// 푸시 알림 (FCM). google-services 플러그인 없이 앱에서 직접 초기화한다. 하나라도 비면 푸시를 끈다.
val firebaseProjectId = localProperty("firebase.projectId")
val firebaseAppId = localProperty("firebase.appId")
val firebaseApiKey = localProperty("firebase.apiKey")
val firebaseSenderId = localProperty("firebase.senderId")
// 로컬 서버로 시험할 때: ./gradlew installDebug -Ptravelmate.apiBaseUrl=http://10.0.2.2:3000/api
val apiBaseUrl = providers.gradleProperty("travelmate.apiBaseUrl")
    .getOrElse("https://api-travelmate.fit-plate.com/api")
// 출시 서명 (업로드 키). 저장소 밖 keystore.properties 에 storeFile·storePassword·keyAlias·keyPassword 를 둔다.
// 없으면 release 도 디버그 키로 서명한다 (기기 시험용. Play 에는 올라가지 않는다).
val keystoreProperties = Properties().apply {
    rootProject.file("keystore.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}
val hasUploadKey = listOf("storeFile", "storePassword", "keyAlias", "keyPassword").all { !keystoreProperties.getProperty(it).isNullOrBlank() }

android {
    namespace = "com.joonsby.travelmate"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.joonsby.travelmate"
        minSdk = 28
        targetSdk = 36
        versionCode = 3
        versionName = "0.1.1"

        buildConfigField("String", "API_BASE_URL", "\"$apiBaseUrl\"")
        buildConfigField("String", "KAKAO_NATIVE_APP_KEY", "\"$kakaoNativeAppKey\"")
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"$googleWebClientId\"")
        buildConfigField("Boolean", "MAPS_ENABLED", mapsApiKey.isNotEmpty().toString())
        buildConfigField("String", "FIREBASE_PROJECT_ID", "\"$firebaseProjectId\"")
        buildConfigField("String", "FIREBASE_APP_ID", "\"$firebaseAppId\"")
        buildConfigField("String", "FIREBASE_API_KEY", "\"$firebaseApiKey\"")
        buildConfigField("String", "FIREBASE_SENDER_ID", "\"$firebaseSenderId\"")
        manifestPlaceholders["kakaoScheme"] = "kakao$kakaoNativeAppKey"
        manifestPlaceholders["mapsApiKey"] = mapsApiKey
    }

    signingConfigs {
        if (hasUploadKey) create("upload") {
            storeFile = rootProject.file(keystoreProperties.getProperty("storeFile"))
            storePassword = keystoreProperties.getProperty("storePassword")
            keyAlias = keystoreProperties.getProperty("keyAlias")
            keyPassword = keystoreProperties.getProperty("keyPassword")
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.getByName(if (hasUploadKey) "upload" else "debug")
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
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)
    implementation(libs.androidx.lifecycle.process)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
}
