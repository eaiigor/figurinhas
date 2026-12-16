package dev.igorlima.figurinhas.ui

import android.graphics.Bitmap
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.igorlima.figurinhas.sticker.CropSides
import dev.igorlima.figurinhas.sticker.CropSpec
import kotlin.math.abs
import kotlin.math.min

/** Espaço em volta do corte, para as alças caberem na área. */
val MARGEM_CORTE = 22.dp
private val ALCANCE_ALCA = 26.dp

/** Onde a foto inteira cai na tela quando o corte [visao] está centrado e ocupando a [area]. */
private fun fotoComCorteCentrado(foto: Bitmap, visao: CropSpec, area: Size, margem: Float): Rect {
    val escala = min((area.width - 2 * margem) / (visao.width * foto.width), (area.height - 2 * margem) / (visao.height * foto.height))
    val w = foto.width * escala
    val h = foto.height * escala
    val x = area.width / 2 - w * (visao.left + visao.right) / 2
    val y = area.height / 2 - h * (visao.top + visao.bottom) / 2
    return Rect(x, y, x + w, y + h)
}

private fun molduraDo(corte: CropSpec, foto: Rect) = Rect(
    foto.left + corte.left * foto.width, foto.top + corte.top * foto.height,
    foto.left + corte.right * foto.width, foto.top + corte.bottom * foto.height,
)

private fun ladosPerto(p: Offset, m: Rect, alcance: Float): CropSides {
    if (!m.inflate(alcance).contains(p)) return CropSides()
    val e = abs(p.x - m.left); val d = abs(p.x - m.right)
    val c = abs(p.y - m.top); val b = abs(p.y - m.bottom)
    return CropSides(left = e < alcance && e <= d, top = c < alcance && c <= b, right = d < alcance && d < e, bottom = b < alcance && b < c)
}

/**
 * Corte da foto, como na galeria do celular: puxar um canto ou lado muda o retângulo; um dedo no meio
 * arrasta a foto por baixo dele; dois dedos aproximam. Ao soltar, o corte volta a ocupar a área toda.
 */
@Composable
fun AreaCorte(foto: Bitmap, corte: CropSpec, onMudar: (CropSpec) -> Unit, onSoltar: () -> Unit, modifier: Modifier = Modifier) {
    val imagem = remember(foto) { foto.asImageBitmap() }
    val motion = LocalMotion.current
    val atual by rememberUpdatedState(corte)
    val soltar by rememberUpdatedState(onSoltar)
    var mexendo by remember { mutableStateOf(false) }
    // Puxando uma alça a foto fica parada: a vista é a do começo do gesto.
    var ancora by remember { mutableStateOf<CropSpec?>(null) }

    val alvo = ancora ?: corte
    val anim = if (mexendo || !motion) snap<Float>() else tween(200)
    val l by animateFloatAsState(alvo.left, anim, label = "corteE")
    val t by animateFloatAsState(alvo.top, anim, label = "corteC")
    val r by animateFloatAsState(alvo.right, anim, label = "corteD")
    val b by animateFloatAsState(alvo.bottom, anim, label = "corteB")

    Canvas(
        modifier
            .fillMaxSize()
            .semantics { contentDescription = "Corte da foto: puxe os cantos para cortar, arraste para mover a foto, pince para aproximar" }
            .pointerInput(foto) {
                val area = Size(size.width.toFloat(), size.height.toFloat())
                val margem = MARGEM_CORTE.toPx()
                awaitEachGesture {
                    val toque = awaitFirstDown(requireUnconsumed = false).also { it.consume() }
                    // Acumula aqui dentro: vários movimentos num mesmo quadro não se perdem.
                    var f = atual
                    var mexeu = false
                    val inicio = f
                    val lados = ladosPerto(toque.position, molduraDo(f, fotoComCorteCentrado(foto, f, area, margem)), ALCANCE_ALCA.toPx())
                    if (lados.any) ancora = inicio
                    mexendo = true
                    try {
                        while (true) {
                            val ev = awaitPointerEvent()
                            val pan = ev.calculatePan()
                            val zoom = ev.calculateZoom()
                            if (pan != Offset.Zero || zoom != 1f) {
                                val onde = fotoComCorteCentrado(foto, if (lados.any) inicio else f, area, margem)
                                val dx = pan.x / onde.width
                                val dy = pan.y / onde.height
                                f = if (lados.any) f.resized(lados, dx, dy) else f.moved(-dx, -dy).zoomed(zoom)
                                mexeu = true
                                onMudar(f)
                            }
                            ev.changes.forEach { it.consume() }
                            if (ev.changes.none { it.pressed }) break
                        }
                    } finally {
                        mexendo = false
                        ancora = null
                    }
                    if (mexeu) soltar()
                }
            },
    ) {
        val visao = if (mexendo) alvo else CropSpec(l, t, r, b)
        val onde = fotoComCorteCentrado(foto, visao, size, MARGEM_CORTE.toPx())
        val moldura = molduraDo(corte, onde)
        desenharFoto(imagem, onde)
        clipRect(moldura.left, moldura.top, moldura.right, moldura.bottom, ClipOp.Difference) {
            drawRect(Cores.Tinta.copy(alpha = 0.55f), topLeft = onde.topLeft, size = onde.size)
        }
        drawRect(Cores.Cobalto, topLeft = moldura.topLeft, size = moldura.size, style = Stroke(2.dp.toPx()))
        alcas(moldura)
    }
}

