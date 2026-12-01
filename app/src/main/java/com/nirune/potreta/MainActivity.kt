package com.nirune.potreta

import android.content.Context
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
import com.nirune.potreta.presentation.ui.SettingsHost
import com.nirune.potreta.presentation.ui.StampScreen
import com.nirune.potreta.presentation.ui.ThemeMode
import com.nirune.potreta.presentation.ui.StampelTheme
import com.nirune.potreta.presentation.viewmodel.StampViewModel
import com.nirune.potreta.stamp.AppSettings
import com.nirune.potreta.stamp.LocaleContext

class MainActivity : ComponentActivity() {

    private val galleryViewModel: StampViewModel by viewModels()
    private val cameraViewModel: CameraViewModel by viewModels()

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleContext.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppSettings.init(applicationContext)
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
                var showSettings by rememberSaveable { mutableStateOf(false) }
                if (showSettings) {
                    SettingsHost(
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
                        onClose = {
                            showSettings = false
                            // Format, watermark or filter choices may have changed the stamp.
                            galleryViewModel.refreshPreview()
                        }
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
                        onOpenSettings = { showSettings = true }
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