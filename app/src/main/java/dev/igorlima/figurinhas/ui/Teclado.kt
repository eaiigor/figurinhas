package dev.igorlima.figurinhas.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned

/** Guarda onde estão a tela e o campo de texto, para saber se um toque caiu fora do campo. */
@Stable
class AreaDoCampo {
    internal var tela by mutableStateOf<LayoutCoordinates?>(null)
    internal var campo by mutableStateOf<LayoutCoordinates?>(null)
}

/** No campo de texto: marca a área dele. */
fun Modifier.marcarCampo(area: AreaDoCampo): Modifier = onGloballyPositioned { area.campo = it }

/**
 * Na tela: um toque fora do campo tira o foco dele, e o teclado fecha (o Android não faz isso sozinho).
 * Só observa, e depois que o botão tocado já tratou o toque. Rolar a tela não fecha.
 */
fun Modifier.fecharTecladoAoTocarFora(area: AreaDoCampo, foco: FocusManager): Modifier = this
    .onGloballyPositioned { area.tela = it }
    .pointerInput(area, foco) {
        awaitEachGesture {
            val inicio = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial).position
            while (true) {
                val toque = awaitPointerEvent(PointerEventPass.Final).changes.first()
                if ((toque.position - inicio).getDistance() > viewConfiguration.touchSlop) return@awaitEachGesture
                if (!toque.pressed) break
            }
            val tela = area.tela?.takeIf { it.isAttached } ?: return@awaitEachGesture
            val campo = area.campo?.takeIf { it.isAttached } ?: return@awaitEachGesture
            if (!tela.localBoundingBoxOf(campo).contains(inicio)) foco.clearFocus()
        }
    }
