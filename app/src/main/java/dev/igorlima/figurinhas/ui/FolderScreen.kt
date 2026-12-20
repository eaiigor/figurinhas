package dev.igorlima.figurinhas.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.igorlima.figurinhas.packs.MAX_PER_PACK
import dev.igorlima.figurinhas.packs.Pack
import java.io.File

@Composable
fun FolderScreen(
    pack: Pack,
    cor: Color,
    novas: Set<String>,
    arquivo: (packId: String, nome: String) -> File,
    onVoltar: () -> Unit,
    onMenu: () -> Unit,
    onVer: (String) -> Unit,
    onWhatsApp: () -> Unit,
    onNovaFigurinha: () -> Unit,
) {
    val sit = situacaoDe(pack)
    Column(Modifier.fillMaxSize().papel()) {
        Column(Modifier.fillMaxWidth().background(cor).statusBarsPadding().padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 18.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                IconButton(onClick = onVoltar, modifier = Modifier.size(48.dp)) {
                    Icon(Icones.Voltar, contentDescription = "Voltar para as pastas", tint = tintaSobre(cor), modifier = Modifier.size(26.dp))
                }
                IconButton(onClick = onMenu, modifier = Modifier.size(48.dp)) {
                    Icon(Icones.Menu, contentDescription = "Opções da pasta", tint = tintaSobre(cor))
                }
            }
            Column(Modifier.padding(horizontal = 16.dp)) {
                Text(pack.name, style = Texto.Titulo.copy(color = tintaSobre(cor)), maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(6.dp))
                Text("${pack.stickers.size} de $MAX_PER_PACK figurinhas${when { pack.stickers.isEmpty() -> ""; pack.animated -> " animadas"; else -> " de foto" }}", style = Texto.Corpo.copy(color = tintaSobre(cor).copy(alpha = 0.85f), fontWeight = Texto.BotaoSec.fontWeight))
            }
        }
        HorizontalDivider(thickness = 2.dp, color = Cores.Tinta)

        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(22.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            itemsIndexed(pack.stickers, key = { _, nome -> nome }) { i, nome ->
                val ordemNova = novas.sorted().indexOf(nome)
                Box(
                    Modifier
                        .aspectRatio(1f)
                        .colar(giroDe(i), nova = ordemNova >= 0, atraso = ordemNova.coerceAtLeast(0) * Movimento.CASCATA)
                        .clickable(role = Role.Button, onClickLabel = "Ver") { onVer(nome) }
                        .padding(4.dp),
                ) {
                    FigurinhaSalva(arquivo(pack.id, nome), pack.animated, Modifier.fillMaxSize(), descricao = "Figurinha ${i + 1}${if (pack.soundOf(nome) != null) ", com som" else ""}")
                    // Marquinha de alto-falante: essa figurinha toca som no WhatsApp.
                    if (pack.soundOf(nome) != null) Box(
                        Modifier.align(Alignment.BottomEnd).size(28.dp).clip(androidx.compose.foundation.shape.CircleShape).background(Cores.Branco)
                            .border(2.dp, Cores.Tinta, androidx.compose.foundation.shape.CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icones.Som, contentDescription = null, tint = Cores.Tinta, modifier = Modifier.size(16.dp)) }
                }
            }
            item(span = { GridItemSpan(3) }) {
                Text(
                    if (pack.stickers.isEmpty()) "Nenhuma figurinha ainda. Toque em Nova figurinha pra começar." else "Toque numa figurinha pra ver, mover ou apagar",
                    style = Texto.Corpo.copy(fontSize = if (pack.stickers.isEmpty()) 17.sp else 14.sp),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = if (pack.stickers.isEmpty()) 40.dp else 0.dp, start = 30.dp, end = 30.dp),
                )
            }
        }

        HorizontalDivider(thickness = 2.dp, color = Cores.Tinta)
        Column(
            Modifier.fillMaxWidth().background(Cores.Branco).navigationBarsPadding().padding(start = 24.dp, end = 24.dp, top = 14.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            BotaoSecundario(
                sit.botao, onWhatsApp,
                habilitado = sit.botaoHabilitado,
                icone = if (sit.enviada) Icones.Check else null,
                corIcone = Cores.Apoio,
                modifier = Modifier.fillMaxWidth(),
            )
            BotaoPrincipal("Nova figurinha", onNovaFigurinha, icone = Icones.Mais, modifier = Modifier.fillMaxWidth())
        }
    }
}

/** Mantém o alinhamento entre telas que usam o mesmo cabeçalho simples. */
@Composable
fun CabecalhoSimples(titulo: String, onVoltar: () -> Unit, fim: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().statusBarsPadding().height(64.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onVoltar, modifier = Modifier.size(48.dp)) {
            Icon(Icones.Voltar, contentDescription = "Voltar", tint = Cores.Tinta, modifier = Modifier.size(26.dp))
        }
        Text(titulo, style = Texto.TituloTela, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(start = 4.dp))
        fim()
    }
}
