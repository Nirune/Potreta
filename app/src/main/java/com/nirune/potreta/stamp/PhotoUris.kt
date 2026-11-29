package com.nirune.potreta.stamp

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.core.content.ContextCompat

/**
 * Resolves the document URI returned by ACTION_OPEN_DOCUMENT to the original
 * MediaStore image URI when possible, so that [MediaStore.setRequireOriginal]
 * can expose the unredacted EXIF (GPS) block.
 */
object PhotoUris {

    fun originalUri(context: Context, uri: Uri): Uri {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_MEDIA_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) return uri

        return try {
            when (uri.authority) {
                MediaStore.AUTHORITY -> MediaStore.setRequireOriginal(uri)

                "com.android.providers.media.documents" -> {
                    val documentId = DocumentsContract.getDocumentId(uri)
                    val parts = documentId.split(':')
                    val id = parts.lastOrNull()?.toLongOrNull() ?: return uri
                    val volume = if (parts.size > 1) parts[0] else "external"
                    val base = if (volume == "external") {
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                    } else {
                        MediaStore.Images.Media.getContentUri(volume)
                    }
                    MediaStore.setRequireOriginal(
                        android.content.ContentUris.withAppendedId(base, id)
                    )
                }

                else -> uri
            }
        } catch (t: Throwable) {
            uri
        }
    }

    fun persistReadPermission(context: Context, uri: Uri) {
        try {
            context.contentResolver.takePersistableUriPermission(
                uri,
                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: SecurityException) {
            // Non-persistable provider: reading still works for this session.
        } catch (_: Throwable) {
            // Ignore, the URI can still be read while the grant lives.
        }
    }
}