package dev.igorlima.figurinhas

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import dev.igorlima.figurinhas.packs.Entrada
import dev.igorlima.figurinhas.packs.Ordem
import dev.igorlima.figurinhas.packs.MAX_PER_PACK
import dev.igorlima.figurinhas.packs.entradas
import dev.igorlima.figurinhas.packs.gruposExistentes
import dev.igorlima.figurinhas.ui.SeletorGrupo
import dev.igorlima.figurinhas.ui.GrupoScreen
import dev.igorlima.figurinhas.ui.OrdenarScreen
import dev.igorlima.figurinhas.ui.VerFigurinhaSalva
import dev.igorlima.figurinhas.packs.pastaPara
import dev.igorlima.figurinhas.segment.MlKitSubjectCutter
import dev.igorlima.figurinhas.sticker.decodeSticker
import dev.igorlima.figurinhas.sticker.encodeTrayPng
import dev.igorlima.figurinhas.sticker.loadBitmap
import dev.igorlima.figurinhas.ui.AvisoRapido
import dev.igorlima.figurinhas.ui.BatchScreen
import dev.igorlima.figurinhas.ui.tipoDe
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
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
import dev.igorlima.figurinhas.ui.PASTA_ANIMADAS
import dev.igorlima.figurinhas.ui.PASTA_PARADAS
import dev.igorlima.figurinhas.ui.StickerViewModel
import dev.igorlima.figurinhas.ui.Texto
import dev.igorlima.figurinhas.ui.VideoScreen
import dev.igorlima.figurinhas.ui.motionEnabled
import dev.igorlima.figurinhas.video.abrirVideo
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
        store = PackStore(File(filesDir, "packs"), trayFrom = { encodeTrayPng(decodeSticker(it)!!) }),
        cutter = MlKitSubjectCutter().also { it.pedirModelo(applicationContext) },
        initialTarget = prefs.getString("ultimaPasta", null),
        rememberTarget = { prefs.edit().putString("ultimaPasta", it).apply() },
        initialTargetAnimada = prefs.getString("ultimaPastaAnimada", null),
        rememberTargetAnimada = { prefs.edit().putString("ultimaPastaAnimada", it).apply() },
        initialOrdem = prefs.getString("ordem", null)?.let { n -> Ordem.entries.firstOrNull { it.name == n } } ?: Ordem.MEU_JEITO,
        rememberOrdem = { prefs.edit().putString("ordem", it.name).apply() },
        fonte = { FontesFrase.typeface(applicationContext, it) },
    )

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun App() {
        val vm: StickerViewModel = viewModel(factory = viewModelFactory { initializer { criarViewModel() } })
        val packs by vm.packs.collectAsStateWithLifecycle()
        val abertaId by vm.openFolderId.collectAsStateWithLifecycle()
        val ordem by vm.ordem.collectAsStateWithLifecycle()
        val grupoAberto by vm.openGroup.collectAsStateWithLifecycle()
        var ordenando by rememberSaveable { mutableStateOf(false) }
        var verFigurinha by rememberSaveable { mutableStateOf<String?>(null) }
        var moverFigurinha by rememberSaveable { mutableStateOf<String?>(null) }
        val alvoId by vm.targetFolderId.collectAsStateWithLifecycle()
        val alvoAnimId by vm.targetAnimadaId.collectAsStateWithLifecycle()
        val listaAnimadas by vm.batchAnimadas.collectAsStateWithLifecycle()
        val editandoVideo by vm.editingVideoIndex.collectAsStateWithLifecycle()
        var folhaAnimada by rememberSaveable { mutableStateOf(false) }
        val rolagemLista = rememberLazyListState()
        val editor by vm.editor.collectAsStateWithLifecycle()
        val video by vm.video.collectAsStateWithLifecycle()
        val progressoVideo by vm.videoProgress.collectAsStateWithLifecycle()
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
        var grupoEscolhido by rememberSaveable { mutableStateOf<String?>(null) }  // grupo da pasta nova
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
        // Onde cada tipo vai cair. Animada e parada não ficam juntas; `null` = a pasta nasce ao salvar.
        // Lista com os dois tipos: a pasta vazia escolhida fica com as fotos, então as animadas vão pra outra.
        fun pastasPara(animada: Boolean) =
            if (animada && lista.isNotEmpty()) pastaPara(packs, alvoId, false).let { f -> packs.filter { it.id != f?.id } } else packs
        fun alvoDe(animada: Boolean) = pastaPara(pastasPara(animada), if (animada) alvoAnimId else alvoId, animada)
        fun nomeDe(animada: Boolean) = alvoDe(animada)?.name ?: if (animada) PASTA_ANIMADAS else PASTA_PARADAS
        fun corDoAlvo(animada: Boolean) = alvoDe(animada)?.let { corDe(it.id) } ?: corDaPasta(packs.first(), packs.size)
        val temLista = lista.isNotEmpty() || listaAnimadas.isNotEmpty()
        val totalLista = lista.size + listaAnimadas.size
        // Lista fechou: a próxima começa do topo.
        LaunchedEffect(temLista) { if (!temLista) rolagemLista.scrollToItem(0) }

        fun abrirImagens(uris: List<Uri>) {
            // Uma foto: resolução alta pro recorte. Várias: menor, pra caber 30 na memória.
            val lado = if (uris.size == 1) 2048 else 1024
            val contexto = applicationContext
            vm.openUris(uris, loadVideo = { abrirVideo(contexto, it) }) { uri -> withContext(Dispatchers.IO) { loadBitmap(contexto, uri, lado) } }
        }

        // O app tem uma janela só: o que chega da galeria abre nela. Se já tem figurinha começada, pergunta antes.
        var pendentes by remember { mutableStateOf<List<Uri>?>(null) }
        if (chegaram.isNotEmpty()) {
            compartilhadas.value = emptyList()
            pendentes = chegaram
        }
        pendentes?.let { pend ->
            when {
                salvando -> Unit // espera terminar de salvar
                !vm.temTrabalhoAberto -> { pendentes = null; abrirImagens(pend) }
                else -> DialogoCartela(
                    titulo = if (pend.size == 1) "Abrir a imagem que chegou?" else "Abrir as ${pend.size} que chegaram?",
                    texto = "Você está no meio de uma figurinha. Se abrir ${if (pend.size == 1) "a nova" else "as novas"}, ela será descartada.",
                    confirmar = if (pend.size == 1) "Abrir a nova" else "Abrir as novas", cancelar = "Continuar", perigo = true,
                    onCancelar = { pendentes = null },
                    onConfirmar = { pendentes = null; vm.descartarTrabalhoAberto(); abrirImagens(pend) },
                )
            }
        }

        val galeria = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(MAX_BATCH)) { uris ->
            if (uris.isNotEmpty()) abrirImagens(uris)
        }
        val videos = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(MAX_BATCH)) { uris ->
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
        BackHandler(enabled = video != null) { vm.cancelVideo() }
        BackHandler(enabled = video == null && editor != null) { if (naLista) vm.closeBatchEditor() else vm.cancel() }
        BackHandler(enabled = video == null && editor == null && temLista) { descartarLista = true }
        BackHandler(enabled = video == null && editor == null && !temLista && aberta != null) { vm.openFolder(null) }
        BackHandler(enabled = video == null && editor == null && !temLista && aberta == null && ordenando) { ordenando = false }
        BackHandler(enabled = video == null && editor == null && !temLista && aberta == null && !ordenando && grupoAberto != null) { vm.openGroup(null) }

        Box(Modifier.fillMaxSize()) {
            val tela = when {
                video != null -> "video"
                editor != null -> "editor"
                temLista -> "lista"
                aberta != null -> "pasta"
                ordenando -> "ordenar"
                grupoAberto != null -> "grupo"
                else -> "inicio"
            }
            // Hora e bateria: claras em cima de pasta escura, escuras no resto do app.
            val barraClara = tela == "pasta" && !abrindo && tintaSobre(corDe(aberta?.id)) == Cores.Branco
            SideEffect { WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = !barraClara }
            val dur = if (motion) Movimento.TELA else 0
            AnimatedContent(
                targetState = tela,
                transitionSpec = {
                    val ordem = listOf("inicio", "grupo", "ordenar", "pasta", "lista", "editor", "video")
                    val indo = ordem.indexOf(targetState) > ordem.indexOf(initialState)
                    if (indo) (slideInHorizontally(tween(dur)) { it / 8 } + fadeIn(tween(dur))) togetherWith fadeOut(tween(dur / 2))
                    else (slideInHorizontally(tween(dur)) { -it / 8 } + fadeIn(tween(dur))) togetherWith fadeOut(tween(dur / 2))
                },
                label = "telas",
            ) { t ->
                when (t) {
                    "video" -> video?.let { v ->
                        val daLista = editandoVideo
                        VideoScreen(
                            estado = v,
                            titulo = daLista?.let { "${tipoDe(v)} ${listaAnimadas.take(it + 1).count { o -> tipoDe(o) == tipoDe(v) }}" } ?: "Nova figurinha",
                            naLista = daLista != null,
                            nomePasta = nomeDe(true), corPasta = corDoAlvo(true), salvando = salvando, progresso = progressoVideo,
                            onVoltar = vm::cancelVideo, onTrecho = vm::setTrecho, onEnquadre = vm::setEnquadre,
                            onBorda = vm::setVideoBorder, onFrase = vm::setVideoText, onComSom = vm::setComSom,
                            onEscolherPasta = { folhaAnimada = true; folha = "pastas" },
                            onSalvar = { if (daLista != null) vm.doneBatchVideo() else vm.saveVideo() },
                        )
                    }
                    "editor" -> editor?.let { ed ->
                        EditorScreen(
                            estado = ed,
                            titulo = editandoDaLista?.let { "Foto ${it + 1} de ${lista.size}" } ?: "Nova figurinha",
                            nomePasta = nomeDe(false), corPasta = corDoAlvo(false), naLista = naLista,
                            onVoltar = { if (naLista) vm.closeBatchEditor() else vm.cancel() },
                            onModo = vm::setMode, onBorda = vm::setBorder,
                            onEscolherPasta = { folhaAnimada = false; folha = "pastas" }, onUsarEmTodas = vm::applyToAll,
                            onSalvar = { if (naLista) vm.doneBatchItem() else vm.save() },
                            salvando = salvando,
                            onTraco = vm::setTrace, onLimparTraco = vm::clearTrace, onAjustar = vm::adjustTrace,
                            onEscolherAjustado = vm::chooseAdjusted, onForma = vm::setShape, onFrase = vm::setText, onCorte = vm::setCrop,
                        )
                    }
                    "lista" -> BatchScreen(
                        itens = lista, nomePasta = nomeDe(false), corPasta = corDoAlvo(false),
                        onVoltar = { descartarLista = true }, onEditar = vm::editBatchItem, onRemover = vm::removeBatchItem,
                        onEscolherPasta = { folhaAnimada = false; folha = "pastas" }, onSalvar = vm::saveBatch, salvando = salvando,
                        animadas = listaAnimadas, nomePastaAnimadas = nomeDe(true), corPastaAnimadas = corDoAlvo(true),
                        onEditarAnimada = vm::editBatchVideo, onRemoverAnimada = vm::removeBatchVideo,
                        onEscolherPastaAnimadas = { folhaAnimada = true; folha = "pastas" },
                        progresso = progressoVideo, rolagem = rolagemLista,
                    )
                    "pasta" -> aberta?.let { p ->
                        FolderScreen(
                            pack = p, cor = corDe(p.id), novas = novas, arquivo = arquivo,
                            onVoltar = { vm.openFolder(null) }, onMenu = { folha = "menu" },
                            onVer = { verFigurinha = it }, onWhatsApp = { mandarProWhatsApp(p.id) },
                            onNovaFigurinha = { vm.setTarget(p.id); folha = "origem" },
                        )
                    }
                    "ordenar" -> OrdenarScreen(
                        itens = entradas(packs, Ordem.MEU_JEITO), cor = { corDe(it.id) },
                        onVoltar = { ordenando = false },
                        onPronto = { lista ->
                            vm.reorder(
                                lista.flatMap { if (it is Entrada.Solta) listOf(it.pack.id) else (it as Entrada.Grupo).packs.map { p -> p.id } },
                                coresAtuais = packs.associate { it.id to corDe(it.id).toArgb() },
                            )
                            ordenando = false
                        },
                    )
                    "grupo" -> grupoAberto?.let { g ->
                        GrupoScreen(
                            nome = g, packs = packs.filter { it.group == g }, cor = { corDe(it.id) }, arquivo = arquivo,
                            onVoltar = { vm.openGroup(null) }, onMenu = { folha = "menuGrupo" }, onAbrir = vm::openFolder,
                            onNovaPasta = { nomeDigitado = ""; corEscolhida = packs.firstOrNull { it.group == g }?.let { corDe(it.id) }?.toArgb() ?: corSugerida(packs).toArgb(); grupoEscolhido = g; dialogoNome = "novaNoGrupo" },
                            onNovaFigurinha = {
                                packs.lastOrNull { it.group == g && it.stickers.size < MAX_PER_PACK }?.let { vm.setTarget(it.id) }
                                folha = "origem"
                            },
                        )
                    }
                    else -> FoldersScreen(
                        packs = packs, arquivo = arquivo, onAbrir = vm::openFolder,
                        ordem = ordem, onOrdem = { folha = "ordem" }, onAbrirGrupo = vm::openGroup,
                        onNovaPasta = { nomeDigitado = ""; corEscolhida = corSugerida(packs).toArgb(); nomeVeioDaEscolha = false; grupoEscolhido = null; dialogoNome = "nova" },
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
                        Text("Abrindo…", style = Texto.Corpo)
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
                            BotaoSecundario("Fotos: uma ou várias", {
                                folha = null
                                galeria.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }, Modifier.fillMaxWidth(), icone = Icones.Galeria, altura = 64.dp)
                            BotaoSecundario("Vídeo: escolher um trecho", {
                                folha = null
                                videos.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                            }, Modifier.fillMaxWidth(), icone = Icones.Video, altura = 64.dp)
                            BotaoSecundario("Câmera", { folha = null; tirarFoto() }, Modifier.fillMaxWidth(), icone = Icones.Camera, altura = 64.dp)
                        }
                        "pastas" -> {
                            val animada = folhaAnimada
                            val alvo = alvoDe(animada)
                            Text(if (animada) "Salvar animadas em qual pasta?" else "Salvar em qual pasta?", style = Texto.TituloTela)
                            if (packs.any { !it.accepts(animada) }) Text(
                                if (animada) "Figurinha animada fica numa pasta só de animadas." else "Pastas de animadas não aceitam foto parada.",
                                style = Texto.Corpo,
                            )
                            entradas(packs, ordem).flatMap { if (it is Entrada.Solta) listOf(it.pack) else (it as Entrada.Grupo).packs }.forEach { p ->
                                val i = packs.indexOf(p)
                                if (!p.accepts(animada) || pastasPara(animada).none { it.id == p.id }) return@forEach
                                val escolhida = p.id == alvo?.id
                                val forma = RoundedCornerShape(14.dp)
                                Row(
                                    Modifier.fillMaxWidth().heightIn(min = 58.dp).clip(forma).background(corDaPasta(p, i))
                                        .border(if (escolhida) 3.dp else 0.dp, if (escolhida) Cores.Tinta else Color.Transparent, forma)
                                        .clickable(role = Role.RadioButton) { vm.setTarget(p.id, animada); folha = null }
                                        .padding(horizontal = 16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    val tinta = tintaSobre(corDaPasta(p, i))
                                    Text(p.name, style = Texto.Rotulo.copy(color = tinta), modifier = Modifier.weight(1f))
                                    Text((p.group?.takeIf { it != p.name }?.let { "$it · " } ?: "") + "${p.stickers.size} de 30", style = Texto.Corpo.copy(color = tinta))
                                    if (escolhida) Icon(Icones.Check, contentDescription = "Escolhida", tint = Cores.Tinta, modifier = Modifier.padding(start = 8.dp).size(20.dp))
                                }
                            }
                            BotaoSecundario("Nova pasta", {
                                folha = null; nomeDigitado = ""; corEscolhida = corSugerida(packs).toArgb(); nomeVeioDaEscolha = true; grupoEscolhido = null; dialogoNome = "nova"
                            }, Modifier.fillMaxWidth(), icone = Icones.Mais, corIcone = Cores.Tinta)
                        }
                        "menu" -> aberta?.let { p ->
                            Text(p.name, style = Texto.TituloTela)
                            BotaoSecundario("Editar nome e cor", {
                                folha = null; nomeDigitado = p.name; corEscolhida = corDe(p.id).toArgb(); dialogoNome = "renomear"
                            }, Modifier.fillMaxWidth(), icone = Icones.Lapis, altura = 58.dp)
                            BotaoSecundario(if (p.group == null) "Colocar num grupo" else "Mudar de grupo", { folha = "grupos" },
                                Modifier.fillMaxWidth(), icone = Icones.Pasta, altura = 58.dp)
                            p.group?.let { g ->
                                BotaoSecundario("Tirar do grupo $g", { folha = null; vm.setGroup(p.id, null) }, Modifier.fillMaxWidth(), altura = 58.dp)
                            }
                            if (packs.size > 1) {
                                BotaoSecundario("Apagar pasta", { folha = null; apagarPasta = true }, Modifier.fillMaxWidth(),
                                    icone = Icones.Lixo, corTexto = Cores.Perigo, corIcone = Cores.Perigo, altura = 58.dp)
                            }
                        }
                        "ordem" -> {
                            Text("Ordem das pastas", style = Texto.TituloTela)
                            Ordem.entries.forEach { o ->
                                val escolhida = o == ordem
                                val forma = RoundedCornerShape(14.dp)
                                Row(
                                    Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(forma).background(if (escolhida) Cores.Papel else Cores.Branco)
                                        .border(if (escolhida) 3.dp else 2.dp, Cores.Tinta, forma)
                                        .clickable(role = Role.RadioButton) {
                                            folha = null
                                            // "Do meu jeito" abre a lista pra arrastar; as outras valem na hora.
                                            if (o == Ordem.MEU_JEITO) ordenando = true else vm.setOrdem(o)
                                        }
                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        Modifier.size(20.dp).clip(CircleShape).border(2.dp, Cores.Tinta, CircleShape).padding(4.dp)
                                            .clip(CircleShape).background(if (escolhida) Cores.Cobalto else Color.Transparent),
                                    )
                                    Column(Modifier.padding(start = 12.dp)) {
                                        Text(o.rotulo, style = Texto.Rotulo)
                                        if (o == Ordem.MEU_JEITO) Text("Arraste as pastas pra onde quiser", style = Texto.Corpo.copy(fontSize = 13.sp))
                                    }
                                }
                            }
                        }
                        "grupos" -> aberta?.let { p ->
                            Text("Em qual grupo?", style = Texto.TituloTela)
                            packs.mapNotNull { it.group }.distinct().filter { it != p.group }.forEach { g ->
                                val forma = RoundedCornerShape(14.dp)
                                val c = corDe(packs.first { it.group == g }.id)
                                Row(
                                    Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(forma).background(c)
                                        .clickable(role = Role.Button) { folha = null; vm.setGroup(p.id, g) }.padding(horizontal = 16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(g, style = Texto.Rotulo.copy(color = tintaSobre(c)), modifier = Modifier.weight(1f))
                                    val n = packs.count { it.group == g }
                                    Text(if (n == 1) "1 pasta" else "$n pastas", style = Texto.Corpo.copy(color = tintaSobre(c)))
                                }
                            }
                            BotaoSecundario("Novo grupo", { folha = null; nomeDigitado = ""; dialogoNome = "grupo" },
                                Modifier.fillMaxWidth(), icone = Icones.Mais, corIcone = Cores.Tinta)
                        }
                        "menuGrupo" -> grupoAberto?.let { g ->
                            Text(g, style = Texto.TituloTela)
                            BotaoSecundario("Renomear grupo", { folha = null; nomeDigitado = g; dialogoNome = "renomearGrupo" },
                                Modifier.fillMaxWidth(), icone = Icones.Lapis, altura = 58.dp)
                            BotaoSecundario("Desfazer grupo", { folha = null; vm.renameGroup(g, "") }, Modifier.fillMaxWidth(), altura = 58.dp)
                            Text("Desfazer só separa as pastas. Nenhuma figurinha é apagada.", style = Texto.Corpo.copy(fontSize = 14.sp))
                        }
                        "mover" -> aberta?.let { p ->
                            Text("Mover para qual pasta?", style = Texto.TituloTela)
                            Text(
                                if (p.animated) "Só aparecem pastas de animadas: o WhatsApp não mistura foto com animada."
                                else "Só aparecem pastas de foto: o WhatsApp não mistura foto com animada.",
                                style = Texto.Corpo.copy(fontSize = 14.sp),
                            )
                            val opcoes = entradas(packs, ordem).flatMap { if (it is Entrada.Solta) listOf(it.pack) else (it as Entrada.Grupo).packs }
                                .filter { it.id != p.id && it.accepts(p.animated) && it.stickers.size < MAX_PER_PACK }
                            Column(Modifier.heightIn(max = 340.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                opcoes.forEach { o ->
                                    val forma = RoundedCornerShape(14.dp)
                                    val c = corDe(o.id)
                                    Row(
                                        Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(forma).background(c)
                                            .clickable(role = Role.Button) {
                                                moverFigurinha?.let { vm.moveSticker(p.id, it, o.id) }
                                                moverFigurinha = null; folha = null
                                            }.padding(horizontal = 16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(o.name, style = Texto.Rotulo.copy(color = tintaSobre(c)), modifier = Modifier.weight(1f))
                                        Text((o.group?.takeIf { it != o.name }?.let { "$it · " } ?: "") + "${o.stickers.size} de 30", style = Texto.Corpo.copy(color = tintaSobre(c), fontSize = 14.sp))
                                    }
                                }
                            }
                            BotaoSecundario("Nova pasta", {
                                folha = null; nomeDigitado = ""; corEscolhida = corSugerida(packs).toArgb(); grupoEscolhido = null; dialogoNome = "novaMover"
                            }, Modifier.fillMaxWidth(), icone = Icones.Mais, corIcone = Cores.Tinta)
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
            val ehGrupo = tipo == "grupo" || tipo == "renomearGrupo"
            DialogoCartela(
                titulo = when (tipo) { "renomear" -> "Editar pasta"; "grupo" -> "Novo grupo"; "renomearGrupo" -> "Renomear grupo"; else -> "Nova pasta" },
                confirmar = when (tipo) { "renomear", "renomearGrupo" -> "Salvar"; "grupo" -> "Criar grupo"; "novaMover" -> "Criar e mover"; else -> "Criar pasta" },
                onCancelar = { dialogoNome = null; if (tipo == "novaMover") moverFigurinha = null },
                onConfirmar = {
                    if (tipo == "renomear") abertaId?.let { vm.editFolder(it, nomeDigitado, corEscolhida) }
                    else if (tipo == "grupo") { if (nomeDigitado.isNotBlank()) abertaId?.let { vm.setGroup(it, nomeDigitado) } }
                    else if (tipo == "renomearGrupo") { grupoAberto?.let { vm.renameGroup(it, nomeDigitado) } }
                    else if (tipo == "novaNoGrupo") { vm.createFolder(nomeDigitado, corEscolhida, group = grupoEscolhido) }
                    else if (tipo == "novaMover") {
                        val id = vm.createFolder(nomeDigitado, corEscolhida, group = grupoEscolhido)
                        val de = abertaId; val f = moverFigurinha
                        if (de != null && f != null) vm.moveSticker(de, f, id)
                        moverFigurinha = null
                    }
                    else {
                        val id = vm.createFolder(nomeDigitado, corEscolhida, group = grupoEscolhido)
                        if (nomeVeioDaEscolha) vm.setTarget(id, folhaAnimada) else vm.openFolder(id)
                    }
                    dialogoNome = null
                },
            ) {
                OutlinedTextField(
                    value = nomeDigitado, onValueChange = { nomeDigitado = it.take(40) },
                    label = { Text(if (ehGrupo) "Nome do grupo" else "Nome da pasta", style = Texto.Corpo) },
                    placeholder = { Text(if (ehGrupo) "Ex.: Bichos" else "Ex.: Gatos", style = Texto.Corpo) },
                    singleLine = true, textStyle = Texto.Rotulo,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Cores.Cobalto, unfocusedBorderColor = Cores.Tinta, cursorColor = Cores.Cobalto),
                    modifier = Modifier.fillMaxWidth(),
                )
                val grupos = gruposExistentes(packs)
                if (tipo in setOf("nova", "novaNoGrupo", "novaMover") && grupos.isNotEmpty()) SeletorGrupo(
                    grupos, grupoEscolhido,
                    corDo = { g -> corDe(packs.first { it.group == g }.id) },
                    contagem = { g -> packs.count { it.group == g } },
                ) { g ->
                    grupoEscolhido = g
                    // Entrando num grupo, a pasta nova pega a cor dele (dá pra trocar logo abaixo).
                    if (g != null) corEscolhida = corDe(packs.first { it.group == g }.id).toArgb()
                }
                if (!ehGrupo) SeletorCor(Color(corEscolhida)) { corEscolhida = it.toArgb() }
            }
        }
        verFigurinha?.let { nome ->
            val p = aberta
            if (p == null || nome !in p.stickers) verFigurinha = null
            else VerFigurinhaSalva(
                arquivo(p.id, nome), p.animated, som = p.soundOf(nome)?.let { arquivo(p.id, it) },
                podeMover = true,
                onMover = { moverFigurinha = nome; verFigurinha = null; folha = "mover" },
                onApagar = { apagarFigurinha = nome; verFigurinha = null },
                onFechar = { verFigurinha = null },
            )
        }
        apagarFigurinha?.let { nome ->
            DialogoCartela(
                titulo = "Apagar figurinha?", confirmar = "Apagar", perigo = true,
                onCancelar = { apagarFigurinha = null },
                onConfirmar = { abertaId?.let { vm.deleteSticker(it, nome) }; apagarFigurinha = null },
            )
        }
        if (descartarLista && temLista) {
            DialogoCartela(
                titulo = if (listaAnimadas.isEmpty()) "Descartar as ${lista.size} fotos?" else "Descartar as $totalLista figurinhas?", confirmar = "Descartar", cancelar = "Continuar", perigo = true,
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
