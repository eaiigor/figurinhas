package dev.igorlima.figurinhas.sticker

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StickerRendererTest {

    private fun solid(w: Int, h: Int, color: Int) =
        Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { eraseColor(color) }

    private fun redCircle(): Bitmap {
        val bmp = Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888)
        Canvas(bmp).drawCircle(200f, 200f, 150f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.RED })
        return bmp
    }

    @Test fun output_is_512_square() {
        val out = renderSticker(solid(300, 900, Color.BLUE), Border())
        assertEquals(512, out.width)
        assertEquals(512, out.height)
        assertEquals(Bitmap.Config.ARGB_8888, out.config)
    }

    @Test fun full_image_corners_transparent() {
        val out = renderSticker(solid(1000, 500, Color.RED), Border())
        assertEquals(0, Color.alpha(out.getPixel(0, 0)))
        assertEquals(Color.RED, out.getPixel(256, 256))
    }

    @Test fun no_border_keeps_margin() {
        val out = renderSticker(solid(500, 500, Color.RED), Border())
        assertEquals(0, Color.alpha(out.getPixel(10, 256)))
    }

    @Test fun border_paints_white_around() {
        val out = renderSticker(redCircle(), Border(enabled = true, widthPx = 12, color = Color.WHITE))
        // Círculo ocupa da margem (16+12) até 512-28; logo fora da borda esquerda do círculo há branco.
        val whiteJustOutside = (16 until 40).any { x -> out.getPixel(x, 256) == Color.WHITE }
        assertTrue("esperava contorno branco à esquerda do círculo", whiteJustOutside)
        assertEquals(Color.RED, out.getPixel(256, 256))
    }

    @Test fun opaqueBounds_null_when_empty() {
        assertNull(opaqueBounds(Bitmap.createBitmap(50, 50, Bitmap.Config.ARGB_8888)))
    }

    @Test fun opaqueBounds_finds_box() {
        val bmp = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
        Canvas(bmp).drawRect(10f, 20f, 30f, 60f, Paint().apply { color = Color.BLACK })
        val r = opaqueBounds(bmp)!!
        assertEquals(10, r.left); assertEquals(20, r.top); assertEquals(30, r.right); assertEquals(60, r.bottom)
    }
}
