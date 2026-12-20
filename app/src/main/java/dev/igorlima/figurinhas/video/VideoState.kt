package dev.igorlima.figurinhas.video

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import dev.igorlima.figurinhas.sticker.Border
import dev.igorlima.figurinhas.sticker.STICKER_MARGIN
import dev.igorlima.figurinhas.sticker.STICKER_SIZE
import dev.igorlima.figurinhas.sticker.TextSpec
import dev.igorlima.figurinhas.sticker.drawStickerText
import dev.igorlima.figurinhas.sticker.encodeAnimatedSticker
import dev.igorlima.figurinhas.sticker.fitInto
import dev.igorlima.figurinhas.sticker.renderSticker

data class VideoState(
    val source: VideoSource,
    val trecho: Trecho,
    val enquadre: Enquadre = Enquadre(),
    val border: Border = Border(),
    val text: TextSpec = TextSpec(),
    /** Primeiro quadro do trecho já com a borda (a frase é desenhada por cima na tela). */
    val preview: Bitmap? = null,
    /** A pessoa quer o som do trecho (só vale se o vídeo tiver som). */
    val comSom: Boolean = true,
) {
    val levaSom get() = comSom && source.temSom
}

/** Um quadro do vídeo já no enquadre escolhido. */
fun VideoState.quadroEm(ms: Long): Bitmap? {
    val (w, h) = tamanhoDoQuadro(source.largura, source.altura, enquadre)
    return source.quadro(ms, w, h)?.let { enquadrar(it, enquadre) }
}

/** [somFalhou]: o vídeo tinha som e a pessoa queria, mas não deu pra ler. A figurinha sai sem som. */
class FigurinhaAnimada(val webp: ByteArray, val primeiroQuadro: Bitmap, val som: Som? = null, val somFalhou: Boolean = false)

/** Tira os quadros do trecho, põe borda e frase em todos e junta. [progresso] vai de 0 a 1. */
fun criarAnimada(v: VideoState, fonte: Typeface, progresso: (Float) -> Unit = {}): FigurinhaAnimada {
    val momentos = v.trecho.momentos()
    val quadros = ArrayList<Bitmap>(momentos.size)
    var fundo: Bitmap? = null
    momentos.forEachIndexed { i, ms ->
        val cru = v.quadroEm(ms)
        if (cru == null) {
            // Quadro que o celular não conseguiu ler: repete o anterior.
            quadros += quadros.lastOrNull() ?: throw IllegalStateException("Não consegui ler o vídeo.")
        } else {
            // A borda é igual em todos: desenha uma vez e só troca a imagem de dentro.
            val contorno = fundo ?: contornoDe(cru, v.border).also { fundo = it }
            val pronto = montarQuadro(cru, v.border, contorno)
            if (!v.text.isBlank) drawStickerText(Canvas(pronto), pronto.width, v.text, fonte)
            quadros += pronto
        }
        progresso((i + 1f) / momentos.size * 0.6f)
    }
    val webp = encodeAnimatedSticker(quadros, v.trecho.duracao) { progresso(0.6f + it * 0.95f * 0.4f) }
    // O som é opcional: se não der pra ler, a figurinha sai assim mesmo (perder o trabalho seria pior).
    val som = if (v.levaSom) runCatching { v.source.som(v.trecho.inicio, v.trecho.fim) }.getOrNull() else null
    progresso(1f)
    return FigurinhaAnimada(webp, quadros.first(), som, somFalhou = v.levaSom && som == null)
}

/** Um quadro com a borda, sem a frase. É o mesmo desenho na prévia e no arquivo. */
fun montarQuadro(cru: Bitmap, border: Border, contorno: Bitmap = contornoDe(cru, border)): Bitmap {
    val pronto = contorno.copy(Bitmap.Config.ARGB_8888, true)
    val f = fitInto(cru.width, cru.height, STICKER_MARGIN + if (border.enabled) border.widthPx else 0)
    Canvas(pronto).drawBitmap(
        cru, null, Rect(f.left, f.top, f.left + f.width, f.top + f.height),
        Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG),
    )
    return pronto
}

/** A borda de um retângulo do tamanho de [cru], na cor dela; tudo transparente se estiver desligada. */
private fun contornoDe(cru: Bitmap, border: Border): Bitmap {
    if (!border.enabled) return Bitmap.createBitmap(STICKER_SIZE, STICKER_SIZE, Bitmap.Config.ARGB_8888)
    val cheio = Bitmap.createBitmap(cru.width, cru.height, Bitmap.Config.ARGB_8888).apply { eraseColor(border.color) }
    return renderSticker(cheio, border)
}
