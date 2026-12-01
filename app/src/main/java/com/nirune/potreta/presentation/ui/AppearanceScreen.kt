package com.nirune.potreta.presentation.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nirune.potreta.R

/** Appearance page: light, dark or system mode, then the colour theme list. */
@Composable
fun AppearanceScreen(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    appTheme: AppTheme,
    onAppThemeChange: (AppTheme) -> Unit,
    onBack: () -> Unit
) {
    SettingsScaffold(title = stringResource(R.string.appearance_title), onBack = onBack) {
        SectionLabel(stringResource(R.string.appearance_mode))
        SegmentedChoice(
            options = ThemeMode.entries.toList(),
            selected = themeMode,
            label = { stringResource(it.labelRes) },
            onSelect = onThemeModeChange
        )
        SectionLabel(stringResource(R.string.appearance_theme), modifier = Modifier.padding(top = 8.dp))
        // Swatches follow the mode that is showing right now.
        val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AppTheme.entries.forEach { theme ->
                ThemeRow(
                    theme = theme,
                    dark = dark,
                    selected = theme == appTheme,
                    onClick = { onAppThemeChange(theme) }
                )
            }
        }
    }
}

@Composable
private fun ThemeRow(theme: AppTheme, dark: Boolean, selected: Boolean, onClick: () -> Unit) {
    val scheme = theme.scheme(dark)
    val shape = RoundedCornerShape(16.dp)
    val accent = MaterialTheme.colorScheme.primary
    val textColor = MaterialTheme.colorScheme.onSurface
    // A theme whose secondary equals its primary shows the tertiary colour as the third dot.
    val thirdDot = if (scheme.secondary == scheme.primary) scheme.tertiary else scheme.secondary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(
                width = 2.dp,
                color = if (selected) accent else androidx.compose.ui.graphics.Color.Transparent,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Three overlapping dots: background, primary, secondary.
        Box(modifier = Modifier.width(76.dp).height(28.dp)) {
            listOf(scheme.background, scheme.primary, thirdDot).forEachIndexed { index, color ->
                Box(
                    modifier = Modifier
                        .offset(x = (index * 20).dp)
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(color)
                )
            }
        }
        Text(
            text = theme.label,
            style = MaterialTheme.typography.titleMedium,
            color = textColor,
            modifier = Modifier.weight(1f).padding(start = 8.dp)
        )
        if (selected) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = stringResource(R.string.common_selected),
                tint = accent
            )
        }
    }
}
