package dev.igorlima.figurinhas

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import dev.igorlima.figurinhas.ui.Abertura
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import androidx.compose.runtime.SideEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.igorlima.figurinhas.packs.PackStore
import dev.igorlima.figurinhas.segment.MlKitSubjectCutter
import dev.igorlima.figurinhas.sticker.encodeTrayPng
import dev.igorlima.figurinhas.sticker.loadBitmap
import dev.igorlima.figurinhas.ui.AvisoRapido
import dev.igorlima.figurinhas.ui.BatchScreen
import dev.igorlima.figurinhas.ui.MAX_BATCH
import dev.igorlima.figurinhas.ui.BotaoSecundario
import dev.igorlima.figurinhas.ui.Cores
import dev.igorlima.figurinhas.ui.SeletorCor
import dev.igorlima.figurinhas.ui.corDaPasta
import dev.igorlima.figurinhas.ui.corSugerida
import dev.igorlima.figurinhas.ui.tintaSobre
import dev.igorlima.figurinhas.ui.DialogoCartela
import dev.igorlima.figurinhas.ui.EditorScreen
import dev.igorlima.figurinhas.ui.FigurinhasTheme
import dev.igorlima.figurinhas.ui.FolderScreen
import dev.igorlima.figurinhas.ui.FontesFrase
import dev.igorlima.figurinhas.ui.FoldersScreen
import dev.igorlima.figurinhas.ui.Icones
import dev.igorlima.figurinhas.ui.LocalMotion
import dev.igorlima.figurinhas.ui.Movimento
import dev.igorlima.figurinhas.ui.StickerViewModel
import dev.igorlima.figurinhas.ui.Texto
import dev.igorlima.figurinhas.ui.motionEnabled
import dev.igorlima.figurinhas.whatsapp.AUTHORITY_SUFFIX
import dev.igorlima.figurinhas.whatsapp.addPackIntent
import dev.igorlima.figurinhas.whatsapp.installedWhatsApps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

/** Tamanho do app em relação ao padrão do celular (1 = padrão). Vale para tudo, inclusive janelas e menus. */
private const val ESCALA_APP = 0.92f

class MainActivity : ComponentActivity() {

    override fun attachBaseContext(base: Context) {
        val menor = Configuration().apply {
            fontScale = 0f // não mexe no tamanho de letra que a pessoa escolheu no celular
            densityDpi = (base.resources.configuration.densityDpi * ESCALA_APP).roundToInt()
        }
        super.attachBaseContext(base.createConfigurationContext(menor))
    }

