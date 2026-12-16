package dev.igorlima.figurinhas.ui

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Respeita o "remover animações" do Android (escala de duração 0). */
fun motionEnabled(context: Context): Boolean =
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f

val LocalMotion = staticCompositionLocalOf { true }

object Movimento {
    const val TELA = 280
    const val DIALOGO = 220
    const val ESMAECER = 250
    const val CASCATA = 90
}

/** Giro fixo de cada figurinha na cartela, para parecerem coladas à mão. */
fun giroDe(index: Int): Float = listOf(-4f, 3f, -2f, 4f, -3f, 2f, -1f)[index.mod(7)]

/**
 * Figurinha recém-salva entra "colando": chega maior e mais girada e assenta com mola.
 * As outras ficam paradas no giro delas.
 */
@Composable
fun Modifier.colar(giro: Float, nova: Boolean, atraso: Int = 0): Modifier {
    val motion = LocalMotion.current
    val animar = nova && motion
    val escala = remember(animar) { Animatable(if (animar) 1.35f else 1f) }
    val rotacao = remember(animar) { Animatable(if (animar) giro - 14f else giro) }
    val alfa = remember(animar) { Animatable(if (animar) 0f else 1f) }
    LaunchedEffect(animar, giro) {
        if (!animar) {
            rotacao.snapTo(giro); escala.snapTo(1f); alfa.snapTo(1f)
            return@LaunchedEffect
        }
        delay(atraso.toLong())
        val mola = spring<Float>(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow)
        launch { alfa.animateTo(1f, tween(150)) }
        launch { rotacao.animateTo(giro, mola) }
        escala.animateTo(1f, mola)
    }
    return graphicsLayer {
        rotationZ = rotacao.value
        scaleX = escala.value
        scaleY = escala.value
        alpha = alfa.value
    }
}
