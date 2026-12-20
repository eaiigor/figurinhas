package dev.igorlima.figurinhas.video

import android.content.Context
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.Build
import java.nio.ByteBuffer
import java.nio.ByteOrder

private const val ESPERA_US = 10_000L

/** Faixa de áudio do vídeo, ou -1 se ele não tiver som. */
private fun faixaDeAudio(ex: MediaExtractor): Int =
    (0 until ex.trackCount).firstOrNull { ex.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true } ?: -1

fun temAudio(context: Context, uri: Uri): Boolean {
    val ex = MediaExtractor()
    return try { ex.setDataSource(context, uri, null); faixaDeAudio(ex) >= 0 } catch (e: Exception) { false } finally { ex.release() }
}

/**
 * O som de [inicioMs] a [fimMs] do vídeo, pronto pro WhatsApp. `null` se o vídeo não tiver som.
 * Opus do Android 10 pra cima (o formato que o WhatsApp recomenda); antes disso, AAC em `.m4a`.
 */
fun extrairSom(context: Context, uri: Uri, inicioMs: Long, fimMs: Long): Som? {
    val (pcm, _) = decodificar(context, uri, inicioMs * 1000, fimMs * 1000) ?: return null
    if (pcm.isEmpty()) return null
    val limpo = suavizarPontas(pcm)
    val som = if (Build.VERSION.SDK_INT >= 29) codificarOpus(limpo) else codificarAac(limpo)
    check(som.bytes.size <= SOM_MAX_BYTES) { "Som grande demais" }
    return som
}

/** PCM mono 48 kHz só do trecho, cortado na amostra certa. */
private fun decodificar(context: Context, uri: Uri, inicioUs: Long, fimUs: Long): Pair<ShortArray, Int>? {
    val ex = MediaExtractor()
    try {
        ex.setDataSource(context, uri, null)
        val faixa = faixaDeAudio(ex)
        if (faixa < 0) return null
        ex.selectTrack(faixa)
        val formato = ex.getTrackFormat(faixa)
        ex.seekTo(inicioUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
        val dec = MediaCodec.createDecoderByType(formato.getString(MediaFormat.KEY_MIME)!!)
        try {
            dec.configure(formato, null, null, 0)
            dec.start()
            var taxa = formato.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var canais = formato.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            val saida = ShortList()
            val info = MediaCodec.BufferInfo()
            var fimEntrada = false
            var fimSaida = false
            while (!fimSaida) {
                if (!fimEntrada) {
                    val i = dec.dequeueInputBuffer(ESPERA_US)
                    if (i >= 0) {
                        val n = ex.readSampleData(dec.getInputBuffer(i)!!, 0)
                        if (n < 0 || ex.sampleTime > fimUs + 200_000) {
                            dec.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); fimEntrada = true
                        } else {
                            dec.queueInputBuffer(i, 0, n, ex.sampleTime, 0); ex.advance()
                        }
                    }
                }
                val o = dec.dequeueOutputBuffer(info, ESPERA_US)
                when {
                    o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        taxa = dec.outputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        canais = dec.outputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    }
                    o >= 0 -> {
                        if (info.size > 0) {
                            val buf = dec.getOutputBuffer(o)!!.order(ByteOrder.LITTLE_ENDIAN)
                            buf.position(info.offset); buf.limit(info.offset + info.size)
                            val s = buf.asShortBuffer()
                            val quadros = s.remaining() / canais
                            // Corta pela amostra: o pedaço decodificado pode começar antes do trecho e passar do fim.
                            for (q in 0 until quadros) {
                                val t = info.presentationTimeUs + q * 1_000_000L / taxa
                                if (t < inicioUs || t >= fimUs) continue
                                for (c in 0 until canais) saida.add(s.get(q * canais + c))
                            }
                        }
                        dec.releaseOutputBuffer(o, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) fimSaida = true
                    }
                }
            }
            return paraMono48k(saida.toArray(), canais, taxa) to TAXA_SOM
        } finally {
            runCatching { dec.stop() }; dec.release()
        }
    } finally {
        ex.release()
    }
}

