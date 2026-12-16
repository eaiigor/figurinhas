package dev.igorlima.figurinhas.ui

import android.graphics.Bitmap
import android.graphics.Color
import dev.igorlima.figurinhas.packs.PackStore
import dev.igorlima.figurinhas.segment.ModelNotReadyException
import dev.igorlima.figurinhas.segment.SubjectCutter
import dev.igorlima.figurinhas.sticker.Border
import dev.igorlima.figurinhas.sticker.PontoN
import dev.igorlima.figurinhas.sticker.ShapeKind
import dev.igorlima.figurinhas.sticker.ShapeSpec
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
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

private class CountingCutter(val result: () -> Bitmap?) : SubjectCutter {
    var calls = 0
    override suspend fun cut(bitmap: Bitmap): Bitmap? { calls++; return result() }
}

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ManualShapeTest {
    @get:Rule val tmp = TemporaryFolder()
    private val dispatcher = StandardTestDispatcher()
    private lateinit var store: PackStore

    /** Quadrado que envolve o círculo de circle() (centro 400,300 r=200 numa foto 800x600). */
    private val emVolta = listOf(PontoN(0.2f, 0.1f), PontoN(0.8f, 0.1f), PontoN(0.8f, 0.9f), PontoN(0.2f, 0.9f))
    private val noCanto = listOf(PontoN(0f, 0f), PontoN(0.15f, 0f), PontoN(0.15f, 0.15f), PontoN(0f, 0.15f))

    @Before fun setUp() {
        Dispatchers.setMain(dispatcher)
        store = PackStore(tmp.root, trayFrom = { byteArrayOf(1) })
    }

    @After fun tearDown() = Dispatchers.resetMain()

    @Test fun manual_mode_does_not_call_cutter() = runTest(dispatcher) {
        val cutter = CountingCutter { circle() }
        val vm = StickerViewModel(store, cutter, dispatcher)
        vm.open(photo()); advanceUntilIdle()
        val antes = cutter.calls
        vm.setMode(Mode.MANUAL); advanceUntilIdle()
        assertEquals(antes, cutter.calls)
        assertNull(vm.editor.value!!.preview)
        assertFalse(vm.editor.value!!.busy)
    }

    @Test fun tiny_trace_is_refused_with_message() = runTest(dispatcher) {
        val vm = StickerViewModel(store, FakeCutter { circle() }, dispatcher)
        vm.open(photo()); advanceUntilIdle()
        vm.setMode(Mode.MANUAL)
        vm.setTrace(listOf(PontoN(0.1f, 0.1f), PontoN(0.2f, 0.2f)))
        advanceUntilIdle()
        assertTrue(vm.editor.value!!.trace.isEmpty())
        assertEquals(MSG_TRACE_TOO_SMALL, vm.toast.value)
    }

    @Test fun trace_renders_preview() = runTest(dispatcher) {
        val vm = StickerViewModel(store, FakeCutter { circle() }, dispatcher)
        vm.open(photo()); advanceUntilIdle()
        vm.setMode(Mode.MANUAL)
        vm.setTrace(emVolta); advanceUntilIdle()
        assertNotNull(vm.editor.value!!.preview)
        assertFalse(vm.editor.value!!.busy)
    }

    @Test fun save_without_trace_warns_and_does_not_save() = runTest(dispatcher) {
        val vm = StickerViewModel(store, FakeCutter { circle() }, dispatcher)
        vm.open(photo()); advanceUntilIdle()
        vm.setMode(Mode.MANUAL); advanceUntilIdle()
        vm.save(); advanceUntilIdle()
        assertEquals(0, vm.packs.value.sumOf { it.stickers.size })
        assertEquals(MSG_TRACE_FIRST, vm.toast.value)
        assertNotNull(vm.editor.value)
    }

    @Test fun adjust_keeps_trace_and_both_results() = runTest(dispatcher) {
        val cutter = CountingCutter { circle() }
        val vm = StickerViewModel(store, cutter, dispatcher)
        vm.open(photo()); advanceUntilIdle()
        vm.setMode(Mode.MANUAL)
        vm.setTrace(emVolta); advanceUntilIdle()
        val soTraco = vm.editor.value!!.preview
        vm.adjustTrace(); advanceUntilIdle()
        val ed = vm.editor.value!!
        assertNotNull(ed.adjusted)
        assertTrue(ed.useAdjusted)
        assertEquals(emVolta, ed.trace)
        val ajustada = ed.preview
        assertNotSame(soTraco, ajustada)
        val chamadas = cutter.calls
        vm.chooseAdjusted(false); advanceUntilIdle()
        assertFalse(vm.editor.value!!.useAdjusted)
        assertNotSame(ajustada, vm.editor.value!!.preview)
        assertEquals(chamadas, cutter.calls)
    }

    @Test fun adjusted_follows_the_subject() = runTest(dispatcher) {
        val vm = StickerViewModel(store, FakeCutter { circle() }, dispatcher)
        vm.open(photo()); advanceUntilIdle()
        vm.setMode(Mode.MANUAL)
        vm.setTrace(emVolta)
        vm.adjustTrace(); advanceUntilIdle()
        val m = vm.editor.value!!.adjusted!!
        // Dentro do traço mas fora do círculo (canto do quadrado) fica transparente; centro do círculo fica.
        assertEquals(0, Color.alpha(m.getPixel(180, 70)))
        assertEquals(255, Color.alpha(m.getPixel(400, 300)))
    }

    @Test fun adjust_with_nothing_inside_falls_back_to_smoothed() = runTest(dispatcher) {
        val vm = StickerViewModel(store, FakeCutter { circle() }, dispatcher)
        vm.open(photo()); advanceUntilIdle()
        vm.setMode(Mode.MANUAL)
        vm.setTrace(noCanto)
        vm.adjustTrace(); advanceUntilIdle()
        val ed = vm.editor.value!!
        assertEquals(MSG_ADJUST_NOTHING, ed.message)
        assertNotNull(ed.adjusted)
        assertEquals(noCanto, ed.trace)
    }

    @Test fun adjust_with_model_not_ready_falls_back() = runTest(dispatcher) {
        val vm = StickerViewModel(store, FakeCutter { throw ModelNotReadyException() }, dispatcher)
        vm.open(photo()); advanceUntilIdle()
        vm.setMode(Mode.MANUAL)
        vm.setTrace(emVolta)
        vm.adjustTrace(); advanceUntilIdle()
        val ed = vm.editor.value!!
        assertEquals(MSG_MODEL_NOT_READY, ed.message)
        assertNotNull(ed.adjusted)
        assertEquals(Mode.MANUAL, ed.mode)
        assertEquals(emVolta, ed.trace)
    }

    @Test fun shape_is_clamped_and_saves() = runTest(dispatcher) {
        val vm = StickerViewModel(store, FakeCutter { circle() }, dispatcher)
        vm.open(photo()); advanceUntilIdle()
        vm.setMode(Mode.SHAPE)
        vm.setShape(ShapeSpec(ShapeKind.HEART, size = 9f)); advanceUntilIdle()
        assertEquals(1f, vm.editor.value!!.shape.size)
        assertNotNull(vm.editor.value!!.preview)
        vm.save(); advanceUntilIdle()
        assertEquals(1, vm.packs.value.sumOf { it.stickers.size })
    }

    @Test fun apply_to_all_from_manual_copies_only_border() = runTest(dispatcher) {
        val vm = StickerViewModel(store, FakeCutter { circle() }, dispatcher)
        vm.openMany(List(3) { photo() }); advanceUntilIdle()
        vm.editBatchItem(0)
        vm.setMode(Mode.MANUAL)
        vm.setTrace(emVolta)
        vm.setBorder(Border(enabled = true)); advanceUntilIdle()
        vm.applyToAll(); advanceUntilIdle()
        val b = vm.batch.value
        assertEquals(Mode.MANUAL, b[0].mode)
        for (i in 1..2) {
            assertEquals(Mode.CUTOUT, b[i].mode)
            assertTrue(b[i].border.enabled)
            assertTrue(b[i].trace.isEmpty())
        }
        assertEquals(MSG_APPLIED_BORDER_ONLY, vm.toast.value)
    }

    @Test fun apply_to_all_from_full_still_copies_mode() = runTest(dispatcher) {
        val vm = StickerViewModel(store, FakeCutter { circle() }, dispatcher)
        vm.openMany(List(3) { photo() }); advanceUntilIdle()
        vm.editBatchItem(0)
        vm.setMode(Mode.FULL)
        vm.setBorder(Border(enabled = true)); advanceUntilIdle()
        vm.applyToAll(); advanceUntilIdle()
        vm.batch.value.forEach { assertEquals(Mode.FULL, it.mode); assertTrue(it.border.enabled) }
    }

    @Test fun description_of_new_modes() {
        val base = EditorState(source = photo())
        assertEquals("Recorte manual, sem borda", descricaoDe(base.copy(mode = Mode.MANUAL)))
        assertEquals("Recorte manual ajustado, sem borda", descricaoDe(base.copy(mode = Mode.MANUAL, useAdjusted = true, adjusted = photo())))
        assertEquals(
            "Forma: coração, borda preta",
            descricaoDe(base.copy(mode = Mode.SHAPE, shape = ShapeSpec(ShapeKind.HEART), border = Border(enabled = true, color = Color.BLACK))),
        )
    }
}
