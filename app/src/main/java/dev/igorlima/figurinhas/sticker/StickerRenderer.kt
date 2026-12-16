package dev.igorlima.figurinhas.sticker

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Rect
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

data class Border(val enabled: Boolean = false, val widthPx: Int = 12, val color: Int = Color.WHITE)

/** Caixa dos pixels visíveis (alfa > 0); right/bottom exclusivos. `null` se tudo transparente. */
fun opaqueBounds(bitmap: Bitmap): Rect? {
    val w = bitmap.width
    val h = bitmap.height
    val row = IntArray(w)
    var left = w; var top = h; var right = -1; var bottom = -1
    for (y in 0 until h) {
        bitmap.getPixels(row, 0, w, 0, y, w, 1)
        for (x in 0 until w) {
            if (row[x] ushr 24 != 0) {
                if (x < left) left = x
                if (x > right) right = x
                if (y < top) top = y
                bottom = y
            }
        }
    }
    return if (right < 0) null else Rect(left, top, right + 1, bottom + 1)
}

/**
 * Monta a figurinha 512×512 transparente. Serve aos dois modos: no recorte, [content]
 * já vem sem fundo; na imagem completa é a foto inteira (a borda vira um retângulo).
 * [sharpCorners] deixa a borda com quina reta (forma quadrada) em vez de arredondada.
 */
fun renderSticker(content: Bitmap, border: Border, sharpCorners: Boolean = false): Bitmap {
    val bounds = opaqueBounds(content) ?: Rect(0, 0, content.width, content.height)
    val inset = STICKER_MARGIN + if (border.enabled) border.widthPx else 0
    val fit = fitInto(bounds.width(), bounds.height(), inset)

    // Conteúdo já no tamanho final, numa camada própria (para virar silhueta da borda).
    val layer = Bitmap.createBitmap(STICKER_SIZE, STICKER_SIZE, Bitmap.Config.ARGB_8888)
    Canvas(layer).drawBitmap(
        content,
        bounds,
        Rect(fit.left, fit.top, fit.left + fit.width, fit.top + fit.height),
        Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG),
    )

    val out = Bitmap.createBitmap(STICKER_SIZE, STICKER_SIZE, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    if (border.enabled && border.widthPx > 0) {
        val silhouette = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = PorterDuffColorFilter(border.color, PorterDuff.Mode.SRC_IN)
        }
        for (radius in listOf(border.widthPx.toFloat(), border.widthPx / 2f)) {
            for (step in 0 until 24) {
                val angle = Math.toRadians(step * 15.0)
                // Em círculo a quina sai redonda; esticado até o quadrado em volta dele, sai reta.
                val stretch = if (sharpCorners) radius / maxOf(abs(cos(angle)), abs(sin(angle))) else radius.toDouble()
                canvas.drawBitmap(layer, (cos(angle) * stretch).toFloat(), (sin(angle) * stretch).toFloat(), silhouette)
            }
        }
    }
    canvas.drawBitmap(layer, 0f, 0f, null)
    layer.recycle()
    return out
}
