package dev.igorlima.figurinhas.ui

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Row
import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.igorlima.figurinhas.sticker.PontoN
import kotlin.math.min
import kotlin.math.roundToInt

/** Onde a foto aparece dentro de uma área de [area], sem distorcer (centrada). */
fun fotoNaArea(fotoW: Int, fotoH: Int, area: Size): Rect {
    val escala = min(area.width / fotoW, area.height / fotoH)
    val w = fotoW * escala
    val h = fotoH * escala
    val x = (area.width - w) / 2
    val y = (area.height - h) / 2
    return Rect(x, y, x + w, y + h)
}

internal fun DrawScope.desenharFoto(foto: ImageBitmap, onde: Rect) {
    drawImage(
        foto,
        dstOffset = IntOffset(onde.left.roundToInt(), onde.top.roundToInt()),
        dstSize = IntSize(onde.width.roundToInt(), onde.height.roundToInt()),
    )
}

/**
 * Foto inteira para contornar com o dedo. Mostra o [traco] atual (se houver); um traço novo substitui.
 * Todos os toques são consumidos aqui, para a rolagem da tela não roubar o desenho.
 */
@Composable
fun AreaDesenho(foto: Bitmap, traco: List<PontoN>, onTraco: (List<PontoN>) -> Unit, modifier: Modifier = Modifier) {
    val imagem = remember(foto) { foto.asImageBitmap() }
    // Uma lista só por foto (o gesto e o desenho olham a mesma); acompanha o traço salvo quando ele muda.
    val vivos = remember(foto) { mutableStateListOf<PontoN>() }
    LaunchedEffect(traco) { vivos.clear(); vivos.addAll(traco) }

    Box(modifier) {
        Canvas(
            Modifier
                .fillMaxSize()
                .semantics { contentDescription = "Área para contornar a figurinha com o dedo" }
                .pointerInput(foto) {
                    fun normal(o: Offset): PontoN {
                        val r = fotoNaArea(foto.width, foto.height, Size(size.width.toFloat(), size.height.toFloat()))
                        return PontoN(((o.x - r.left) / r.width).coerceIn(0f, 1f), ((o.y - r.top) / r.height).coerceIn(0f, 1f))
                    }
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        vivos.clear()
                        vivos.add(normal(down.position))
                        // Só o primeiro dedo desenha: outro dedo ou a palma encostando não embaralham o traço.
                        while (true) {
                            val ev = awaitPointerEvent()
                            ev.changes.forEach { it.consume() }
                            val dedo = ev.changes.firstOrNull { it.id == down.id } ?: break
                            if (!dedo.pressed) break
                            vivos.add(normal(dedo.position))
                        }
                        val feito = vivos.toList()
                        // Se o traço for recusado (pequeno demais), volta a mostrar o anterior.
                        vivos.clear(); vivos.addAll(traco)
                        onTraco(feito)
                    }
                },
        ) {
            val onde = fotoNaArea(foto.width, foto.height, size)
            desenharFoto(imagem, onde)
            if (vivos.size > 1) {
                val path = Path().apply {
                    vivos.forEachIndexed { i, p ->
                        val x = onde.left + p.x * onde.width
                        val y = onde.top + p.y * onde.height
                        if (i == 0) moveTo(x, y) else lineTo(x, y)
                    }
                }
                // Contorno branco por baixo para o traço aparecer em foto escura ou clara.
                drawPath(path, Color.White, style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(path, Cores.Cobalto, style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
        if (vivos.isEmpty()) {
            Text(
                MSG_TRACE_FIRST,
                style = Texto.BotaoSec.copy(fontSize = 15.sp, color = Cores.Branco, textAlign = TextAlign.Center),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(12.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Cores.Tinta.copy(alpha = 0.78f))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
    }
}

/** Botões do modo Manual, mostrados quando já existe um traço. */
@Composable
fun ControlesManual(
    estado: EditorState,
    onAjustar: () -> Unit,
    onEscolherAjustado: (Boolean) -> Unit,
    onLimpar: () -> Unit,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (estado.adjusted == null) {
            BotaoSecundario("Ajustar ao contorno", onAjustar, Modifier.fillMaxWidth(), habilitado = !estado.busy, altura = 50.dp)
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(false to "Meu traço", true to "Ajustado").forEach { (ajustado, rotulo) ->
                    val ativa = estado.useAdjusted == ajustado
                    Box(Modifier.weight(1f).height(46.dp).opcao(ativa) { onEscolherAjustado(ajustado) }, contentAlignment = Alignment.Center) {
                        Text(rotulo, style = Texto.BotaoSec.copy(fontSize = 15.sp, color = if (ativa) Cores.Branco else Cores.Tinta))
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            if (estado.adjusted != null) Atalho("Ajustar de novo", habilitado = !estado.busy, onAjustar)
            Atalho("Desenhar de novo", habilitado = true, onLimpar)
        }
    }
}

@Composable
private fun Atalho(texto: String, habilitado: Boolean, onClick: () -> Unit) {
    Text(
        texto,
        style = Texto.BotaoSec.copy(fontSize = 15.sp, color = if (habilitado) Cores.Cobalto else Cores.Desligado),
        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(enabled = habilitado, role = Role.Button, onClick = onClick).padding(12.dp),
    )
}
