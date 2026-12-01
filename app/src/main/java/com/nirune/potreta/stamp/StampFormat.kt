package com.nirune.potreta.stamp

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Time and date wording for the stamp, driven by [AppSettings]. */
object StampFormat {
    /** "14:38" in 24 hour mode, "2:38 PM" in 12 hour mode. */
    fun time(millis: Long): String =
        if (AppSettings.use24Hour) {
            SimpleDateFormat("HH:mm", AppSettings.locale()).format(Date(millis))
        } else {
            SimpleDateFormat("h:mm a", Locale.US).format(Date(millis))
        }

    /**
     * Date text. With the template style the template's own [templatePattern] is used; otherwise
     * the chosen style replaces the date part and a leading weekday ("EEEE, ") is kept.
     */
    fun date(millis: Long, templatePattern: String): String {
        val custom = AppSettings.dateStyle.pattern
        val pattern = if (custom == null) {
            templatePattern
        } else {
            val weekday = if (templatePattern.startsWith("EEEE, ")) "EEEE, " else ""
            weekday + custom
        }
        return SimpleDateFormat(pattern, AppSettings.locale()).format(Date(millis))
    }

    /** "Kode Foto" in Indonesian, "Photo Code" otherwise. */
    fun codeLabel(): String =
        if (AppSettings.locale().language == "in" || AppSettings.locale().language == "id") "Kode Foto" else "Photo Code"
}
