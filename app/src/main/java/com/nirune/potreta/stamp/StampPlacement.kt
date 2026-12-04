package com.nirune.potreta.stamp

import kotlin.math.max
import kotlin.math.min

/** Final scale and top left corner of a moved stamp, in photo pixels. */
data class PlacedStamp(val scale: Float, val left: Float, val top: Float)

/**
 * A user chosen spot and size for the stamp. [x] and [y] are fractions of the free space around
 * the stamp (0 = left or top edge, 1 = right or bottom edge), so one choice fits any photo size,
 * aspect ratio and template.
 */
data class StampPlacement(val x: Float, val y: Float, val scale: Float = 1f) {

    /** Places a stamp block of [boxWidth] x [boxHeight] pixels, always fully inside the photo. */
    fun resolve(boxWidth: Float, boxHeight: Float, width: Int, height: Int): PlacedStamp {
        val margin = margin(width, height)
        val largest = min((width - 2 * margin) / boxWidth, (height - 2 * margin) / boxHeight)
        val applied = min(scale.coerceIn(MIN_SCALE, MAX_SCALE), largest)
        val freeX = max(0f, width - 2 * margin - boxWidth * applied)
        val freeY = max(0f, height - 2 * margin - boxHeight * applied)
        return PlacedStamp(
            scale = applied,
            left = margin + x.coerceIn(0f, 1f) * freeX,
            top = margin + y.coerceIn(0f, 1f) * freeY
        )
    }

    companion object {
        const val MIN_SCALE = 0.5f
        const val MAX_SCALE = 1.8f
        private const val MARGIN_FRACTION = 0.025f

        private fun margin(width: Int, height: Int): Float = MARGIN_FRACTION * min(width, height)

        /** The placement that puts the block's top left corner at ([left], [top]), or as close as fits. */
        fun at(
            left: Float,
            top: Float,
            boxWidth: Float,
            boxHeight: Float,
            width: Int,
            height: Int,
            scale: Float
        ): StampPlacement {
            val size = StampPlacement(0f, 0f, scale).resolve(boxWidth, boxHeight, width, height).scale
            val margin = margin(width, height)
            val freeX = width - 2 * margin - boxWidth * size
            val freeY = height - 2 * margin - boxHeight * size
            return StampPlacement(
                x = if (freeX > 0f) ((left - margin) / freeX).coerceIn(0f, 1f) else 0f,
                y = if (freeY > 0f) ((top - margin) / freeY).coerceIn(0f, 1f) else 0f,
                scale = scale.coerceIn(MIN_SCALE, MAX_SCALE)
            )
        }
    }
}
