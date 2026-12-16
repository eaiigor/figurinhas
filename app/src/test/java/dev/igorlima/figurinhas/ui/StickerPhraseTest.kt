package dev.igorlima.figurinhas.ui

import dev.igorlima.figurinhas.packs.PackStore
import dev.igorlima.figurinhas.sticker.Border
import dev.igorlima.figurinhas.sticker.FontKind
import dev.igorlima.figurinhas.sticker.TEXT_MAX_SIZE
import dev.igorlima.figurinhas.sticker.TextSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StickerPhraseTest {
    @get:Rule val tmp = TemporaryFolder()
    private val dispatcher = StandardTestDispatcher()
    private lateinit var store: PackStore

    @Before fun setUp() {
        Dispatchers.setMain(dispatcher)
        store = PackStore(tmp.root, trayFrom = { byteArrayOf(1) })
    }

    @After fun tearDown() = Dispatchers.resetMain()

    @Test fun set_text_is_clamped_and_does_not_call_cutter_again() = runTest(dispatcher) {
        var chamadas = 0
        val vm = StickerViewModel(store, FakeCutter { chamadas++; circle() }, dispatcher)
        vm.open(photo()); advanceUntilIdle()
        val antes = chamadas
        vm.setText(TextSpec("Bom dia!", font = FontKind.BANGERS, size = 5f)); advanceUntilIdle()
        val t = vm.editor.value!!.text
        assertEquals("Bom dia!", t.text)
        assertEquals(TEXT_MAX_SIZE, t.size)
        assertEquals(antes, chamadas)
    }

    @Test fun sticker_with_text_saves() = runTest(dispatcher) {
        val vm = StickerViewModel(store, FakeCutter { circle() }, dispatcher)
        vm.open(photo()); advanceUntilIdle()
        vm.setText(TextSpec("Oi")); advanceUntilIdle()
        vm.save(); advanceUntilIdle()
        assertEquals(1, vm.packs.value.sumOf { it.stickers.size })
    }

    @Test fun apply_to_all_does_not_copy_text() = runTest(dispatcher) {
        val vm = StickerViewModel(store, FakeCutter { circle() }, dispatcher)
        vm.openMany(List(2) { photo() }); advanceUntilIdle()
        vm.editBatchItem(0)
        vm.setText(TextSpec("Só nesta"))
        vm.setBorder(Border(enabled = true)); advanceUntilIdle()
        vm.applyToAll(); advanceUntilIdle()
        assertEquals("Só nesta", vm.batch.value[0].text.text)
        assertTrue(vm.batch.value[1].text.text.isEmpty())
        assertTrue(vm.batch.value[1].border.enabled)
    }

    @Test fun description_mentions_phrase() {
        val base = EditorState(source = photo())
        assertEquals("Recorte automático, sem borda, com frase", descricaoDe(base.copy(text = TextSpec("Oi"))))
        assertEquals("Recorte automático, sem borda", descricaoDe(base.copy(text = TextSpec("   "))))
    }
}
