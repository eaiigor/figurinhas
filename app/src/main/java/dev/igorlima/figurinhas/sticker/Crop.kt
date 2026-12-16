package dev.igorlima.figurinhas.sticker

import android.graphics.Bitmap
import kotlin.math.roundToInt

/** Menor lado do corte, como fração da foto. */
const val CROP_MIN_SIZE = 0.08f

/** Lados do corte que o dedo está puxando (um canto são dois lados). */
data class CropSides(
    val left: Boolean = false,
    val top: Boolean = false,
    val right: Boolean = false,
    val bottom: Boolean = false,
) {
    val any: Boolean get() = left || top || right || bottom
}

/** Retângulo de corte em coordenadas da foto (0..1). O padrão é a foto inteira. */
data class CropSpec(val left: Float = 0f, val top: Float = 0f, val right: Float = 1f, val bottom: Float = 1f) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
    val isFull: Boolean get() = left <= 0f && top <= 0f && right >= 1f && bottom >= 1f

    /** Anda sem mudar de tamanho; para na beira da foto. */
    fun moved(dx: Float, dy: Float): CropSpec {
        val x = dx.coerceIn(-left, (1f - right).coerceAtLeast(-left))
        val y = dy.coerceIn(-top, (1f - bottom).coerceAtLeast(-top))
        return CropSpec(left + x, top + y, right + x, bottom + y)
    }

    /** Puxa só os [sides]; o lado oposto fica parado. */
    fun resized(sides: CropSides, dx: Float, dy: Float) = CropSpec(
        left = if (sides.left) (left + dx).coerceIn(0f, right - CROP_MIN_SIZE) else left,
        top = if (sides.top) (top + dy).coerceIn(0f, bottom - CROP_MIN_SIZE) else top,
        right = if (sides.right) (right + dx).coerceIn(left + CROP_MIN_SIZE, 1f) else right,
        bottom = if (sides.bottom) (bottom + dy).coerceIn(top + CROP_MIN_SIZE, 1f) else bottom,
    )

    /** Aproxima ([factor] > 1) ou afasta em volta do centro, mantendo a proporção do corte. */
    fun zoomed(factor: Float): CropSpec {
        if (factor <= 0f) return this
        val maior = 1f / maxOf(width, height)
        val menor = (CROP_MIN_SIZE / minOf(width, height)).coerceAtMost(maior)
        val k = (1f / factor).coerceIn(menor, maior)
        val w = (width * k).coerceAtMost(1f)
        val h = (height * k).coerceAtMost(1f)
        val l = ((left + right - w) / 2).coerceIn(0f, 1f - w)
        val t = ((top + bottom - h) / 2).coerceIn(0f, 1f - h)
        return CropSpec(l, t, l + w, t + h)
    }
}

/** O pedaço da foto dentro do corte; com a foto inteira devolve a própria [foto]. */
fun cropBitmap(foto: Bitmap, spec: CropSpec): Bitmap {
    if (spec.isFull) return foto
    val x = (spec.left * foto.width).roundToInt().coerceIn(0, foto.width - 1)
    val y = (spec.top * foto.height).roundToInt().coerceIn(0, foto.height - 1)
    val w = ((spec.right * foto.width).roundToInt() - x).coerceIn(1, foto.width - x)
    val h = ((spec.bottom * foto.height).roundToInt() - y).coerceIn(1, foto.height - y)
    return Bitmap.createBitmap(foto, x, y, w, h)
}
