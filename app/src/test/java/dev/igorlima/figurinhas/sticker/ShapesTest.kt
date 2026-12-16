package dev.igorlima.figurinhas.sticker

import android.graphics.Bitmap
import android.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ShapesTest {
    private fun alpha(b: Bitmap, x: Float, y: Float) = Color.alpha(b.getPixel(x.toInt(), y.toInt()))

    @Test fun every_shape_has_opaque_center_and_only_the_square_has_corners() {
        for (kind in ShapeKind.values()) {
            val spec = ShapeSpec(kind)
            val m = shapeMask(300, 300, spec)
            val box = shapeBox(300, 300, spec)
            assertEquals("$kind centro", 255, alpha(m, box.centerX(), box.centerY()))
            val i = 2f
            for ((x, y) in listOf(box.left + i to box.top + i, box.right - i to box.top + i, box.left + i to box.bottom - i, box.right - i to box.bottom - i)) {
                assertEquals("$kind canto", if (kind == ShapeKind.SQUARE) 255 else 0, alpha(m, x, y))
            }
            if (kind == ShapeKind.SQUARE) {
                assertEquals(255, alpha(m, box.left + i, box.centerY()))
                assertEquals(255, alpha(m, box.centerX(), box.top + i))
            }
        }
    }

    @Test fun square_border_has_sharp_corners() {
        val azul = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.BLUE) }
        val borda = Border(enabled = true, widthPx = 20)
        val i = STICKER_MARGIN + 1f
        assertEquals(255, alpha(renderSticker(azul, borda, sharpCorners = true), i, i))
        assertEquals(0, alpha(renderSticker(azul, borda), i, i))
    }

    @Test fun heart_has_top_notch() {
        val spec = ShapeSpec(ShapeKind.HEART)
        val m = shapeMask(300, 300, spec)
        val b = shapeBox(300, 300, spec)
        assertEquals(0, alpha(m, b.centerX(), b.top + b.height() * 0.08f))
        assertEquals(255, alpha(m, b.left + b.width() * 0.25f, b.top + b.height() * 0.25f))
        assertEquals(255, alpha(m, b.left + b.width() * 0.75f, b.top + b.height() * 0.25f))
    }

    @Test fun size_is_clamped() {
        assertEquals(0.2f, ShapeSpec(size = 0f).clamped().size)
        assertEquals(1f, ShapeSpec(size = 5f).clamped().size)
    }

    @Test fun center_is_clamped() {
        val c = ShapeSpec(cx = -3f, cy = 9f).clamped()
        assertEquals(0f, c.cx); assertEquals(1f, c.cy)
        assertTrue(opaqueFraction(shapeMask(200, 200, c)) > 0f)
    }

    @Test fun box_uses_smaller_side() {
        val b = shapeBox(400, 200, ShapeSpec(size = 0.5f))
        assertEquals(100f, b.width(), 0.01f); assertEquals(100f, b.height(), 0.01f)
        assertEquals(200f, b.centerX(), 0.01f); assertEquals(100f, b.centerY(), 0.01f)
    }
}
