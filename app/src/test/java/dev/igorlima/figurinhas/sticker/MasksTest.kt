package dev.igorlima.figurinhas.sticker

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MasksTest {
    private val quadrado = listOf(PontoN(0.2f, 0.2f), PontoN(0.8f, 0.2f), PontoN(0.8f, 0.8f), PontoN(0.2f, 0.8f))

    private fun alpha(b: Bitmap, x: Int, y: Int) = Color.alpha(b.getPixel(x, y))

    @Test fun square_trace_is_opaque_inside_and_clear_outside() {
        val m = lassoMask(200, 100, quadrado)!!
        assertEquals(200, m.width); assertEquals(100, m.height)
        assertEquals(255, alpha(m, 100, 50))
        assertEquals(0, alpha(m, 5, 5))
        assertEquals(0, alpha(m, 195, 95))
    }

    @Test fun open_trace_is_closed() {
        // Triângulo sem repetir o primeiro ponto: o lado de volta (fim → começo) também fecha.
        val m = lassoMask(200, 200, listOf(PontoN(0.1f, 0.1f), PontoN(0.9f, 0.1f), PontoN(0.1f, 0.9f)))!!
        assertEquals(255, alpha(m, 40, 100))
        assertEquals(0, alpha(m, 170, 170))
    }

    @Test fun tiny_trace_is_refused() {
        val minusculo = listOf(PontoN(0.5f, 0.5f), PontoN(0.52f, 0.5f), PontoN(0.52f, 0.52f), PontoN(0.5f, 0.52f))
        assertNull(lassoMask(200, 200, minusculo))
        assertNull(lassoMask(200, 200, listOf(PontoN(0.1f, 0.1f), PontoN(0.9f, 0.9f))))
        assertNull(lassoMask(200, 200, emptyList()))
    }

    @Test fun figure_eight_has_no_empty_result() {
        val oito = listOf(PontoN(0.1f, 0.1f), PontoN(0.9f, 0.9f), PontoN(0.9f, 0.1f), PontoN(0.1f, 0.9f))
        val m = lassoMask(200, 200, oito)
        assertNotNull(m)
        assertTrue(opaqueFraction(m!!) > 0.1f)
    }

    @Test fun grow_adds_margin() {
        val m = lassoMask(200, 100, quadrado, growPx = 10f)!!
        assertEquals(255, alpha(m, 36, 50))
        assertEquals(0, alpha(lassoMask(200, 100, quadrado)!!, 36, 50))
    }

    @Test fun smooth_keeps_shape_and_adds_points() {
        val s = smoothTrace(quadrado, passes = 3)
        assertEquals(32, s.size)
        s.forEach { assertTrue(it.x in 0.2f..0.8f && it.y in 0.2f..0.8f) }
    }

    @Test fun apply_mask_makes_outside_transparent() {
        val src = Bitmap.createBitmap(200, 100, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) }
        val out = applyMask(src, lassoMask(200, 100, quadrado)!!)
        assertEquals(0, alpha(out, 5, 5))
        assertEquals(Color.RED, out.getPixel(100, 50))
    }

    @Test fun apply_mask_scales_smaller_mask() {
        val src = Bitmap.createBitmap(400, 200, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) }
        val out = applyMask(src, lassoMask(200, 100, quadrado)!!)
        assertEquals(255, alpha(out, 200, 100))
        assertEquals(0, alpha(out, 10, 10))
    }

    @Test fun intersect_keeps_only_overlap() {
        fun metade(esquerda: Boolean) = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888).also {
            val p = Paint().apply { color = Color.WHITE }
            if (esquerda) Canvas(it).drawRect(0f, 0f, 50f, 100f, p) else Canvas(it).drawRect(0f, 0f, 100f, 50f, p)
        }
        val m = intersectMasks(metade(true), metade(false))
        assertEquals(255, alpha(m, 20, 20))
        assertEquals(0, alpha(m, 80, 20))
        assertEquals(0, alpha(m, 20, 80))
        assertEquals(0.25f, opaqueFraction(m), 0.01f)
    }
}
