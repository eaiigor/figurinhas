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
import dev.igorlima.figurinhas.packs.Entrada
import dev.igorlima.figurinhas.packs.Ordem
import dev.igorlima.figurinhas.packs.Pack
import dev.igorlima.figurinhas.packs.entradas
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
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

/** A partir de quantas pastas aparecem "Procurar" e a ordem: com poucas, só ocupariam espaço. */
const val PASTAS_PARA_FERRAMENTAS = 4

/** Nome curto da ordem, pro botão. */
fun curtoDe(o: Ordem) = when (o) { Ordem.MEU_JEITO -> "Meu jeito"; Ordem.RECENTES -> "Recentes"; Ordem.ANTIGAS -> "Antigas"; Ordem.NOME -> "A a Z" }

@Composable
fun FoldersScreen(
    packs: List<Pack>,
    arquivo: (packId: String, nome: String) -> File,
    onAbrir: (String) -> Unit,
    onNovaPasta: () -> Unit,
    onNovaFigurinha: () -> Unit,
    ordem: Ordem = Ordem.MEU_JEITO,
    onOrdem: () -> Unit = {},
    onAbrirGrupo: (String) -> Unit = {},
) {
    var busca by rememberSaveable { mutableStateOf("") }
    val comFerramentas = packs.size >= PASTAS_PARA_FERRAMENTAS
    val itens = entradas(packs, ordem, if (comFerramentas) busca else "")
    val cor = { p: Pack -> corDaPasta(p, packs.indexOf(p).coerceAtLeast(0)) }
    // Mudou a ordem ou a busca: volta pro começo (senão a primeira pasta fica escondida em cima).
    // Voltar de uma pasta não conta como mudança, e a lista fica onde estava.
    val rolagem = androidx.compose.foundation.lazy.rememberLazyListState()
    val filtro = "${ordem.name}|${busca.trim()}"
    var filtroVisto by rememberSaveable { mutableStateOf(filtro) }
    androidx.compose.runtime.LaunchedEffect(filtro) { if (filtro != filtroVisto) { filtroVisto = filtro; rolagem.scrollToItem(0) } }
    Column(Modifier.fillMaxSize().papel().statusBarsPadding()) {
        Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 30.dp, bottom = 6.dp)) {
            Text("Figurinhas", style = Texto.Titulo, maxLines = 1)
            Text(if (packs.size == 1) "1 pasta" else "${packs.size} pastas", style = Texto.Corpo.copy(fontWeight = Texto.BotaoSec.fontWeight))
        }
        if (comFerramentas) Row(
            Modifier.padding(start = 24.dp, end = 24.dp, top = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CampoBusca(busca, { busca = it }, Modifier.weight(1f))
            val pilula = RoundedCornerShape(14.dp)
            Row(
                Modifier.height(48.dp).clip(pilula).background(Cores.Branco).border(2.dp, Cores.Tinta, pilula)
                    .clickable(role = Role.Button, onClickLabel = "Mudar a ordem", onClick = onOrdem).padding(start = 12.dp, end = 8.dp)
                    .semantics { contentDescription = "Ordem: ${ordem.rotulo}" },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(curtoDe(ordem), style = Texto.BotaoSec.copy(fontSize = 14.sp))
                Icon(Icones.SetaBaixo, contentDescription = null, tint = Cores.Tinta, modifier = Modifier.padding(start = 4.dp).size(16.dp))
            }
        }
        LazyColumn(
            Modifier.weight(1f),
            state = rolagem,
            contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 18.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            if (itens.isEmpty()) item {
                Text("Nenhuma pasta com “${busca.trim()}”.", style = Texto.Corpo, modifier = Modifier.fillMaxWidth().padding(top = 30.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
            itemsIndexed(itens, key = { _, e -> if (e is Entrada.Solta) e.pack.id else "grupo:${e.nome}" }) { _, e ->
                when (e) {
                    is Entrada.Solta -> CartelaPasta(e.pack, cor(e.pack), arquivo, onClick = { onAbrir(e.pack.id) }, modifier = Modifier.animateItem())
                    is Entrada.Grupo -> CartelaGrupo(e, cor(e.packs.first()), arquivo, onClick = { onAbrirGrupo(e.nome) }, modifier = Modifier.animateItem())
                }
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
fun CampoBusca(texto: String, onTexto: (String) -> Unit, modifier: Modifier = Modifier) {
    val forma = RoundedCornerShape(14.dp)
    Row(
        modifier.height(48.dp).clip(forma).background(Cores.Branco).border(2.dp, if (texto.isEmpty()) Cores.Tinta else Cores.Cobalto, forma).padding(start = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icones.Lupa, contentDescription = null, tint = Cores.Apoio, modifier = Modifier.size(20.dp))
        Box(Modifier.weight(1f).padding(start = 8.dp)) {
            if (texto.isEmpty()) Text("Procurar pasta", style = Texto.Corpo.copy(color = Cores.Apoio))
            BasicTextField(
                texto, { onTexto(it.take(40)) }, singleLine = true,
                textStyle = Texto.Corpo.copy(color = Cores.Tinta), cursorBrush = SolidColor(Cores.Cobalto),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Search),
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Procurar pasta" },
            )
        }
        if (texto.isNotEmpty()) androidx.compose.material3.IconButton(onClick = { onTexto("") }, modifier = Modifier.size(40.dp)) {
            Icon(Icones.Fechar, contentDescription = "Limpar busca", tint = Cores.Tinta, modifier = Modifier.size(18.dp))
        }
    }
}

/** Situação de um grupo no WhatsApp: novidade se alguma tem; "No WhatsApp" se todas estão lá; senão, nada. */
fun situacaoDoGrupo(packs: List<Pack>): Situacao? = when {
    packs.any { it.needsUpdate } -> Situacao("Tem novidade pra atualizar", "", true, false)
    packs.all { it.isUpToDate } -> Situacao("No WhatsApp", "", true, true)
    else -> null
}

/** "3 pastas · 74 de foto" (ou "animadas"; misturado, só "figurinhas"). */
fun contagemDoGrupo(packs: List<Pack>): String {
    val n = packs.sumOf { it.stickers.size }
    val cheias = packs.filter { it.stickers.isNotEmpty() }
    val tipo = when {
        cheias.isEmpty() -> "figurinhas"
        cheias.all { it.animated } -> if (n == 1) "animada" else "animadas"
        cheias.none { it.animated } -> "de foto"
        else -> if (n == 1) "figurinha" else "figurinhas"
    }
    return "${packs.size} pastas · $n $tipo"
}

@Composable
fun CartelaPasta(p: Pack, cor: Color, arquivo: (String, String) -> File, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Cartela(
        nome = p.name, figurinhas = p.stickers.take(4).map { arquivo(p.id, it) }, cor = cor, selo = situacaoDe(p),
        descricao = "Abrir pasta ${p.name}", onClick = onClick, modifier = modifier,
    ) { tinta -> TipoDaPasta(p, tinta) }
}

/** Grupo: a cartela de pasta com outras duas atrás, pra parecer uma pilha. */
@Composable
fun CartelaGrupo(g: Entrada.Grupo, cor: Color, arquivo: (String, String) -> File, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Cartela(
        nome = g.nome, figurinhas = g.packs.flatMap { p -> p.stickers.map { arquivo(p.id, it) } }.take(4), cor = cor,
        selo = situacaoDoGrupo(g.packs), descricao = "Abrir grupo ${g.nome}, ${g.packs.size} pastas", empilhada = true,
        onClick = onClick, modifier = modifier,
    ) { tinta ->
        val cheias = g.packs.filter { it.stickers.isNotEmpty() }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (cheias.isNotEmpty() && cheias.map { it.animated }.distinct().size == 1) {
                Icon(if (cheias.first().animated) Icones.Video else Icones.Galeria, contentDescription = null, tint = tinta.copy(alpha = 0.85f), modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
            }
            Text(contagemDoGrupo(g.packs), style = Texto.Corpo.copy(color = tinta.copy(alpha = 0.85f), fontSize = 14.sp))
        }
    }
}

@Composable
private fun Cartela(
    nome: String,
    figurinhas: List<File>,
    cor: Color,
    selo: Situacao?,
    descricao: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    empilhada: Boolean = false,
    conta: @Composable (tinta: Color) -> Unit,
) {
    val toque = remember { MutableInteractionSource() }
    val apertada by toque.collectIsPressedAsState()
    val descida by animateDpAsState(if (apertada) 3.dp else 0.dp, tween(90), label = "pastaApertada")
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(ALTURA_PASTA + 4.dp)
            .clickable(interactionSource = toque, indication = null, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = descricao }
    ) {
        val largura = maxWidth
        // Sombra dura (como os botões) que fica parada quando a pasta afunda.
        FundoPasta(Cores.Tinta, Modifier.fillMaxWidth().height(ALTURA_PASTA).offset(y = 4.dp), contorno = false)
        if (empilhada) {
            // Duas pastas atrás, um pouco deslocadas: é o que diz "aqui dentro tem mais de uma".
            FundoPasta(lerp(cor, Cores.Tinta, 0.22f), Modifier.fillMaxWidth().height(ALTURA_PASTA).offset(x = 8.dp, y = (-10).dp))
            FundoPasta(lerp(cor, Cores.Tinta, 0.14f), Modifier.fillMaxWidth().height(ALTURA_PASTA).offset(x = 4.dp, y = (-5).dp))
        }
        Box(Modifier.fillMaxWidth().height(ALTURA_PASTA).offset(y = descida)) {
            // Fundo da pasta, um tom mais escuro, com a aba.
            FundoPasta(lerp(cor, Cores.Tinta, 0.07f), Modifier.fillMaxSize())
            if (figurinhas.isEmpty()) {
                Box(
                    Modifier.offset(x = largura * 0.5f, y = 30.dp).size(width = 128.dp, height = 84.dp).rotate(-4f)
                        .clip(RoundedCornerShape(8.dp)).background(Cores.Branco).border(2.dp, Cores.Tinta, RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.TopCenter,
                ) { Text("Vazia", style = Texto.BotaoSec.copy(fontSize = 13.sp, color = Cores.Apoio), modifier = Modifier.padding(top = 12.dp)) }
            }
            // Figurinhas "dentro" da pasta: o bolso da frente cobre a parte de baixo delas.
            figurinhas.take(4).forEachIndexed { k, f ->
                val l = lugares[k]
                FigurinhaArquivo(
                    f,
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
                if (selo != null) Box(Modifier.align(Alignment.TopEnd).padding(top = 16.dp, end = 14.dp)) { SeloSituacao(selo) }
                Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = 18.dp, end = 18.dp, bottom = 14.dp)) {
                    val tinta = tintaSobre(cor)
                    Text(nome, style = Texto.Nome.copy(color = tinta), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(2.dp))
                    conta(tinta)
                }
            }
        }
    }
}

/** Quantas e de que tipo: "12 de foto" ou "5 animadas", com o ícone. A pasta vazia ainda não tem tipo. */
fun contagemDe(p: Pack): String = when {
    p.stickers.isEmpty() -> "0 figurinhas"
    p.animated -> if (p.stickers.size == 1) "1 animada" else "${p.stickers.size} animadas"
    else -> if (p.stickers.size == 1) "1 de foto" else "${p.stickers.size} de foto"
}

@Composable
fun TipoDaPasta(p: Pack, tinta: Color, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        if (p.stickers.isNotEmpty()) {
            Icon(if (p.animated) Icones.Video else Icones.Galeria, contentDescription = null, tint = tinta.copy(alpha = 0.85f), modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(5.dp))
        }
        Text(contagemDe(p), style = Texto.Corpo.copy(color = tinta.copy(alpha = 0.85f), fontSize = 14.sp))
    }
}

/** Silhueta da pasta (aba + corpo) numa peça só, para o contorno seguir a aba. */
@Composable
fun FundoPasta(cor: Color, modifier: Modifier, contorno: Boolean = true) {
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
