package dev.igorlima.figurinhas.ui

import android.graphics.Bitmap
import android.graphics.Color
import dev.igorlima.figurinhas.packs.PackStore
import dev.igorlima.figurinhas.sticker.Border
import dev.igorlima.figurinhas.sticker.CropSpec
import dev.igorlima.figurinhas.sticker.PontoN
import dev.igorlima.figurinhas.segment.SubjectCutter
import dev.igorlima.figurinhas.sticker.TextSpec
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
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
class PendenciasEditorTest {
    @get:Rule val tmp = TemporaryFolder()
    private val dispatcher = StandardTestDispatcher()
    private lateinit var store: PackStore
    private val traco = listOf(PontoN(0.2f, 0.2f), PontoN(0.8f, 0.2f), PontoN(0.8f, 0.8f), PontoN(0.2f, 0.8f))
    private val emPe = CropSpec(0.4f, 0f, 0.6f, 1f)

    @Before fun setUp() {
        Dispatchers.setMain(dispatcher)
        store = PackStore(tmp.root, trayFrom = { byteArrayOf(1) })
    }

    @After fun tearDown() = Dispatchers.resetMain()

    private fun vm(cutter: SubjectCutter = FakeCutter { circle() }) = StickerViewModel(store, cutter, dispatcher)

    @Test fun cortar_muda_a_previa() = runTest(dispatcher) {
        val vm = vm()
        vm.open(photo()); advanceUntilIdle()
        vm.setMode(Mode.FULL); advanceUntilIdle()
        // 800x600 inteira: sobra faixa transparente em cima. Cortada em pé: sobra dos lados.
        assertEquals(0, Color.alpha(vm.editor.value!!.preview!!.getPixel(256, 30)))
        vm.setCrop(emPe); advanceUntilIdle()
        val p = vm.editor.value!!.preview!!
        assertEquals(255, Color.alpha(p.getPixel(256, 30)))
        assertEquals(0, Color.alpha(p.getPixel(40, 256)))
    }

    @Test fun usar_em_todas_nao_copia_o_corte() = runTest(dispatcher) {
        val vm = vm()
        vm.openMany(List(2) { photo() }); advanceUntilIdle()
        vm.editBatchItem(0)
        vm.setMode(Mode.FULL); vm.setCrop(emPe); advanceUntilIdle()
        vm.applyToAll(); advanceUntilIdle()
        assertEquals(emPe, vm.batch.value[0].crop)
        assertTrue(vm.batch.value[1].crop.isFull)
        assertEquals(Mode.FULL, vm.batch.value[1].mode)
    }

    @Test fun descricao_fala_do_corte() {
        assertEquals("Foto cortada, sem borda", descricaoDe(EditorState(source = photo(), mode = Mode.FULL, crop = emPe)))
    }

    @Test fun frase_digitada_durante_o_recorte_nao_se_perde() = runTest(dispatcher) {
        val porta = CompletableDeferred<Unit>()
        val vm = vm(object : SubjectCutter {
            override suspend fun cut(bitmap: Bitmap): Bitmap? { porta.await(); return circle() }
        })
        vm.open(photo()); runCurrent()
        vm.setText(TextSpec("Bom dia"))
        porta.complete(Unit); advanceUntilIdle()
        assertNotNull(vm.editor.value!!.preview)
        assertEquals("Bom dia", vm.editor.value!!.text.text)
    }

    @Test fun voltar_pro_meu_traco_tira_o_aviso() = runTest(dispatcher) {
        val vm = vm(FakeCutter { null })
        vm.open(photo()); vm.setMode(Mode.MANUAL); vm.setTrace(traco); vm.adjustTrace(); advanceUntilIdle()
        assertNotNull(vm.editor.value!!.message)
        vm.chooseAdjusted(false); advanceUntilIdle()
        assertNull(vm.editor.value!!.message)
    }

    @Test fun pronto_ou_borda_durante_o_ajuste_nao_perde_o_ajuste() = runTest(dispatcher) {
        val vm = vm()
        vm.openMany(List(2) { photo() }); advanceUntilIdle()
        vm.editBatchItem(0); vm.setMode(Mode.MANUAL); vm.setTrace(traco); advanceUntilIdle()
        vm.adjustTrace(); vm.setBorder(Border(enabled = true)); vm.doneBatchItem(); advanceUntilIdle()
        val item = vm.batch.value[0]
        assertNotNull(item.adjusted)
        assertTrue(item.useAdjusted && item.border.enabled && !item.busy)
    }
}
