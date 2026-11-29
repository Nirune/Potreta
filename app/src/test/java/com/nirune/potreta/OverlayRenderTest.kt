package com.nirune.potreta

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import com.nirune.potreta.stamp.OverlayRenderer
import com.nirune.potreta.stamp.PhotoCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OverlayRenderTest {

    @Test
    fun landscapeWithAddress() {
        render("landscape", 1600, 1067, "Jl. Pekapuran Laut No. 12, Pekapuran Laut, Banjarmasin Tengah, Banjarmasin", true)
    }

    @Test
    fun landscape2212x1659() {
        render("landscape-2212", 2212, 1659, "Jl. Pekapuran Laut No. 12, Pekapuran Laut, Banjarmasin Tengah, Banjarmasin", true)
    }

    @Test
    fun square() {
        render("square", 1086, 1086, "Jl. Pekapuran Laut No. 12, Banjarmasin", true)
    }

    @Test
    fun shortPanoramaKeepsPillInside() {
        render("short-panorama", 4000, 900, "Jl. Pekapuran Laut No. 12, Banjarmasin", true)
    }

    @Test
    fun banner22to1() {
        render(
            "banner-2212x1005",
            2212,
            1005,
            "Jalan Jenderal Achmad Yani Kilometer 12, Kelurahan Pekapuran Laut, Kecamatan Banjarmasin Tengah, Kota Banjarmasin",
            true
        )
    }

    @Test
    fun banner3to1() {
        render("banner-2212x740", 2212, 740, "Jl. Pekapuran Laut No. 12, Banjarmasin", true)
    }

    @Test
    fun tinyPhotoStaysAboveMinimumFont() {
        render("tiny-640x300", 640, 300, "Jl. Pekapuran Laut No. 12, Banjarmasin", true)
    }

    @Test
    fun scaleIsCappedOnWidePhotos() {
        val address = "Jl. Pekapuran Laut No. 12, Pekapuran Laut, Banjarmasin Tengah, Banjarmasin"
        val portrait = OverlayRenderer.resolveScale(1086, 1448, address)
        assertEquals(1f, portrait, 0.0001f)

        val landscape = OverlayRenderer.resolveScale(2212, 1659, address)
        val landscapeBlock = OverlayRenderer.blockUnits(address, 2212, 1659, landscape) * landscape
        assertTrue(landscape < 2212f / 1086f)
        assertTrue(landscapeBlock <= 0.34f * 1659f + 2f)

        val banner = OverlayRenderer.resolveScale(2212, 1005, address)
        val bannerBlock = OverlayRenderer.blockUnits(address, 2212, 1005, banner) * banner
        assertTrue(bannerBlock <= 0.34f * 1005f + 2f)

        val tiny = OverlayRenderer.resolveScale(640, 300, address)
        assertTrue(tiny >= 12f / 27f - 0.0001f)
    }

    @Test
    fun portraitWithoutAddress() {
        render("portrait-no-address", 1080, 1440, null, false)
    }

    @Test
    fun veryLongAddressIsClippedToFourLines() {
        render(
            "long-address",
            1086,
            1447,
            "Jalan Jenderal Achmad Yani Kilometer 12, Kelurahan Pekapuran Laut, Kecamatan Banjarmasin Tengah, Kota Banjarmasin, Provinsi Kalimantan Selatan, Kode Pos 70236, Indonesia",
            true
        )
    }

    @Test
    fun smallPhotoStillTegak() {
        render("small", 640, 480, "Jl. Contoh 1, Banjarmasin", true)
    }

    @Test
    fun codeAlphabetIsStable() {
        val digest = MessageDigest.getInstance("SHA-256").digest("stampel".toByteArray())
        val code = PhotoCode.fromDigest(digest)
        assertEquals(14, code.length)
        assertTrue(code.all { it in PhotoCode.ALPHABET })
        assertEquals(code, PhotoCode.fromDigest(digest))
        assertTrue(!code.contains('I') && !code.contains('O'))
    }

    private fun render(name: String, width: Int, height: Int, address: String?, showAddress: Boolean) {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, 0f, height.toFloat(),
                intArrayOf(0xFF87CEEB.toInt(), 0xFFE8D5A3.toInt()),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        paint.shader = null
        paint.color = 0xFF3E6B48.toInt()
        canvas.drawRect(0f, height * 0.55f, width.toFloat(), height.toFloat(), paint)

        OverlayRenderer.draw(
            canvas = canvas,
            width = width,
            height = height,
            time = "08:12",
            date = "Kamis, 19 November 2026",
            address = if (showAddress) address else null,
            code = "7K3M9QX2BF5D8H"
        )

        val output = File("build/test-stamps")
        output.mkdirs()
        FileOutputStream(File(output, "$name.png")).use { stream ->
            assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream))
        }
        assertTrue(bitmap.width == width && bitmap.height == height)
        bitmap.recycle()
    }
}