package dev.igorlima.figurinhas.sticker

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Limite do WhatsApp para figurinha animada. */
const val MAX_ANIMATED_BYTES = 500_000
const val MAX_ANIMATED_MS = 10_000L

/** Abaixo disso a imagem fica feia: vale mais a pena tirar quadros. */
private const val QUALIDADE_BOA = 35

private val IMAGEM = setOf("ALPH", "VP8 ", "VP8L")

private class Bloco(val nome: String, val inicio: Int, val tamanho: Int)

/** Blocos RIFF de [bytes] entre [de] e [ate]. */
private fun blocos(bytes: ByteArray, de: Int, ate: Int = bytes.size): List<Bloco> {
    val b = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
    val r = mutableListOf<Bloco>()
    var i = de
    while (i + 8 <= ate) {
        val t = b.getInt(i + 4)
        if (t < 0 || i + 8L + t > ate) break
        r += Bloco(String(bytes, i, 4, Charsets.ISO_8859_1), i + 8, t)
        i += 8 + t + (t and 1)
    }
    return r
}

private fun ByteArrayOutputStream.n24(v: Int) { write(v); write(v shr 8); write(v shr 16) }
private fun ByteArrayOutputStream.n32(v: Int) { n24(v); write(v ushr 24) }

private fun ByteArrayOutputStream.bloco(nome: String, dados: ByteArray) {
    write(nome.toByteArray(Charsets.ISO_8859_1))
    n32(dados.size)
    write(dados)
    if (dados.size % 2 == 1) write(0)
}

private fun montar(f: ByteArrayOutputStream.() -> Unit): ByteArray = ByteArrayOutputStream().apply(f).toByteArray()

/** Só os blocos de imagem de [bytes], prontos para ir dentro de outro arquivo. */
private fun imagem(bytes: ByteArray, de: Int, ate: Int = bytes.size) = montar {
    blocos(bytes, de, ate).filter { it.nome in IMAGEM }.forEach { bloco(it.nome, bytes.copyOfRange(it.inicio, it.inicio + it.tamanho)) }
}

private fun vp8x(flags: Int, w: Int, h: Int) = montar { n32(flags); n24(w - 1); n24(h - 1) }

/** Junta WebPs parados, todos de [lado]×[lado], num WebP animado que repete sem parar. */
fun muxAnimatedWebp(quadros: List<ByteArray>, msPorQuadro: Int, lado: Int = STICKER_SIZE): ByteArray {
    require(quadros.size >= 2) { "Animação precisa de 2 quadros ou mais." }
    val corpo = montar {
        write("WEBP".toByteArray())
        bloco("VP8X", vp8x(0x12, lado, lado)) // animação + transparência
        bloco("ANIM", ByteArray(6))
        quadros.forEach { q ->
            bloco("ANMF", montar {
                n24(0); n24(0); n24(lado - 1); n24(lado - 1); n24(msPorQuadro)
                write(2) // troca o quadro inteiro, sem misturar com o anterior
                write(imagem(q, 12))
            })
        }
    }
    return montar { bloco("RIFF", corpo) }
}

/** O primeiro quadro de um WebP animado, como WebP parado; `null` se o arquivo não for animado. */
fun firstFrameOf(webp: ByteArray): ByteArray? {
    val q = blocos(webp, 12).firstOrNull { it.nome == "ANMF" } ?: return null
    fun lado(i: Int) = ((webp[i].toInt() and 255) or ((webp[i + 1].toInt() and 255) shl 8) or ((webp[i + 2].toInt() and 255) shl 16)) + 1
    val corpo = montar {
        write("WEBP".toByteArray())
        bloco("VP8X", vp8x(0x10, lado(q.inicio + 6), lado(q.inicio + 9)))
        write(imagem(webp, q.inicio + 16, q.inicio + q.tamanho))
    }
    return montar { bloco("RIFF", corpo) }
}

/** Abre a figurinha salva; de uma animada, o primeiro quadro (Android antigo pode não ler WebP animado sozinho). */
fun decodeSticker(arquivo: File): Bitmap? = BitmapFactory.decodeFile(arquivo.path)
    ?: runCatching { firstFrameOf(arquivo.readBytes()) }.getOrNull()?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }

/**
 * Figurinha animada com a melhor imagem que cabe em [limite]. Se ficar feia demais,
 * usa metade ou um terço dos quadros, que passam a durar mais.
 */
fun encodeAnimatedSticker(
    quadros: List<Bitmap>,
    duracaoMs: Long,
    limite: Int = MAX_ANIMATED_BYTES,
    progresso: (Float) -> Unit = {},
): ByteArray {
    var melhor: ByteArray? = null
    var melhorQualidade = -1
    for (passo in 1..3) {
        val usados = quadros.filterIndexed { i, _ -> i % passo == 0 }
        if (usados.size < 2) break
        val ms = (minOf(duracaoMs, MAX_ANIMATED_MS) / usados.size).toInt().coerceAtLeast(8)
        var baixo = 10
        var alto = 85
        while (baixo <= alto) {
            val q = (baixo + alto) / 2
            val bytes = comprimir(usados, q, ms, limite)
            if (bytes != null) {
                if (q > melhorQualidade) { melhor = bytes; melhorQualidade = q }
                baixo = q + 8
            } else {
                alto = q - 8
            }
            progresso(1f - (alto - baixo).coerceAtLeast(0) / 75f)
        }
        if (melhorQualidade >= QUALIDADE_BOA) break
    }
    return melhor ?: throw IllegalStateException("O trecho ficou grande demais para o WhatsApp.")
}

/** `null` se passar do [limite]; para assim que estoura, sem comprimir o resto. */
private fun comprimir(quadros: List<Bitmap>, qualidade: Int, ms: Int, limite: Int): ByteArray? {
    val partes = ArrayList<ByteArray>(quadros.size)
    var soma = 0
    for (q in quadros) {
        val b = compressWebp(q, qualidade)
        soma += b.size
        if (soma > limite) return null
        partes += b
    }
    return muxAnimatedWebp(partes, ms).takeIf { it.size <= limite }
}
