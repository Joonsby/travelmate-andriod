# kotlinx.serialization 은 자체 규칙을 라이브러리에 담고 있다.
# 카카오 SDK (공식 안내 규칙)
-keep class com.kakao.sdk.**.model.* { <fields>; }
-keep class * extends com.google.gson.TypeAdapter
-keep interface com.kakao.sdk.**.*Api
# Credential Manager (Google 로그인)
-if class androidx.credentials.CredentialManager
-keep class androidx.credentials.playservices.** { *; }
# 화면 이동 경로 인자로 쓰는 enum 은 Navigation 이 클래스 이름으로 찾는다 (예: ProfileField)
-keepnames enum com.joonsby.travelmate.**
