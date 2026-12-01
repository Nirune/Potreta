package com.nirune.potreta

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import com.nirune.potreta.camera.CameraScreen
import com.nirune.potreta.camera.CameraViewModel
import com.nirune.potreta.presentation.ui.AppTheme
import com.nirune.potreta.presentation.ui.AppearanceScreen
import com.nirune.potreta.presentation.ui.StampScreen
import com.nirune.potreta.presentation.ui.ThemeMode
import com.nirune.potreta.presentation.ui.StampelTheme
import com.nirune.potreta.presentation.viewmodel.StampViewModel

class MainActivity : ComponentActivity() {

    private val galleryViewModel: StampViewModel by viewModels()
    private val cameraViewModel: CameraViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            var themeMode by remember { mutableStateOf(ThemeMode.load(applicationContext)) }
            var appTheme by remember { mutableStateOf(AppTheme.load(applicationContext)) }
            val dark = when (themeMode) {
                ThemeMode.AUTO -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            WindowCompat.getInsetsController(window, window.decorView).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
            StampelTheme(darkTheme = dark, appTheme = appTheme) {
                var mode by rememberSaveable { mutableStateOf(MODE_GALLERY) }
                var showAppearance by rememberSaveable { mutableStateOf(false) }
                if (showAppearance) {
                    AppearanceScreen(
                        themeMode = themeMode,
                        onThemeModeChange = { selected ->
                            themeMode = selected
                            ThemeMode.save(applicationContext, selected)
                        },
                        appTheme = appTheme,
                        onAppThemeChange = { selected ->
                            appTheme = selected
                            AppTheme.save(applicationContext, selected)
                        },
                        onBack = { showAppearance = false }
                    )
                    return@StampelTheme
                }
                when (mode) {
                    MODE_CAMERA -> CameraScreen(
                        viewModel = cameraViewModel,
                        onOpenGallery = { mode = MODE_GALLERY }
                    )

                    else -> StampScreen(
                        viewModel = galleryViewModel,
                        onOpenCamera = { mode = MODE_CAMERA },
                        onOpenSettings = { showAppearance = true }
                    )
                }
            }
        }
    }

    private companion object {
        const val MODE_GALLERY = "gallery"
        const val MODE_CAMERA = "camera"
    }
}