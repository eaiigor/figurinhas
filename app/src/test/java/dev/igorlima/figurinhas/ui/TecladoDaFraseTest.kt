package dev.igorlima.figurinhas.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import dev.igorlima.figurinhas.sticker.FontKind
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** O teclado segue o foco do campo: sem foco, ele fecha. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w393dp-h851dp")
class TecladoDaFraseTest {
    @get:Rule val tela = createComposeRule()

    private var estado by mutableStateOf(EditorState(photo(), mode = Mode.FULL, preview = photo(), busy = false))
    private val campo get() = tela.onNode(hasSetTextAction())

    @Before fun abreOCampo() {
        tela.setContent {
            FigurinhasTheme {
                EditorScreen(
                    estado, titulo = "Nova figurinha", nomePasta = "Gatos", corPasta = Color.Red, naLista = false,
                    onVoltar = {}, onModo = {}, onBorda = {}, onEscolherPasta = {}, onUsarEmTodas = {}, onSalvar = {},
                    onFrase = { estado = estado.copy(text = it) },
                )
            }
        }
        tela.onNodeWithText("Frase").performClick()
        campo.performScrollTo().performClick()
        campo.assertIsFocused()
    }

    @Test fun `tocar fora do campo fecha o teclado`() {
        tela.onNodeWithText("Nova figurinha").performClick()
        campo.assertIsNotFocused()
    }

    @Test fun `escolher a fonte fecha o teclado e troca a fonte`() {
        tela.onNodeWithContentDescription("Fonte Bangers").performScrollTo().performClick()
        campo.assertIsNotFocused()
        assertEquals(FontKind.BANGERS, estado.text.font)
    }

    @Test fun `digitar e tocar no proprio campo mantem o teclado`() {
        campo.performTextInput("Oi")
        campo.performClick()
        campo.assertIsFocused()
        assertEquals("Oi", estado.text.text)
    }

    @Test fun `rolar a tela nao fecha o teclado`() {
        tela.onNodeWithContentDescription("Fonte Anton").performTouchInput {
            down(center); repeat(5) { moveBy(androidx.compose.ui.geometry.Offset(0f, -40f)) }; up()
        }
        campo.assertIsFocused()
    }
}
