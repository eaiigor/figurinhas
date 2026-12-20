package dev.igorlima.figurinhas.video

import android.graphics.Bitmap
import dev.igorlima.figurinhas.sticker.MAX_ANIMATED_MS
import kotlin.math.roundToInt

const val TRECHO_MIN_MS = 500L
const val TRECHO_INICIAL_MS = 3_000L

/** Quanto do vídeo a linha do tempo mostra de uma vez. */
const val JANELA_MS = 15_000L

/** 4 s fluidos (15 por segundo); trecho maior usa os mesmos quadros, mais espaçados, para caber em 500 KB. */
const val MAX_QUADROS = 60
const val QUADROS_POR_SEGUNDO = 15

/** Pedaço escolhido do vídeo, em milissegundos. As mudanças nunca saem do vídeo nem dos limites do WhatsApp. */
data class Trecho(val inicio: Long, val fim: Long, val total: Long) {
    val duracao get() = fim - inicio
    private val minimo get() = minOf(TRECHO_MIN_MS, total)

    fun comInicio(ms: Long) = copy(inicio = ms.coerceIn(maxOf(0L, fim - MAX_ANIMATED_MS), fim - minimo))
    fun comFim(ms: Long) = copy(fim = ms.coerceIn(inicio + minimo, minOf(total, inicio + MAX_ANIMATED_MS)))

    /** Leva o trecho inteiro para começar em [ms], com a mesma duração. */
    fun movidoPara(ms: Long): Trecho {
        val i = ms.coerceIn(0L, total - duracao)
        return copy(inicio = i, fim = i + duracao)
    }

    /** Momentos do vídeo que viram quadro. */
    fun momentos(): List<Long> {
        val n = (duracao * QUADROS_POR_SEGUNDO / 1000f).roundToInt().coerceIn(2, MAX_QUADROS)
        return List(n) { inicio + duracao * it / n }
    }

    companion object {
        fun inicial(total: Long) = Trecho(0, minOf(TRECHO_INICIAL_MS, total), total)
    }
}

/** O que do vídeo aparece: um quadrado que o dedo arrasta ([px]/[py] de 0 a 1) ou o vídeo [inteiro]. */
data class Enquadre(val inteiro: Boolean = false, val px: Float = 0.5f, val py: Float = 0.5f)

fun enquadrar(quadro: Bitmap, e: Enquadre): Bitmap {
    if (e.inteiro || quadro.width == quadro.height) return quadro
    val lado = minOf(quadro.width, quadro.height)
    return Bitmap.createBitmap(quadro, ((quadro.width - lado) * e.px).roundToInt(), ((quadro.height - lado) * e.py).roundToInt(), lado, lado)
}

/** Tamanho para pedir o quadro: só o que a figurinha usa, sem aumentar vídeo pequeno. */
fun tamanhoDoQuadro(largura: Int, altura: Int, e: Enquadre, lado: Int = 512): Pair<Int, Int> {
    val base = if (e.inteiro) maxOf(largura, altura) else minOf(largura, altura)
    val k = minOf(1f, lado.toFloat() / base)
    return (largura * k).roundToInt().coerceAtLeast(1) to (altura * k).roundToInt().coerceAtLeast(1)
}
