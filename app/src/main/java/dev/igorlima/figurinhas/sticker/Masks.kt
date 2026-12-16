package dev.igorlima.figurinhas.sticker

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect

/** Ponto do traço em coordenadas da foto: 0..1 nos dois eixos (vale para qualquer tamanho de foto). */
data class PontoN(val x: Float, val y: Float)

/** Traço que cobre menos que isto da foto é recusado (toque sem querer). */
const val MIN_TRACE_FRACTION = 0.01f

/** O "Ajustar ao contorno" alarga o traço nesta fração do lado menor, para não cortar o cabelo que o dedo raspou. */
const val ADJUST_GROW_FRACTION = 0.03f

/** Se o ajuste guardar menos que isto da área do traço, o recorte não achou nada ali dentro. */
const val ADJUST_MIN_KEEP = 0.05f

/**
 * Máscara do traço fechado: opaca dentro, transparente fora. [growPx] alarga a área por todos os lados.
 * `null` se o traço tiver menos de 3 pontos ou cobrir menos de [MIN_TRACE_FRACTION] da foto.
 */
fun lassoMask(w: Int, h: Int, pontos: List<PontoN>, growPx: Float = 0f): Bitmap? {
    if (pontos.size < 3) return null
    val path = Path().apply {
        // WINDING: um traço que se cruza (um "8") preenche as duas voltas em vez de deixar buracos.
        fillType = Path.FillType.WINDING
        moveTo(pontos[0].x * w, pontos[0].y * h)
        for (p in pontos.drop(1)) lineTo(p.x * w, p.y * h)
        close()
    }
    val mask = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(mask)
    canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.FILL })
    if (growPx > 0f) {
        canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 2 * growPx
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
        })
    }
    return if (opaqueFraction(mask) < MIN_TRACE_FRACTION) null else mask
}

/** Arredonda o traço tremido (corte de cantos de Chaikin; cada passada dobra os pontos). */
fun smoothTrace(pontos: List<PontoN>, passes: Int = 3): List<PontoN> {
    var atual = pontos
    repeat(passes) {
        if (atual.size < 3) return atual
        atual = atual.indices.flatMap { i ->
            val a = atual[i]
            val b = atual[(i + 1) % atual.size]
            listOf(
                PontoN(0.75f * a.x + 0.25f * b.x, 0.75f * a.y + 0.25f * b.y),
                PontoN(0.25f * a.x + 0.75f * b.x, 0.25f * a.y + 0.75f * b.y),
            )
        }
    }
    return atual
}

/** Cópia de [source] em que só fica o que a [mask] cobre (a máscara é esticada ao tamanho da foto). */
fun applyMask(source: Bitmap, mask: Bitmap): Bitmap {
    val out = source.copy(Bitmap.Config.ARGB_8888, true)
    drawDstIn(out, mask)
    return out
}

/** Só o que está nas duas máscaras. */
fun intersectMasks(a: Bitmap, b: Bitmap): Bitmap {
    val out = a.copy(Bitmap.Config.ARGB_8888, true)
    drawDstIn(out, b)
    return out
}

private fun drawDstIn(target: Bitmap, mask: Bitmap) {
    Canvas(target).drawBitmap(
        mask,
        Rect(0, 0, mask.width, mask.height),
        Rect(0, 0, target.width, target.height),
        Paint(Paint.FILTER_BITMAP_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) },
    )
}

/** Fração dos pixels com alfa acima da metade. */
fun opaqueFraction(mask: Bitmap): Float {
    val px = IntArray(mask.width * mask.height)
    mask.getPixels(px, 0, mask.width, 0, 0, mask.width, mask.height)
    if (px.isEmpty()) return 0f
    return px.count { (it ushr 24) > 127 }.toFloat() / px.size
}

/** Lado da imagem pequena usada só para saber se o traço é grande o bastante. */
private const val CHECK_SIDE = 128

/**
 * O traço cobre pelo menos [MIN_TRACE_FRACTION] da foto? A proporção não muda com o tamanho
 * da imagem, então dá para medir numa de 128px em vez da foto inteira (rápido, cabe na thread da tela).
 */
fun traceIsBigEnough(pontos: List<PontoN>): Boolean =
    lassoMask(CHECK_SIDE, CHECK_SIDE, pontos)?.also { it.recycle() } != null

/**
 * Espessura da borda na tela quando o conteúdo (a forma) aparece com [contentSideOnScreen] px de lado:
 * a mesma proporção que a borda terá na figurinha de 512px.
 */
fun borderOnScreen(border: Border, contentSideOnScreen: Float): Float {
    if (!border.enabled || border.widthPx <= 0) return 0f
    val content = STICKER_SIZE - 2 * (STICKER_MARGIN + border.widthPx)
    return border.widthPx * contentSideOnScreen / content
}
