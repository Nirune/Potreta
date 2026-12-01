package com.nirune.potreta.presentation.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val StampelBlue = Color(0xFF4F86F7)
private val StampelBlueDark = Color(0xFF0B4DB5)
private val StampelYellow = Color(0xFFF5B800)

internal val PotretaLight = lightColorScheme(
    primary = StampelBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD8E4FF),
    onPrimaryContainer = Color(0xFF0B3A8C),
    secondary = StampelBlue,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD8E4FF),
    onSecondaryContainer = Color(0xFF0B3A8C),
    tertiary = StampelYellow,
    onTertiary = Color(0xFF3A2A00),
    background = Color(0xFFF8F9FB),
    onBackground = Color(0xFF1A1C1E),
    surface = Color(0xFFF8F9FB),
    onSurface = Color(0xFF1A1C1E),
    surfaceVariant = Color(0xFFE4E6EA),
    onSurfaceVariant = Color(0xFF454B57),
)

internal val PotretaDark = darkColorScheme(
    primary = StampelBlue,
    onPrimary = Color(0xFF0B1E45),
    primaryContainer = Color(0xFF0B3A8C),
    onPrimaryContainer = Color(0xFFD8E4FF),
    secondary = StampelBlue,
    onSecondary = Color(0xFF0B1E45),
    secondaryContainer = Color(0xFF0B3A8C),
    onSecondaryContainer = Color(0xFFD8E4FF),
    tertiary = StampelYellow,
    onTertiary = Color(0xFF3A2A00),
    background = Color(0xFF121316),
    onBackground = Color(0xFFE4E6EA),
    surface = Color(0xFF121316),
    onSurface = Color(0xFFE4E6EA),
    surfaceVariant = Color(0xFF2A2D32),
    onSurfaceVariant = Color(0xFFA9B1C2),
)

@Composable
fun StampelTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    appTheme: AppTheme = AppTheme.POTRETA,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = appTheme.scheme(darkTheme),
        content = content
    )
}