package com.nirune.potreta.stamp

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** A corner of the crop frame that can be dragged. */
enum class CropCorner(val isLeft: Boolean, val isTop: Boolean) {
    TOP_LEFT(true, true),
    TOP_RIGHT(false, true),
    BOTTOM_LEFT(true, false),
    BOTTOM_RIGHT(false, false)
}

/**
 * Crop frame in fractions of the photo (0..1), so the same frame applies to the preview and the
 * full resolution bitmap. Ratios passed here are normalized: frame width fraction divided by frame
 * height fraction, see [normalizedRatio].
 */
data class CropRect(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 1f,
    val bottom: Float = 1f
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
    val isFull: Boolean
        get() = left <= EPSILON && top <= EPSILON && right >= 1f - EPSILON && bottom >= 1f - EPSILON

    /** Shifts the frame without resizing it, stopping at the photo edges. */
    fun moved(dx: Float, dy: Float): CropRect {
        val x = (left + dx).coerceIn(0f, max(0f, 1f - width))
        val y = (top + dy).coerceIn(0f, max(0f, 1f - height))
        return CropRect(x, y, x + width, y + height)
    }

    /** Drags one corner while the opposite corner stays put. A null [ratio] resizes freely. */
    fun resized(corner: CropCorner, dx: Float, dy: Float, ratio: Float?): CropRect {
        val anchorX = if (corner.isLeft) right else left
        val anchorY = if (corner.isTop) bottom else top
        // Positive growth means the frame gets bigger along that axis.
        val growX = if (corner.isLeft) -dx else dx
        val growY = if (corner.isTop) -dy else dy
        val roomX = if (corner.isLeft) anchorX else 1f - anchorX
        val roomY = if (corner.isTop) anchorY else 1f - anchorY

        val newWidth: Float
        val newHeight: Float
        if (ratio == null) {
            newWidth = (width + growX).coerceIn(min(MIN_SIZE, roomX), roomX)
            newHeight = (height + growY).coerceIn(min(MIN_SIZE, roomY), roomY)
        } else {
            // The axis the finger moved most drives the size, the other one follows.
            val wanted = if (abs(growX) >= abs(growY * ratio)) {
                width + growX
            } else {
                (height + growY) * ratio
            }
            val largest = min(roomX, roomY * ratio)
            val smallest = min(max(MIN_SIZE, MIN_SIZE * ratio), largest)
            newWidth = wanted.coerceIn(smallest, largest)
            newHeight = newWidth / ratio
        }

        val x = if (corner.isLeft) anchorX - newWidth else anchorX
        val y = if (corner.isTop) anchorY - newHeight else anchorY
        return CropRect(x, y, x + newWidth, y + newHeight)
    }

    companion object {
        const val MIN_SIZE = 0.2f
        private const val EPSILON = 0.001f
        val FULL = CropRect()

        /** Turns a pixel aspect ratio (width / height) into frame fractions for a given photo. */
        fun normalizedRatio(aspect: Float, photoWidth: Int, photoHeight: Int): Float =
            aspect * photoHeight / photoWidth

        /** Largest centered frame with the normalized [ratio]. */
        fun centered(ratio: Float): CropRect {
            val w = if (ratio >= 1f) 1f else ratio
            val h = if (ratio >= 1f) 1f / ratio else 1f
            val x = (1f - w) / 2f
            val y = (1f - h) / 2f
            return CropRect(x, y, x + w, y + h)
        }
    }
}
