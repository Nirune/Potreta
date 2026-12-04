package com.nirune.potreta.stamp

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.nirune.potreta.R

/** How the date part of the stamp is written. TEMPLATE keeps each template's own wording. */
enum class DateStyle(val labelRes: Int, val pattern: String?) {
    TEMPLATE(R.string.settings_date_template, null),
    SHORT(R.string.settings_date_short, "d MMM yyyy"),
    LONG(R.string.settings_date_long, "d MMMM yyyy"),
    NUMERIC(R.string.settings_date_numeric, "dd/MM/yyyy")
}

/** JPEG quality of saved photos. */
enum class JpegQuality(val labelRes: Int, val hintRes: Int, val value: Int) {
    HIGH(R.string.settings_quality_high, R.string.settings_quality_high_hint, 95),
    MEDIUM(R.string.settings_quality_medium, R.string.settings_quality_medium_hint, 85),
    SAVER(R.string.settings_quality_saver, R.string.settings_quality_saver_hint, 70)
}

/**
 * App wide options shared by the settings pages, the view models and the renderer.
 * Values are Compose state so open screens update, and every setter writes to preferences.
 * The watermark keeps its original preference key so an earlier choice is not lost.
 */
object AppSettings {
    private const val PREFS = "app_settings"
    private const val KEY_24H = "time_24h"
    private const val KEY_DATE = "date_style"
    private const val KEY_QUALITY = "jpeg_quality"
    private const val KEY_GPS = "gps_in_exif"
    private const val KEY_GRID = "camera_grid"
    private const val KEY_NOTE = "stamp_note"
    private const val KEY_PLACE_X = "stamp_place_x"
    private const val KEY_PLACE_Y = "stamp_place_y"
    private const val KEY_PLACE_SCALE = "stamp_place_scale"
    private const val KEY_TIMER = "camera_timer"
    private const val KEY_SOUND = "shutter_sound"
    val TIMER_OPTIONS = listOf(0, 3, 5, 10)
    const val NOTE_MAX_LENGTH = 80

    var use24Hour by mutableStateOf(true)
        private set
    var dateStyle by mutableStateOf(DateStyle.TEMPLATE)
        private set
    var jpegQuality by mutableStateOf(JpegQuality.HIGH)
        private set
    var saveGpsInExif by mutableStateOf(false)
        private set
    var showGrid by mutableStateOf(false)
        private set
    var note by mutableStateOf("")
        private set
    var shutterSound by mutableStateOf(true)
        private set
    /** Seconds to count down before the shutter fires; 0 means off. */
    var timerSeconds by mutableStateOf(0)
        private set
    var watermark by mutableStateOf(false)
        private set
    /** Where the user moved the stamp; null keeps the template's own spot and size. */
    var placement by mutableStateOf<StampPlacement?>(null)
        private set
    var language by mutableStateOf(AppLanguage.SYSTEM)
        private set
    var stampLanguage by mutableStateOf(StampLanguage.FOLLOW_APP)
        private set

    private var loaded = false

    /** Loads saved values once. Safe to call from every entry point. */
    @Synchronized
    fun init(context: Context) {
        if (loaded) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        use24Hour = prefs.getBoolean(KEY_24H, true)
        dateStyle = DateStyle.entries.firstOrNull { it.name == prefs.getString(KEY_DATE, null) }
            ?: DateStyle.TEMPLATE
        jpegQuality = JpegQuality.entries.firstOrNull { it.name == prefs.getString(KEY_QUALITY, null) }
            ?: JpegQuality.HIGH
        saveGpsInExif = prefs.getBoolean(KEY_GPS, false)
        showGrid = prefs.getBoolean(KEY_GRID, false)
        note = prefs.getString(KEY_NOTE, "").orEmpty()
        shutterSound = prefs.getBoolean(KEY_SOUND, true)
        timerSeconds = prefs.getInt(KEY_TIMER, 0).takeIf { it in TIMER_OPTIONS } ?: 0
        watermark = StampTemplate.loadWatermark(context.applicationContext)
        placement = if (prefs.contains(KEY_PLACE_X)) {
            StampPlacement(
                prefs.getFloat(KEY_PLACE_X, 0f),
                prefs.getFloat(KEY_PLACE_Y, 1f),
                prefs.getFloat(KEY_PLACE_SCALE, 1f)
            )
        } else {
            null
        }
        language = AppLanguage.load(context.applicationContext)
        stampLanguage = StampLanguage.load(context.applicationContext)
        loaded = true
    }

    fun setUse24Hour(context: Context, value: Boolean) {
        use24Hour = value
        edit(context) { putBoolean(KEY_24H, value) }
    }

    fun setDateStyle(context: Context, value: DateStyle) {
        dateStyle = value
        edit(context) { putString(KEY_DATE, value.name) }
    }

    fun setJpegQuality(context: Context, value: JpegQuality) {
        jpegQuality = value
        edit(context) { putString(KEY_QUALITY, value.name) }
    }

    fun setSaveGpsInExif(context: Context, value: Boolean) {
        saveGpsInExif = value
        edit(context) { putBoolean(KEY_GPS, value) }
    }

    fun setLanguage(context: Context, value: AppLanguage) {
        language = value
        AppLanguage.save(context.applicationContext, value)
    }

    fun setStampLanguage(context: Context, value: StampLanguage) {
        stampLanguage = value
        StampLanguage.save(context.applicationContext, value)
    }

    /** Locale for dates and other stamp wording: its own choice, else the app language. */
    fun locale(): java.util.Locale = stampLanguage.toLocaleOrNull() ?: language.toLocale()

    fun setShowGrid(context: Context, value: Boolean) {
        showGrid = value
        edit(context) { putBoolean(KEY_GRID, value) }
    }

    /** Moves to the next timer option: off, 3, 5, 10 seconds, then off again. */
    fun cycleTimer(context: Context) {
        val next = TIMER_OPTIONS[(TIMER_OPTIONS.indexOf(timerSeconds) + 1) % TIMER_OPTIONS.size]
        timerSeconds = next
        edit(context) { putInt(KEY_TIMER, next) }
    }

    fun setShutterSound(context: Context, value: Boolean) {
        shutterSound = value
        edit(context) { putBoolean(KEY_SOUND, value) }
    }

    fun setNote(context: Context, value: String) {
        note = value.trim().take(NOTE_MAX_LENGTH)
        edit(context) { putString(KEY_NOTE, note) }
    }

    fun setWatermark(context: Context, value: Boolean) {
        watermark = value
        StampTemplate.saveWatermark(context.applicationContext, value)
    }

    fun setPlacement(context: Context, value: StampPlacement?) {
        placement = value
        edit(context) {
            if (value == null) {
                remove(KEY_PLACE_X)
                remove(KEY_PLACE_Y)
                remove(KEY_PLACE_SCALE)
            } else {
                putFloat(KEY_PLACE_X, value.x)
                putFloat(KEY_PLACE_Y, value.y)
                putFloat(KEY_PLACE_SCALE, value.scale)
            }
        }
    }

    private inline fun edit(context: Context, block: android.content.SharedPreferences.Editor.() -> Unit) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().apply(block).apply()
    }
}
