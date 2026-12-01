package com.nirune.potreta.stamp

import android.content.Context
import android.content.res.Configuration
import android.os.LocaleList
import java.util.Locale

/** UI and stamp language. SYSTEM follows the phone, the other two force one language. */
enum class AppLanguage(val nativeName: String?, private val tag: String?) {
    SYSTEM(null, null),
    INDONESIAN("Bahasa Indonesia", "in-ID"),
    ENGLISH("English", "en");

    /** Locale to use, or the phone's default for SYSTEM. */
    fun toLocale(): Locale = tag?.let { Locale.forLanguageTag(it) } ?: Locale.getDefault()

    companion object {
        private const val PREFS = "app_settings"
        private const val KEY_LANGUAGE = "language"

        fun fromName(value: String?): AppLanguage =
            entries.firstOrNull { it.name == value } ?: SYSTEM

        fun load(context: Context): AppLanguage = fromName(
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_LANGUAGE, null)
        )

        fun save(context: Context, language: AppLanguage) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString(KEY_LANGUAGE, language.name).apply()
        }
    }
}

/** Language of the stamp text and dates. FOLLOW_APP uses whatever the app language is. */
enum class StampLanguage(val nativeName: String?, private val tag: String?) {
    FOLLOW_APP(null, null),
    INDONESIAN("Bahasa Indonesia", "in-ID"),
    ENGLISH("English", "en");

    /** Locale for this choice, or null when the app language should decide. */
    fun toLocaleOrNull(): Locale? = tag?.let { Locale.forLanguageTag(it) }

    companion object {
        private const val PREFS = "app_settings"
        private const val KEY_STAMP_LANGUAGE = "stamp_language"

        fun fromName(value: String?): StampLanguage =
            entries.firstOrNull { it.name == value } ?: FOLLOW_APP

        fun load(context: Context): StampLanguage = fromName(
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_STAMP_LANGUAGE, null)
        )

        fun save(context: Context, language: StampLanguage) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString(KEY_STAMP_LANGUAGE, language.name).apply()
        }
    }
}

/** Wraps a context so its resources use the chosen app language. */
object LocaleContext {
    fun wrap(base: Context): Context {
        val language = AppLanguage.load(base)
        if (language == AppLanguage.SYSTEM) return base
        val locale = language.toLocale()
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        config.setLocales(LocaleList(locale))
        return base.createConfigurationContext(config)
    }
}

/** Context whose strings follow the app language, for code that has no Activity at hand. */
fun Context.localized(): Context = LocaleContext.wrap(applicationContext)
