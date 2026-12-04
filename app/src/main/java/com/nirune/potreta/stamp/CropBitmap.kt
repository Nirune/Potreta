package com.nirune.potreta.stamp

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import kotlin.math.roundToInt

/** Returns a new mutable bitmap holding only the framed part of [source]. */
fun CropRect.copyOf(source: Bitmap): Bitmap {
    val x = (left * source.width).roundToInt().coerceIn(0, source.width - 1)
    val y = (top * source.height).roundToInt().coerceIn(0, source.height - 1)
    val w = (width * source.width).roundToInt().coerceIn(1, source.width - x)
    val h = (height * source.height).roundToInt().coerceIn(1, source.height - y)
    val result = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    Canvas(result).drawBitmap(
        source,
        Rect(x, y, x + w, y + h),
        Rect(0, 0, w, h),
        Paint(Paint.FILTER_BITMAP_FLAG)
    )
    return result
}
