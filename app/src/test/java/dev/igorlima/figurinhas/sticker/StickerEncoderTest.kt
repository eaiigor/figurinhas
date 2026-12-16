package dev.igorlima.figurinhas.sticker

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StickerEncoderTest {

    private fun noisy(): Bitmap {
        val rnd = Random(42)
        val pixels = IntArray(512 * 512) { Color.rgb(rnd.nextInt(256), rnd.nextInt(256), rnd.nextInt(256)) }
        return Bitmap.createBitmap(pixels, 512, 512, Bitmap.Config.ARGB_8888)
    }

    @Test fun noisy_sticker_fits_limit() {
        val bytes = encodeStickerWebp(noisy())
        assertTrue("tamanho ${bytes.size}", bytes.size <= MAX_STICKER_BYTES)
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        assertEquals(512, decoded.width)
        assertEquals(512, decoded.height)
    }

    @Config(sdk = [28])
    @Test fun noisy_sticker_fits_limit_on_old_android() {
        assertTrue(encodeStickerWebp(noisy()).size <= MAX_STICKER_BYTES)
    }

    @Test fun simple_sticker_is_webp() {
        val bytes = encodeStickerWebp(Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) })
        assertArrayEquals("RIFF".toByteArray(), bytes.copyOfRange(0, 4))
        assertArrayEquals("WEBP".toByteArray(), bytes.copyOfRange(8, 12))
    }

    @Test fun tray_is_96_png_under_limit() {
        val bytes = encodeTrayPng(noisy())
        assertTrue(bytes.size <= MAX_TRAY_BYTES)
        assertArrayEquals(byteArrayOf(0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte()), bytes.copyOfRange(0, 4))
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        assertEquals(96, decoded.width)
        assertEquals(96, decoded.height)
    }
}
