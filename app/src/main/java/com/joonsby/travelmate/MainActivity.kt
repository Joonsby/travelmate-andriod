package com.joonsby.travelmate

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.joonsby.travelmate.core.data.Appearance
import com.joonsby.travelmate.core.designsystem.TravelMateTheme
import com.joonsby.travelmate.update.AppUpdatePrompt
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val viewModel: RootViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // 화면 모드 변경 등으로 다시 만들어질 때는 같은 링크·알림을 또 처리하지 않는다.
        if (savedInstanceState == null) handleIntent(intent)
        setContent {
            val appearance by viewModel.appearance.collectAsStateWithLifecycle()
            val dark = when (appearance) {
                Appearance.System -> isSystemInDarkTheme()
                Appearance.Light -> false
                Appearance.Dark -> true
            }
            TravelMateTheme(darkTheme = dark) {
                Box {
                    RootScreen(viewModel)
                    // 업데이트 안내 (서버가 알려 준 최소·최신 버전과 비교)
                    AppUpdatePrompt(viewModel.updates)
                }
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // 클립보드는 창에 포커스가 있어야 읽힌다
        if (hasFocus) viewModel.deepLinks.checkClipboardOnFirstLaunch()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    /** 초대 링크(https·travelmate://)는 받아 두고, 알림을 눌러 열었으면 그 화면을 연다. 로그인 전이면 로그인한 뒤에 연다. */
    private fun handleIntent(intent: Intent?) {
        intent ?: return
        val data = intent.data
        if (intent.action == Intent.ACTION_VIEW && data != null) {
            viewModel.deepLinks.receive(data.toString())
            return
        }
        viewModel.push.receiveTap(intent.extras)
    }
}
