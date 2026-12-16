package dev.igorlima.figurinhas.ui

import android.graphics.Color
import dev.igorlima.figurinhas.packs.PackStore
import dev.igorlima.figurinhas.sticker.Border
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
class BatchTest {
    @get:Rule val tmp = TemporaryFolder()
    private val dispatcher = StandardTestDispatcher()
    private lateinit var store: PackStore

    @Before fun setUp() {
        Dispatchers.setMain(dispatcher)
        store = PackStore(tmp.root, trayFrom = { byteArrayOf(1) })
    }

    @After fun tearDown() = Dispatchers.resetMain()

    private fun vm() = StickerViewModel(store, FakeCutter { circle() }, dispatcher)

    @Test fun one_photo_goes_straight_to_editor() = runTest(dispatcher) {
        val vm = vm()
        vm.openMany(listOf(photo()))
        advanceUntilIdle()
        assertNotNull(vm.editor.value)
        assertTrue(vm.batch.value.isEmpty())
    }

    @Test fun many_photos_open_list_with_previews() = runTest(dispatcher) {
        val vm = vm()
        vm.openMany(List(3) { photo() })
        advanceUntilIdle()
        assertEquals(3, vm.batch.value.size)
        vm.batch.value.forEach {
            assertEquals(Mode.CUTOUT, it.mode)
            assertFalse(it.border.enabled)
            assertNotNull(it.preview)
        }
        assertNull(vm.editor.value)
    }

    @Test fun more_than_30_is_trimmed() = runTest(dispatcher) {
        val vm = vm()
        vm.openMany(List(35) { photo() })
        advanceUntilIdle()
        assertEquals(30, vm.batch.value.size)
        assertEquals("Só dá pra fazer 30 de uma vez — peguei as 30 primeiras.", vm.toast.value)
    }

    @Test fun done_writes_back_item() = runTest(dispatcher) {
        val vm = vm()
        vm.openMany(List(3) { photo() })
        advanceUntilIdle()
        vm.editBatchItem(1)
        vm.setBorder(Border(enabled = true))
        advanceUntilIdle()
        vm.doneBatchItem()
        assertTrue(vm.batch.value[1].border.enabled)
        assertFalse(vm.batch.value[0].border.enabled)
        assertNull(vm.editor.value)
    }

    @Test fun apply_to_all_copies_options() = runTest(dispatcher) {
        val vm = vm()
        vm.openMany(List(3) { photo() })
        advanceUntilIdle()
        vm.editBatchItem(0)
        vm.setMode(Mode.FULL)
        vm.setBorder(Border(enabled = true, color = Color.BLACK))
        advanceUntilIdle()
        vm.applyToAll()
        advanceUntilIdle()
        vm.batch.value.forEach {
            assertEquals(Mode.FULL, it.mode)
            assertTrue(it.border.enabled)
            assertEquals(Color.BLACK, it.border.color)
        }
        assertNull(vm.editor.value)
    }

    @Test fun remove_item() = runTest(dispatcher) {
        val vm = vm()
        vm.openMany(List(3) { photo() })
        advanceUntilIdle()
        vm.removeBatchItem(0)
        assertEquals(2, vm.batch.value.size)
    }

    @Test fun save_batch_spills_into_next_pack() = runTest(dispatcher) {
        val first = store.packs().first().id
        repeat(29) { store.addSticker(first, byteArrayOf(1), byteArrayOf(1)) }
        val vm = vm()
        vm.openMany(List(3) { photo() })
        advanceUntilIdle()
        vm.saveBatch()
        advanceUntilIdle()
        val packs = vm.packs.value
        assertEquals(30, packs.first { it.name == "Minhas figurinhas" }.stickers.size)
        assertEquals(2, packs.first { it.name == "Minhas figurinhas 2" }.stickers.size)
        assertTrue(vm.batch.value.isEmpty())
    }
}
