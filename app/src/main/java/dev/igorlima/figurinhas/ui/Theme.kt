package dev.igorlima.figurinhas.ui

import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.igorlima.figurinhas.packs.Pack
import dev.igorlima.figurinhas.R

/** Paleta "cartela de figurinhas" (ver protótipo). */
object Cores {
    val Papel = Color(0xFFEEF1F5)
    val Grade = Color(0xFFDCE2EA)
    val Tinta = Color(0xFF1A1B26)
    val TintaSuave = Color(0xFF2A2C3A)
    val Apoio = Color(0xFF4B5063)
    val Cobalto = Color(0xFF2D46F5)
    val CobaltoEscuro = Color(0xFF1B2BB0)
    val Perigo = Color(0xFFC0261B)
    val Branco = Color.White
    val Desligado = Color(0xFFB9C0CC)
    val Selecionado = Color(0xFFFFE14D)
    /** Cores das pastas antigas (sem cor escolhida), pela posição na lista. */
    val Pastas = listOf(Color(0xFFFFE14D), Color(0xFFFF9EC4), Color(0xFF8EE3B5), Color(0xFF9CC8FF))
    fun pasta(index: Int) = Pastas[index.mod(Pastas.size)]

    /** Cores para escolher: as quatro de sempre primeiro, depois as novas. */
    val Paleta = Pastas + listOf(Color(0xFFC9B6FF), Color(0xFFFFB566), Color(0xFFFF8F80), Color(0xFF7FDCD6))
}

val Bricolage = FontFamily(
    Font(R.font.bricolage_medium, FontWeight.Medium),
    Font(R.font.bricolage_semibold, FontWeight.SemiBold),
    Font(R.font.bricolage_bold, FontWeight.Bold),
    Font(R.font.bricolage_extrabold, FontWeight.ExtraBold),
)

object Texto {
    val Titulo = TextStyle(fontFamily = Bricolage, fontWeight = FontWeight.ExtraBold, fontSize = 34.sp, letterSpacing = (-1.1).sp, color = Cores.Tinta)
    val TituloTela = TextStyle(fontFamily = Bricolage, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp, letterSpacing = (-0.4).sp, color = Cores.Tinta)
    val Nome = TextStyle(fontFamily = Bricolage, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp, lineHeight = 23.sp, letterSpacing = (-0.4).sp, color = Cores.Tinta)
    val Botao = TextStyle(fontFamily = Bricolage, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = Cores.Branco)
    val BotaoSec = TextStyle(fontFamily = Bricolage, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Cores.Tinta)
    val Corpo = TextStyle(fontFamily = Bricolage, fontWeight = FontWeight.Medium, fontSize = 15.sp, color = Cores.Apoio)
    val Rotulo = TextStyle(fontFamily = Bricolage, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Cores.Tinta)
}

/** Fundo de papel de cartela: cinza-azulado com quadriculado a cada 16 dp. Também indica transparência. */
fun Modifier.papel(): Modifier = this
    .background(Cores.Papel)
    .drawBehind {
        val step = 16.dp.toPx()
        val line = 1.dp.toPx()
        var x = 0f
        while (x < size.width) {
            drawLine(Cores.Grade, Offset(x, 0f), Offset(x, size.height), line); x += step
        }
        var y = 0f
        while (y < size.height) {
            drawLine(Cores.Grade, Offset(0f, y), Offset(size.width, y), line); y += step
        }
    }

@Composable
fun FigurinhasTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Cores.Cobalto,
            onPrimary = Cores.Branco,
            background = Cores.Papel,
            surface = Cores.Branco,
            onSurface = Cores.Tinta,
            error = Cores.Perigo,
        ),
        content = content,
    )
}

/** Cor da pasta: a escolhida, ou (pasta antiga) a da posição na lista. */
fun corDaPasta(p: Pack, index: Int): Color = p.color?.let { Color(it) } ?: Cores.pasta(index)

/** Para uma pasta nova: a primeira cor da paleta que nenhuma pasta usa ainda. */
fun corSugerida(packs: List<Pack>): Color {
    val usadas = packs.mapIndexed { i, p -> corDaPasta(p, i) }.toSet()
    return Cores.Paleta.firstOrNull { it !in usadas } ?: Cores.Paleta[packs.size.mod(Cores.Paleta.size)]
}

/** Cor do texto em cima de uma pasta: branco se a pasta for escura, tinta se for clara. */
fun tintaSobre(fundo: Color): Color = if (fundo.luminance() < 0.3f) Cores.Branco else Cores.Tinta