/** Passa o PCM pelo codificador e devolve os pacotes, o formato de saída e o csd. */
private fun codificar(formato: MediaFormat, pcm: ShortArray): Pair<List<ByteArray>, MediaFormat?> {
    val enc = MediaCodec.createEncoderByType(formato.getString(MediaFormat.KEY_MIME)!!)
    try {
        enc.configure(formato, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        enc.start()
        val bytes = ByteBuffer.allocate(pcm.size * 2).order(ByteOrder.LITTLE_ENDIAN).apply { asShortBuffer().put(pcm) }.array()
        var pos = 0
        val pacotes = ArrayList<ByteArray>()
        var saidaFormato: MediaFormat? = null
        val info = MediaCodec.BufferInfo()
        var fimEntrada = false
        while (true) {
            if (!fimEntrada) {
                val i = enc.dequeueInputBuffer(ESPERA_US)
                if (i >= 0) {
                    val buf = enc.getInputBuffer(i)!!
                    val n = minOf(buf.remaining(), bytes.size - pos) and 1.inv()
                    val us = (pos / 2).toLong() * 1_000_000 / TAXA_SOM
                    if (n <= 0) {
                        enc.queueInputBuffer(i, 0, 0, us, MediaCodec.BUFFER_FLAG_END_OF_STREAM); fimEntrada = true
                    } else {
                        buf.put(bytes, pos, n); pos += n
                        enc.queueInputBuffer(i, 0, n, us, 0)
                    }
                }
            }
            val o = enc.dequeueOutputBuffer(info, ESPERA_US)
            if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) saidaFormato = enc.outputFormat
            if (o >= 0) {
                if (info.size > 0 && info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0) {
                    val buf = enc.getOutputBuffer(o)!!
                    buf.position(info.offset); buf.limit(info.offset + info.size)
                    pacotes += ByteArray(info.size).also { buf.get(it) }
                }
                enc.releaseOutputBuffer(o, false)
                if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
            }
        }
        return pacotes to (saidaFormato ?: enc.outputFormat)
    } finally {
        runCatching { enc.stop() }; enc.release()
    }
}

private fun csd(f: MediaFormat?, chave: String): ByteArray? =
    f?.getByteBuffer(chave)?.let { b -> ByteArray(b.remaining()).also { b.duplicate().get(it) } }

private fun codificarOpus(pcm: ShortArray): Som {
    val formato = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_OPUS, TAXA_SOM, 1).apply {
        setInteger(MediaFormat.KEY_BIT_RATE, 32_000)
    }
    val (pacotes, saida) = codificar(formato, pcm)
    // O Android costuma devolver o OpusHead pronto (com o atraso certo do codificador); senão, monta um com o atraso padrão.
    val head = csd(saida, "csd-0")?.takeIf { it.size >= 19 && String(it, 0, 8, Charsets.ISO_8859_1) == "OpusHead" }
    val preSkip = head?.let { (it[10].toInt() and 0xFF) or ((it[11].toInt() and 0xFF) shl 8) } ?: 312
    return Som(escreverOggOpus(pacotes, preSkip, pcm.size, head), "opus")
}

private fun codificarAac(pcm: ShortArray): Som {
    val formato = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, TAXA_SOM, 1).apply {
        setInteger(MediaFormat.KEY_BIT_RATE, 64_000)
        setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
    }
    val (quadros, saida) = codificar(formato, pcm)
    val asc = csd(saida, "csd-0") ?: byteArrayOf(0x11, 0x88.toByte()) // AAC LC, 48 kHz, mono
    return Som(escreverM4a(quadros, asc, TAXA_SOM), "m4a")
}

/** Lista de Short sem caixa (um vídeo de 10 s estéreo tem quase um milhão de amostras). */
private class ShortList {
    private var a = ShortArray(1 shl 16)
    private var n = 0
    fun add(v: Short) { if (n == a.size) a = a.copyOf(n * 2); a[n++] = v }
    fun toArray() = a.copyOf(n)
}
