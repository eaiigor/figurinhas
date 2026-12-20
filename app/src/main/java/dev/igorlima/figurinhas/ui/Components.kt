package dev.igorlima.figurinhas.ui

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import dev.igorlima.figurinhas.sticker.decodeSticker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

// ---------- Ícones (traço, copiados do protótipo) ----------

private fun icone(vararg paths: String, traco: Float = 2.4f, preenchido: Boolean = false): ImageVector {
    val b = ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
    paths.forEach { d ->
        b.addPath(
            pathData = PathParser().parsePathString(d).toNodes(),
            fill = if (preenchido) SolidColor(Color.Black) else null,
            stroke = if (preenchido) null else SolidColor(Color.Black),
            strokeLineWidth = traco,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }
    return b.build()
}

object Icones {
    val Voltar = icone("M15 5l-7 7 7 7", traco = 2.6f)
    val Mais = icone("M12 5v14M5 12h14", traco = 2.8f)
    val Check = icone("M5 12.5l4.5 4.5L19 7.5", traco = 2.8f)
    val Fechar = icone("M6 6l12 12M18 6L6 18", traco = 2.6f)
    val SetaBaixo = icone("M6 9l6 6 6-6", traco = 2.6f)
    val Galeria = icone("M6 4h12a3 3 0 0 1 3 3v10a3 3 0 0 1-3 3H6a3 3 0 0 1-3-3V7a3 3 0 0 1 3-3z", "M9 8a2 2 0 1 1 0 4a2 2 0 1 1 0-4z", "M21 16l-5-5-9 9", traco = 2.2f)
    val Video = icone("M5 5h9a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2z", "M16 10.5l5-3v9l-5-3", traco = 2.2f)
    val Som = icone("M4 9h4l5-4v14l-5-4H4z", "M16.5 9a4 4 0 0 1 0 6M19 6a8 8 0 0 1 0 12", traco = 2.2f)
    val SemSom = icone("M4 9h4l5-4v14l-5-4H4z", "M16.5 9.5l5 5M21.5 9.5l-5 5", traco = 2.2f)
    val Lupa = icone("M11 4a7 7 0 1 1 0 14a7 7 0 1 1 0-14z", "M16.5 16.5L21 21", traco = 2.4f)
    val Alca = icone("M5 8h14M5 12h14M5 16h14", traco = 2.4f)
    val Camera = icone("M4 8h3l2-3h6l2 3h3v11H4z", "M12 9.5a3.5 3.5 0 1 1 0 7a3.5 3.5 0 1 1 0-7z", traco = 2.2f)
    val Pasta = icone("M3 7a2 2 0 0 1 2-2h4l2 2h8a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z", "M12 10v6M9 13h6", traco = 2.2f)
    val Lapis = icone("M4 20h4L19 9l-4-4L4 16z", traco = 2.2f)
    val Lixo = icone("M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13", traco = 2.2f)
    val Varinha = icone("M4 20L15 9", "M17 3v4M15 5h4", "M20 10v3M18.5 11.5h3", "M9 3v3M7.5 4.5h3", traco = 2.2f)
    val Laco = icone("M15 3l4 4-8 8H7v-4z", "M3 20c2.5-1.5 4.5-1.5 7 0s4.5 1.5 7 0", traco = 2.2f)
    val Formas = icone("M8.5 3.5a5 5 0 1 1 0 10a5 5 0 1 1 0-10z", "M12 12h8v8h-8z", traco = 2.2f)
    val Moldura = icone("M4 4h16v16H4z", "M4 16l5-5 4 4 2-2 5 5", traco = 2.2f)
    val Cortar = icone("M7 2v15h15", "M2 7h15v15", traco = 2.4f)
    val Texto = icone("M5 7V5h14v2", "M12 5v14", "M9 19h6", traco = 2.4f)
    val Menu = icone("M12 3a2 2 0 1 1 0 4a2 2 0 1 1 0-4zM12 10a2 2 0 1 1 0 4a2 2 0 1 1 0-4zM12 17a2 2 0 1 1 0 4a2 2 0 1 1 0-4z", preenchido = true)
}

// ---------- Botões ----------

/** Botão principal cobalto com "borda de baixo" que afunda ao tocar, como uma tecla. */
@Composable
fun BotaoPrincipal(texto: String, onClick: () -> Unit, modifier: Modifier = Modifier, icone: ImageVector? = null, altura: Dp = 58.dp, habilitado: Boolean = true) {
    val interacao = remember { MutableInteractionSource() }
    val apertado by interacao.collectIsPressedAsState()
    val afundar = if (apertado) 3.dp else 0.dp
    Box(modifier.height(altura + 3.dp).alpha(if (habilitado) 1f else 0.55f)) {
        Box(Modifier.fillMaxWidth().height(altura).offset(y = 3.dp).clip(RoundedCornerShape(16.dp)).background(Cores.CobaltoEscuro))
        Row(
            Modifier
                .fillMaxWidth()
                .height(altura)
                .offset(y = afundar)
                .clip(RoundedCornerShape(16.dp))
                .background(Cores.Cobalto)
                .clickable(interactionSource = interacao, indication = null, enabled = habilitado, role = Role.Button, onClick = onClick),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icone != null) {
                Icon(icone, contentDescription = null, tint = Cores.Branco, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(texto, style = Texto.Botao)
        }
    }
}

/** Botão branco com contorno de tinta e uma sombra dura de 2 dp que some ao tocar. */
@Composable
fun BotaoSecundario(
    texto: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icone: ImageVector? = null,
    habilitado: Boolean = true,
    corTexto: Color = Cores.Tinta,
    corIcone: Color = Cores.Cobalto,
    altura: Dp = 52.dp,
) {
    val interacao = remember { MutableInteractionSource() }
    val apertado by interacao.collectIsPressedAsState()
    val contorno = if (habilitado) Cores.Tinta else Cores.Desligado
    val forma = RoundedCornerShape(16.dp)
    Box(modifier.height(altura + 2.dp)) {
        if (habilitado) Box(Modifier.fillMaxWidth().height(altura).offset(y = 2.dp).clip(forma).background(Cores.Tinta))
        Row(
            Modifier
                .fillMaxWidth()
                .height(altura)
                .offset(y = if (apertado && habilitado) 2.dp else 0.dp)
                .clip(forma)
                .background(Cores.Branco)
                .border(BorderStroke(2.dp, contorno), forma)
                .clickable(enabled = habilitado, interactionSource = interacao, indication = null, role = Role.Button, onClick = onClick)
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icone != null) {
                Icon(icone, contentDescription = null, tint = if (habilitado) corIcone else Cores.Apoio, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(texto, style = Texto.BotaoSec.copy(color = if (habilitado) corTexto else Cores.Apoio))
        }
    }
}

// ---------- Figurinha salva (arquivo) ----------

@Composable
fun FigurinhaArquivo(arquivo: File, modifier: Modifier = Modifier, descricao: String? = null) {
    val bitmap by produceState<Bitmap?>(null, arquivo.path) {
        value = withContext(Dispatchers.IO) { decodeSticker(arquivo) }
    }
    Box(modifier, contentAlignment = Alignment.Center) {
        bitmap?.let { Image(it.asImageBitmap(), contentDescription = descricao, modifier = Modifier.fillMaxWidth()) }
    }
}

// ---------- Diálogo no estilo do app ----------

@Composable
fun DialogoCartela(
    titulo: String,
    confirmar: String,
    onConfirmar: () -> Unit,
    onCancelar: () -> Unit,
    cancelar: String = "Cancelar",
    perigo: Boolean = false,
    texto: String? = null,
    conteudo: (@Composable () -> Unit)? = null,
) {
    Dialog(onDismissRequest = onCancelar) {
        val forma = RoundedCornerShape(22.dp)
        Box(Modifier.padding(bottom = 4.dp)) {
            Box(Modifier.matchParentSize().offset(y = 4.dp).clip(forma).background(Cores.Tinta))
            Column(
                Modifier.fillMaxWidth().clip(forma).background(Cores.Branco).border(2.dp, Cores.Tinta, forma)
                    .verticalScroll(rememberScrollState()).padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(titulo, style = Texto.TituloTela)
                if (texto != null) Text(texto, style = Texto.Corpo.copy(color = Cores.TintaSuave, fontSize = Texto.Corpo.fontSize))
                conteudo?.invoke()
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BotaoSecundario(cancelar, onCancelar, Modifier.weight(1f), altura = 50.dp)
                    if (perigo) {
                        Box(
                            Modifier.weight(1f).height(50.dp).clip(RoundedCornerShape(16.dp)).background(Cores.Perigo)
                                .clickable(role = Role.Button, onClick = onConfirmar),
                            contentAlignment = Alignment.Center,
                        ) { Text(confirmar, style = Texto.BotaoSec.copy(color = Cores.Branco, fontWeight = Texto.Botao.fontWeight)) }
                    } else {
                        BotaoPrincipal(confirmar, onConfirmar, Modifier.weight(1f), altura = 50.dp)
                    }
                }
            }
        }
    }
}

// ---------- Aviso rápido ----------

@Composable
fun AvisoRapido(mensagem: String?, onSumir: () -> Unit, modifier: Modifier = Modifier) {
    LaunchedEffect(mensagem) {
        if (mensagem != null) {
            delay(2300)
            onSumir()
        }
    }
    AnimatedVisibility(
        visible = mensagem != null,
        modifier = modifier,
        enter = fadeIn(tween(Movimento.DIALOGO)) + slideInVertically(tween(Movimento.DIALOGO)) { it / 3 } + scaleIn(initialScale = 0.96f),
        exit = fadeOut(tween(180)),
    ) {
        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Cores.Tinta).padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Text(mensagem.orEmpty(), style = Texto.Corpo.copy(color = Cores.Branco, fontWeight = Texto.BotaoSec.fontWeight))
        }
    }
}
