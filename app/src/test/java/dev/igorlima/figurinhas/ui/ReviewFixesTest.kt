package dev.igorlima.figurinhas.ui

import android.graphics.Bitmap
import android.net.Uri
import dev.igorlima.figurinhas.packs.Pack
import dev.igorlima.figurinhas.packs.PackStore
import dev.igorlima.figurinhas.segment.SubjectCutter
import dev.igorlima.figurinhas.sticker.Border
import kotlinx.coroutines.CompletableDeferred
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

/** Recorte que só termina quando o teste manda (para simular o ML Kit demorando). */
private class GatedCutter : SubjectCutter {
    val gates = mutableMapOf<Bitmap, CompletableDeferred<Unit>>()
    var open = false
    override suspend fun cut(bitmap: Bitmap): Bitmap? {
        if (!open) gates.getOrPut(bitmap) { CompletableDeferred() }.await()
        return circle()
    }
    fun release(b: Bitmap) = gates.getOrPut(b) { CompletableDeferred() }.complete(Unit)
}

private class BrokenCutter : SubjectCutter {
    override suspend fun cut(bitmap: Bitmap): Bitmap? = throw IllegalStateException("ML Kit INTERNAL")
}

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReviewFixesTest {
    @get:Rule val tmp = TemporaryFolder()
    private val dispatcher = StandardTestDispatcher()
    private lateinit var store: PackStore

    @Before fun setUp() {
        Dispatchers.setMain(dispatcher)
        store = PackStore(tmp.root, trayFrom = { byteArrayOf(1) })
    }

    @After fun tearDown() = Dispatchers.resetMain()

    @Test fun stale_batch_render_does_not_undo_an_edit() = runTest(dispatcher) {
        val cutter = GatedCutter()
        val vm = StickerViewModel(store, cutter, dispatcher)
        val fotos = List(3) { photo() }
        vm.openMany(fotos)
        advanceUntilIdle()
        // Edita a foto 2 enquanto o recorte de fundo dela ainda está preso.
        vm.editBatchItem(1)
        vm.setMode(Mode.FULL)
        vm.setBorder(Border(enabled = true))
        advanceUntilIdle()
        vm.doneBatchItem()
        cutter.open = true
        fotos.forEach { cutter.release(it) }
        advanceUntilIdle()
        assertTrue(vm.batch.value[1].border.enabled)
        assertEquals(Mode.FULL, vm.batch.value[1].mode)
    }

    @Test fun removing_while_rendering_still_fills_every_preview() = runTest(dispatcher) {
        val cutter = GatedCutter()
        val vm = StickerViewModel(store, cutter, dispatcher)
        val fotos = List(4) { photo() }
        vm.openMany(fotos)
        advanceUntilIdle()
        vm.removeBatchItem(0)
        fotos.forEach { cutter.release(it) }
        advanceUntilIdle()
        assertEquals(3, vm.batch.value.size)
        vm.batch.value.forEach { assertNotNull(it.preview); assertFalse(it.busy) }
    }

    @Test fun saving_batch_twice_saves_once() = runTest(dispatcher) {
        val vm = StickerViewModel(store, FakeCutter { circle() }, dispatcher)
        vm.openMany(List(3) { photo() })
        advanceUntilIdle()
        vm.saveBatch()
        assertTrue(vm.saving.value)
        vm.saveBatch()
        advanceUntilIdle()
        assertEquals(3, vm.packs.value.sumOf { it.stickers.size })
        assertFalse(vm.saving.value)
    }

    @Test fun saving_single_twice_saves_once() = runTest(dispatcher) {
        val vm = StickerViewModel(store, FakeCutter { circle() }, dispatcher)
        vm.open(photo())
        advanceUntilIdle()
        vm.save()
        vm.save()
        advanceUntilIdle()
        assertEquals(1, vm.packs.value.sumOf { it.stickers.size })
    }

    @Test fun cutter_error_falls_back_to_full_in_editor() = runTest(dispatcher) {
        val vm = StickerViewModel(store, BrokenCutter(), dispatcher)
        vm.open(photo())
        advanceUntilIdle()
        val ed = vm.editor.value!!
        assertEquals(Mode.FULL, ed.mode)
        assertEquals(MSG_CUT_FAILED, ed.message)
        assertNotNull(ed.preview)
    }

    @Test fun cutter_error_does_not_break_batch_save() = runTest(dispatcher) {
        val vm = StickerViewModel(store, BrokenCutter(), dispatcher)
        vm.openMany(List(3) { photo() })
        advanceUntilIdle()
        vm.batch.value.forEach { assertEquals(Mode.FULL, it.mode) }
        vm.saveBatch()
        advanceUntilIdle()
        assertEquals(3, vm.packs.value.sumOf { it.stickers.size })
    }

    @Test fun open_uris_loads_in_viewmodel_with_loading_flag() = runTest(dispatcher) {
        val vm = StickerViewModel(store, FakeCutter { circle() }, dispatcher)
        val uris = List(3) { Uri.parse("content://fotos/$it") }
        vm.openUris(uris) { u -> if (u == uris[2]) null else photo() }
        assertTrue(vm.loading.value)
        advanceUntilIdle()
        assertFalse(vm.loading.value)
        assertEquals(2, vm.batch.value.size)
        assertEquals("Não consegui abrir 1 das fotos.", vm.toast.value)
    }

    @Test fun open_uris_all_failing_shows_message() = runTest(dispatcher) {
        val vm = StickerViewModel(store, FakeCutter { circle() }, dispatcher)
        vm.openUris(listOf(Uri.parse("content://x"))) { null }
        advanceUntilIdle()
        assertNull(vm.editor.value)
        assertEquals("Não consegui abrir essa imagem.", vm.toast.value)
    }

    @Test fun pack_already_in_whatsapp_can_still_be_sent_again() {
        val p = Pack(id = "a", name = "A", stickers = listOf("1", "2", "3"), imageDataVersion = 2, sentVersion = 2)
        val sit = situacaoDe(p)
        assertTrue(sit.enviada)
        assertTrue(sit.botaoHabilitado)
    }
}
