package dev.igorlima.figurinhas.ui

import android.graphics.Color as AColor
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.igorlima.figurinhas.sticker.ShapeKind

/** Nome da forma como aparece na tela ("Coração"). */
fun nomeDaForma(kind: ShapeKind): String = when (kind) {
    ShapeKind.CIRCLE -> "Círculo"
    ShapeKind.SQUARE -> "Quadrado"
    ShapeKind.HEART -> "Coração"
    ShapeKind.STAR -> "Estrela"
}

fun descricaoDe(item: BatchItem): String {
    val modo = when (item.mode) {
        Mode.CUTOUT -> "Recorte automático"
        Mode.FULL -> if (item.crop.isFull) "Imagem completa" else "Foto cortada"
        Mode.MANUAL -> if (item.useAdjusted && item.adjusted != null) "Recorte manual ajustado" else "Recorte manual"
        Mode.SHAPE -> "Forma: ${nomeDaForma(item.shape.kind).lowercase()}"
    }
    val borda = when {
        !item.border.enabled -> "sem borda"
        item.border.color == AColor.WHITE -> "borda branca"
        else -> "borda preta"
    }
    val frase = if (item.text.isBlank) "" else ", com frase"
    return "$modo, $borda$frase"
}

@Composable
fun BatchScreen(
    itens: List<BatchItem>,
    nomePasta: String,
    corPasta: Color,
    onVoltar: () -> Unit,
    onEditar: (Int) -> Unit,
    onRemover: (Int) -> Unit,
    onEscolherPasta: () -> Unit,
    onSalvar: () -> Unit,
    salvando: Boolean = false,
) {
    Column(Modifier.fillMaxSize().papel()) {
        CabecalhoSimples("${itens.size} fotos", onVoltar)
        Text(
            "Todas começam com recorte automático. Toque numa foto pra mudar.",
            style = Texto.Corpo,
            modifier = Modifier.padding(start = 24.dp, end = 48.dp, bottom = 12.dp),
        )
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            itemsIndexed(itens) { i, item ->
                val forma = RoundedCornerShape(18.dp)
                Row(
                    Modifier.fillMaxWidth().clip(forma).background(Cores.Branco).border(2.dp, Cores.Tinta, forma)
                        .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClickLabel = "Editar foto ${i + 1}") { onEditar(i) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(74.dp).clip(RoundedCornerShape(12.dp)).papel(), contentAlignment = Alignment.Center) {
                            val prev = item.preview
                            if (prev != null) PreviaComFrase(prev, item.text, Modifier.fillMaxSize().padding(4.dp), descricao = null)
                            else CircularProgressIndicator(color = Cores.Cobalto, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                        }
                        Column(Modifier.padding(start = 14.dp)) {
                            Text("Foto ${i + 1}", style = Texto.Rotulo)
                            Text(descricaoDe(item), style = Texto.Corpo.copy(fontSize = 14.sp))
                        }
                    }
                    IconButton(onClick = { onRemover(i) }, modifier = Modifier.size(48.dp)) {
                        Icon(Icones.Fechar, contentDescription = "Remover foto ${i + 1}", tint = Cores.Tinta, modifier = Modifier.size(22.dp))
                    }
                }
            }
        }
        HorizontalDivider(thickness = 2.dp, color = Cores.Tinta)
        Column(
            Modifier.fillMaxWidth().background(Cores.Branco).navigationBarsPadding().padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            SalvarEm(nomePasta, corPasta, onEscolherPasta)
            BotaoPrincipal(
                if (salvando) "Salvando ${itens.size} figurinhas…" else "Salvar ${itens.size} figurinhas",
                onSalvar, Modifier.fillMaxWidth(), habilitado = !salvando,
            )
        }
    }
}
