package dev.igorlima.figurinhas.sticker

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import dev.igorlima.figurinhas.R

/** As fontes da frase: conhecidas, de licença livre (OFL/Apache), embutidas no app. */
enum class FontKind(val label: String, val fontRes: Int) {
    ANTON("Anton", R.font.anton),
    BANGERS("Bangers", R.font.bangers),
    BEBAS("Bebas Neue", R.font.bebas_neue),
    PACIFICO("Pacifico", R.font.pacifico),
    LOBSTER("Lobster", R.font.lobster),
    MARKER("Marker", R.font.permanent_marker),
    COMIC("Comic", R.font.comic_neue_bold),
    BRICOLAGE("Bricolage", R.font.bricolage_extrabold),
}

const val TEXT_MIN_SIZE = 0.04f
const val TEXT_MAX_SIZE = 0.4f

/** Cores da frase (o contorno sai sozinho, na cor que contrasta). */
val TEXT_COLORS = listOf(
    Color.WHITE, Color.BLACK, 0xFFFFE14D.toInt(), 0xFFFF7EB6.toInt(), 0xFF2D46F5.toInt(), 0xFFE53935.toInt(),
)

/**
 * Frase da figurinha. Posição e tamanho no espaço da figurinha (0..1 do lado de 512px):
 * [cx]/[cy] = centro, [size] = altura da letra, [rotation] em graus.
 */
data class TextSpec(
    val text: String = "",
    val font: FontKind = FontKind.ANTON,
    val color: Int = Color.WHITE,
    val cx: Float = 0.5f,
    val cy: Float = 0.82f,
    val size: Float = 0.13f,
    val rotation: Float = 0f,
) {
    val isBlank: Boolean get() = text.isBlank()

    fun clamped(): TextSpec {
        var r = rotation % 360f
        if (r > 180f) r -= 360f
        if (r < -180f) r += 360f
        return copy(cx = cx.coerceIn(0f, 1f), cy = cy.coerceIn(0f, 1f), size = size.coerceIn(TEXT_MIN_SIZE, TEXT_MAX_SIZE), rotation = r)
    }
}

/** Contorno preto para letra clara, branco para letra escura. */
fun outlineFor(color: Int): Int {
    val lum = (0.299 * Color.red(color) + 0.587 * Color.green(color) + 0.114 * Color.blue(color)) / 255.0
    return if (lum > 0.5) Color.BLACK else Color.WHITE
}

/**
 * Desenha a frase num quadrado de [side] px (a figurinha de 512 ou a prévia na tela).
 * É a mesma função nos dois lugares, então o que aparece na tela é o que sai na figurinha.
 */
fun drawStickerText(canvas: Canvas, side: Int, spec: TextSpec, typeface: Typeface) {
    if (spec.isBlank) return
    val linhas = spec.text.trimEnd().split('\n')
    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.typeface = typeface
        textSize = spec.size * side
        textAlign = Paint.Align.CENTER
        color = spec.color
    }
    val stroke = Paint(fill).apply {
        style = Paint.Style.STROKE
        strokeWidth = fill.textSize * 0.16f
        strokeJoin = Paint.Join.ROUND
        strokeMiter = 2f
        color = outlineFor(spec.color)
    }
    val m = fill.fontMetrics
    val altLinha = m.descent - m.ascent
    val total = altLinha * linhas.size
    val x = spec.cx * side
    val y = spec.cy * side
    canvas.save()
    canvas.rotate(spec.rotation, x, y)
    linhas.forEachIndexed { i, linha ->
        val base = y - total / 2 + i * altLinha - m.ascent
        canvas.drawText(linha, x, base, stroke)
        canvas.drawText(linha, x, base, fill)
    }
    canvas.restore()
}
