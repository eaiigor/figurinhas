package dev.igorlima.figurinhas.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import dev.igorlima.figurinhas.sticker.TextSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Dedos na tela (um e dois), inclusive a pinça, que o emulador não simula. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w393dp-h851dp")
class GestosDoEditorTest {
    @get:Rule val tela = createComposeRule()
    private var estado by mutableStateOf(EditorState(photo(), mode = Mode.FULL, preview = circle(), busy = false))
    private var formas = 0

    private fun abrir(inicial: EditorState = estado) {
        estado = inicial
        tela.setContent {
            FigurinhasTheme {
                EditorScreen(
                    estado, titulo = "Nova figurinha", nomePasta = "Gatos", corPasta = Color.Red, naLista = false,
                    onVoltar = {}, onModo = {}, onBorda = {}, onEscolherPasta = {}, onUsarEmTodas = {}, onSalvar = {},
                    onFrase = { estado = estado.copy(text = it) },
                    onForma = { formas++; estado = estado.copy(shape = it) },
                    onCorte = { estado = estado.copy(crop = it) },
                )
            }
        }
    }

    private fun area(nome: String) = tela.onNode(hasContentDescription(nome, substring = true))

    private fun abrirDedos(nome: String) = area(nome).performTouchInput {
        pinch(center - Offset(40f, 0f), center - Offset(80f, 0f), center + Offset(40f, 0f), center + Offset(80f, 0f))
    }

    @Test fun `pinca aumenta a forma`() {
        abrir(estado.copy(mode = Mode.SHAPE, shape = estado.shape.copy(size = 0.4f)))
        abrirDedos("Forma sobre a foto")
        tela.runOnIdle { assertTrue("${estado.shape.size}", estado.shape.size > 0.6f) }
    }

    @Test fun `tocar na forma sem mexer nao refaz a previa`() {
        abrir(estado.copy(mode = Mode.SHAPE))
        area("Forma sobre a foto").performTouchInput { down(center); up() }
        tela.runOnIdle { assertEquals(0, formas) }
    }

    @Test fun `pinca aumenta a frase`() {
        abrir(estado.copy(text = TextSpec("Oi", size = 0.1f)))
        tela.onNodeWithText("Frase").performClick()
        abrirDedos("Frase na figurinha")
        tela.runOnIdle { assertTrue("${estado.text.size}", estado.text.size > 0.15f) }
    }

    @Test fun `cortar com canto, pinca e arrasto`() {
        abrir()
        tela.onNodeWithText("Cortar foto").performScrollTo().performClick()
        // A foto (4:3) ocupa a largura, com a margem das alças em volta.
        area("Corte da foto").performTouchInput {
            val m = MARGEM_CORTE.toPx()
            val h = (width - 2 * m) * 600 / 800
            down(Offset(m, height / 2 - h / 2))
            repeat(5) { moveBy(Offset(width * 0.05f, h * 0.05f)) }
            up()
        }
        tela.waitForIdle()
        val canto = estado.crop
        assertTrue("$canto", canto.left > 0.15f && canto.top > 0.15f && canto.right == 1f && canto.bottom == 1f)

        abrirDedos("Corte da foto")
        tela.waitForIdle()
        val perto = estado.crop
        assertTrue("$perto", perto.right - perto.left < (canto.right - canto.left) * 0.8f)

        area("Corte da foto").performTouchInput { down(center); repeat(4) { moveBy(Offset(15f, 0f)) }; up() }
        tela.waitForIdle()
        assertTrue("foto pra direita = corte pra esquerda", estado.crop.left < perto.left)

        tela.onNodeWithText("Foto inteira").performScrollTo().performClick()
        tela.runOnIdle { assertTrue(estado.crop.isFull) }
    }

    @Test fun `cada aba mostra so as opcoes dela`() {
        abrir()
        tela.onNodeWithText("Cortar foto").assertIsDisplayed()
        tela.onNodeWithText("Borda").performClick()
        tela.onNodeWithText("Borda em volta").assertIsDisplayed()
        tela.onNodeWithText("Cortar foto").assertDoesNotExist()
        tela.onNodeWithText("Frase").performClick()
        tela.onNodeWithText("Escreva a frase").assertIsDisplayed()
        tela.onNodeWithText("Borda em volta").assertDoesNotExist()
        tela.onNodeWithText("Salvar figurinha").assertIsDisplayed()
    }

    @Test fun `miniatura abre a figurinha grande`() {
        abrir(estado.copy(mode = Mode.SHAPE))
        tela.onNodeWithContentDescription("Ver figurinha").assertIsDisplayed().performClick()
        tela.onNodeWithText("Assim vai ficar").assertIsDisplayed()
        tela.onNodeWithText("Fechar").performClick()
        tela.onNodeWithText("Assim vai ficar").assertDoesNotExist()
    }
}
