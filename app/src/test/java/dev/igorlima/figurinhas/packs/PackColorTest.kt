package dev.igorlima.figurinhas.packs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class PackColorTest {
    @get:Rule val tmp = TemporaryFolder()
    private fun store() = PackStore(tmp.root, trayFrom = { byteArrayOf(7) })

    @Test fun new_folder_keeps_chosen_color() {
        val s = store()
        val gatos = s.createPack("Gatos", color = 0xFFFF9EC4.toInt())
        assertEquals(0xFFFF9EC4.toInt(), store().packs().first { it.id == gatos.id }.color)
    }

    @Test fun folder_without_color_stays_null() {
        assertNull(store().packs().first().color)
    }

    @Test fun edit_color_persists_and_does_not_ask_to_resend() {
        val s = store()
        val p = s.packs().first()
        s.markSent(p.id)
        val mudou = s.setPackColor(p.id, 0xFF8EE3B5.toInt())
        assertEquals(0xFF8EE3B5.toInt(), mudou.color)
        // A cor é só do app: o pacote no WhatsApp continua em dia.
        assertEquals(true, store().packs().first().isUpToDate)
    }

    @Test fun old_file_without_color_still_loads() {
        File(tmp.root, "packs.json").writeText("""{"packs":[{"id":"p1","name":"Antiga","stickers":[]}]}""")
        val p = store().packs().first()
        assertEquals("Antiga", p.name)
        assertNull(p.color)
    }
}
