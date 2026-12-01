package com.nirune.potreta.presentation.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import com.nirune.potreta.stamp.AppSettings
import com.nirune.potreta.stamp.DateStyle
import com.nirune.potreta.stamp.JpegQuality
import com.nirune.potreta.stamp.StampFormat
import androidx.compose.foundation.layout.padding

private const val PAGE_ROOT = "root"
private const val PAGE_APPEARANCE = "appearance"
private const val PAGE_STAMP = "stamp"
private const val PAGE_CAMERA = "camera"
private const val PAGE_STORAGE = "storage"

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
        else -> SettingsScaffold(title = "Pengaturan", onBack = onClose) {
            Column(
                modifier = Modifier.padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NavRow("Tampilan", "Mode terang atau gelap dan tema warna") { page = PAGE_APPEARANCE }
                NavRow("Stempel", "Format jam, format tanggal, watermark") { page = PAGE_STAMP }
                NavRow("Kamera", "Koordinat GPS di EXIF foto") { page = PAGE_CAMERA }
                NavRow("Penyimpanan", "Kualitas JPEG") { page = PAGE_STORAGE }
            }
        }
    }
}

@Composable
private fun StampSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val now = remember { System.currentTimeMillis() }
    SettingsScaffold(title = "Stempel", onBack = onBack) {
        SectionLabel("Format jam")
        SegmentedChoice(
            options = listOf(true, false),
            selected = AppSettings.use24Hour,
            label = { if (it) "24 jam" else "12 jam" },
            onSelect = { AppSettings.setUse24Hour(context, it) }
        )
        Text(
            text = "Contoh: ${StampFormat.time(now)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp, start = 4.dp)
        )

        SectionLabel("Format tanggal")
        ChoiceList {
            DateStyle.entries.forEach { style ->
                ChoiceRow(
                    title = style.label,
                    subtitle = when (style) {
                        DateStyle.TEMPLATE -> "Tiap template memakai penulisannya sendiri"
                        else -> java.text.SimpleDateFormat(
                            style.pattern!!,
                            java.util.Locale("id", "ID")
                        ).format(java.util.Date(now))
                    },
                    selected = style == AppSettings.dateStyle,
                    onClick = { AppSettings.setDateStyle(context, style) }
                )
            }
        }
        Text(
            text = "Template VHS tetap memakai gaya kamera lawasnya.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp, start = 4.dp)
        )

        SectionLabel("Watermark")
        SwitchRow(
            title = "Watermark Potreta",
            subtitle = "Logo dan nama aplikasi di pojok kanan bawah",
            checked = AppSettings.watermark,
            onCheckedChange = { AppSettings.setWatermark(context, it) }
        )
    }
}

@Composable
private fun CameraSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    SettingsScaffold(title = "Kamera", onBack = onBack) {
        SectionLabel("Lokasi")
        SwitchRow(
            title = "Simpan koordinat di EXIF",
            subtitle = "Menyimpan lintang dan bujur ke data foto, hanya bila lokasi terbaru dan asli",
            checked = AppSettings.saveGpsInExif,
            onCheckedChange = { AppSettings.setSaveGpsInExif(context, it) }
        )
    }
}

@Composable
private fun StorageSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    SettingsScaffold(title = "Penyimpanan", onBack = onBack) {
        SectionLabel("Kualitas JPEG")
        ChoiceList {
            JpegQuality.entries.forEach { quality ->
                ChoiceRow(
                    title = quality.label,
                    subtitle = quality.hint,
                    selected = quality == AppSettings.jpegQuality,
                    onClick = { AppSettings.setJpegQuality(context, quality) }
                )
            }
        }
        Text(
            text = "Berlaku untuk foto yang disimpan sesudah ini, dari kamera maupun galeri.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp, start = 4.dp)
        )
    }
}
