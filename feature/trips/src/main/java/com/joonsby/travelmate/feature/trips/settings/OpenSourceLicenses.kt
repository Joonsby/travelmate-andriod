package com.joonsby.travelmate.feature.trips.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTheme

/** 앱에 들어간 오픈소스 한 줄. text 가 있으면 앱 안에서 라이선스 전문을 보여 준다 (MIT 등). */
internal data class OpenSourceLibrary(val name: String, val license: String, val url: String, val text: String? = null)

internal object OpenSourceLicenses {
    private const val APACHE = "Apache License 2.0"

    private val mitText = """
        MIT License

        Copyright (c) Microsoft Corporation.

        Permission is hereby granted, free of charge, to any person obtaining a copy of this software and associated documentation files (the "Software"), to deal in the Software without restriction, including without limitation the rights to use, copy, modify, merge, publish, distribute, sublicense, and/or sell copies of the Software, and to permit persons to whom the Software is furnished to do so, subject to the following conditions:

        The above copyright notice and this permission notice shall be included in all copies or substantial portions of the Software.

        THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
    """.trimIndent()

    private val notoText = """
        Noto Emoji Animation
        Copyright Google LLC

        Creative Commons Attribution 4.0 International (CC BY 4.0)
        https://creativecommons.org/licenses/by/4.0/

        TravelMate 는 원본 Lottie 애니메이션 파일을 고치지 않고 그대로 보여 줍니다.
    """.trimIndent()

    /** Android 앱이 실제로 쓰는 것 (iOS 목록과 라이브러리가 다르다) */
    val libraries: List<OpenSourceLibrary> = listOf(
        OpenSourceLibrary("Android Jetpack (Compose · Navigation · Lifecycle · DataStore · Credentials)", APACHE, "https://github.com/androidx/androidx"),
        OpenSourceLibrary("Coil", APACHE, "https://github.com/coil-kt/coil"),
        OpenSourceLibrary("Dagger Hilt", APACHE, "https://github.com/google/dagger"),
        OpenSourceLibrary("Fluent Emoji (이모티콘)", "MIT License · © Microsoft Corporation", "https://github.com/microsoft/fluentui-emoji", mitText),
        OpenSourceLibrary("Google Identity Services (googleid)", APACHE, "https://developers.google.com/identity"),
        OpenSourceLibrary("Google Maps Compose", APACHE, "https://github.com/googlemaps/android-maps-compose"),
        OpenSourceLibrary("Kakao SDK for Android", APACHE, "https://github.com/kakao/kakao-android-sdk"),
        OpenSourceLibrary("Kotlin", APACHE, "https://github.com/JetBrains/kotlin"),
        OpenSourceLibrary("kotlinx.coroutines", APACHE, "https://github.com/Kotlin/kotlinx.coroutines"),
        OpenSourceLibrary("kotlinx.serialization", APACHE, "https://github.com/Kotlin/kotlinx.serialization"),
        OpenSourceLibrary("LiveKit Android SDK", APACHE, "https://github.com/livekit/client-sdk-android"),
        OpenSourceLibrary("Lottie for Android", APACHE, "https://github.com/airbnb/lottie-android"),
        OpenSourceLibrary("Noto Emoji Animation (움직이는 이모티콘)", "CC BY 4.0 · © Google", "https://googlefonts.github.io/noto-emoji-animation/", notoText),
        OpenSourceLibrary("OkHttp", APACHE, "https://github.com/square/okhttp"),
        OpenSourceLibrary("Pretendard", "SIL Open Font License 1.1", "https://github.com/orioncactus/pretendard"),
        OpenSourceLibrary("Retrofit", APACHE, "https://github.com/square/retrofit"),
        OpenSourceLibrary("WebRTC (LiveKit 빌드)", "BSD 3-Clause License", "https://github.com/livekit/webrtc-android"),
    )
}

/** 오픈소스 라이선스 목록. 전문이 있는 줄은 onOpenText, 나머지는 브라우저로 연다. */
@Composable
internal fun OpenSourceLicensesScreen(onBack: () -> Unit, onOpenText: (OpenSourceLibrary) -> Unit) {
    val context = LocalContext.current
    SettingsScaffold("오픈소스 라이선스", onBack) {
        SettingsSection(rows = OpenSourceLicenses.libraries.map { library ->
            @Composable {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 52.dp)
                        .clickable(role = Role.Button) {
                            if (library.text != null) onOpenText(library) else openUrl(context, library.url)
                        }
                        .padding(horizontal = TMSpacing.md, vertical = TMSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(library.name, style = TMTheme.type.body, color = TMTheme.colors.textPrimary)
                        Text(library.license, style = TMTheme.type.caption, color = TMTheme.colors.textSecondary)
                    }
                    if (library.text != null) Icon(Icons.Rounded.ChevronRight, null, tint = TMTheme.colors.textTertiary)
                }
            }
        })
    }
}

/** 라이선스 전문 */
@Composable
internal fun LicenseTextScreen(library: OpenSourceLibrary, onBack: () -> Unit) {
    val context = LocalContext.current
    SettingsScaffold(library.name, onBack) {
        Column(verticalArrangement = Arrangement.spacedBy(TMSpacing.md)) {
            Text(
                library.url, style = TMTheme.type.footnote, color = TMTheme.colors.brand,
                modifier = Modifier.clickable(role = Role.Button) { openUrl(context, library.url) },
            )
            SelectionContainer {
                Text(library.text.orEmpty(), style = TMTheme.type.footnote, color = TMTheme.colors.textPrimary)
            }
        }
    }
}
