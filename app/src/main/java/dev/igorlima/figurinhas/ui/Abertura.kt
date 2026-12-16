package dev.igorlima.figurinhas.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.igorlima.figurinhas.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Quanto a abertura fica na tela antes de sumir sozinha (com animação ligada / desligada). */
const val ABERTURA_MS = 1600L
const val ABERTURA_SEM_MOVIMENTO_MS = 900L

/**
 * Tela de abertura: uma figurinha "colada" torta no papel quadriculado e o nome do app.
 * Some sozinha, ou antes se a pessoa tocar.
 */
@Composable
fun Abertura(onFim: () -> Unit) {
    val motion = LocalMotion.current
    val escala = remember { Animatable(if (motion) 0.55f else 1f) }
    val giro = remember { Animatable(if (motion) -14f else -5f) }
    val titulo = remember { Animatable(if (motion) 0f else 1f) }

    LaunchedEffect(Unit) {
        if (motion) {
            launch { escala.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessLow)) }
            launch { giro.animateTo(-5f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessLow)) }
            launch { delay(260); titulo.animateTo(1f, tween(320)) }
        }
        delay(if (motion) ABERTURA_MS else ABERTURA_SEM_MOVIMENTO_MS)
        onFim()
    }

    Box(
        Modifier
            .fillMaxSize()
            .papel()
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onFim)
            .semantics { contentDescription = "Figurinhas" },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Box(
                Modifier.graphicsLayer {
                    scaleX = escala.value; scaleY = escala.value; rotationZ = giro.value
                },
            ) {
                val figurinha = painterResource(R.drawable.figurinha_abertura)
                // Sombra dura de tinta, no mesmo jeito dos botões e cartelas do app.
                Image(
                    figurinha, contentDescription = null,
                    colorFilter = ColorFilter.tint(Cores.Tinta),
                    modifier = Modifier.height(300.dp).offset(x = 6.dp, y = 8.dp).alpha(0.85f),
                )
                Image(figurinha, contentDescription = null, modifier = Modifier.height(300.dp))
            }
            Spacer(Modifier.height(36.dp))
            Text(
                "Figurinhas",
                style = Texto.Titulo.copy(textAlign = TextAlign.Center),
                maxLines = 1,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .graphicsLayer { alpha = titulo.value; translationY = (1f - titulo.value) * 24.dp.toPx() },
            )
        }
    }
}
