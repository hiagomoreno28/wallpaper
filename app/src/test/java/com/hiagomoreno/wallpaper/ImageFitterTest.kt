package com.hiagomoreno.wallpaper

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class ImageFitterTest {
    private val w = 1080
    private val h = 2400

    private fun png(width: Int, height: Int, color: Int): ByteArray {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(color)
        return ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
    }

    private fun fit(source: ByteArray): Bitmap? =
        ImageFitter.toWallpaperPng(w, h) { source.inputStream() }
            ?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }

    @Test
    fun `imagem gigante nunca passa do limite de memoria`() {
        for ((sw, sh) in listOf(12000 to 9000, 9000 to 12000, 30000 to 2500, 16000 to 1000, 4000 to 3000)) {
            val s = ImageFitter.sampleSize(sw, sh, w, h)
            assertTrue("$sw x $sh", (sw / s).toLong() * (sh / s) <= 4L * w * h)
        }
    }

    @Test
    fun `imagem do tamanho da tela nao perde resolucao`() {
        assertEquals(1, ImageFitter.sampleSize(w, h, w, h))
        assertEquals(1, ImageFitter.sampleSize(500, 500, w, h))
        assertEquals(2, ImageFitter.sampleSize(w * 2, h * 2, w, h))
    }

    @Test
    fun `resultado tem o tamanho da tela e a cor da imagem`() {
        for ((sw, sh) in listOf(300 to 200, 4000 to 500, 500 to 4000, w to h)) {
            val out = fit(png(sw, sh, Color.RED))
            assertNotNull(out)
            assertEquals(w, out!!.width)
            assertEquals(h, out.height)
            for ((x, y) in listOf(0 to 0, w - 1 to 0, 0 to h - 1, w - 1 to h - 1, w / 2 to h / 2)) {
                assertEquals("$sw x $sh em $x,$y", Color.RED, out.getPixel(x, y))
            }
        }
    }

    @Test
    fun `imagem transparente vira opaca`() {
        val out = fit(png(300, 300, Color.TRANSPARENT))!!
        assertEquals(Color.BLACK, out.getPixel(w / 2, h / 2))
    }

    @Test
    fun `arquivo que nao e imagem devolve null`() {
        assertNull(fit("isto não é uma imagem".toByteArray()))
        assertNull(ImageFitter.toWallpaperPng(w, h) { null })
    }
}
