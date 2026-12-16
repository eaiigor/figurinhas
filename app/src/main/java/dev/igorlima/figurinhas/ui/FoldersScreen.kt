package dev.igorlima.figurinhas.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Brush
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.selected
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.igorlima.figurinhas.packs.Pack
import java.io.File

data class Situacao(val curta: String, val botao: String, val botaoHabilitado: Boolean, val enviada: Boolean)

/** Como a pasta está em relação ao WhatsApp — usado no cartão e no botão da pasta. */
fun situacaoDe(p: Pack): Situacao = when {
    !p.canSend -> (if (p.missing == 1) "Falta 1" else "Faltam ${p.missing}").let { Situacao("$it pra mandar", "$it pra mandar ao WhatsApp", false, false) }
    // Se a pessoa apagou o pacote no WhatsApp ou trocou de celular, precisa poder mandar de novo.
    p.isUpToDate -> Situacao("No WhatsApp", "Mandar de novo pro WhatsApp", true, true)
    p.needsUpdate -> Situacao("Tem novidade pra atualizar", "Atualizar no WhatsApp", true, false)
    else -> Situacao("Pronta pra mandar", "Adicionar ao WhatsApp", true, false)
}

/** Onde cada uma das 4 primeiras figurinhas fica, "dentro" da pasta (x em fração da largura). */
private data class Lugar(val fx: Float, val y: Int, val tamanho: Int, val giro: Float)

private val lugares = listOf(Lugar(0.40f, 30, 76, -8f), Lugar(0.56f, 20, 80, 6f), Lugar(0.72f, 32, 74, -4f), Lugar(0.87f, 24, 72, 9f))

private val ALTURA_PASTA = 188.dp
private val TOPO_BOLSO = 84.dp

@Composable
fun FoldersScreen(
    packs: List<Pack>,
    arquivo: (packId: String, nome: String) -> File,
    onAbrir: (String) -> Unit,
    onNovaPasta: () -> Unit,
    onNovaFigurinha: () -> Unit,
) {
    Column(Modifier.fillMaxSize().papel().statusBarsPadding()) {
        Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 30.dp, bottom = 6.dp)) {
            Text("Figurinhas", style = Texto.Titulo, maxLines = 1)
            Text(if (packs.size == 1) "1 pasta" else "${packs.size} pastas", style = Texto.Corpo.copy(fontWeight = Texto.BotaoSec.fontWeight))
        }
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 18.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            itemsIndexed(packs, key = { _, p -> p.id }) { i, p ->
                CartelaPasta(p, corDaPasta(p, i), arquivo, onClick = { onAbrir(p.id) }, modifier = Modifier.animateItem())
            }
        }
        HorizontalDivider(thickness = 2.dp, color = Cores.Tinta)
        Row(
            Modifier.fillMaxWidth().background(Cores.Branco).navigationBarsPadding().padding(start = 24.dp, end = 24.dp, top = 14.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            BotaoSecundario("Nova pasta", onNovaPasta, icone = Icones.Pasta, corIcone = Cores.Tinta, altura = 58.dp, modifier = Modifier.width(150.dp))
            BotaoPrincipal("Nova figurinha", onNovaFigurinha, icone = Icones.Mais, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun CartelaPasta(p: Pack, cor: Color, arquivo: (String, String) -> File, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val sit = situacaoDe(p)
    val toque = remember { MutableInteractionSource() }
    val apertada by toque.collectIsPressedAsState()
    val descida by animateDpAsState(if (apertada) 3.dp else 0.dp, tween(90), label = "pastaApertada")
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(ALTURA_PASTA + 4.dp)
            .clickable(interactionSource = toque, indication = null, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "Abrir pasta ${p.name}" }
    ) {
        val largura = maxWidth
        // Sombra dura (como os botões) que fica parada quando a pasta afunda.
        FundoPasta(Cores.Tinta, Modifier.fillMaxWidth().height(ALTURA_PASTA).offset(y = 4.dp), contorno = false)
        Box(Modifier.fillMaxWidth().height(ALTURA_PASTA).offset(y = descida)) {
            // Fundo da pasta, um tom mais escuro, com a aba.
            FundoPasta(lerp(cor, Cores.Tinta, 0.07f), Modifier.fillMaxSize())
            if (p.stickers.isEmpty()) {
                Box(
                    Modifier.offset(x = largura * 0.5f, y = 30.dp).size(width = 128.dp, height = 84.dp).rotate(-4f)
                        .clip(RoundedCornerShape(8.dp)).background(Cores.Branco).border(2.dp, Cores.Tinta, RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.TopCenter,
                ) { Text("Vazia", style = Texto.BotaoSec.copy(fontSize = 13.sp, color = Cores.Apoio), modifier = Modifier.padding(top = 12.dp)) }
            }
            // Figurinhas "dentro" da pasta: o bolso da frente cobre a parte de baixo delas.
            p.stickers.take(4).forEachIndexed { k, nome ->
                val l = lugares[k]
                FigurinhaArquivo(
                    arquivo(p.id, nome),
                    Modifier.offset(x = largura * l.fx - (l.tamanho / 2).dp, y = l.y.dp).size(l.tamanho.dp).rotate(l.giro),
                )
            }
            // Bolso da frente.
            val bolso = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 22.dp, bottomEnd = 22.dp)
            Box(
                Modifier.padding(top = TOPO_BOLSO).fillMaxSize().clip(bolso).background(cor).border(2.dp, Cores.Tinta, bolso)
            ) {
                // Brilho na beirada do bolso.
                Box(Modifier.padding(start = 16.dp, end = 16.dp, top = 7.dp).fillMaxWidth().height(3.dp).clip(CircleShape).background(Cores.Branco.copy(alpha = 0.45f)))
                Box(Modifier.align(Alignment.TopEnd).padding(top = 16.dp, end = 14.dp)) { SeloSituacao(sit) }
                Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = 18.dp, end = 18.dp, bottom = 14.dp)) {
                    val tinta = tintaSobre(cor)
                    Text(p.name, style = Texto.Nome.copy(color = tinta), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        if (p.stickers.size == 1) "1 figurinha" else "${p.stickers.size} figurinhas",
                        style = Texto.Corpo.copy(color = tinta.copy(alpha = 0.85f), fontSize = 14.sp),
                    )
                }
            }
        }
    }
}

