package dev.igorlima.figurinhas.video

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.roundToInt

/**
 * Som de uma figurinha, já no formato do WhatsApp: `opus` (Ogg, o recomendado) ou `m4a` (AAC, sem lista de edição).
 * Regras: até 10 s e 256 KB; um som inválido faz o WhatsApp recusar a pasta inteira.
 */
class Som(val bytes: ByteArray, val extensao: String)

const val SOM_MAX_BYTES = 256 * 1024
const val TAXA_SOM = 48_000

// ---------------------------------------------------------------- PCM

/** Junta os canais num só e leva pra 48 kHz (o Opus só aceita algumas taxas; 48k serve pros dois formatos). */
fun paraMono48k(pcm: ShortArray, canais: Int, taxa: Int): ShortArray {
    val n = pcm.size / canais
    val mono = if (canais == 1) pcm else ShortArray(n) { i ->
        var soma = 0
        for (c in 0 until canais) soma += pcm[i * canais + c]
        (soma / canais).toShort()
    }
    if (taxa == TAXA_SOM) return mono
    val saida = (n.toLong() * TAXA_SOM / taxa).toInt()
    return ShortArray(saida) { j ->
        val pos = j.toDouble() * taxa / TAXA_SOM
        val i = pos.toInt().coerceAtMost(n - 1)
        val f = pos - i
        val a = mono[i].toDouble()
        val b = mono[(i + 1).coerceAtMost(n - 1)].toDouble()
        (a + (b - a) * f).roundToInt().toShort()
    }
}

/** Sobe e desce o volume nos primeiros e últimos 10 ms: sem isso, o corte no meio do som dá um estalo. */
fun suavizarPontas(pcm: ShortArray, amostras: Int = TAXA_SOM / 100): ShortArray {
    val k = minOf(amostras, pcm.size / 2)
    if (k < 2) return pcm
    val out = pcm.copyOf()
    for (i in 0 until k) {
        val g = i.toFloat() / (k - 1)
        out[i] = (out[i] * g).roundToInt().toShort()
        out[out.size - 1 - i] = (out[out.size - 1 - i] * g).roundToInt().toShort()
    }
    return out
}

// ---------------------------------------------------------------- Opus em Ogg

/** Quantas amostras (a 48 kHz) um pacote Opus tem, pelo primeiro byte dele (RFC 6716, 3.1). */
fun amostrasOpus(pacote: ByteArray): Int {
    if (pacote.isEmpty()) return 0
    val toc = pacote[0].toInt() and 0xFF
    val config = toc shr 3
    val porQuadro = when {
        config < 12 -> intArrayOf(480, 960, 1920, 2880)[config % 4]
        config < 16 -> intArrayOf(480, 960)[config % 2]
        else -> intArrayOf(120, 240, 480, 960)[config % 4]
    }
    val quadros = when (toc and 3) {
        0 -> 1
        1, 2 -> 2
        else -> if (pacote.size > 1) pacote[1].toInt() and 0x3F else 0
    }
    return porQuadro * quadros
}

private val TABELA_CRC = IntArray(256) { i ->
    var r = i shl 24
    repeat(8) { r = if (r and 0x80000000.toInt() != 0) (r shl 1) xor 0x04C11DB7 else r shl 1 }
    r
}

/** A soma de conferência do Ogg (polinômio 0x04C11DB7, começa em 0, sem inverter). */
fun crcOgg(dados: ByteArray): Int {
    var crc = 0
    for (b in dados) crc = (crc shl 8) xor TABELA_CRC[((crc ushr 24) xor (b.toInt() and 0xFF)) and 0xFF]
    return crc
}

private fun cabecalhoOpus(preSkip: Int): ByteArray =
    ByteBuffer.allocate(19).order(ByteOrder.LITTLE_ENDIAN).apply {
        put("OpusHead".toByteArray()); put(1); put(1) // versão, mono
        putShort(preSkip.toShort()); putInt(TAXA_SOM); putShort(0); put(0)
    }.array()

private fun etiquetasOpus(): ByteArray {
    val vendor = "Figurinhas".toByteArray()
    return ByteBuffer.allocate(8 + 4 + vendor.size + 4).order(ByteOrder.LITTLE_ENDIAN).apply {
        put("OpusTags".toByteArray()); putInt(vendor.size); put(vendor); putInt(0)
    }.array()
}

