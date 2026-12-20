package dev.igorlima.figurinhas.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.zIndex
import dev.igorlima.figurinhas.packs.Entrada
import dev.igorlima.figurinhas.packs.Pack
import java.io.File

/** Dentro do grupo: as pastas dele, como na tela inicial. */
@Composable
fun GrupoScreen(
    nome: String,
    packs: List<Pack>,
    cor: (Pack) -> Color,
    arquivo: (String, String) -> File,
    onVoltar: () -> Unit,
    onMenu: () -> Unit,
    onAbrir: (String) -> Unit,
    onNovaPasta: () -> Unit,
    onNovaFigurinha: () -> Unit,
) {
    Column(Modifier.fillMaxSize().papel()) {
        CabecalhoSimples(nome, onVoltar) {
            IconButton(onClick = onMenu, modifier = Modifier.size(48.dp)) { Icon(Icones.Menu, contentDescription = "Opções do grupo", tint = Cores.Tinta) }
        }
        Text(
            "${packs.size} ${if (packs.size == 1) "pasta" else "pastas"} · ${packs.sumOf { it.stickers.size }} figurinhas",
            style = Texto.Corpo.copy(fontWeight = Texto.BotaoSec.fontWeight), modifier = Modifier.padding(start = 28.dp),
        )
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 18.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            items(packs, key = { it.id }) { p -> CartelaPasta(p, cor(p), arquivo, onClick = { onAbrir(p.id) }, modifier = Modifier.animateItem()) }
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

private val ALTURA_LINHA = 58.dp
private val ESPACO_LINHA = 10.dp

/**
 * "Do meu jeito": lista compacta pra arrastar pela alça. Grupo anda inteiro.
 * Quem usa leitor de tela tem "Subir" e "Descer" em cada linha.
 */
@Composable
fun OrdenarScreen(
    itens: List<Entrada>,
    cor: (Pack) -> Color,
    onVoltar: () -> Unit,
    onPronto: (List<Entrada>) -> Unit,
) {
    val lista = remember { mutableStateListOf(*itens.toTypedArray()) }
    var arrastando by remember { mutableStateOf<Entrada?>(null) }
    var deslocamento by remember { mutableFloatStateOf(0f) }
    val passo = with(LocalDensity.current) { (ALTURA_LINHA + ESPACO_LINHA).toPx() }
    fun mover(de: Int, para: Int) { if (para in lista.indices && de != para) lista.add(para, lista.removeAt(de)) }

    Column(Modifier.fillMaxSize().papel()) {
        CabecalhoSimples("Arraste pra ordenar", onVoltar)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(ESPACO_LINHA),
        ) {
            lista.forEach { e ->
                key(if (e is Entrada.Solta) e.pack.id else "grupo:${e.nome}") {
                    val atual by rememberUpdatedState(e)
                    val ativo = arrastando == e
                    val fundo = cor(if (e is Entrada.Solta) e.pack else (e as Entrada.Grupo).packs.first())
                    val forma = RoundedCornerShape(14.dp)
                    Row(
                        Modifier.fillMaxWidth().height(ALTURA_LINHA).zIndex(if (ativo) 1f else 0f)
                            .graphicsLayer {
                                translationY = if (ativo) deslocamento else 0f
                                rotationZ = if (ativo) -1.2f else 0f
                                shadowElevation = if (ativo) 12f else 0f
                                shape = forma
                            }
                            .clip(forma).background(fundo).border(2.dp, Cores.Tinta, forma).padding(start = 16.dp)
                            .semantics {
                                customActions = listOf(
                                    CustomAccessibilityAction("Subir") { val i = lista.indexOf(atual); mover(i, i - 1); true },
                                    CustomAccessibilityAction("Descer") { val i = lista.indexOf(atual); mover(i, i + 1); true },
                                )
                            },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val tinta = tintaSobre(fundo)
                        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        Text(e.nome, style = Texto.Rotulo.copy(color = tinta), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                        if (e is Entrada.Grupo) {
                            val chip = RoundedCornerShape(8.dp)
                            Text(
                                "${e.packs.size} pastas", style = Texto.BotaoSec.copy(fontSize = 11.sp, color = tinta),
                                modifier = Modifier.padding(start = 8.dp).clip(chip).background(Cores.Branco.copy(alpha = 0.55f)).border(1.5.dp, Cores.Tinta, chip).padding(horizontal = 7.dp, vertical = 1.dp),
                            )
                        }
                        }
                        Box(
                            Modifier.size(ALTURA_LINHA).pointerInput(Unit) {
                                detectDragGestures(
                                    onDragStart = { arrastando = atual; deslocamento = 0f },
                                    onDragEnd = { arrastando = null; deslocamento = 0f },
                                    onDragCancel = { arrastando = null; deslocamento = 0f },
                                ) { mudanca, d ->
                                    mudanca.consume()
                                    deslocamento += d.y
                                    var i = lista.indexOf(atual)
                                    // Passou da metade da vizinha: troca de lugar com ela.
                                    while (deslocamento > passo / 2 && i < lista.lastIndex) { mover(i, i + 1); i++; deslocamento -= passo }
                                    while (deslocamento < -passo / 2 && i > 0) { mover(i, i - 1); i--; deslocamento += passo }
                                }
                            }.semantics { contentDescription = "Arrastar ${e.nome}" },
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icones.Alca, contentDescription = null, tint = tinta, modifier = Modifier.size(24.dp)) }
                    }
                }
            }
        }
        HorizontalDivider(thickness = 2.dp, color = Cores.Tinta)
        Column(Modifier.fillMaxWidth().background(Cores.Branco).navigationBarsPadding().padding(start = 24.dp, end = 24.dp, top = 14.dp, bottom = 24.dp)) {
            BotaoPrincipal("Pronto", { onPronto(lista.toList()) }, Modifier.fillMaxWidth())
        }
    }
}

