package dev.igorlima.figurinhas.sticker

import kotlin.math.min
import kotlin.math.roundToInt

/** Lado da figurinha exigido pelo WhatsApp. */
const val STICKER_SIZE = 512

/** Espaço livre em volta do conteúdo, em px da figurinha final. */
const val STICKER_MARGIN = 16

data class RectI(val left: Int, val top: Int, val width: Int, val height: Int)

/**
 * Encaixa uma imagem srcW×srcH (sem cortar, mantendo a proporção) no quadrado da
 * figurinha, deixando [inset] px livres de cada lado, e centraliza.
 */
fun fitInto(srcW: Int, srcH: Int, inset: Int): RectI {
    val box = STICKER_SIZE - 2 * inset
    val scale = min(box.toFloat() / srcW, box.toFloat() / srcH)
    val w = (srcW * scale).roundToInt()
    val h = (srcH * scale).roundToInt()
    return RectI(inset + (box - w) / 2, inset + (box - h) / 2, w, h)
}
