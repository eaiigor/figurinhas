package dev.igorlima.figurinhas.ui

import androidx.compose.material3.IconButton
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import dev.igorlima.figurinhas.sticker.FontKind
import dev.igorlima.figurinhas.sticker.TEXT_COLORS
import dev.igorlima.figurinhas.sticker.TextSpec
import dev.igorlima.figurinhas.sticker.drawStickerText
import dev.igorlima.figurinhas.sticker.outlineFor

/** Typeface de cada fonte da frase, carregada uma vez. */
object FontesFrase {
    private val cache = mutableMapOf<FontKind, Typeface>()

    @Synchronized
    fun typeface(context: Context, kind: FontKind): Typeface =
        cache.getOrPut(kind) { ResourcesCompat.getFont(context, kind.fontRes) ?: Typeface.DEFAULT_BOLD }
}

/**
 * Prévia da figurinha com a frase por cima, desenhada pela mesma função que grava o arquivo.
 * Com [onFrase] (editando), um dedo arrasta a frase e dois dedos mudam o tamanho e giram.
 */
@Composable
fun PreviaComFrase(previa: Bitmap, frase: TextSpec, modifier: Modifier = Modifier, descricao: String? = "Prévia da figurinha", onFrase: ((TextSpec) -> Unit)? = null) {
    val contexto = LocalContext.current
    val fonte = remember(frase.font) { FontesFrase.typeface(contexto, frase.font) }
    val atual by rememberUpdatedState(frase)
    val gestos = if (onFrase == null) Modifier else Modifier
        .semantics { contentDescription = "Frase na figurinha: arraste para mover, pince para mudar o tamanho e girar" }
        .pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false).consume()
                // Acumula aqui dentro: vários movimentos num mesmo quadro não se perdem.
                var f = atual
                while (true) {
                    val ev = awaitPointerEvent()
                    val pan = ev.calculatePan()
                    val zoom = ev.calculateZoom()
                    val giro = ev.calculateRotation()
                    if (pan.x != 0f || pan.y != 0f || zoom != 1f || giro != 0f) {
                        f = f.copy(
                            cx = f.cx + pan.x / size.width,
                            cy = f.cy + pan.y / size.height,
                            size = f.size * zoom,
                            rotation = f.rotation + giro,
                        ).clamped()
                        onFrase(f)
                    }
                    ev.changes.forEach { it.consume() }
                    if (ev.changes.none { it.pressed }) break
                }
            }
        }
    Box(modifier.then(gestos)) {
        Image(previa.asImageBitmap(), contentDescription = descricao, modifier = Modifier.fillMaxSize())
        Canvas(Modifier.fillMaxSize()) {
            drawIntoCanvas { drawStickerText(it.nativeCanvas, size.width.toInt(), frase, fonte) }
        }
    }
}

/** Texto, fonte e cor da frase. Os dedos mexem na frase direto na foto. */
@Composable
fun ControlesFrase(frase: TextSpec, onFrase: (TextSpec) -> Unit, campo: Modifier = Modifier) {
    OutlinedTextField(
        value = frase.text,
        onValueChange = { onFrase(frase.copy(text = it.take(60))) },
        placeholder = { Text("Escreva a frase", style = Texto.Corpo) },
        trailingIcon = if (frase.isBlank) null else {
            { IconButton(onClick = { onFrase(frase.copy(text = "")) }) { Icon(Icones.Fechar, contentDescription = "Tirar frase", tint = Cores.Apoio, modifier = Modifier.size(20.dp)) } }
        },
        maxLines = 3, textStyle = Texto.Rotulo,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Cores.Cobalto, unfocusedBorderColor = Cores.Desligado, cursorColor = Cores.Cobalto),
        modifier = campo.fillMaxWidth(),
    )
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FontKind.values().forEach { kind ->
            val escolhida = kind == frase.font
            val familia = remember(kind) { FontFamily(Font(kind.fontRes)) }
            val tinta = if (escolhida) Cores.Branco else Cores.Tinta
            Column(
                Modifier.size(width = 76.dp, height = 60.dp).opcao(escolhida) { onFrase(frase.copy(font = kind)) }
                    .semantics { contentDescription = "Fonte ${kind.label}" },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text("Aa", style = Texto.Rotulo.copy(fontFamily = familia, fontSize = 20.sp, lineHeight = 26.sp, color = tinta))
                Text(kind.label, style = Texto.Corpo.copy(fontSize = 11.sp, color = tinta), maxLines = 1)
            }
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        TEXT_COLORS.forEach { argb ->
            val escolhida = argb == frase.color
            Box(
                Modifier.size(40.dp).clip(CircleShape).background(Color(argb))
                    .border(if (escolhida) 3.dp else 1.dp, if (escolhida) Cores.Cobalto else Cores.Desligado, CircleShape)
                    .clickable(role = Role.RadioButton) { onFrase(frase.copy(color = argb)) }
                    .semantics { selected = escolhida },
                contentAlignment = Alignment.Center,
            ) {
                if (escolhida) Icon(Icones.Check, contentDescription = null, tint = Color(outlineFor(argb)), modifier = Modifier.size(20.dp))
            }
        }
    }
    if (!frase.isBlank) Text("Arraste a frase na foto. Dois dedos mudam o tamanho e giram.", style = Texto.Corpo.copy(fontSize = 13.sp))
}
