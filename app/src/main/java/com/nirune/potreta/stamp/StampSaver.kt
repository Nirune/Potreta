package com.nirune.potreta.stamp

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.provider.BaseColumns
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import java.io.IOException

/**
 * Writes a stamped copy into Pictures/Potreta through MediaStore.
 * The source file is never modified. GPS is not copied to the output.
 */
object StampSaver {

    private const val ALBUM = "Potreta"
    const val ALBUM_PATH = "Pictures/$ALBUM"
    private const val QUALITY = 95
    const val USER_COMMENT_GALLERY = "Stamped manually by Potreta"
    const val USER_COMMENT_CAMERA = "Captured and stamped by Potreta"

    fun save(
        context: Context,
        bitmap: Bitmap,
        takenAt: Long,
        code: String,
        userComment: String = USER_COMMENT_GALLERY,
        gps: DoubleArray? = null
    ): Uri {
        val baseName = "STAMP_${PhotoMeta.fileNameStamp(takenAt)}_$code.jpg"
        return saveScoped(context, bitmap, baseName, takenAt, userComment, gps)
    }

    private fun saveScoped(
        context: Context,
        bitmap: Bitmap,
        baseName: String,
        takenAt: Long,
        userComment: String,
        gps: DoubleArray?
    ): Uri {
        val resolver = context.contentResolver
        val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val relativePath = "Pictures/$ALBUM/"
        val displayName = uniqueName(resolver, collection, relativePath, baseName)

        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
            put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
            put(MediaStore.MediaColumns.DATE_TAKEN, takenAt)
        }

        val uri = resolver.insert(collection, values)
            ?: throw IOException("MediaStore menolak membuat file baru")

        try {
            resolver.openOutputStream(uri)?.use { output ->
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, QUALITY, output)) {
                    throw IOException("Gagal meng-encode JPEG")
                }
            } ?: throw IOException("Tidak bisa membuka output stream")

            writeExif(resolver, uri, takenAt, userComment, gps)

            resolver.update(
                uri,
                ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) },
                null,
                null
            )
            return uri
        } catch (t: Throwable) {
            runCatching { resolver.delete(uri, null, null) }
            throw t
        }
    }

    private fun writeExif(
        resolver: ContentResolver,
        uri: Uri,
        takenAt: Long,
        userComment: String,
        gps: DoubleArray?
    ) {
        resolver.openFileDescriptor(uri, "rw")?.use { descriptor ->
            val exif = ExifInterface(descriptor.fileDescriptor)
            exif.setAttribute(
                ExifInterface.TAG_DATETIME_ORIGINAL,
                PhotoMeta.exifDateText(takenAt)
            )
            exif.setAttribute(ExifInterface.TAG_USER_COMMENT, userComment)
            if (gps != null && gps.size >= 2 && gps[0].isFinite() && gps[1].isFinite()) {
                exif.setAttribute(ExifInterface.TAG_GPS_LATITUDE, toDmsRational(gps[0]))
                exif.setAttribute(
                    ExifInterface.TAG_GPS_LATITUDE_REF,
                    if (gps[0] >= 0) "N" else "S"
                )
                exif.setAttribute(ExifInterface.TAG_GPS_LONGITUDE, toDmsRational(gps[1]))
                exif.setAttribute(
                    ExifInterface.TAG_GPS_LONGITUDE_REF,
                    if (gps[1] >= 0) "E" else "W"
                )
            }
            exif.saveAttributes()
        }
    }

    private fun toDmsRational(value: Double): String {
        val absolute = kotlin.math.abs(value)
        val degrees = absolute.toInt()
        val minutesTotal = (absolute - degrees) * 60.0
        val minutes = minutesTotal.toInt()
        val seconds = ((minutesTotal - minutes) * 60.0 * 10000.0).toLong()
        return "$degrees/1,$minutes/1,$seconds/10000"
    }

    private fun uniqueName(
        resolver: ContentResolver,
        collection: Uri,
        relativePath: String,
        baseName: String
    ): String {
        if (!exists(resolver, collection, relativePath, baseName)) return baseName
        val stem = baseName.substringBeforeLast('.')
        var counter = 2
        var candidate = "${stem}_$counter.jpg"
        while (exists(resolver, collection, relativePath, candidate)) {
            counter++
            candidate = "${stem}_$counter.jpg"
        }
        return candidate
    }

    private fun exists(
        resolver: ContentResolver,
        collection: Uri,
        relativePath: String,
        displayName: String
    ): Boolean {
        val selection =
            "${MediaStore.MediaColumns.DISPLAY_NAME}=? AND ${MediaStore.MediaColumns.RELATIVE_PATH}=?"
        return runCatching {
            resolver.query(
                collection,
                arrayOf(BaseColumns._ID),
                selection,
                arrayOf(displayName, relativePath),
                null
            )?.use { it.count > 0 } ?: false
        }.getOrDefault(false)
    }
}