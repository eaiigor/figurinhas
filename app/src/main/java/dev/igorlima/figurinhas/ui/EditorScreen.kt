package dev.igorlima.figurinhas.ui

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.runtime.key
import android.graphics.Color as AColor
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.igorlima.figurinhas.sticker.Border
import dev.igorlima.figurinhas.sticker.CropSpec
import dev.igorlima.figurinhas.sticker.PontoN
import dev.igorlima.figurinhas.sticker.ShapeSpec
import dev.igorlima.figurinhas.sticker.TextSpec

/**
 * Editor de uma figurinha. [nomePasta]/[corPasta] e [onEscolherPasta] mostram o "Salvar em";
 * quando vem da lista de várias fotos, [naLista] troca o botão para "Pronto" e mostra "Usar em todas".
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditorScreen(
    estado: EditorState,
    titulo: String,
    nomePasta: String,
    corPasta: Color,
    naLista: Boolean,
    onVoltar: () -> Unit,
    onModo: (Mode) -> Unit,
    onBorda: (Border) -> Unit,
    onEscolherPasta: () -> Unit,
    onUsarEmTodas: () -> Unit,
    onSalvar: () -> Unit,
    salvando: Boolean = false,
    onTraco: (List<PontoN>) -> Unit = {},
    onLimparTraco: () -> Unit = {},
    onAjustar: () -> Unit = {},
    onEscolherAjustado: (Boolean) -> Unit = {},
    onForma: (ShapeSpec) -> Unit = {},
    onFrase: (TextSpec) -> Unit = {},
    onCorte: (CropSpec) -> Unit = {},
) {
    val motion = LocalMotion.current
    // Manual com traço: tocar na prévia volta à foto para contornar de novo.
    var desenhando by remember(estado.source) { mutableStateOf(false) }
    // Forma: acompanha o dedo aqui e só manda ao ViewModel quando solta (a prévia pesada não roda a cada quadro).
    var formaLocal by remember(estado.source) { mutableStateOf(estado.shape) }
    LaunchedEffect(estado.shape) { formaLocal = estado.shape }
    var aba by remember(estado.source) { mutableStateOf(Aba.RECORTE) }
    // Cortando a foto inteira: como na forma, só manda ao ViewModel quando solta.
    var cortando by remember(estado.source) { mutableStateOf(false) }
    var corteLocal by remember(estado.source) { mutableStateOf(estado.crop) }
    LaunchedEffect(estado.crop) { corteLocal = estado.crop }
    val campoFrase = remember { AreaDoCampo() }
    val foco = LocalFocusManager.current
    // No Recorte, estes mostram a foto de edição; nos outros casos a área já é a figurinha pronta.
    val desenhandoAgora = estado.mode == Mode.MANUAL && (estado.trace.isEmpty() || desenhando)
    val editandoFoto = aba == Aba.RECORTE && (desenhandoAgora || estado.mode == Mode.SHAPE || (estado.mode == Mode.FULL && cortando))
    // Celular deitado: não cabe foto fixa + opções, então a tela toda rola.
    val baixa = LocalConfiguration.current.screenHeightDp < 480

    Column(
        Modifier.fillMaxSize().background(Cores.Branco).fecharTecladoAoTocarFora(campoFrase, foco).imePadding()
            .then(if (baixa) Modifier.verticalScroll(rememberScrollState()) else Modifier),
    ) {
        CabecalhoSimples(titulo, onVoltar) {
            if (editandoFoto) estado.preview?.let { MiniFigurinha(it, estado.text) }
        }

        // A foto fica sempre no lugar; o papel quadriculado mostra o que fica transparente.
        Box(
            Modifier.padding(horizontal = 20.dp).fillMaxWidth().then(if (baixa) Modifier.height(280.dp) else Modifier.weight(0.59f))
                .clip(RoundedCornerShape(20.dp)).papel().border(2.dp, Cores.Tinta, RoundedCornerShape(20.dp)),
            contentAlignment = Alignment.Center,
        ) {
            when {
                aba == Aba.FRASE && estado.preview != null -> PreviaComFrase(
                    previa = estado.preview,
                    frase = estado.text,
                    modifier = Modifier.padding(8.dp).aspectRatio(1f),
                    onFrase = if (estado.text.isBlank) null else onFrase,
                )
                desenhandoAgora -> AreaDesenho(
                    foto = estado.source,
                    traco = estado.trace,
                    onTraco = { desenhando = false; onTraco(it) },
                    modifier = Modifier.fillMaxSize().padding(8.dp),
                )
                editandoFoto && estado.mode == Mode.SHAPE -> AreaForma(
                    foto = estado.source,
                    forma = formaLocal,
                    onMudar = { formaLocal = it },
                    onSoltar = { onForma(formaLocal) },
                    modifier = Modifier.fillMaxSize().padding(8.dp),
                    borda = estado.border,
                )
                editandoFoto -> AreaCorte(
                    foto = estado.source,
                    corte = corteLocal,
                    onMudar = { corteLocal = it },
                    onSoltar = { onCorte(corteLocal) },
                )
                else -> {
                    val tocarParaRedesenhar = if (aba == Aba.RECORTE && estado.mode == Mode.MANUAL) {
                        Modifier.clickable(onClickLabel = "Contornar de novo") { desenhando = true }
                    } else Modifier
                    Crossfade(targetState = estado.preview, animationSpec = tween(if (motion) Movimento.ESMAECER else 0), label = "previa") { bmp ->
                        if (bmp != null) PreviaComFrase(bmp, estado.text, Modifier.padding(8.dp).aspectRatio(1f).then(tocarParaRedesenhar))
                    }
                    if (estado.busy) CircularProgressIndicator(color = Cores.Cobalto, strokeWidth = 3.dp, modifier = Modifier.size(36.dp))
                }
            }
        }

        Abas(Aba.values().map { it.rotulo }, aba.ordinal) { aba = Aba.values()[it]; desenhando = false; cortando = false }

        // Só as opções da aba aberta.
        key(aba) {
            Column(
                Modifier.fillMaxWidth().then(if (baixa) Modifier else Modifier.weight(0.41f).verticalScroll(rememberScrollState()))
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (aba) {
                    Aba.RECORTE -> {
                        SeletorModo(estado.mode) { desenhando = false; cortando = false; onModo(it) }
                        if (estado.message != null) Text(estado.message, style = Texto.Corpo.copy(fontSize = 14.sp))
                        when {
                            estado.needsTrace -> Unit // a dica já está em cima da foto
                            estado.mode == Mode.MANUAL ->
                                ControlesManual(estado, onAjustar, onEscolherAjustado, onLimpar = { desenhando = false; onLimparTraco() })
                            estado.mode == Mode.SHAPE ->
                                ControlesForma(formaLocal, onMudar = { formaLocal = it }, onSoltar = { onForma(formaLocal) })
                            estado.mode == Mode.FULL -> ControlesCorte(
                                cortando, corteLocal,
                                onAbrir = { cortando = true },
                                onInteira = { corteLocal = CropSpec(); onCorte(CropSpec()) },
                                onPronto = { cortando = false },
                            )
                        }
                    }
                    Aba.FRASE -> ControlesFrase(estado.text, onFrase, campo = Modifier.marcarCampo(campoFrase))
                    Aba.BORDA -> ControlesBorda(estado.border, onBorda)
                }
            }
        }

        // Com o teclado aberto o rodapé sai, para sobrar espaço para a foto e a frase.
        if (!WindowInsets.isImeVisible) Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (naLista) {
                Text(
                    "Usar estas opções em todas",
                    style = Texto.BotaoSec.copy(color = Cores.Cobalto, textDecoration = TextDecoration.Underline),
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button, onClick = onUsarEmTodas).padding(12.dp),
                )
            } else {
                SalvarEm(nomePasta, corPasta, onClick = onEscolherPasta)
            }
            BotaoPrincipal(
                when { naLista -> "Pronto"; salvando -> "Salvando…"; else -> "Salvar figurinha" },
                onSalvar, Modifier.fillMaxWidth(), habilitado = !salvando,
            )
        }
    }
}

private enum class Aba(val rotulo: String) { RECORTE("Recorte"), FRASE("Frase"), BORDA("Borda") }

/** Abas das opções: texto com um traço azul embaixo da aberta. */
@Composable
internal fun Abas(rotulos: List<String>, ativa: Int, onAba: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 6.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            rotulos.forEachIndexed { a, rotulo ->
                val sel = a == ativa
                val traco by animateColorAsState(if (sel) Cores.Cobalto else Color.Transparent, tween(160), label = "tracoAba")
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp))
                        .clickable(role = Role.Tab) { onAba(a) }.semantics { selected = sel },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(rotulo, style = Texto.BotaoSec.copy(color = if (sel) Cores.Cobalto else Cores.Apoio), modifier = Modifier.padding(vertical = 12.dp))
                    Box(Modifier.width(56.dp).height(3.dp).clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp)).background(traco))
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Cores.Grade))
    }
}