/**
 * Campo "Grupo" da janela de nova pasta: "Sem grupo" ou um dos que já existem.
 * Só aparece quando há grupo, pra não ocupar espaço à toa.
 */
@Composable
fun SeletorGrupo(grupos: List<String>, escolhido: String?, corDo: (String) -> Color, contagem: (String) -> Int, onEscolher: (String?) -> Unit) {
    var aberto by remember { mutableStateOf(false) }
    val forma = RoundedCornerShape(12.dp)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Grupo", style = Texto.Corpo.copy(fontSize = 14.sp))
        Box {
            Row(
                Modifier.fillMaxWidth().height(56.dp).clip(forma).background(Cores.Branco).border(2.dp, if (aberto) Cores.Cobalto else Cores.Tinta, forma)
                    .clickable(role = androidx.compose.ui.semantics.Role.DropdownList, onClickLabel = "Escolher grupo") { aberto = true }
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (escolhido != null) Box(Modifier.size(18.dp).clip(androidx.compose.foundation.shape.CircleShape).background(corDo(escolhido)).border(1.5.dp, Cores.Tinta, androidx.compose.foundation.shape.CircleShape))
                Text(
                    escolhido ?: "Sem grupo",
                    style = if (escolhido != null) Texto.Rotulo else Texto.Corpo.copy(color = Cores.Apoio),
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(start = if (escolhido != null) 10.dp else 0.dp),
                )
                Icon(Icones.SetaBaixo, contentDescription = null, tint = Cores.Tinta, modifier = Modifier.size(20.dp))
            }
            androidx.compose.material3.DropdownMenu(
                expanded = aberto, onDismissRequest = { aberto = false },
                modifier = Modifier.background(Cores.Branco),
            ) {
                androidx.compose.material3.DropdownMenuItem(
                    text = { Text("Sem grupo", style = Texto.Rotulo.copy(color = if (escolhido == null) Cores.Cobalto else Cores.Tinta)) },
                    onClick = { onEscolher(null); aberto = false },
                )
                grupos.forEach { g ->
                    androidx.compose.material3.DropdownMenuItem(
                        leadingIcon = { Box(Modifier.size(18.dp).clip(androidx.compose.foundation.shape.CircleShape).background(corDo(g)).border(1.5.dp, Cores.Tinta, androidx.compose.foundation.shape.CircleShape)) },
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(g, style = Texto.Rotulo.copy(color = if (g == escolhido) Cores.Cobalto else Cores.Tinta), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                                val n = contagem(g)
                                Text(if (n == 1) "  1 pasta" else "  $n pastas", style = Texto.Corpo.copy(fontSize = 13.sp))
                            }
                        },
                        onClick = { onEscolher(g); aberto = false },
                    )
                }
            }
        }
    }
}

/** A figurinha grande (a animada se mexe), com mover e apagar. */
@Composable
fun VerFigurinhaSalva(arquivo: File, animada: Boolean, som: File? = null, podeMover: Boolean, onMover: () -> Unit, onApagar: () -> Unit, onFechar: () -> Unit) {
    var vez by remember { mutableStateOf(0) }
    TocarSom(som, vez)
    Dialog(onDismissRequest = onFechar) {
        val cartela = RoundedCornerShape(22.dp)
        Column(
            Modifier.fillMaxWidth().clip(cartela).background(Cores.Branco).border(2.dp, Cores.Tinta, cartela).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(16.dp)).papel().padding(10.dp)) {
                FigurinhaSalva(arquivo, animada, Modifier.fillMaxSize(), descricao = if (som != null) "Figurinha com som" else "Figurinha")
                if (som != null) {
                    val forma = RoundedCornerShape(50)
                    Row(
                        Modifier.align(Alignment.BottomEnd).height(40.dp).clip(forma).background(Cores.Branco).border(2.dp, Cores.Tinta, forma)
                            .clickable(role = androidx.compose.ui.semantics.Role.Button) { vez++ }.padding(start = 10.dp, end = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icones.Som, contentDescription = null, tint = Cores.Tinta, modifier = Modifier.size(22.dp))
                        Text("Ouvir de novo", style = Texto.BotaoSec.copy(fontSize = 14.sp), modifier = Modifier.padding(start = 6.dp))
                    }
                }
            }
            if (podeMover) BotaoSecundario("Mover para outra pasta", onMover, Modifier.fillMaxWidth(), altura = 52.dp)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BotaoSecundario("Apagar", onApagar, Modifier.weight(1f), corTexto = Cores.Perigo, altura = 52.dp)
                BotaoSecundario("Fechar", onFechar, Modifier.weight(1f), altura = 52.dp)
            }
        }
    }
}
