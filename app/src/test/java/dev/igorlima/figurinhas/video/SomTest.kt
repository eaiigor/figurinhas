package dev.igorlima.figurinhas.video

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class SomTest {

    // ---------- Opus ----------

    @Test fun amostras_pelo_cabecalho_do_pacote() {
        // config 31 (CELT 20 ms), 1 quadro
        assertEquals(960, amostrasOpus(byteArrayOf((31 shl 3).toByte())))
        // config 28 (CELT 2,5 ms), 2 quadros iguais
        assertEquals(240, amostrasOpus(byteArrayOf(((28 shl 3) or 1).toByte())))
        // config 1 (SILK 20 ms), código 3 com 3 quadros
        assertEquals(2880, amostrasOpus(byteArrayOf(((1 shl 3) or 3).toByte(), 3)))
        // config 13 (híbrido 20 ms)
        assertEquals(960, amostrasOpus(byteArrayOf((13 shl 3).toByte())))
    }

    private class Pagina(val flags: Int, val granulo: Long, val serie: Int, val numero: Int, val pacotes: List<ByteArray>, val crcOk: Boolean)

    /** Lê as páginas de volta e confere a soma de cada uma. */
    private fun paginas(ogg: ByteArray): List<Pagina> {
        val out = ArrayList<Pagina>()
        var i = 0
        var pendente = ByteArray(0)
        while (i < ogg.size) {
            assertEquals("OggS", String(ogg, i, 4))
            val b = ByteBuffer.wrap(ogg, i, ogg.size - i).order(ByteOrder.LITTLE_ENDIAN)
            val flags = ogg[i + 5].toInt()
            val granulo = b.getLong(i + 6)
            val serie = b.getInt(i + 14)
            val numero = b.getInt(i + 18)
            val crc = b.getInt(i + 22)
            val nSeg = ogg[i + 26].toInt() and 0xFF
            val segs = (0 until nSeg).map { ogg[i + 27 + it].toInt() and 0xFF }
            val inicio = i + 27 + nSeg
            val fim = inicio + segs.sum()
            val copia = ogg.copyOfRange(i, fim).also { for (k in 22..25) it[k] = 0 }
            val pacotes = ArrayList<ByteArray>()
            var p = inicio
            for (s in segs) {
                pendente += ogg.copyOfRange(p, p + s); p += s
                if (s < 255) { pacotes += pendente; pendente = ByteArray(0) }
            }
            out += Pagina(flags, granulo, serie, numero, pacotes, crcOgg(copia) == crc)
            i = fim
        }
        return out
    }

    @Test fun ogg_opus_bem_formado() {
        val pacote = ByteArray(80) { (31 shl 3).toByte() } // 20 ms cada
        val pacotes = List(120) { pacote }                  // 2,4 s
        val ogg = escreverOggOpus(pacotes, preSkip = 312, amostrasReais = 120 * 960 - 500)
        val pgs = paginas(ogg)
        assertTrue(pgs.all { it.crcOk })
        assertEquals(1, pgs.map { it.serie }.distinct().size)
        assertEquals(pgs.indices.toList(), pgs.map { it.numero })
        // Cabeçalhos, cada um na sua página, com granulo 0.
        assertEquals("OpusHead", String(pgs[0].pacotes.single(), 0, 8))
        assertEquals(2, pgs[0].flags)
        assertEquals(1, pgs[0].pacotes.single()[9].toInt()) // mono
        assertEquals(312, ByteBuffer.wrap(pgs[0].pacotes.single()).order(ByteOrder.LITTLE_ENDIAN).getShort(10).toInt())
        assertEquals("OpusTags", String(pgs[1].pacotes.single(), 0, 8))
        assertEquals(0L, pgs[0].granulo + pgs[1].granulo)
        // Áudio: todos os pacotes, granulo só cresce, e o último marca o fim exato.
        val audio = pgs.drop(2)
        assertEquals(120, audio.sumOf { it.pacotes.size })
        assertTrue(audio.zipWithNext().all { (a, b) -> b.granulo > a.granulo })
        assertEquals(4, audio.last().flags)
        assertEquals(312L + 120 * 960 - 500, audio.last().granulo)
        assertEquals(312L + 50 * 960, audio.first().granulo)
    }

    @Test fun pacote_grande_passa_de_uma_pagina_sem_quebrar() {
        val grande = ByteArray(700) { 7 }.also { it[0] = (31 shl 3).toByte() }
        val ogg = escreverOggOpus(List(400) { grande }, preSkip = 312, amostrasReais = 400 * 960)
        val pgs = paginas(ogg)
        assertTrue(pgs.all { it.crcOk })
        val audio = pgs.drop(2).flatMap { it.pacotes }
        assertEquals(400, audio.size)
        assertTrue(audio.all { it.contentEquals(grande) })
    }

    @Test fun cabecalho_que_o_celular_deu_e_usado() {
        val head = "OpusHead".toByteArray() + byteArrayOf(1, 1, 0x38, 1, -128, -69, 0, 0, 0, 0, 0)
        val ogg = escreverOggOpus(List(3) { byteArrayOf((31 shl 3).toByte()) }, preSkip = 312, amostrasReais = 2880, opusHead = head)
        assertArrayEquals(head, paginas(ogg)[0].pacotes.single())
    }

    // ---------- m4a ----------

    private fun caixas(b: ByteArray, de: Int = 0, ate: Int = b.size): List<Triple<String, Int, Int>> {
        val out = ArrayList<Triple<String, Int, Int>>()
        var i = de
        while (i + 8 <= ate) {
            val t = ByteBuffer.wrap(b, i, 4).int
            out += Triple(String(b, i + 4, 4), i, t)
            assertTrue(t >= 8); i += t
        }
        assertEquals(ate, i)
        return out
    }

    private fun todas(b: ByteArray): List<String> {
        val dentro = setOf("moov", "trak", "mdia", "minf", "stbl", "dinf")
        fun rec(de: Int, ate: Int): List<String> = caixas(b, de, ate).flatMap { (n, i, t) ->
            listOf(n) + if (n in dentro) rec(i + 8, i + t) else emptyList()
        }
        return rec(0, b.size)
    }

    @Test fun m4a_sem_lista_de_edicao_e_com_os_quadros() {
        val asc = byteArrayOf(0x11, -0x70) // AAC LC, 48 kHz, mono
        val quadros = List(50) { n -> ByteArray(100 + n) { n.toByte() } }
        val m4a = escreverM4a(quadros, asc, taxa = 48_000)
        val nomes = todas(m4a)
        assertEquals(listOf("ftyp", "moov", "mdat"), caixas(m4a).map { it.first })
        assertFalse("o WhatsApp recusa m4a com lista de edição", "edts" in nomes || "elst" in nomes)
        assertTrue(nomes.containsAll(listOf("mvhd", "tkhd", "mdhd", "hdlr", "smhd", "stsd", "stts", "stsc", "stsz", "stco")))
        // O mdat tem os quadros em ordem, e o stco aponta pro começo deles.
        val (_, iMdat, tMdat) = caixas(m4a).last()
        assertEquals(quadros.sumOf { it.size } + 8, tMdat)
        assertArrayEquals(quadros.reduce { a, b -> a + b }, m4a.copyOfRange(iMdat + 8, iMdat + tMdat))
        val stco = String(m4a, Charsets.ISO_8859_1).indexOf("stco")
        assertEquals(iMdat + 8, ByteBuffer.wrap(m4a, stco + 12, 4).int)
        // A configuração do AAC vai dentro do esds.
        val esds = String(m4a, Charsets.ISO_8859_1).indexOf("esds")
        assertTrue(String(m4a, esds, 60, Charsets.ISO_8859_1).contains(String(asc, Charsets.ISO_8859_1)))
    }

    // ---------- PCM ----------

    @Test fun vira_mono_48k() {
        // 44,1 kHz estéreo, 1 s: esquerda 1000, direita 3000
        val pcm = ShortArray(44_100 * 2) { if (it % 2 == 0) 1000 else 3000 }
        val mono = paraMono48k(pcm, canais = 2, taxa = 44_100)
        assertEquals(48_000, mono.size, 2f)
        assertTrue(mono.all { it in 1990..2010 })
    }

    @Test fun ja_mono_48k_fica_igual() {
        val pcm = ShortArray(960) { (it * 3).toShort() }
        assertArrayEquals(pcm, paraMono48k(pcm, 1, 48_000))
    }

    @Test fun suaviza_as_pontas() {
        val pcm = ShortArray(4800) { 10_000 }
        val s = suavizarPontas(pcm)
        assertEquals(0, s.first().toInt())
        assertEquals(0, s.last().toInt())
        assertEquals(10_000, s[2400].toInt())
    }

    private fun assertEquals(esperado: Int, real: Int, folga: Float) =
        assertTrue("$real longe de $esperado", kotlin.math.abs(esperado - real) <= folga)
}
