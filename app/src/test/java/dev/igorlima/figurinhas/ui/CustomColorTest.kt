package dev.igorlima.figurinhas.ui

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

class CustomColorTest {
    @Test fun text_on_dark_folder_is_white_and_on_light_is_ink() {
        assertEquals(Cores.Branco, tintaSobre(Color(0xFF1B1F5E)))
        assertEquals(Cores.Tinta, tintaSobre(Cores.Paleta[0]))
    }
}
