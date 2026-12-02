package com.nirune.potreta.presentation.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.nirune.potreta.R
import com.nirune.potreta.stamp.AppLanguage
import com.nirune.potreta.stamp.AppSettings
import com.nirune.potreta.stamp.DateStyle
import com.nirune.potreta.stamp.JpegQuality
import com.nirune.potreta.stamp.StampLanguage
import com.nirune.potreta.stamp.StampFormat
import androidx.compose.foundation.layout.padding

private const val PAGE_ROOT = "root"
private const val PAGE_APPEARANCE = "appearance"
private const val PAGE_STAMP = "stamp"
private const val PAGE_CAMERA = "camera"
private const val PAGE_STORAGE = "storage"
private const val PAGE_LANGUAGE = "language"

/** Settings entry: a list of categories, each opening its own page. */
@Composable
fun SettingsHost(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    appTheme: AppTheme,
    onAppThemeChange: (AppTheme) -> Unit,
    onClose: () -> Unit
) {
    var page by rememberSaveable { mutableStateOf(PAGE_ROOT) }
    when (page) {
        PAGE_APPEARANCE -> AppearanceScreen(
            themeMode = themeMode,
            onThemeModeChange = onThemeModeChange,
            appTheme = appTheme,
            onAppThemeChange = onAppThemeChange,
            onBack = { page = PAGE_ROOT }
        )
        PAGE_STAMP -> StampSettingsScreen(onBack = { page = PAGE_ROOT })
        PAGE_CAMERA -> CameraSettingsScreen(onBack = { page = PAGE_ROOT })
        PAGE_STORAGE -> StorageSettingsScreen(onBack = { page = PAGE_ROOT })
        PAGE_LANGUAGE -> LanguageSettingsScreen(onBack = { page = PAGE_ROOT })
        else -> SettingsScaffold(title = stringResource(R.string.settings_title), onBack = onClose) {
            Column(
                modifier = Modifier.padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NavRow(
                    stringResource(R.string.settings_nav_appearance),
                    stringResource(R.string.settings_nav_appearance_sub)
                ) { page = PAGE_APPEARANCE }
                NavRow(
                    stringResource(R.string.settings_nav_stamp),
                    stringResource(R.string.settings_nav_stamp_sub)
                ) { page = PAGE_STAMP }
                NavRow(
                    stringResource(R.string.settings_nav_camera),
                    stringResource(R.string.settings_nav_camera_sub)
                ) { page = PAGE_CAMERA }
                NavRow(
                    stringResource(R.string.settings_nav_storage),
                    stringResource(R.string.settings_nav_storage_sub)
                ) { page = PAGE_STORAGE }
                NavRow(
                    stringResource(R.string.settings_language_title),
                    stringResource(R.string.settings_language_subtitle)
                ) { page = PAGE_LANGUAGE }
            }
        }
    }
}

@Composable
private fun StampSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val now = remember { System.currentTimeMillis() }
    SettingsScaffold(title = stringResource(R.string.settings_stamp_title), onBack = onBack) {
        SectionLabel(stringResource(R.string.settings_time_format))
        SegmentedChoice(
            options = listOf(true, false),
            selected = AppSettings.use24Hour,
            label = {
                if (it) stringResource(R.string.settings_24h) else stringResource(R.string.settings_12h)
            },
            onSelect = { AppSettings.setUse24Hour(context, it) }
        )
        Text(
            text = stringResource(R.string.settings_time_example, StampFormat.time(now)),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp, start = 4.dp)
        )

        SectionLabel(stringResource(R.string.settings_date_format))
        ChoiceList {
            DateStyle.entries.forEach { style ->
                ChoiceRow(
                    title = stringResource(style.labelRes),
                    subtitle = when (style) {
                        DateStyle.TEMPLATE -> stringResource(R.string.settings_date_template_hint)
                        else -> java.text.SimpleDateFormat(
                            style.pattern!!,
                            AppSettings.locale()
                        ).format(java.util.Date(now))
                    },
                    selected = style == AppSettings.dateStyle,
                    onClick = { AppSettings.setDateStyle(context, style) }
                )
            }
        }
        Text(
            text = stringResource(R.string.settings_vhs_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp, start = 4.dp)
        )

        SectionLabel(stringResource(R.string.settings_watermark_section))
        SwitchRow(
            title = stringResource(R.string.template_watermark_title),
            subtitle = stringResource(R.string.template_watermark_sub),
            checked = AppSettings.watermark,
            onCheckedChange = { AppSettings.setWatermark(context, it) }
        )
    }
}

@Composable
private fun CameraSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    SettingsScaffold(title = stringResource(R.string.settings_camera_title), onBack = onBack) {
        SectionLabel(stringResource(R.string.settings_preview))
        SwitchRow(
            title = stringResource(R.string.settings_grid),
            subtitle = stringResource(R.string.settings_grid_sub),
            checked = AppSettings.showGrid,
            onCheckedChange = { AppSettings.setShowGrid(context, it) }
        )

        SectionLabel(stringResource(R.string.settings_sound))
        SwitchRow(
            title = stringResource(R.string.settings_shutter_sound),
            subtitle = stringResource(R.string.settings_shutter_sound_sub),
            checked = AppSettings.shutterSound,
            onCheckedChange = { AppSettings.setShutterSound(context, it) }
        )

        SectionLabel(stringResource(R.string.settings_location))
        SwitchRow(
            title = stringResource(R.string.settings_save_exif),
            subtitle = stringResource(R.string.settings_save_exif_sub),
            checked = AppSettings.saveGpsInExif,
            onCheckedChange = { AppSettings.setSaveGpsInExif(context, it) }
        )
    }
}

@Composable
private fun StorageSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    SettingsScaffold(title = stringResource(R.string.settings_storage_title), onBack = onBack) {
        SectionLabel(stringResource(R.string.settings_jpeg_quality))
        ChoiceList {
            JpegQuality.entries.forEach { quality ->
                ChoiceRow(
                    title = stringResource(quality.labelRes),
                    subtitle = stringResource(quality.hintRes),
                    selected = quality == AppSettings.jpegQuality,
                    onClick = { AppSettings.setJpegQuality(context, quality) }
                )
            }
        }
        Text(
            text = stringResource(R.string.settings_jpeg_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp, start = 4.dp)
        )
    }
}

@Composable
private fun LanguageSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    SettingsScaffold(title = stringResource(R.string.settings_language_title), onBack = onBack) {
        SectionLabel(stringResource(R.string.language_section_app))
        ChoiceList {
            AppLanguage.entries.forEach { language ->
                ChoiceRow(
                    title = language.nativeName ?: stringResource(R.string.language_system),
                    subtitle = null,
                    selected = language == AppSettings.language,
                    onClick = {
                        if (language != AppSettings.language) {
                            AppSettings.setLanguage(context, language)
                            // Resources are wrapped when the Activity is created, so rebuild it.
                            context.findActivity()?.recreate()
                        }
                    }
                )
            }
        }
        SectionLabel(stringResource(R.string.language_section_stamp))
        ChoiceList {
            StampLanguage.entries.forEach { language ->
                ChoiceRow(
                    title = language.nativeName ?: stringResource(R.string.language_stamp_follow),
                    subtitle = null,
                    selected = language == AppSettings.stampLanguage,
                    onClick = { AppSettings.setStampLanguage(context, language) }
                )
            }
        }
        Text(
            text = stringResource(R.string.language_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp, start = 4.dp)
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
