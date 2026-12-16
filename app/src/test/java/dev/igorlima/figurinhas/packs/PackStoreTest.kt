package dev.igorlima.figurinhas.packs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class PackStoreTest {
    @get:Rule val tmp = TemporaryFolder()

    private val webp = byteArrayOf(1, 2, 3)
    private val tray = byteArrayOf(9)
    private fun store(root: File = tmp.root) = PackStore(root, trayFrom = { byteArrayOf(7) })
    private fun PackStore.first() = packs().first()
    private fun PackStore.add(n: Int, packId: String = first().id) = repeat(n) { addSticker(packId, webp, tray) }

    @Test fun fresh_store_has_default_folder() {
        val packs = store().packs()
        assertEquals(1, packs.size)
        assertEquals("Minhas figurinhas", packs[0].name)
    }

    @Test fun first_sticker_writes_tray() {
        val s = store()
        val pack = s.addSticker(s.first().id, webp, tray)
        assertEquals(1, pack.stickers.size)
        assertTrue(s.file(pack.id, "tray.png").exists())
        assertTrue(s.file(pack.id, pack.stickers[0]).exists())
    }

    @Test fun create_rename_delete() {
        val s = store()
        val gatos = s.createPack("  Gatos ")
        assertEquals("Gatos", gatos.name)
        assertEquals("Nova pasta", s.createPack("").name)
        assertEquals("Bichos", s.renamePack(gatos.id, "Bichos").name)
        s.deletePack(gatos.id)
        assertFalse(s.packs().any { it.id == gatos.id })
        assertTrue(s.packs().all { it.id.matches(Regex("[a-z0-9_]+")) })
    }

    @Test(expected = IllegalStateException::class)
    fun cannot_delete_last_folder() {
        val s = store()
        s.deletePack(s.first().id)
    }

    @Test fun full_folder_spills_to_name_2() {
        val s = store()
        val gatos = s.createPack("Gatos")
        s.add(30, gatos.id)
        val spilled = s.addSticker(gatos.id, webp, tray)
        assertEquals("Gatos 2", spilled.name)
        assertEquals(1, spilled.stickers.size)
        assertEquals("Gatos 2", s.addSticker(gatos.id, webp, tray).name)
        assertEquals(30, s.packs().first { it.id == gatos.id }.stickers.size)
    }

    @Test fun cannot_send_below_3() {
        val s = store()
        s.add(2)
        assertFalse(s.first().canSend)
        assertEquals(1, s.first().missing)
    }

    @Test fun delete_after_send_needs_update() {
        val s = store()
        s.add(3)
        s.markSent(s.first().id)
        assertFalse(s.first().needsUpdate)
        val p = s.deleteSticker(s.first().id, s.first().stickers[0])
        assertTrue(p.needsUpdate)
        assertFalse(p.canSend)
        assertEquals(1, p.missing)
    }

    @Test fun add_after_send_needs_update() {
        val s = store()
        s.add(3)
        s.markSent(s.first().id)
        s.add(1)
        assertTrue(s.first().needsUpdate)
    }

    @Test fun deleting_first_rewrites_tray() {
        val s = store()
        s.add(2)
        s.deleteSticker(s.first().id, s.first().stickers[0])
        assertEquals(7, s.file(s.first().id, "tray.png").readBytes()[0].toInt())
    }

    @Test fun addStickers_bulk_respects_30() {
        val s = store()
        s.add(28)
        val touched = s.addStickers(s.first().id, List(5) { webp to tray })
        assertEquals(listOf("Minhas figurinhas", "Minhas figurinhas 2"), touched.map { it.name })
        assertEquals(30, s.first().stickers.size)
        assertEquals(3, s.packs()[1].stickers.size)
    }

    @Test fun survives_reload() {
        val s = store()
        s.createPack("Família")
        s.add(2)
        val again = store().packs()
        assertEquals(listOf("Minhas figurinhas", "Família"), again.map { it.name })
        assertEquals(2, again[0].stickers.size)
    }
}
