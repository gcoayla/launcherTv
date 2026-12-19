package com.auratv.launcher

import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.auratv.launcher.model.WallpaperThemes
import com.auratv.launcher.ui.ActiveOverlay
import com.auratv.launcher.ui.LauncherViewModel
import com.auratv.launcher.ui.screens.LauncherHomeScreen
import com.auratv.launcher.ui.theme.AuraTvTheme

class MainActivity : ComponentActivity() {

    private val viewModel: LauncherViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    if (!viewModel.handleBackPress()) {
                        finish()
                    }
                }
            },
        )

        setContent {
            val state by viewModel.uiState.collectAsState()
            val theme = WallpaperThemes.byId(state.activeThemeId)

            AuraTvTheme(wallpaperTheme = theme) {
                LauncherHomeScreen(
                    state = state,
                    viewModel = viewModel,
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.setForegroundActive(true)
    }

    override fun onStop() {
        super.onStop()
        viewModel.setForegroundActive(false)
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        viewModel.onTrimMemory(level)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME) || intent.getBooleanExtra(EXTRA_RETURN_HOME, false)) {
            viewModel.setOverlay(ActiveOverlay.NONE)
        }
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        if (event?.isCanceled == true) {
            return false
        }
        if (viewModel.handleRemoteShortcutKey(keyCode)) {
            return true
        }
        return when (keyCode) {
            KeyEvent.KEYCODE_SEARCH -> {
                viewModel.setOverlay(ActiveOverlay.SEARCH)
                true
            }
            KeyEvent.KEYCODE_SETTINGS -> {
                viewModel.openSystemSettings()
                true
            }
            else -> super.onKeyUp(keyCode, event)
        }
    }

    companion object {
        const val EXTRA_RETURN_HOME = "com.auratv.launcher.EXTRA_RETURN_HOME"
    }
}
