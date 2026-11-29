package com.nirune.potreta.stamp

import android.content.Context
import android.location.Geocoder
import android.net.Uri
import android.provider.DocumentsContract
import androidx.exifinterface.media.ExifInterface
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Reads capture time and GPS coordinates from the photo itself, never from a live fix. */
object PhotoMeta {

    private val INDONESIAN = Locale("id", "ID")

    fun takenAt(context: Context, uri: Uri): Long {
        val exif = openExif(context, uri, requireOriginal = false)
        if (exif != null) {
            for (tag in listOf(ExifInterface.TAG_DATETIME_ORIGINAL, ExifInterface.TAG_DATETIME)) {
                val raw = exif.getAttribute(tag)?.trim()
                if (!raw.isNullOrEmpty()) {
                    val parsed = runCatching {
                        SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US).apply {
                            isLenient = false
                        }.parse(raw)
                    }.getOrNull()
                    if (parsed != null) return parsed.time
                }
            }
        }
        return lastModified(context, uri) ?: System.currentTimeMillis()
    }

    fun location(context: Context, uri: Uri): DoubleArray? {
        val exif = openExif(context, uri, requireOriginal = true) ?: return null
        val latLong = runCatching { exif.latLong }.getOrNull() ?: return null
        if (latLong.size < 2) return null
        val lat = latLong[0]
        val lon = latLong[1]
        if (!lat.isFinite() || !lon.isFinite()) return null
        if (lat == 0.0 && lon == 0.0) return null
        if (lat < -90.0 || lat > 90.0 || lon < -180.0 || lon > 180.0) return null
        return doubleArrayOf(lat, lon)
    }

    fun timeText(millis: Long): String =
        SimpleDateFormat("HH:mm", INDONESIAN).format(Date(millis))

    fun dateText(millis: Long): String =
        SimpleDateFormat("EEEE, d MMMM yyyy", INDONESIAN).format(Date(millis))

    fun shortDateTimeText(millis: Long): String =
        SimpleDateFormat("d MMM HH:mm", INDONESIAN).format(Date(millis))

    fun exifDateText(millis: Long): String =
        SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US).format(Date(millis))

    fun fileNameStamp(millis: Long): String =
        SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(millis))

    /** Reverse geocodes with the Indonesian locale. Returns null when unavailable or offline. */
    fun reverseGeocode(context: Context, latitude: Double, longitude: Double): String? {
        return try {
            if (!Geocoder.isPresent()) return null
            val geocoder = Geocoder(context, INDONESIAN)
            @Suppress("DEPRECATION")
            val results = geocoder.getFromLocation(latitude, longitude, 1)
            val address = results?.firstOrNull() ?: return null
            val parts = LinkedHashSet<String>()
            val street = listOfNotNull(address.thoroughfare, address.subThoroughfare)
                .joinToString(" ")
                .trim()
            if (street.isNotEmpty()) parts.add(street)
            for (part in listOf(
                address.subLocality,
                address.locality,
                address.subAdminArea,
                address.adminArea
            )) {
                if (!part.isNullOrBlank()) parts.add(part.trim())
            }
            parts.joinToString(", ").ifBlank { null }
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        } catch (_: Throwable) {
            null
        }
    }

    private fun openExif(context: Context, uri: Uri, requireOriginal: Boolean): ExifInterface? {
        val target = if (requireOriginal) PhotoUris.originalUri(context, uri) else uri
        return try {
            context.contentResolver.openInputStream(target)?.use { ExifInterface(it) }
        } catch (_: Throwable) {
            if (target != uri) {
                try {
                    context.contentResolver.openInputStream(uri)?.use { ExifInterface(it) }
                } catch (_: Throwable) {
                    null
                }
            } else {
                null
            }
        }
    }

    private fun lastModified(context: Context, uri: Uri): Long? {
        val value = runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(DocumentsContract.Document.COLUMN_LAST_MODIFIED),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else null
            }
        }.getOrNull()
        return if (value != null && value > 0L) value else null
    }
}