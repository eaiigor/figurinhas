package dev.igorlima.figurinhas.sticker

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Typeface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StickerTextTest {
    private fun desenhar(spec: TextSpec): Bitmap {
        val bmp = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
        drawStickerText(Canvas(bmp), 512, spec, Typeface.DEFAULT_BOLD)
        return bmp
    }

    private fun opacos(b: Bitmap, x0: Int, y0: Int, x1: Int, y1: Int): Int {
        var n = 0
        for (y in y0 until y1) for (x in x0 until x1) if (Color.alpha(b.getPixel(x, y)) > 0) n++
        return n
    }

    @Test fun text_is_drawn_around_its_center() {
        val b = desenhar(TextSpec("MMMM", cx = 0.5f, cy = 0.5f, size = 0.2f))
        assertTrue(opacos(b, 156, 206, 356, 306) > 2000)
        assertEquals(0, opacos(b, 0, 0, 100, 100))
    }

    @Test fun text_moves_with_center() {
        val b = desenhar(TextSpec("MMMM", cx = 0.5f, cy = 0.15f, size = 0.12f))
        assertTrue(opacos(b, 100, 40, 412, 115) > 500)
        assertEquals(0, opacos(b, 0, 300, 512, 512))
    }

    @Test fun blank_text_draws_nothing() {
        assertEquals(0, opacos(desenhar(TextSpec("   ")), 0, 0, 512, 512))
    }

    @Test fun spec_is_clamped() {
        val c = TextSpec("oi", cx = 3f, cy = -1f, size = 9f, rotation = 400f).clamped()
        assertEquals(1f, c.cx)
        assertEquals(0f, c.cy)
        assertEquals(TEXT_MAX_SIZE, c.size)
        assertEquals(40f, c.rotation, 0.001f)
        assertEquals(TEXT_MIN_SIZE, TextSpec("oi", size = 0f).clamped().size)
    }

    @Test fun outline_contrasts_with_fill() {
        assertEquals(Color.BLACK, outlineFor(Color.WHITE))
        assertEquals(Color.BLACK, outlineFor(0xFFFFE14D.toInt()))
        assertEquals(Color.WHITE, outlineFor(Color.BLACK))
        assertEquals(Color.WHITE, outlineFor(0xFF2D46F5.toInt()))
    }

    @Test fun every_font_has_a_name() {
        assertEquals(8, FontKind.values().size)
        assertTrue(FontKind.values().all { it.label.isNotBlank() })
    }
}
