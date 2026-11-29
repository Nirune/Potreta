package com.nirune.potreta.stamp

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Decodes photos with ImageDecoder, so EXIF rotation is applied automatically.
 * Very large sources are downsampled before decoding, so the working bitmap
 * never blows the heap.
 */
object BitmapLoader {

    /** Upper bound for the working bitmap, roughly 96 MB at ARGB_8888. */
    private const val MAX_PIXELS = 24_000_000L

    fun decodeFull(context: Context, uri: Uri): Bitmap = decode(context, uri, MAX_PIXELS, 0)

    fun decodePreview(context: Context, uri: Uri, maxEdge: Int): Bitmap =
        decode(context, uri, 0, maxEdge)

    private fun decode(context: Context, uri: Uri, maxPixels: Long, maxEdge: Int): Bitmap {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        return decode(source, maxPixels, maxEdge)
    }

    fun decodeJpegBytes(bytes: ByteArray, maxPixels: Long = MAX_PIXELS): Bitmap {
        val source = ImageDecoder.createSource(java.nio.ByteBuffer.wrap(bytes))
        return decode(source, maxPixels, 0)
    }

    private fun decode(source: ImageDecoder.Source, maxPixels: Long, maxEdge: Int): Bitmap {
        return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.isMutableRequired = true
            val width = info.size.width.toLong()
            val height = info.size.height.toLong()
            if (width <= 0L || height <= 0L) return@decodeBitmap
            val pixels = width * height
            val scaleByPixels = if (maxPixels > 0L && pixels > maxPixels) {
                sqrt(maxPixels.toDouble() / pixels.toDouble())
            } else {
                1.0
            }
            val longest = max(width, height).toDouble()
            val scaleByEdge = if (maxEdge > 0 && longest > maxEdge) {
                maxEdge.toDouble() / longest
            } else {
                1.0
            }
            val scale = minOf(scaleByPixels, scaleByEdge)
            if (scale < 0.999) {
                val targetWidth = (width * scale).roundToInt().coerceAtLeast(1)
                val targetHeight = (height * scale).roundToInt().coerceAtLeast(1)
                decoder.setTargetSize(targetWidth, targetHeight)
            }
        }
    }
}