/** Silhueta da pasta (aba + corpo) numa peça só, para o contorno seguir a aba. */
@Composable
private fun FundoPasta(cor: Color, modifier: Modifier, contorno: Boolean = true) {
    Canvas(modifier) {
        val abaL = 128.dp.toPx()
        val abaA = 30.dp.toPx()
        val r = 22.dp.toPx()
        val corpoTopo = 18.dp.toPx()
        val aba = Path().apply { addRoundRect(RoundRect(0f, 0f, abaL, abaA + r, CornerRadius(14.dp.toPx()))) }
        val corpo = Path().apply { addRoundRect(RoundRect(0f, corpoTopo, size.width, size.height, CornerRadius(r))) }
        val pasta = Path().apply { op(aba, corpo, PathOperation.Union) }
        drawPath(pasta, cor)
        if (contorno) drawPath(pasta, Cores.Tinta, style = Stroke(width = 2.dp.toPx()))
    }
}

/** Selo com a situação da pasta no WhatsApp. */
@Composable
private fun SeloSituacao(sit: Situacao) {
    val pilula = RoundedCornerShape(50)
    Row(
        Modifier.clip(pilula).background(Cores.Branco).border(2.dp, Cores.Tinta, pilula).padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (sit.enviada) {
            Icon(Icones.Check, contentDescription = null, tint = Cores.Cobalto, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
        }
        Text(sit.curta, style = Texto.BotaoSec.copy(fontSize = 12.sp), maxLines = 1)
    }
}

private val nomesDasCores = listOf("Amarela", "Rosa", "Verde", "Azul", "Lilás", "Laranja", "Coral", "Água")

/** Bolinhas para escolher a cor da pasta (duas fileiras de quatro) e, embaixo, "Outra cor" com R, G e B. */
@Composable
fun SeletorCor(cor: Color, onCor: (Color) -> Unit) {
    val daPaleta = cor in Cores.Paleta
    var outraAberta by remember { mutableStateOf(!daPaleta) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Cor", style = Texto.Rotulo)
        Cores.Paleta.chunked(4).forEachIndexed { linha, cores ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                cores.forEachIndexed { k, c ->
                    val escolhida = c == cor
                    Box(
                        Modifier.size(48.dp).clip(CircleShape).background(c)
                            .border(if (escolhida) 3.dp else 2.dp, Cores.Tinta, CircleShape)
                            .clickable(role = Role.RadioButton) { onCor(c); outraAberta = false }
                            .semantics { contentDescription = nomesDasCores[linha * 4 + k]; selected = escolhida },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (escolhida) Icon(Icones.Check, contentDescription = null, tint = tintaSobre(c), modifier = Modifier.size(22.dp))
                    }
                }
            }
        }
        // "Mais cores": a bolinha mostra a cor livre quando ela está escolhida, senão um arco-íris.
        val pilula = RoundedCornerShape(16.dp)
        Row(
            Modifier.fillMaxWidth().height(50.dp).clip(pilula)
                .background(if (outraAberta) Cores.Papel else Cores.Branco)
                .border(2.dp, Cores.Tinta, pilula)
                .clickable(role = Role.Button) { outraAberta = !outraAberta }
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(28.dp).clip(CircleShape)
                    .background(if (daPaleta) Brush.sweepGradient(arcoIris) else Brush.linearGradient(listOf(cor, cor)))
                    .border(2.dp, Cores.Tinta, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (!daPaleta) Icon(Icones.Check, contentDescription = null, tint = tintaSobre(cor), modifier = Modifier.size(16.dp))
            }
            Spacer(Modifier.width(10.dp))
            Text("Mais cores", style = Texto.BotaoSec, modifier = Modifier.weight(1f))
            Icon(Icones.SetaBaixo, contentDescription = null, tint = Cores.Tinta, modifier = Modifier.size(20.dp).rotate(if (outraAberta) 180f else 0f))
        }
        AnimatedVisibility(outraAberta, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            QuadroDeCores(cor, onCor)
        }
    }
}

private val arcoIris = listOf(
    Color(0xFFFF5A5A), Color(0xFFFFD84D), Color(0xFF6EE07A), Color(0xFF5AC8FF), Color(0xFF8A7BFF), Color(0xFFFF6FD8), Color(0xFFFF5A5A),
)