/** Cantos grossos e tracinho no meio de cada lado, com contorno branco para aparecer em qualquer foto. */
private fun DrawScope.alcas(m: Rect) {
    val c = min(18.dp.toPx(), min(m.width, m.height) / 4)
    val meioX = m.center.x
    val meioY = m.center.y
    val tracos = listOf(
        m.topLeft to Offset(m.left + c, m.top), m.topLeft to Offset(m.left, m.top + c),
        m.topRight to Offset(m.right - c, m.top), m.topRight to Offset(m.right, m.top + c),
        m.bottomLeft to Offset(m.left + c, m.bottom), m.bottomLeft to Offset(m.left, m.bottom - c),
        m.bottomRight to Offset(m.right - c, m.bottom), m.bottomRight to Offset(m.right, m.bottom - c),
        Offset(meioX - c / 2, m.top) to Offset(meioX + c / 2, m.top), Offset(meioX - c / 2, m.bottom) to Offset(meioX + c / 2, m.bottom),
        Offset(m.left, meioY - c / 2) to Offset(m.left, meioY + c / 2), Offset(m.right, meioY - c / 2) to Offset(m.right, meioY + c / 2),
    )
    tracos.forEach { (a, z) -> drawLine(Cores.Branco, a, z, 9.dp.toPx(), StrokeCap.Round) }
    tracos.forEach { (a, z) -> drawLine(Cores.Cobalto, a, z, 5.dp.toPx(), StrokeCap.Round) }
}

/** Embaixo da área: abre o corte ou, cortando, explica os gestos e oferece voltar à foto inteira. */
@Composable
fun ControlesCorte(cortando: Boolean, corte: CropSpec, onAbrir: () -> Unit, onInteira: () -> Unit, onPronto: () -> Unit) {
    if (!cortando) {
        BotaoSecundario(if (corte.isFull) "Cortar foto" else "Mudar o corte", onAbrir, Modifier.fillMaxWidth(), icone = Icones.Cortar, altura = 50.dp)
        return
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Puxe os cantos para cortar. Um dedo arrasta a foto; dois aproximam.", style = Texto.Corpo.copy(fontSize = 14.sp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BotaoSecundario("Foto inteira", onInteira, Modifier.weight(1f), habilitado = !corte.isFull, altura = 50.dp)
            BotaoSecundario("Pronto", onPronto, Modifier.weight(1f), icone = Icones.Check, altura = 50.dp)
        }
    }
}