/**
 * Junta os pacotes Opus num arquivo `.opus`. [amostrasReais] é quanto som de verdade entrou no codificador:
 * o último granulo marca esse fim, pra cortar o silêncio que o último pacote completa.
 * O granulo cresce sem buracos (o WhatsApp recusa quando tem).
 */
fun escreverOggOpus(pacotes: List<ByteArray>, preSkip: Int, amostrasReais: Int, opusHead: ByteArray? = null): ByteArray {
    val out = ByteArrayOutputStream()
    val serie = 0x46696775 // "Figu"
    var numero = 0
    fun pagina(flags: Int, granulo: Long, segmentos: List<Int>, corpo: ByteArray) {
        val cab = ByteBuffer.allocate(27 + segmentos.size).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("OggS".toByteArray()); put(0); put(flags.toByte()); putLong(granulo)
            putInt(serie); putInt(numero++); putInt(0); put(segmentos.size.toByte())
            segmentos.forEach { put(it.toByte()) }
        }.array()
        val tudo = cab + corpo
        ByteBuffer.wrap(tudo).order(ByteOrder.LITTLE_ENDIAN).putInt(22, crcOgg(tudo))
        out.write(tudo)
    }
    fun lacos(tamanho: Int) = List(tamanho / 255) { 255 } + (tamanho % 255)

    val head = opusHead ?: cabecalhoOpus(preSkip)
    pagina(2, 0, lacos(head.size), head)
    val tags = etiquetasOpus()
    pagina(0, 0, lacos(tags.size), tags)

    val fim = preSkip.toLong() + amostrasReais
    var granulo = preSkip.toLong()
    var segs = ArrayList<Int>()
    var corpo = ByteArrayOutputStream()
    var continua = false // a página atual começa no meio de um pacote
    var fechouPacote = false
    fun soltar(ultima: Boolean) {
        val flags = (if (continua) 1 else 0) or (if (ultima) 4 else 0)
        // Página que só tem o pedaço de um pacote não diz granulo (-1).
        val g = if (!fechouPacote) -1L else if (ultima) minOf(granulo, fim) else granulo
        pagina(flags, g, segs, corpo.toByteArray())
        segs = ArrayList(); corpo = ByteArrayOutputStream(); fechouPacote = false
    }
    pacotes.forEachIndexed { idx, p ->
        val l = lacos(p.size)
        var usados = 0
        var pos = 0
        while (usados < l.size) {
            if (segs.size == 255) { soltar(false); continua = usados > 0 }
            val s = l[usados]
            segs += s; corpo.write(p, pos, s); pos += s; usados++
        }
        continua = false
        granulo += amostrasOpus(p)
        fechouPacote = true
        // Uma página por segundo, mais ou menos: o WhatsApp lê de qualquer jeito, e fica fácil de pular.
        val ultimo = idx == pacotes.lastIndex
        if (ultimo || (idx + 1) % 50 == 0) soltar(ultimo)
    }
    if (pacotes.isEmpty()) pagina(4, preSkip.toLong(), emptyList(), ByteArray(0))
    return out.toByteArray()
}

// ---------------------------------------------------------------- AAC em MP4 (.m4a)

private class Caixa(val tipo: String) {
    val b = ByteArrayOutputStream()
    fun u8(v: Int) = apply { b.write(v) }
    fun u16(v: Int) = apply { b.write(v ushr 8); b.write(v) }
    fun u32(v: Long) = apply { u16((v ushr 16).toInt() and 0xFFFF); u16(v.toInt() and 0xFFFF) }
    fun u32(v: Int) = u32(v.toLong() and 0xFFFFFFFFL)
    fun bytes(v: ByteArray) = apply { b.write(v) }
    fun zeros(n: Int) = apply { repeat(n) { b.write(0) } }
    fun texto(s: String) = bytes(s.toByteArray(Charsets.ISO_8859_1))
    fun filha(c: Caixa) = bytes(c.pronta())
    fun pronta(): ByteArray {
        val corpo = b.toByteArray()
        return ByteBuffer.allocate(8 + corpo.size).putInt(8 + corpo.size).put(tipo.toByteArray(Charsets.ISO_8859_1)).put(corpo).array()
    }
}

