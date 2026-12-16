package dev.igorlima.figurinhas.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w393dp-h851dp")
class QuadroDeCoresTest {
    @get:Rule val tela = createComposeRule()

    @Test fun `no meio a cor e viva, em cima clara e embaixo escura`() {
        assertEquals(Color.Red, corDoQuadro(0f, 0.5f))
        assertTrue(corDoQuadro(0f, 0f).luminance() > 0.6f)
        assertTrue(corDoQuadro(0f, 1f).luminance() < 0.05f)
    }

    @Test fun `a coluna da direita e de cinzas, do branco ao preto`() {
        assertEquals(Color.White, corDoQuadro(1f, 0f))
        assertEquals(Color.Black, corDoQuadro(1f, 1f))
        val c = corDoQuadro(0.97f, 0.5f)
        assertEquals(c.red, c.green, 0.001f); assertEquals(c.green, c.blue, 0.001f)
    }

    @Test fun `a bolinha volta para onde a cor foi escolhida`() {
        for (p in listOf(Offset(0.1f, 0.2f), Offset(0.5f, 0.5f), Offset(0.8f, 0.85f), Offset(0.3f, 0.7f))) {
            val volta = lugarNoQuadro(corDoQuadro(p.x, p.y))
            assertEquals("$p", p.x, volta.x, 0.01f)
            assertEquals("$p", p.y, volta.y, 0.01f)
        }
        assertEquals(0.5f, lugarNoQuadro(corDoQuadro(1f, 0.5f)).y, 0.01f)
    }

    @Test fun `tocar e arrastar no quadro escolhe a cor`() {
        var cor by mutableStateOf(Cores.Paleta[0])
        tela.setContent { FigurinhasTheme { SeletorCor(cor) { cor = it } } }
        tela.onNodeWithText("Mais cores").performClick()
        val quadro = tela.onNode(hasContentDescription("Quadro de cores", substring = true))
        quadro.performTouchInput { down(Offset(0f, height * 0.5f)); up() }
        tela.runOnIdle { assertTrue("$cor", cor.red > 0.95f && cor.green < 0.05f && cor.blue < 0.05f) }
        quadro.performTouchInput { down(center); moveTo(Offset(width - 1f, height - 1f)); up() }
        tela.runOnIdle { assertTrue("$cor", cor.luminance() < 0.01f) }
    }
}
