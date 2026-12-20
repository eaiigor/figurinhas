package dev.igorlima.figurinhas.video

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
class TrechoTest {
    private val t = Trecho(5_000, 8_000, 60_000)

    @Test fun comeca_com_tres_segundos_ou_o_video_todo() {
        assertEquals(3_000, Trecho.inicial(60_000).duracao)
        assertEquals(1_200, Trecho.inicial(1_200).duracao)
    }

    @Test fun pontas_respeitam_meio_segundo_e_dez_segundos() {
        assertEquals(7_500, t.comInicio(9_000).inicio)
        assertEquals(0, t.comInicio(-4_000).inicio)
        assertEquals(5_500, t.comFim(1_000).fim)
        assertEquals(15_000, t.comFim(40_000).fim)
        assertEquals(40_000, Trecho(45_000, 50_000, 60_000).comInicio(0).inicio)
    }

    @Test fun mover_mantem_a_duracao_e_nao_sai_do_video() {
        assertEquals(Trecho(57_000, 60_000, 60_000), t.movidoPara(99_000))
        assertEquals(Trecho(0, 3_000, 60_000), t.movidoPara(-1))
    }

    @Test fun video_menor_que_o_minimo_nao_quebra() {
        val curto = Trecho.inicial(300)
        assertEquals(curto, curto.comInicio(200).comFim(0).movidoPara(100))
    }

    @Test fun quadros_por_trecho() {
        assertEquals(30, Trecho(0, 2_000, 9_000).momentos().size)
        assertEquals(60, Trecho(0, 4_000, 9_000).momentos().size)
        assertEquals(60, Trecho(0, 10_000, 10_000).momentos().size)
        val m = t.momentos()
        assertEquals(5_000, m.first())
        assertTrue(m.last() < 8_000)
    }

    @Test fun enquadre_corta_o_lado_escolhido() {
        val b = Bitmap.createBitmap(200, 100, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) }
        for (x in 100 until 200) for (y in 0 until 100) b.setPixel(x, y, Color.BLUE)
        assertEquals(Color.RED, enquadrar(b, Enquadre(px = 0f)).getPixel(50, 50))
        assertEquals(Color.BLUE, enquadrar(b, Enquadre(px = 1f)).getPixel(50, 50))
        assertEquals(200, enquadrar(b, Enquadre(inteiro = true)).width)
    }

    @Test fun quadro_pedido_no_tamanho_da_figurinha() {
        assertEquals(910 to 512, tamanhoDoQuadro(1920, 1080, Enquadre()))
        assertEquals(512 to 288, tamanhoDoQuadro(1920, 1080, Enquadre(inteiro = true)))
        assertEquals(100 to 100, tamanhoDoQuadro(100, 100, Enquadre()))
    }
}
