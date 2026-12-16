package dev.igorlima.figurinhas.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import dev.igorlima.figurinhas.packs.Pack
import dev.igorlima.figurinhas.packs.PackStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class FolderColorTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun only_color_change_keeps_folder_up_to_date() {
        val store = PackStore(tmp.root, trayFrom = { byteArrayOf(1) })
        val vm = StickerViewModel(store, FakeCutter { null })
        val p = vm.packs.value.first()
        store.markSent(p.id)
        vm.editFolder(p.id, p.name, Cores.Paleta[2].toArgb())
        val depois = vm.packs.value.first()
        assertEquals(Cores.Paleta[2].toArgb(), depois.color)
        assertTrue(depois.isUpToDate)
    }

    @Test fun folder_color_uses_chosen_or_falls_back_to_position() {
        val antiga = Pack(id = "a", name = "A", stickers = emptyList())
        assertEquals(Cores.pasta(1), corDaPasta(antiga, 1))
        val escolhida = antiga.copy(color = Cores.Paleta[5].toArgb())
        assertEquals(Cores.Paleta[5], corDaPasta(escolhida, 1))
    }

    @Test fun new_folder_suggests_a_color_not_in_use() {
        val packs = listOf(
            Pack(id = "a", name = "A", stickers = emptyList(), color = Cores.Paleta[0].toArgb()),
            Pack(id = "b", name = "B", stickers = emptyList()), // posição 1 → Paleta[1]
        )
        assertEquals(Cores.Paleta[2], corSugerida(packs))
    }
}
