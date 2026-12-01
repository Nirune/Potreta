package com.nirune.potreta.stamp

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ColorMatrix
import com.nirune.potreta.R
import kotlin.math.max
import kotlin.math.min

/**
 * Colour preset applied to the photo before the stamp is drawn, so the stamp stays clean.
 * Every preset is one 4x5 colour matrix, shared by the camera preview, the gallery preview,
 * the filter thumbnails and the saved photo.
 */
enum class PhotoFilter(val labelRes: Int) {
    ORIGINAL(R.string.filter_original),
    BRIGHT(R.string.filter_bright),
    WARM(R.string.filter_warm),
    COOL(R.string.filter_cool),
    VINTAGE(R.string.filter_vintage),
    FADED(R.string.filter_faded),
    MONO(R.string.filter_mono),
    DRAMATIC(R.string.filter_dramatic);

    /** Matrix for this preset, or null when the photo should stay untouched. */
    fun colorMatrix(): ColorMatrix? = when (this) {
        ORIGINAL -> null
        BRIGHT -> adjust(saturation = 1.15f, contrast = 1.08f, brightness = 14f)
        WARM -> adjust(saturation = 1.05f, contrast = 1.03f, brightness = 6f, red = 1.08f, blue = 0.9f)
        COOL -> adjust(saturation = 1.03f, contrast = 1.03f, red = 0.92f, blue = 1.1f)
        VINTAGE -> adjust(
            saturation = 0.75f, contrast = 0.92f, brightness = 14f,
            red = 1.1f, green = 0.98f, blue = 0.82f
        )
        FADED -> adjust(saturation = 0.8f, contrast = 0.85f, brightness = 22f)
        MONO -> adjust(saturation = 0f, contrast = 1.1f)
        DRAMATIC -> adjust(saturation = 0.9f, contrast = 1.28f, brightness = -14f)
    }

    /** Applies the preset to [bitmap] in place, band by band to keep memory flat. */
    fun applyInPlace(bitmap: Bitmap) {
        val matrix = colorMatrix() ?: return
        if (!bitmap.isMutable) return
        val m = matrix.array
        val width = bitmap.width
        val height = bitmap.height
        val bandRows = max(1, BAND_PIXELS / max(1, width))
        val pixels = IntArray(width * bandRows)
        var y = 0
        while (y < height) {
            val rows = min(bandRows, height - y)
            bitmap.getPixels(pixels, 0, width, 0, y, width, rows)
            for (i in 0 until width * rows) {
                val p = pixels[i]
                val a = p ushr 24
                val r = (p shr 16) and 0xFF
                val g = (p shr 8) and 0xFF
                val b = p and 0xFF
                val nr = clamp(m[0] * r + m[1] * g + m[2] * b + m[4])
                val ng = clamp(m[5] * r + m[6] * g + m[7] * b + m[9])
                val nb = clamp(m[10] * r + m[11] * g + m[12] * b + m[14])
                pixels[i] = (a shl 24) or (nr shl 16) or (ng shl 8) or nb
            }
            bitmap.setPixels(pixels, 0, width, 0, y, width, rows)
            y += rows
        }
    }

    companion object {
        private const val KEY_FILTER = "filter"
        private const val BAND_PIXELS = 1 shl 20

        fun fromName(value: String?): PhotoFilter =
            entries.firstOrNull { it.name == value } ?: ORIGINAL

        fun load(context: Context): PhotoFilter = fromName(
            context.getSharedPreferences(StampTemplate.PREFS, Context.MODE_PRIVATE)
                .getString(KEY_FILTER, null)
        )

        fun save(context: Context, filter: PhotoFilter) {
            context.getSharedPreferences(StampTemplate.PREFS, Context.MODE_PRIVATE)
                .edit().putString(KEY_FILTER, filter.name).apply()
        }

        private fun clamp(v: Float): Int = if (v < 0f) 0 else if (v > 255f) 255 else v.toInt()

        /**
         * Saturation, then contrast around mid gray with a brightness offset (0..255 scale),
         * then per channel gain for warm or cool tints.
         */
        private fun adjust(
            saturation: Float = 1f,
            contrast: Float = 1f,
            brightness: Float = 0f,
            red: Float = 1f,
            green: Float = 1f,
            blue: Float = 1f
        ): ColorMatrix {
            val result = ColorMatrix().apply { setSaturation(saturation) }
            val shift = (-0.5f * contrast + 0.5f) * 255f + brightness
            result.postConcat(
                ColorMatrix(
                    floatArrayOf(
                        contrast, 0f, 0f, 0f, shift,
                        0f, contrast, 0f, 0f, shift,
                        0f, 0f, contrast, 0f, shift,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
            result.postConcat(
                ColorMatrix(
                    floatArrayOf(
                        red, 0f, 0f, 0f, 0f,
                        0f, green, 0f, 0f, 0f,
                        0f, 0f, blue, 0f, 0f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
            return result
        }
    }
}
