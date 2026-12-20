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
import androidx.compose.foundation.lazy.LazyListState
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
import dev.igorlima.figurinhas.sticker.Border
import dev.igorlima.figurinhas.sticker.TextSpec
import dev.igorlima.figurinhas.video.TRECHO_INICIAL_MS
import dev.igorlima.figurinhas.video.VideoState
import java.util.Locale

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
    return "$modo, ${bordaEFrase(item.border, item.text)}"
}

private fun bordaEFrase(border: Border, text: TextSpec): String {
    val borda = when {
        !border.enabled -> "sem borda"
        border.color == AColor.WHITE -> "borda branca"
        else -> "borda preta"
    }
    return borda + if (text.isBlank) "" else ", com frase"
}

/** "GIF" ou "Vídeo": o GIF não tem endereço pro tocador do Android. */
fun tipoDe(v: VideoState) = if (v.source.uri == null) "GIF" else "Vídeo"

fun descricaoDe(v: VideoState): String {
    val t = v.trecho
    val seg = String.format(Locale("pt", "BR"), "%.1f s", t.duracao / 1000f)
    val onde = when {
        t.duracao == t.total -> "inteiro"
        t.inicio == 0L -> "do começo"
        else -> String.format(Locale("pt", "BR"), "a partir de %d:%04.1f", t.inicio / 60_000, (t.inicio % 60_000) / 1000f)
    }
    return "$seg $onde${if (v.levaSom) ", com som" else ""}, ${bordaEFrase(v.border, v.text)}"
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
    animadas: List<VideoState> = emptyList(),
    nomePastaAnimadas: String = "",
    corPastaAnimadas: Color = corPasta,
    onEditarAnimada: (Int) -> Unit = {},
    onRemoverAnimada: (Int) -> Unit = {},
    onEscolherPastaAnimadas: () -> Unit = {},
    progresso: Float = 0f,
    /** Fica com quem chama: voltar do editor pra lista mantém o ponto onde a pessoa estava. */
    rolagem: LazyListState = androidx.compose.foundation.lazy.rememberLazyListState(),
) {
    val total = itens.size + animadas.size
    val soFotos = animadas.isEmpty()
    Column(Modifier.fillMaxSize().papel()) {
        CabecalhoSimples(if (soFotos) "$total fotos" else "$total figurinhas", onVoltar)
        Text(
            when {
                soFotos -> "Todas começam com recorte automático. Toque numa foto pra mudar."
                itens.isEmpty() -> "Todos começam com os ${TRECHO_INICIAL_MS / 1000} primeiros segundos. Toque num pra escolher o trecho."
                else -> "Fotos começam com recorte automático e vídeos com os ${TRECHO_INICIAL_MS / 1000} primeiros segundos. Toque pra mudar."
            },
            style = Texto.Corpo,
            modifier = Modifier.padding(start = 24.dp, end = 48.dp, bottom = 12.dp),
        )
        LazyColumn(
            Modifier.weight(1f),
            state = rolagem,
            contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            itemsIndexed(itens) { i, item ->
                LinhaDaLista(
                    "Foto ${i + 1}", descricaoDe(item), selo = null, ativo = !salvando,
                    onEditar = { onEditar(i) }, onRemover = { onRemover(i) },
                ) {
                    val prev = item.preview
                    if (prev != null) PreviaComFrase(prev, item.text, Modifier.fillMaxSize().padding(4.dp), descricao = null)
                    else CircularProgressIndicator(color = Cores.Cobalto, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                }
            }
            itemsIndexed(animadas) { i, v ->
                // Numeração por tipo ("Vídeo 2", "GIF 1"): é assim que a pessoa lembra o que escolheu.
                val n = animadas.take(i + 1).count { tipoDe(it) == tipoDe(v) }
                LinhaDaLista(
                    "${tipoDe(v)} $n", descricaoDe(v), selo = tipoDe(v), ativo = !salvando,
                    onEditar = { onEditarAnimada(i) }, onRemover = { onRemoverAnimada(i) },
                ) {
                    val prev = v.preview
                    if (prev != null) PreviaComFrase(prev, v.text, Modifier.fillMaxSize().padding(4.dp), descricao = null)
                    else CircularProgressIndicator(color = Cores.Cobalto, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                }
            }
        }
        HorizontalDivider(thickness = 2.dp, color = Cores.Tinta)
        Column(
            Modifier.fillMaxWidth().background(Cores.Branco).navigationBarsPadding().padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            // Fotos e animadas vão pra pastas diferentes (regra do WhatsApp): com as duas, mostra as duas.
            if (itens.isNotEmpty()) SalvarEm(nomePasta, corPasta, if (soFotos) "Salvar em " else "Fotos em ") { if (!salvando) onEscolherPasta() }
            if (animadas.isNotEmpty()) SalvarEm(nomePastaAnimadas, corPastaAnimadas, if (itens.isEmpty()) "Salvar em " else "Animadas em ") { if (!salvando) onEscolherPastaAnimadas() }
            BotaoPrincipal(
                when {
                    !salvando -> if (total == 1) "Salvar figurinha" else "Salvar $total figurinhas"
                    animadas.isEmpty() -> "Salvando $total figurinhas…"
                    else -> "Criando… ${(progresso * 100).toInt()}%"
                },
                onSalvar, Modifier.fillMaxWidth(), habilitado = !salvando,
            )
        }
    }
}

@Composable
private fun LinhaDaLista(
    titulo: String,
    descricao: String,
    selo: String?,
    ativo: Boolean,
    onEditar: () -> Unit,
    onRemover: () -> Unit,
    previa: @Composable () -> Unit,
) {
    val forma = RoundedCornerShape(18.dp)
    Row(
        Modifier.fillMaxWidth().clip(forma).background(Cores.Branco).border(2.dp, Cores.Tinta, forma)
            .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable(enabled = ativo, role = Role.Button, onClickLabel = "Editar ${titulo.lowercase()}", onClick = onEditar),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(74.dp).clip(RoundedCornerShape(12.dp)).papel(), contentAlignment = Alignment.Center) {
                previa()
                if (selo != null) {
                    // Selo no canto: diz de cara que essa vai se mexer.
                    Box(
                        Modifier.align(Alignment.BottomStart).padding(4.dp).clip(RoundedCornerShape(6.dp)).background(Cores.Tinta)
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                    ) { Text(selo, style = Texto.BotaoSec.copy(fontSize = 10.sp, color = Cores.Branco)) }
                }
            }
            Column(Modifier.padding(start = 14.dp)) {
                Text(titulo, style = Texto.Rotulo)
                Text(descricao, style = Texto.Corpo.copy(fontSize = 14.sp))
            }
        }
        IconButton(onClick = onRemover, enabled = ativo, modifier = Modifier.size(48.dp)) {
            Icon(Icones.Fechar, contentDescription = "Remover ${titulo.lowercase()}", tint = Cores.Tinta, modifier = Modifier.size(22.dp))
        }
    }
}