/** Opção do painel: fundo claro sem contorno; a escolhida fica azul. */
@Composable
internal fun Modifier.opcao(ativa: Boolean, canto: Dp = 14.dp, role: Role = Role.RadioButton, onClick: () -> Unit): Modifier {
    val fundo by animateColorAsState(if (ativa) Cores.Cobalto else Cores.Papel, tween(160), label = "fundoOpcao")
    return this.clip(RoundedCornerShape(canto)).background(fundo).clickable(role = role, onClick = onClick).semantics { selected = ativa }
}

@Composable
internal fun ControlesBorda(borda: Border, onBorda: (Border) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text("Borda em volta", style = Texto.Rotulo)
        Chave(borda.enabled) { onBorda(borda.copy(enabled = it)) }
    }
    AnimatedVisibility(
        visible = borda.enabled,
        enter = fadeIn(tween(200)) + expandVertically(tween(220)),
        exit = fadeOut(tween(150)) + shrinkVertically(tween(180)),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OpcaoCor("Branca", Color.White, borda.color == AColor.WHITE, Modifier.weight(1f)) { onBorda(borda.copy(color = AColor.WHITE)) }
                OpcaoCor("Preta", Cores.Tinta, borda.color != AColor.WHITE, Modifier.weight(1f)) { onBorda(borda.copy(color = AColor.BLACK)) }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Espessura", style = Texto.Corpo.copy(color = Cores.TintaSuave, fontWeight = FontWeight.SemiBold))
                Spacer(Modifier.width(12.dp))
                Slider(
                    value = borda.widthPx.toFloat(),
                    onValueChange = { onBorda(borda.copy(widthPx = it.toInt())) },
                    valueRange = 4f..24f,
                    steps = 19,
                    colors = SliderDefaults.colors(thumbColor = Cores.Cobalto, activeTrackColor = Cores.Cobalto, inactiveTrackColor = Cores.Grade, activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent),
                    modifier = Modifier.weight(1f).semantics { contentDescription = "Espessura da borda" },
                )
            }
        }
    }
}

