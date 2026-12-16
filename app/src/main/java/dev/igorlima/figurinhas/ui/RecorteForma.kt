package dev.igorlima.figurinhas.ui

import androidx.compose.foundation.layout.height
import android.graphics.Bitmap
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.igorlima.figurinhas.sticker.Border
import dev.igorlima.figurinhas.sticker.SHAPE_MAX_SIZE
import dev.igorlima.figurinhas.sticker.borderOnScreen
import dev.igorlima.figurinhas.sticker.SHAPE_MIN_SIZE
import dev.igorlima.figurinhas.sticker.ShapeKind
import dev.igorlima.figurinhas.sticker.ShapeSpec
import dev.igorlima.figurinhas.sticker.shapeBox
import dev.igorlima.figurinhas.sticker.shapePath

/**
 * Foto inteira com a forma por cima: fora dela fica escurecido (é o resultado, ao vivo).
 * Um dedo arrasta, dois dedos fazem pinça. [onMudar] a cada movimento; [onSoltar] quando os dedos saem.
 */
@Composable
fun AreaForma(
    foto: Bitmap,
    forma: ShapeSpec,
    onMudar: (ShapeSpec) -> Unit,
    onSoltar: () -> Unit,
    modifier: Modifier = Modifier,
    borda: Border = Border(),
) {
    val imagem = remember(foto) { foto.asImageBitmap() }
    val atual by rememberUpdatedState(forma)
    var mexendo by remember { mutableStateOf(false) }

    Canvas(
        modifier
            .fillMaxSize()
            .semantics { contentDescription = "Forma sobre a foto: arraste para mover, pince para mudar o tamanho" }
            .pointerInput(foto) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false).consume()
                    mexendo = true
                    // Acumula aqui dentro: vários movimentos num mesmo quadro não se perdem.
                    var f = atual
                    var mexeu = false
                    while (true) {
                        val ev = awaitPointerEvent()
                        val area = fotoNaArea(foto.width, foto.height, androidx.compose.ui.geometry.Size(size.width.toFloat(), size.height.toFloat()))
                        val pan = ev.calculatePan()
                        val zoom = ev.calculateZoom()
                        if (pan.x != 0f || pan.y != 0f || zoom != 1f) {
                            f = f.copy(
                                cx = f.cx + pan.x / area.width,
                                cy = f.cy + pan.y / area.height,
                                size = f.size * zoom,
                            ).clamped()
                            mexeu = true
                            onMudar(f)
                        }
                        ev.changes.forEach { it.consume() }
                        if (ev.changes.none { it.pressed }) break
                    }
                    mexendo = false
                    if (mexeu) onSoltar()
                }
            },
    ) {
        val onde = fotoNaArea(foto.width, foto.height, size)
        desenharFoto(imagem, onde)
        // Caixa da forma em pixels da foto → pixels da tela.
        val escala = onde.width / foto.width
        val b = shapeBox(foto.width, foto.height, forma)
        val naTela = RectF(onde.left + b.left * escala, onde.top + b.top * escala, onde.left + b.right * escala, onde.top + b.bottom * escala)
        val contorno = shapePath(forma.kind, naTela).asComposePath()
        clipPath(contorno, clipOp = ClipOp.Difference) {
            drawRect(Cores.Tinta.copy(alpha = 0.55f), topLeft = onde.topLeft, size = onde.size)
        }
        val espessura = borderOnScreen(borda, naTela.width())
        if (espessura > 0f) {
            // A borda da figurinha, na cor e espessura escolhidas, só do lado de fora da forma.
            clipPath(contorno, clipOp = ClipOp.Difference) {
                drawPath(contorno, Color(borda.color), style = Stroke(width = 2 * espessura, join = if (forma.kind == ShapeKind.SQUARE) StrokeJoin.Miter else StrokeJoin.Round))
            }
        } else if (mexendo) {
            // Guia tracejada só enquanto o dedo mexe: parada, a forma aparece como vai ficar, sem parecer que tem borda.
            val traco = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx()))
            drawPath(contorno, Color.White, style = Stroke(width = 1.5.dp.toPx(), pathEffect = traco))
        }
    }
}

/** Escolha da forma e o controle "Tamanho" (faz o mesmo que a pinça). */
@Composable
fun ControlesForma(forma: ShapeSpec, onMudar: (ShapeSpec) -> Unit, onSoltar: () -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (kind in ShapeKind.values()) {
                val ativa = forma.kind == kind
                Box(
                    Modifier.weight(1f).height(50.dp).opcao(ativa) { onMudar(forma.copy(kind = kind)); onSoltar() }
                        .semantics { contentDescription = nomeDaForma(kind) },
                ) {
                    Canvas(Modifier.fillMaxSize().padding(12.dp)) {
                        val lado = minOf(size.width, size.height)
                        val r = RectF((size.width - lado) / 2, (size.height - lado) / 2, (size.width + lado) / 2, (size.height + lado) / 2)
                        drawPath(shapePath(kind, r).asComposePath(), if (ativa) Cores.Branco else Cores.Tinta)
                    }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Tamanho", style = Texto.Corpo.copy(color = Cores.TintaSuave, fontWeight = FontWeight.SemiBold))
            Spacer(Modifier.width(12.dp))
            Slider(
                value = forma.size,
                onValueChange = { onMudar(forma.copy(size = it).clamped()) },
                onValueChangeFinished = onSoltar,
                valueRange = SHAPE_MIN_SIZE..SHAPE_MAX_SIZE,
                colors = SliderDefaults.colors(thumbColor = Cores.Cobalto, activeTrackColor = Cores.Cobalto, inactiveTrackColor = Cores.Grade),
                modifier = Modifier.weight(1f).semantics { contentDescription = "Tamanho da forma" },
            )
        }
    }
}
