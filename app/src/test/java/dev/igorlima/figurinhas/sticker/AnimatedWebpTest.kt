package dev.igorlima.figurinhas.sticker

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
import org.robolectric.annotation.GraphicsMode
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Random
import kotlin.math.abs

/** Duração de cada quadro de um WebP animado, lida do arquivo. */
fun duracoes(webp: ByteArray): List<Int> {
    val b = ByteBuffer.wrap(webp).order(ByteOrder.LITTLE_ENDIAN)
    val r = mutableListOf<Int>()
    var i = 12
    while (i + 8 <= webp.size) {
        val t = b.getInt(i + 4)
        if (String(webp, i, 4) == "ANMF") r += b.getInt(i + 8 + 12) and 0xFFFFFF
        i += 8 + t + (t and 1)
    }
    assertEquals("os blocos têm que fechar certinho no fim do arquivo", webp.size, i)
    assertEquals(webp.size - 8, b.getInt(4))
    return r
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AnimatedWebpTest {
    private fun liso(cor: Int) = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888).apply { eraseColor(cor) }

    /** Chiado colorido: o pior caso para comprimir. */
    private fun chiado(semente: Long) = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888).apply {
        val r = Random(semente)
        setPixels(IntArray(512 * 512) { r.nextInt() or (0xFF shl 24) }, 0, 512, 0, 0, 512, 512)
    }

    @Test fun guarda_todos_os_quadros_e_a_duracao() {
        val webp = encodeAnimatedSticker(List(30) { liso(if (it % 2 == 0) Color.RED else Color.BLUE) }, 2_000)
        assertEquals("RIFF", String(webp, 0, 4))
        assertEquals(List(30) { 66 }, duracoes(webp))
    }

    @Test fun primeiro_quadro_abre_como_imagem_normal() {
        val webp = encodeAnimatedSticker(listOf(liso(Color.RED), liso(Color.BLUE)), 1_000)
        val parado = firstFrameOf(webp)!!
        val b = BitmapFactory.decodeByteArray(parado, 0, parado.size)
        assertNotNull(b)
        assertEquals(512, b.width)
        assertTrue(abs(Color.red(b.getPixel(256, 256)) - 255) < 12 && Color.blue(b.getPixel(256, 256)) < 12)
    }

    @Test fun transparencia_continua() {
        val webp = encodeAnimatedSticker(listOf(liso(Color.TRANSPARENT), liso(Color.TRANSPARENT)), 1_000)
        val p = firstFrameOf(webp)!!
        assertEquals(0, Color.alpha(BitmapFactory.decodeByteArray(p, 0, p.size).getPixel(10, 10)))
    }

    @Test fun webp_parado_nao_tem_quadro() = assertNull(firstFrameOf(encodeStickerWebp(liso(Color.RED))))

    @Test fun nunca_passa_do_limite_e_tira_quadros_se_precisar() {
        val quadros = List(24) { chiado(it.toLong()) }
        val limite = 900_000
        val webp = encodeAnimatedSticker(quadros, 3_000, limite)
        assertTrue(webp.size <= limite)
        assertTrue("sobraram ${duracoes(webp).size} quadros", duracoes(webp).size < 24)
        assertTrue(duracoes(webp).sum() in 2_900..3_000)
    }

    @Test(expected = IllegalStateException::class)
    fun avisa_quando_nao_cabe_de_jeito_nenhum() { encodeAnimatedSticker(List(6) { chiado(it.toLong()) }, 1_000, 5_000) }

    @Test fun dez_segundos_no_maximo() {
        val webp = encodeAnimatedSticker(List(60) { liso(Color.GREEN) }, 12_000)
        assertTrue(duracoes(webp).sum() <= 10_000)
    }
}
