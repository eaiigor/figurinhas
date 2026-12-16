package dev.igorlima.figurinhas.sticker

import android.graphics.Bitmap
import android.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CropTest {
    private val meio = CropSpec(0.25f, 0.25f, 0.75f, 0.75f)

    private fun igual(e: CropSpec, r: CropSpec) {
        assertEquals(e.left, r.left, 1e-4f); assertEquals(e.top, r.top, 1e-4f)
        assertEquals(e.right, r.right, 1e-4f); assertEquals(e.bottom, r.bottom, 1e-4f)
    }

    @Test fun mover_mantem_o_tamanho_e_para_na_beira() {
        igual(CropSpec(0.35f, 0.15f, 0.85f, 0.65f), meio.moved(0.1f, -0.1f))
        igual(CropSpec(0.5f, 0f, 1f, 0.5f), meio.moved(3f, -3f))
    }

    @Test fun puxar_um_canto_so_muda_os_lados_dele() {
        igual(CropSpec(0.35f, 0.3f, 0.75f, 0.75f), meio.resized(CropSides(left = true, top = true), 0.1f, 0.05f))
        igual(CropSpec(0.25f, 0.25f, 1f, 0.75f), meio.resized(CropSides(right = true), 9f, 9f))
    }

    @Test fun nao_encolhe_abaixo_do_minimo() {
        val r = meio.resized(CropSides(left = true), 9f, 0f)
        assertEquals(CROP_MIN_SIZE, r.right - r.left, 1e-4f)
        val z = meio.zoomed(1000f)
        assertEquals(CROP_MIN_SIZE, z.right - z.left, 1e-4f)
    }

    @Test fun aproximar_encolhe_o_corte_em_volta_do_centro() {
        igual(CropSpec(0.375f, 0.375f, 0.625f, 0.625f), meio.zoomed(2f))
    }

    @Test fun afastar_mantem_a_proporcao_e_fica_dentro_da_foto() {
        val z = CropSpec(0f, 0f, 0.5f, 0.25f).zoomed(0.01f)
        assertEquals(1f, z.right - z.left, 1e-4f)
        assertEquals(0.5f, z.bottom - z.top, 1e-4f)
        assertTrue(z.top >= 0f && z.bottom <= 1f)
    }

    @Test fun corta_os_pixels_certos() {
        val foto = Bitmap.createBitmap(100, 50, Bitmap.Config.ARGB_8888)
        foto.eraseColor(Color.BLUE)
        for (x in 50 until 100) for (y in 0 until 50) foto.setPixel(x, y, Color.RED)
        val c = cropBitmap(foto, CropSpec(0.5f, 0f, 1f, 1f))
        assertEquals(50, c.width); assertEquals(50, c.height)
        assertEquals(Color.RED, c.getPixel(0, 0))
    }

    @Test fun foto_inteira_nao_copia() {
        val foto = Bitmap.createBitmap(10, 10, Bitmap.Config.ARGB_8888)
        assertSame(foto, cropBitmap(foto, CropSpec()))
    }
}
