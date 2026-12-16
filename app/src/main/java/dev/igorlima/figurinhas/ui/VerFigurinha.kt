package dev.igorlima.figurinhas.ui

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import dev.igorlima.figurinhas.sticker.TextSpec

/**
 * Miniatura da figurinha pronta (recorte, borda e frase) no topo do editor: aparece mesmo quando a área
 * de edição mostra a foto ou saiu da tela. Tocar abre grande.
 */
@Composable
fun MiniFigurinha(previa: Bitmap, frase: TextSpec) {
    var aberta by remember { mutableStateOf(false) }
    val forma = RoundedCornerShape(12.dp)
    Box(
        Modifier.padding(end = 12.dp).size(52.dp).clip(forma).papel().border(2.dp, Cores.Tinta, forma)
            .clickable(role = Role.Button) { aberta = true }
            .semantics { contentDescription = "Ver figurinha" }
            .padding(4.dp),
    ) { PreviaComFrase(previa, frase, Modifier.fillMaxSize(), descricao = null) }

    if (aberta) {
        Dialog(onDismissRequest = { aberta = false }) {
            val cartela = RoundedCornerShape(22.dp)
            Column(
                Modifier.fillMaxWidth().clip(cartela).background(Cores.Branco).border(2.dp, Cores.Tinta, cartela).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text("Assim vai ficar", style = Texto.TituloTela)
                Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(16.dp)).papel().padding(6.dp)) {
                    PreviaComFrase(previa, frase, Modifier.fillMaxSize())
                }
                BotaoSecundario("Fechar", { aberta = false }, Modifier.fillMaxWidth(), altura = 50.dp)
            }
        }
    }
}
