package dev.igorlima.figurinhas.sticker

import android.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TraceCheckTest {
    @Test fun tap_and_two_points_are_too_small() {
        assertFalse(traceIsBigEnough(listOf(PontoN(0.5f, 0.5f))))
        assertFalse(traceIsBigEnough(listOf(PontoN(0.1f, 0.1f), PontoN(0.2f, 0.2f))))
    }

    @Test fun tiny_square_is_too_small_and_normal_one_is_fine() {
        // 5% de lado = 0,25% da foto (abaixo de 1%); 50% de lado = 25%.
        assertFalse(traceIsBigEnough(listOf(PontoN(0f, 0f), PontoN(0.05f, 0f), PontoN(0.05f, 0.05f), PontoN(0f, 0.05f))))
        assertTrue(traceIsBigEnough(listOf(PontoN(0.2f, 0.2f), PontoN(0.7f, 0.2f), PontoN(0.7f, 0.7f), PontoN(0.2f, 0.7f))))
    }

    @Test fun figure_eight_counts_both_loops() {
        val oito = listOf(PontoN(0.1f, 0.1f), PontoN(0.9f, 0.9f), PontoN(0.9f, 0.1f), PontoN(0.1f, 0.9f))
        assertTrue(traceIsBigEnough(oito))
    }

    @Test fun border_on_screen_matches_sticker_proportion() {
        // Borda de 12px numa figurinha de 512: o conteúdo ocupa 512 - 2*(16+12) = 456px.
        // Se a forma aparece com 228px na tela (metade), a borda na tela tem 6px.
        assertEquals(6f, borderOnScreen(Border(enabled = true, widthPx = 12, color = Color.WHITE), 228f), 0.01f)
        assertEquals(0f, borderOnScreen(Border(enabled = false, widthPx = 12), 228f), 0.0f)
    }
}
