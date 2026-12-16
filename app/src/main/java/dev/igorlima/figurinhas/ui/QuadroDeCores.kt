package dev.igorlima.figurinhas.ui

import android.graphics.Color as AColor
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** Onde acabam as cores e começa a coluna de cinzas. */
private const val FIM_DAS_CORES = 0.92f
private const val CLARO = 0.88f
private const val ESCURO = 0.85f

private fun matiz(h: Float) = Color(AColor.HSVToColor(floatArrayOf(h, 1f, 1f)))
private val arco = List(7) { matiz(it * 60f % 360f) }

/**
 * Cor num ponto do quadro (0..1): as cores do arco-íris da esquerda pra direita, claras em cima,
 * vivas no meio e escuras embaixo. A coluna da direita vai do branco ao preto.
 */
fun corDoQuadro(x: Float, y: Float): Color {
    val ny = y.coerceIn(0f, 1f)
    if (x > FIM_DAS_CORES) return (1f - ny).let { Color(it, it, it) }
    val h = (x.coerceAtLeast(0f) / FIM_DAS_CORES * 360f).coerceAtMost(359.9f)
    val s = if (ny < 0.5f) 1f - CLARO * (1f - 2 * ny) else 1f
    val v = if (ny > 0.5f) 1f - ESCURO * (2 * ny - 1f) else 1f
    return Color(AColor.HSVToColor(floatArrayOf(h, s, v)))
}

/** O caminho de volta: onde pôr a bolinha para [cor] (o ponto mais parecido, se ela não estiver no quadro). */
fun lugarNoQuadro(cor: Color): Offset {
    val hsv = FloatArray(3)
    AColor.colorToHSV(cor.toArgb(), hsv)
    val (h, s, v) = hsv
    if (s < 0.06f) return Offset((1f + FIM_DAS_CORES) / 2, 1f - v)
    val clareza = (1f - s) / CLARO
    val escuro = (1f - v) / ESCURO
    val y = if (escuro > clareza) 0.5f + escuro / 2 else 0.5f - clareza / 2
    return Offset(h / 360f * FIM_DAS_CORES, y.coerceIn(0f, 1f))
}

/** Quadro com todas as cores: encostar ou arrastar o dedo escolhe. */
@Composable
fun QuadroDeCores(cor: Color, onCor: (Color) -> Unit, modifier: Modifier = Modifier) {
    val escolher by rememberUpdatedState(onCor)
    // A bolinha fica onde o dedo deixou; só recalcula se a cor veio de outro lugar.
    var lugar by remember { mutableStateOf(lugarNoQuadro(cor)) }
    val onde = if (corDoQuadro(lugar.x, lugar.y) == cor) lugar else lugarNoQuadro(cor)
    val forma = RoundedCornerShape(16.dp)

    Canvas(
        modifier.fillMaxWidth().height(190.dp).clip(forma).border(2.dp, Cores.Tinta, forma)
            .semantics { contentDescription = "Quadro de cores: toque na cor que quiser" }
            .pointerInput(Unit) {
                fun em(p: Offset) {
                    lugar = Offset((p.x / size.width).coerceIn(0f, 1f), (p.y / size.height).coerceIn(0f, 1f))
                    escolher(corDoQuadro(lugar.x, lugar.y))
                }
                awaitEachGesture {
                    // Consome tudo, para a janela não rolar enquanto o dedo procura a cor.
                    val toque = awaitFirstDown(requireUnconsumed = false)
                    toque.consume()
                    em(toque.position)
                    while (true) {
                        val dedo = awaitPointerEvent().changes.firstOrNull { it.id == toque.id } ?: break
                        if (dedo.position != dedo.previousPosition) em(dedo.position)
                        dedo.consume()
                        if (!dedo.pressed) break
                    }
                }
            },
    ) {
        val fim = size.width * FIM_DAS_CORES
        val cores = Size(fim, size.height)
        drawRect(Brush.horizontalGradient(arco, 0f, fim), size = cores)
        drawRect(
            Brush.verticalGradient(0f to Color.White.copy(alpha = CLARO), 0.5f to Color.White.copy(alpha = 0f)),
            size = cores,
        )
        drawRect(Brush.verticalGradient(0.5f to Color.Black.copy(alpha = 0f), 1f to Color.Black.copy(alpha = ESCURO)), size = cores)
        drawRect(Brush.verticalGradient(listOf(Color.White, Color.Black)), topLeft = Offset(fim, 0f), size = Size(size.width - fim, size.height))

        val r = 15.dp.toPx()
        val centro = Offset((onde.x * size.width).coerceIn(r, size.width - r), (onde.y * size.height).coerceIn(r, size.height - r))
        drawCircle(Cores.Tinta, r, centro)
        drawCircle(Color.White, r - 2.dp.toPx(), centro)
        drawCircle(cor, r - 5.dp.toPx(), centro)
    }
}
