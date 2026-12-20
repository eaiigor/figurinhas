package dev.igorlima.figurinhas.packs

import dev.igorlima.figurinhas.video.Som
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SomNaPastaTest {
    @get:Rule val tmp = TemporaryFolder()
    private fun store() = PackStore(tmp.root, trayFrom = { byteArrayOf(7) })
    private val som = Som(byteArrayOf(9, 9, 9), "opus")

    private fun comSom(s: PackStore): Pack {
        val p = s.createPack("Vídeos")
        return s.addStickers(p.id, listOf(byteArrayOf(1) to byteArrayOf(2), byteArrayOf(3) to null), animated = true, sons = listOf(som, null)).single()
    }

    @Test fun guarda_o_som_ao_lado_da_figurinha() {
        val s = store()
        val p = comSom(s)
        val (a, b) = p.stickers
        val nome = p.sounds.getValue(a)
        assertEquals(a.removeSuffix(".webp") + ".opus", nome)
        assertArrayEquals(som.bytes, s.file(p.id, nome).readBytes())
        assertNull(p.soundOf(b))
        assertEquals(nome, p.soundOf(a))
    }

    @Test fun apagar_leva_o_som_junto() {
        val s = store()
        val p = comSom(s)
        val a = p.stickers.first()
        val arquivo = s.file(p.id, p.sounds.getValue(a))
        val depois = s.deleteSticker(p.id, a)
        assertFalse(arquivo.exists())
        assertTrue(depois.sounds.isEmpty())
    }

    @Test fun mover_leva_o_som_junto() {
        val s = store()
        val p = comSom(s)
        val outra = s.createPack("Outra")
        s.addSticker(outra.id, byteArrayOf(5), null, animated = true)
        val a = p.stickers.first()
        val (de, para) = s.moveSticker(p.id, a, outra.id)
        assertTrue(de.sounds.isEmpty())
        val novo = para.stickers.last()
        val nome = para.sounds.getValue(novo)
        assertArrayEquals(som.bytes, s.file(para.id, nome).readBytes())
        assertFalse(s.file(p.id, a.removeSuffix(".webp") + ".opus").exists())
    }

    @Test fun pasta_antiga_sem_sons_abre_normal() {
        tmp.root.resolve("packs.json").writeText("""{"packs":[{"id":"minhas","name":"Minhas figurinhas","stickers":["a.webp"]}]}""")
        val p = store().packs().single()
        assertTrue(p.sounds.isEmpty())
    }
}
