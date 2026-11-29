package com.nirune.potreta

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import com.nirune.potreta.camera.CameraScreen
import com.nirune.potreta.camera.CameraViewModel
import com.nirune.potreta.presentation.ui.StampScreen
import com.nirune.potreta.presentation.ui.StampelTheme
import com.nirune.potreta.presentation.viewmodel.StampViewModel

class MainActivity : ComponentActivity() {

    private val galleryViewModel: StampViewModel by viewModels()
    private val cameraViewModel: CameraViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val dark = isSystemInDarkTheme()
            WindowCompat.getInsetsController(window, window.decorView).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
            StampelTheme(darkTheme = dark) {
                var mode by rememberSaveable { mutableStateOf(MODE_GALLERY) }
                when (mode) {
                    MODE_CAMERA -> CameraScreen(
                        viewModel = cameraViewModel,
                        onOpenGallery = { mode = MODE_GALLERY }
                    )

                    else -> StampScreen(
                        viewModel = galleryViewModel,
                        onOpenCamera = { mode = MODE_CAMERA }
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