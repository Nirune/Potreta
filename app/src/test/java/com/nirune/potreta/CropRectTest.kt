package com.nirune.potreta

import com.nirune.potreta.stamp.CropCorner
import com.nirune.potreta.stamp.CropRect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CropRectTest {

    private fun assertRect(expected: CropRect, actual: CropRect) {
        assertEquals(expected.left, actual.left, 0.0001f)
        assertEquals(expected.top, actual.top, 0.0001f)
        assertEquals(expected.right, actual.right, 0.0001f)
        assertEquals(expected.bottom, actual.bottom, 0.0001f)
    }

    @Test
    fun squareOnLandscapePhotoIsCentered() {
        val ratio = CropRect.normalizedRatio(1f, 1600, 900)
        assertRect(CropRect(0.21875f, 0f, 0.78125f, 1f), CropRect.centered(ratio))
    }

    @Test
    fun moveStopsAtTheEdges() {
        val frame = CropRect(0.2f, 0.2f, 0.6f, 0.6f)
        assertRect(CropRect(0.6f, 0f, 1f, 0.4f), frame.moved(5f, -5f))
    }

    @Test
    fun freeResizeKeepsTheOppositeCornerAndMinimumSize() {
        val frame = CropRect.FULL.resized(CropCorner.TOP_LEFT, 2f, 0.5f, null)
        assertRect(CropRect(1f - CropRect.MIN_SIZE, 0.5f, 1f, 1f), frame)
    }

    @Test
    fun lockedResizeKeepsTheRatioInsideThePhoto() {
        val start = CropRect(0.25f, 0.25f, 0.75f, 0.5f)
        val frame = start.resized(CropCorner.BOTTOM_RIGHT, 5f, 0f, 2f)
        assertEquals(2f, frame.width / frame.height, 0.0001f)
        assertRect(CropRect(0.25f, 0.25f, 1f, 0.625f), frame)
        assertTrue(!frame.isFull)
    }
}
