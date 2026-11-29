# CLAUDE.md — travelmate-android

여행짜자 Android 앱 (Kotlin · Jetpack Compose). 계획과 진행 기록은 `docs/ANDROID_PLAN.md`, `docs/PHASE*.md`.
사용자에게 하는 설명은 한국어로 쓴다.

## 실기기 자동 설치 (2026-11-27 사용자 지시)

**개발 작업을 끝낼 때마다 무선 ADB 로 연결된 실기기에 최신 Debug 빌드를 설치하고 실행한다.**

```bash
A=/c/Users/flame/AppData/Local/Android/Sdk/platform-tools/adb.exe
$A devices -l                         # 실기기(에뮬레이터 아님)의 serial 확인
./gradlew :app:assembleDebug          # 운영 서버(https://api-travelmate.fit-plate.com/api) 를 보는 빌드
$A -s <serial> install -r app/build/outputs/apk/debug/app-debug.apk
$A -s <serial> shell monkey -p com.joonsby.travelmate -c android.intent.category.LAUNCHER 1
```

- **`install -r` 만 쓴다.** 앱을 지우고 다시 깔거나(`uninstall`), `pm clear`·`-g` 처럼 앱 데이터를 지우는 명령은 쓰지 않는다 (로그인·설정 유지)
- 에뮬레이터와 실기기가 함께 붙어 있으므로 **항상 `-s <serial>` 로 실기기를 지정**한다
- 실기기에는 **로컬 서버 주소(`-Ptravelmate.apiBaseUrl=http://10.0.2.2...`)로 빌드한 APK 를 깔지 않는다.** 10.0.2.2 는 에뮬레이터에서만 PC 를 가리킨다
- 기기가 목록에 없으면(무선 연결이 끊김) 설치를 건너뛰고 그 사실을 보고한다. 페어링 포트와 연결 포트는 다르다 — 다시 붙일 때는 휴대폰 «무선 디버깅» 화면의 **IP 주소 및 포트**로 `adb connect` 한다
- 설치나 실행이 실패하면 Logcat 으로 원인을 찾는다:
  `$A -s <serial> logcat -d -t 300 *:E AndroidRuntime:E com.joonsby.travelmate:V`
- 서명 충돌(`INSTALL_FAILED_UPDATE_INCOMPATIBLE`)이면 지우고 다시 깔지 말고 사용자에게 알린다 (지우면 앱 데이터가 사라진다)