private val MATRIZ = intArrayOf(0x10000, 0, 0, 0, 0x10000, 0, 0, 0, 0x40000000)

/** Descritor MPEG-4 (tag + tamanho em 4 bytes) do esds. */
private fun descritor(tag: Int, corpo: ByteArray): ByteArray {
    val n = corpo.size
    return byteArrayOf(tag.toByte(), (0x80 or (n shr 21)).toByte(), (0x80 or (n shr 14 and 0x7F)).toByte(), (0x80 or (n shr 7 and 0x7F)).toByte(), (n and 0x7F).toByte()) + corpo
}

/**
 * Junta os quadros AAC (1024 amostras cada) num `.m4a` mínimo: sem `edts`, que o WhatsApp do Android recusa.
 * [asc] é a configuração que o codificador devolve (`csd-0`).
 */
fun escreverM4a(quadros: List<ByteArray>, asc: ByteArray, taxa: Int, amostrasPorQuadro: Int = 1024): ByteArray {
    val amostras = quadros.size.toLong() * amostrasPorQuadro
    val duracaoMs = amostras * 1000 / taxa
    val bitrate = if (duracaoMs > 0) quadros.sumOf { it.size } * 8_000L / duracaoMs else 0L

    val ftyp = Caixa("ftyp").texto("M4A ").u32(0).texto("M4A ").texto("isom").texto("mp42").pronta()

    fun moov(offsetDados: Int): ByteArray {
        val esds = Caixa("esds").u32(0).bytes(
            descritor(3, byteArrayOf(0, 1, 0) +
                descritor(4, ByteBuffer.allocate(13).put(0x40).put(0x15).put(0).putShort(0x0600)
                    .putInt(bitrate.toInt()).putInt(bitrate.toInt()).array() + descritor(5, asc)) +
                descritor(6, byteArrayOf(2))),
        )
        val mp4a = Caixa("mp4a").zeros(6).u16(1).zeros(8).u16(1).u16(16).u16(0).u16(0).u32(taxa.toLong() shl 16).filha(esds)
        val stbl = Caixa("stbl")
            .filha(Caixa("stsd").u32(0).u32(1).filha(mp4a))
            .filha(Caixa("stts").u32(0).u32(1).u32(quadros.size).u32(amostrasPorQuadro))
            .filha(Caixa("stsc").u32(0).u32(1).u32(1).u32(quadros.size).u32(1))
            .filha(Caixa("stsz").u32(0).u32(0).u32(quadros.size).apply { quadros.forEach { u32(it.size) } })
            .filha(Caixa("stco").u32(0).u32(1).u32(offsetDados))
        val minf = Caixa("minf")
            .filha(Caixa("smhd").u32(0).u16(0).u16(0))
            .filha(Caixa("dinf").filha(Caixa("dref").u32(0).u32(1).filha(Caixa("url ").u32(1))))
            .filha(stbl)
        val mdia = Caixa("mdia")
            .filha(Caixa("mdhd").u32(0).u32(0).u32(0).u32(taxa).u32(amostras).u16(0x55C4).u16(0))
            .filha(Caixa("hdlr").u32(0).u32(0).texto("soun").zeros(12).texto("SoundHandler").u8(0))
            .filha(minf)
        val tkhd = Caixa("tkhd").u32(3).u32(0).u32(0).u32(1).u32(0).u32(duracaoMs).zeros(8).u16(0).u16(0).u16(0x0100).u16(0)
            .apply { MATRIZ.forEach { u32(it) } }.u32(0).u32(0)
        val mvhd = Caixa("mvhd").u32(0).u32(0).u32(0).u32(1000).u32(duracaoMs).u32(0x10000).u16(0x0100).zeros(10)
            .apply { MATRIZ.forEach { u32(it) } }.zeros(24).u32(2)
        return Caixa("moov").filha(mvhd).filha(Caixa("trak").filha(tkhd).filha(mdia)).pronta()
    }

    // O tamanho do moov não depende do offset (stco tem tamanho fixo): mede com 0 e refaz com o certo.
    val offset = ftyp.size + moov(0).size + 8
    val mdat = Caixa("mdat").apply { quadros.forEach { bytes(it) } }.pronta()
    return ftyp + moov(offset) + mdat
}