    /** Imagens que chegaram pelo "Compartilhar" e ainda não foram abertas. */
    private val compartilhadas = MutableStateFlow<List<Uri>>(emptyList())

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) receber(intent)
        setContent {
            FigurinhasTheme {
                CompositionLocalProvider(LocalMotion provides motionEnabled(this)) { App() }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        receber(intent)
    }

    private fun receber(intent: Intent?) {
        intent ?: return
        val uris = when (intent.action) {
            Intent.ACTION_SEND -> listOfNotNull(intent.extraStream())
            Intent.ACTION_SEND_MULTIPLE -> intent.extraStreams()
            else -> emptyList()
        }
        if (uris.isNotEmpty()) compartilhadas.value = uris
    }

    @Suppress("DEPRECATION")
    private fun Intent.extraStream(): Uri? =
        if (Build.VERSION.SDK_INT >= 33) getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java) else getParcelableExtra(Intent.EXTRA_STREAM)

    @Suppress("DEPRECATION")
    private fun Intent.extraStreams(): List<Uri> =
        (if (Build.VERSION.SDK_INT >= 33) getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java) else getParcelableArrayListExtra(Intent.EXTRA_STREAM))
            .orEmpty()

    private val prefs by lazy { getSharedPreferences("figurinhas", MODE_PRIVATE) }

    private fun criarViewModel() = StickerViewModel(
        store = PackStore(File(filesDir, "packs"), trayFrom = { encodeTrayPng(BitmapFactory.decodeFile(it.path)) }),
        cutter = MlKitSubjectCutter().also { it.pedirModelo(applicationContext) },
        initialTarget = prefs.getString("ultimaPasta", null),
        rememberTarget = { prefs.edit().putString("ultimaPasta", it).apply() },
        fonte = { FontesFrase.typeface(applicationContext, it) },
    )

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun App() {
        val vm: StickerViewModel = viewModel(factory = viewModelFactory { initializer { criarViewModel() } })
        val packs by vm.packs.collectAsStateWithLifecycle()
        val abertaId by vm.openFolderId.collectAsStateWithLifecycle()
        val alvoId by vm.targetFolderId.collectAsStateWithLifecycle()
        val editor by vm.editor.collectAsStateWithLifecycle()
        val lista by vm.batch.collectAsStateWithLifecycle()
        val editandoDaLista by vm.editingIndex.collectAsStateWithLifecycle()
        var descartarLista by rememberSaveable { mutableStateOf(false) }
        val aviso by vm.toast.collectAsStateWithLifecycle()
        val novas by vm.justAdded.collectAsStateWithLifecycle()
        val chegaram by compartilhadas.collectAsStateWithLifecycle()
        val salvando by vm.saving.collectAsStateWithLifecycle()
        val carregando by vm.loading.collectAsStateWithLifecycle()
        var abrindo by rememberSaveable { mutableStateOf(true) }
        val motion = LocalMotion.current

        var folha by rememberSaveable { mutableStateOf<String?>(null) }          // origem | pastas | menu
        var dialogoNome by rememberSaveable { mutableStateOf<String?>(null) }    // nova | renomear
        var nomeDigitado by rememberSaveable { mutableStateOf("") }
        var corEscolhida by rememberSaveable { mutableStateOf(Cores.Paleta[0].toArgb()) }
        var nomeVeioDaEscolha by rememberSaveable { mutableStateOf(false) }
        var apagarFigurinha by rememberSaveable { mutableStateOf<String?>(null) }
        var apagarPasta by rememberSaveable { mutableStateOf(false) }
        var pacoteEnviando by rememberSaveable { mutableStateOf<String?>(null) }
        var fotoCamera by rememberSaveable { mutableStateOf<String?>(null) }

        val arquivo = remember { { packId: String, nome: String -> File(File(filesDir, "packs"), "$packId/$nome") } }
        fun corDe(id: String?): Color {
            val i = packs.indexOfFirst { it.id == id }.coerceAtLeast(0)
            return corDaPasta(packs[i], i)
        }
        val aberta = packs.firstOrNull { it.id == abertaId }
        val alvo = packs.firstOrNull { it.id == alvoId } ?: packs.first()

        fun abrirImagens(uris: List<Uri>) {
            // Uma foto: resolução alta pro recorte. Várias: menor, pra caber 30 na memória.
            val lado = if (uris.size == 1) 2048 else 1024
            val contexto = applicationContext
            vm.openUris(uris) { uri -> withContext(Dispatchers.IO) { loadBitmap(contexto, uri, lado) } }
        }

        if (chegaram.isNotEmpty()) {
            compartilhadas.value = emptyList()
            abrirImagens(chegaram)
        }

        val galeria = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(MAX_BATCH)) { uris ->
            if (uris.isNotEmpty()) abrirImagens(uris)
        }
        val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
            val caminho = fotoCamera
            if (ok && caminho != null) abrirImagens(listOf(Uri.fromFile(File(caminho))))
        }
        val whatsapp = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
            val id = pacoteEnviando ?: return@rememberLauncherForActivityResult
            pacoteEnviando = null
            when (r.resultCode) {
                Activity.RESULT_OK -> vm.markSent(id)
                else -> r.data?.getStringExtra("validation_error")?.let { vm.showToast("O WhatsApp recusou: $it") }
            }
        }

        fun tirarFoto() {
            val dir = File(cacheDir, "camera").apply { mkdirs() }
            val f = File(dir, "foto_${System.currentTimeMillis()}.jpg")
            fotoCamera = f.path
            camera.launch(FileProvider.getUriForFile(this@MainActivity, "$packageName.arquivos", f))
        }

        fun mandarProWhatsApp(packId: String) {
            val pack = packs.first { it.id == packId }
            val app = installedWhatsApps(packageManager).firstOrNull()
            if (app == null) { vm.showToast("WhatsApp não encontrado neste celular."); return }
            pacoteEnviando = packId
            runCatching { whatsapp.launch(addPackIntent(app, packageName + AUTHORITY_SUFFIX, pack)) }
                .onFailure { pacoteEnviando = null; vm.showToast("Não consegui abrir o WhatsApp.") }
        }

        val naLista = editandoDaLista != null
        BackHandler(enabled = editor != null) { if (naLista) vm.closeBatchEditor() else vm.cancel() }
        BackHandler(enabled = editor == null && lista.isNotEmpty()) { descartarLista = true }
        BackHandler(enabled = editor == null && lista.isEmpty() && aberta != null) { vm.openFolder(null) }

        Box(Modifier.fillMaxSize()) {
            val tela = when {
                editor != null -> "editor"
                lista.isNotEmpty() -> "lista"
                aberta != null -> "pasta"
                else -> "inicio"
            }
            // Hora e bateria: claras em cima de pasta escura, escuras no resto do app.
            val barraClara = tela == "pasta" && !abrindo && tintaSobre(corDe(aberta?.id)) == Cores.Branco
            SideEffect { WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = !barraClara }
            val dur = if (motion) Movimento.TELA else 0
            AnimatedContent(
                targetState = tela,
                transitionSpec = {
                    val ordem = listOf("inicio", "pasta", "lista", "editor")
                    val indo = ordem.indexOf(targetState) > ordem.indexOf(initialState)
                    if (indo) (slideInHorizontally(tween(dur)) { it / 8 } + fadeIn(tween(dur))) togetherWith fadeOut(tween(dur / 2))
                    else (slideInHorizontally(tween(dur)) { -it / 8 } + fadeIn(tween(dur))) togetherWith fadeOut(tween(dur / 2))
                },
                label = "telas",
            ) { t ->
                when (t) {
                    "editor" -> editor?.let { ed ->
                        EditorScreen(
                            estado = ed,
                            titulo = editandoDaLista?.let { "Foto ${it + 1} de ${lista.size}" } ?: "Nova figurinha",
                            nomePasta = alvo.name, corPasta = corDe(alvo.id), naLista = naLista,
                            onVoltar = { if (naLista) vm.closeBatchEditor() else vm.cancel() },
                            onModo = vm::setMode, onBorda = vm::setBorder,
                            onEscolherPasta = { folha = "pastas" }, onUsarEmTodas = vm::applyToAll,
                            onSalvar = { if (naLista) vm.doneBatchItem() else vm.save() },
                            salvando = salvando,
                            onTraco = vm::setTrace, onLimparTraco = vm::clearTrace, onAjustar = vm::adjustTrace,
                            onEscolherAjustado = vm::chooseAdjusted, onForma = vm::setShape, onFrase = vm::setText, onCorte = vm::setCrop,
                        )
                    }
                    "lista" -> BatchScreen(
                        itens = lista, nomePasta = alvo.name, corPasta = corDe(alvo.id),
                        onVoltar = { descartarLista = true }, onEditar = vm::editBatchItem, onRemover = vm::removeBatchItem,
                        onEscolherPasta = { folha = "pastas" }, onSalvar = vm::saveBatch, salvando = salvando,
                    )
                    "pasta" -> aberta?.let { p ->
                        FolderScreen(
                            pack = p, cor = corDe(p.id), novas = novas, arquivo = arquivo,
                            onVoltar = { vm.openFolder(null) }, onMenu = { folha = "menu" },
                            onPedirApagar = { apagarFigurinha = it }, onWhatsApp = { mandarProWhatsApp(p.id) },
                            onNovaFigurinha = { vm.setTarget(p.id); folha = "origem" },
                        )
                    }
                    else -> FoldersScreen(
                        packs = packs, arquivo = arquivo, onAbrir = vm::openFolder,
                        onNovaPasta = { nomeDigitado = ""; corEscolhida = corSugerida(packs).toArgb(); nomeVeioDaEscolha = false; dialogoNome = "nova" },
                        onNovaFigurinha = { folha = "origem" },
                    )
                }
            }

            if (carregando) {
                Box(
                    Modifier.fillMaxSize().background(Cores.Papel.copy(alpha = 0.85f))
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = Cores.Cobalto)
                        Spacer(Modifier.height(16.dp))
                        Text("Abrindo as fotos…", style = Texto.Corpo)
                    }
                }
            }

            AnimatedVisibility(visible = abrindo, enter = EnterTransition.None, exit = fadeOut(tween(if (motion) Movimento.ESMAECER else 0))) {
                Abertura(onFim = { abrindo = false })
            }

            AvisoRapido(
                aviso, onSumir = vm::consumeToast,
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(start = 24.dp, end = 24.dp, bottom = 180.dp),
            )
        }

        // ---------- Folhas ----------
        if (folha != null) {
            ModalBottomSheet(
                onDismissRequest = { folha = null },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = Cores.Branco,
                shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
                dragHandle = null,
            ) {
                Column(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 30.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    when (folha) {
                        "origem" -> {
                            Text("De onde vem a imagem?", style = Texto.TituloTela)
                            BotaoSecundario("Galeria: uma ou várias fotos", {
                                folha = null
                                galeria.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }, Modifier.fillMaxWidth(), icone = Icones.Galeria, altura = 64.dp)
                            BotaoSecundario("Câmera", { folha = null; tirarFoto() }, Modifier.fillMaxWidth(), icone = Icones.Camera, altura = 64.dp)
                        }
                        "pastas" -> {
                            Text("Salvar em qual pasta?", style = Texto.TituloTela)
                            packs.forEachIndexed { i, p ->
                                val escolhida = p.id == alvo.id
                                val forma = RoundedCornerShape(14.dp)
                                Row(
                                    Modifier.fillMaxWidth().heightIn(min = 58.dp).clip(forma).background(corDaPasta(p, i))
                                        .border(if (escolhida) 3.dp else 0.dp, if (escolhida) Cores.Tinta else Color.Transparent, forma)
                                        .clickable(role = Role.RadioButton) { vm.setTarget(p.id); folha = null }
                                        .padding(horizontal = 16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    val tinta = tintaSobre(corDaPasta(p, i))
                                    Text(p.name, style = Texto.Rotulo.copy(color = tinta), modifier = Modifier.weight(1f))
                                    Text("${p.stickers.size} de 30", style = Texto.Corpo.copy(color = tinta))
                                    if (escolhida) Icon(Icones.Check, contentDescription = "Escolhida", tint = Cores.Tinta, modifier = Modifier.padding(start = 8.dp).size(20.dp))
                                }
                            }
                            BotaoSecundario("Nova pasta", {
                                folha = null; nomeDigitado = ""; corEscolhida = corSugerida(packs).toArgb(); nomeVeioDaEscolha = true; dialogoNome = "nova"
                            }, Modifier.fillMaxWidth(), icone = Icones.Mais, corIcone = Cores.Tinta)
                        }
                        "menu" -> aberta?.let { p ->
                            Text(p.name, style = Texto.TituloTela)
                            BotaoSecundario("Editar nome e cor", {
                                folha = null; nomeDigitado = p.name; corEscolhida = corDe(p.id).toArgb(); dialogoNome = "renomear"
                            }, Modifier.fillMaxWidth(), icone = Icones.Lapis, altura = 58.dp)
                            if (packs.size > 1) {
                                BotaoSecundario("Apagar pasta", { folha = null; apagarPasta = true }, Modifier.fillMaxWidth(),
                                    icone = Icones.Lixo, corTexto = Cores.Perigo, corIcone = Cores.Perigo, altura = 58.dp)
                            }
                        }
                    }
                    Text(
                        "Cancelar", style = Texto.BotaoSec.copy(color = Cores.Apoio),
                        modifier = Modifier.align(Alignment.CenterHorizontally).clip(RoundedCornerShape(8.dp))
                            .clickable(role = Role.Button) { folha = null }.padding(14.dp),
                    )
                }
            }
        }

        // ---------- Diálogos ----------
        dialogoNome?.let { tipo ->
            DialogoCartela(
                titulo = if (tipo == "renomear") "Editar pasta" else "Nova pasta",
                confirmar = if (tipo == "renomear") "Salvar" else "Criar pasta",
                onCancelar = { dialogoNome = null },
                onConfirmar = {
                    if (tipo == "renomear") abertaId?.let { vm.editFolder(it, nomeDigitado, corEscolhida) }
                    else {
                        val id = vm.createFolder(nomeDigitado, corEscolhida)
                        if (nomeVeioDaEscolha) vm.setTarget(id) else vm.openFolder(id)
                    }
                    dialogoNome = null
                },
            ) {
                OutlinedTextField(
                    value = nomeDigitado, onValueChange = { nomeDigitado = it.take(40) },
                    label = { Text("Nome da pasta", style = Texto.Corpo) },
                    placeholder = { Text("Ex.: Gatos", style = Texto.Corpo) },
                    singleLine = true, textStyle = Texto.Rotulo,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Cores.Cobalto, unfocusedBorderColor = Cores.Tinta, cursorColor = Cores.Cobalto),
                    modifier = Modifier.fillMaxWidth(),
                )
                SeletorCor(Color(corEscolhida)) { corEscolhida = it.toArgb() }
            }
        }
        apagarFigurinha?.let { nome ->
            DialogoCartela(
                titulo = "Apagar figurinha?", confirmar = "Apagar", perigo = true,
                onCancelar = { apagarFigurinha = null },
                onConfirmar = { abertaId?.let { vm.deleteSticker(it, nome) }; apagarFigurinha = null },
            )
        }
        if (descartarLista && lista.isNotEmpty()) {
            DialogoCartela(
                titulo = "Descartar as ${lista.size} fotos?", confirmar = "Descartar", cancelar = "Continuar", perigo = true,
                onCancelar = { descartarLista = false },
                onConfirmar = { vm.discardBatch(); descartarLista = false },
            )
        }
        if (apagarPasta && aberta != null) {
            DialogoCartela(
                titulo = "Apagar a pasta ${aberta.name}?", confirmar = "Apagar", perigo = true,
                texto = "As figurinhas dela saem do app. O que já foi pro WhatsApp continua lá.",
                onCancelar = { apagarPasta = false },
                onConfirmar = { vm.deleteFolder(aberta.id); apagarPasta = false },
            )
        }
    }
}