@Composable
fun SalvarEm(nome: String, cor: Color, rotulo: String = "Salvar em ", onClick: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(14.dp).clip(RoundedCornerShape(4.dp)).background(cor).border(2.dp, Cores.Tinta, RoundedCornerShape(4.dp)))
        Spacer(Modifier.width(8.dp))
        Text(rotulo, style = Texto.BotaoSec.copy(fontWeight = FontWeight.Medium))
        Text(nome, style = Texto.BotaoSec.copy(fontWeight = FontWeight.ExtraBold))
        Icon(Icones.SetaBaixo, contentDescription = null, tint = Cores.Tinta, modifier = Modifier.padding(start = 6.dp).size(16.dp))
    }
}

@Composable
private fun SeletorModo(modo: Mode, onModo: (Mode) -> Unit) {
    val opcoes = listOf(
        Triple(Mode.CUTOUT, "Automático", Icones.Varinha),
        Triple(Mode.MANUAL, "Manual", Icones.Laco),
        Triple(Mode.SHAPE, "Forma", Icones.Formas),
        Triple(Mode.FULL, "Foto", Icones.Moldura),
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        opcoes.forEach { (m, rotulo, icone) -> CartaoModo(rotulo, icone, modo == m, Modifier.weight(1f)) { onModo(m) } }
    }
}

@Composable
private fun CartaoModo(rotulo: String, icone: ImageVector, ativo: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.height(66.dp).opcao(ativo, role = Role.Tab, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(icone, contentDescription = null, tint = if (ativo) Cores.Branco else Cores.Cobalto, modifier = Modifier.size(24.dp))
        Spacer(Modifier.height(5.dp))
        Text(rotulo, style = Texto.BotaoSec.copy(fontSize = 12.sp, letterSpacing = (-0.2).sp, color = if (ativo) Cores.Branco else Cores.Tinta), maxLines = 1, softWrap = false)
    }
}

@Composable
private fun Chave(ligada: Boolean, onMudar: (Boolean) -> Unit) {
    val x by animateDpAsState(if (ligada) 27.dp else 3.dp, tween(200), label = "chave")
    val fundo by animateColorAsState(if (ligada) Cores.Cobalto else Cores.Grade, tween(200), label = "fundoChave")
    Box(
        Modifier.size(width = 58.dp, height = 34.dp).clip(RoundedCornerShape(17.dp)).background(fundo)
            .border(2.dp, Cores.Tinta, RoundedCornerShape(17.dp))
            .clickable(role = Role.Switch) { onMudar(!ligada) }
            .semantics { contentDescription = "Borda"; stateDescription = if (ligada) "Ligada" else "Desligada" },
    ) {
        Box(
            Modifier.offset(x = x, y = 3.dp).size(24.dp).clip(CircleShape).background(Cores.Branco).border(2.dp, Cores.Tinta, CircleShape)
        )
    }
}

@Composable
private fun OpcaoCor(rotulo: String, cor: Color, ativa: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier.height(46.dp).opcao(ativa, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(18.dp).clip(CircleShape).background(cor).border(1.5.dp, if (ativa) Cores.Branco else Cores.Tinta, CircleShape))
        Spacer(Modifier.width(8.dp))
        Text(rotulo, style = Texto.BotaoSec.copy(fontSize = 15.sp, color = if (ativa) Cores.Branco else Cores.Tinta))
    }
}
