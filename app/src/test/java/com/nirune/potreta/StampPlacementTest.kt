package com.nirune.potreta

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import com.nirune.potreta.stamp.OverlayRenderer
import com.nirune.potreta.stamp.StampPlacement
import com.nirune.potreta.stamp.StampTemplate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StampPlacementTest {

    @Test
    fun resolvedBlockStaysInsideThePhoto() {
        val placed = StampPlacement(1f, 1f, 1.8f).resolve(900f, 300f, 1000, 1000)
        assertTrue(placed.left >= 0f && placed.top >= 0f)
        assertTrue(placed.left + 900f * placed.scale <= 1000.01f)
        assertTrue(placed.top + 300f * placed.scale <= 1000.01f)
    }

    @Test
    fun placementFromACornerRoundTrips() {
        val start = StampPlacement(0.3f, 0.7f, 1.2f)
        val placed = start.resolve(300f, 200f, 1200, 1600)
        val back = StampPlacement.at(placed.left, placed.top, 300f, 200f, 1200, 1600, 1.2f)
        assertEquals(start.x, back.x, 0.001f)
        assertEquals(start.y, back.y, 0.001f)
    }

    @Test
    fun everyTemplateCanBeMovedToTheTopRight() {
        val dir = File("build/placement").apply { mkdirs() }
        for (template in StampTemplate.entries) {
            val bitmap = Bitmap.createBitmap(1086, 1448, Bitmap.Config.ARGB_8888)
            OverlayRenderer.draw(
                canvas = Canvas(bitmap),
                width = bitmap.width,
                height = bitmap.height,
                time = "09:30",
                date = "Senin, 30 November 2026",
                address = "Jl. Pekapuran Laut No. 12, Banjarmasin",
                code = "ABCDEFGHJK1234",
                template = template,
                stampTimeMillis = 1_796_000_000_000L,
                placement = StampPlacement(1f, 0f, 0.7f)
            )
            var left = bitmap.width
            var bottom = 0
            // VHS keeps its REC tag in the top left corner, so only look below it there.
            val from = if (template == StampTemplate.VHS) 140 else 0
            for (y in from until bitmap.height step 2) {
                for (x in 0 until bitmap.width step 2) {
                    if (Color.alpha(bitmap.getPixel(x, y)) > 40) {
                        if (x < left) left = x
                        if (y > bottom) bottom = y
                    }
                }
            }
            FileOutputStream(File(dir, "${template.name}.png")).use {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
            assertTrue("$template left $left", left > 150)
            assertTrue("$template bottom $bottom", bottom < 700)
        }
    }
}
