package dev.igorlima.figurinhas.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import dev.igorlima.figurinhas.packs.PackStore
import dev.igorlima.figurinhas.segment.ModelNotReadyException
import dev.igorlima.figurinhas.segment.SubjectCutter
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
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/** Fake do recorte: devolve o que o teste mandar. */
class FakeCutter(var result: () -> Bitmap?) : SubjectCutter {
    override suspend fun cut(bitmap: Bitmap): Bitmap? = result()
}

fun photo(): Bitmap = Bitmap.createBitmap(800, 600, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.rgb(120, 180, 230)) }

fun circle(): Bitmap = Bitmap.createBitmap(800, 600, Bitmap.Config.ARGB_8888).also {
    Canvas(it).drawCircle(400f, 300f, 200f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.RED })
}

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StickerViewModelTest {
    @get:Rule val tmp = TemporaryFolder()
    private val dispatcher = StandardTestDispatcher()
    private lateinit var store: PackStore
    private val cutter = FakeCutter { circle() }

    @Before fun setUp() {
        Dispatchers.setMain(dispatcher)
        store = PackStore(tmp.root, trayFrom = { byteArrayOf(1) })
    }

    @After fun tearDown() = Dispatchers.resetMain()

    private fun vm() = StickerViewModel(store, cutter, dispatcher)

    @Test fun open_starts_in_cutout_with_preview() = runTest(dispatcher) {
        val vm = vm()
        vm.open(photo())
        advanceUntilIdle()
        val ed = vm.editor.value!!
        assertEquals(Mode.CUTOUT, ed.mode)
        assertEquals(512, ed.preview!!.width)
        assertFalse(ed.busy)
    }

    @Test fun cutout_nothing_falls_back_to_full() = runTest(dispatcher) {
        cutter.result = { null }
        val vm = vm()
        vm.open(photo())
        advanceUntilIdle()
        val ed = vm.editor.value!!
        assertEquals(Mode.FULL, ed.mode)
        assertEquals("Não achei nada pra recortar — usando a imagem completa.", ed.message)
        assertNotNull(ed.preview)
    }

    @Test fun model_not_ready_falls_back_to_full() = runTest(dispatcher) {
        cutter.result = { throw ModelNotReadyException() }
        val vm = vm()
        vm.open(photo())
        advanceUntilIdle()
        val ed = vm.editor.value!!
        assertEquals(Mode.FULL, ed.mode)
        assertEquals("Preparando o recorte automático… tente de novo em instantes.", ed.message)
    }

    @Test fun border_change_rerenders() = runTest(dispatcher) {
        val vm = vm()
        vm.open(photo())
        advanceUntilIdle()
        val before = vm.editor.value!!.preview!!
        vm.setBorder(Border(enabled = true))
        advanceUntilIdle()
        val after = vm.editor.value!!.preview!!
        assertFalse(before.sameAs(after))
    }

    @Test fun save_adds_to_store_and_closes_editor() = runTest(dispatcher) {
        val vm = vm()
        vm.open(photo())
        advanceUntilIdle()
        vm.save()
        advanceUntilIdle()
        assertEquals(1, vm.packs.value[0].stickers.size)
        assertNull(vm.editor.value)
    }

    @Test fun save_goes_to_target_folder() = runTest(dispatcher) {
        val vm = vm()
        val gatos = vm.createFolder("Gatos")
        vm.setTarget(gatos)
        vm.open(photo())
        advanceUntilIdle()
        vm.save()
        advanceUntilIdle()
        assertEquals(1, vm.packs.value.first { it.id == gatos }.stickers.size)
        assertEquals(gatos, vm.openFolderId.value)
    }

    @Test fun delete_folder_resets_target() = runTest(dispatcher) {
        val vm = vm()
        val gatos = vm.createFolder("Gatos")
        vm.setTarget(gatos)
        vm.deleteFolder(gatos)
        assertEquals(vm.packs.value.first().id, vm.targetFolderId.value)
    }
}
