package com.wenes.leitorpdf

import androidx.compose.material.icons.automirrored.rounded.NoteAdd
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.runtime.produceState
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.max
import kotlin.math.min
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.text.SimpleDateFormat
import kotlinx.coroutines.launch
import java.util.Date
import java.util.Locale

private val abas = listOf("Recentes", "Favoritos", "Todos")

private const val FLAGS_ACESSO = Intent.FLAG_GRANT_READ_URI_PERMISSION or
    Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION

/** Escolher arquivo pedindo também escrita, para poder renomear depois. */
class AbrirComEscrita : ActivityResultContracts.OpenDocument() {
    override fun createIntent(context: android.content.Context, input: Array<String>): Intent =
        super.createIntent(context, input).addFlags(FLAGS_ACESSO)
}

/** Escolher vários arquivos pedindo também escrita. */
class AbrirVariosComEscrita : ActivityResultContracts.OpenMultipleDocuments() {
    override fun createIntent(context: android.content.Context, input: Array<String>): Intent =
        super.createIntent(context, input).addFlags(FLAGS_ACESSO)
}

/** Escolher pasta pedindo também escrita. */
class PastaComEscrita : ActivityResultContracts.OpenDocumentTree() {
    override fun createIntent(context: android.content.Context, input: Uri?): Intent =
        super.createIntent(context, input).addFlags(FLAGS_ACESSO)
}

@Composable
fun Inicio(vm: MainViewModel, onAjustes: () -> Unit) {
    val ctx = LocalContext.current
    val cfg by vm.config.collectAsStateWithLifecycle()
    val itens by vm.itens.collectAsStateWithLifecycle()
    val todos by vm.todos.collectAsStateWithLifecycle()
    val acento = LocalAcento.current
    val ordem = cfg?.ordem ?: 0

    val aba by vm.aba.collectAsStateWithLifecycle()
    var buscando by rememberSaveable { mutableStateOf(false) }
    var busca by rememberSaveable { mutableStateOf("") }
    var menuOrdem by remember { mutableStateOf(false) }

    // Relê as pastas ao abrir e sempre que o app volta para a frente (arquivo novo aparece sem refazer a pasta).
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) { vm.atualizar() }
    val escopo = androidx.compose.runtime.rememberCoroutineScope()
    var renomear by remember { mutableStateOf<PdfItem?>(null) }
    var removerUm by remember { mutableStateOf<PdfItem?>(null) }
    var selecionados by remember { mutableStateOf(setOf<String>()) }
    var confirmarRemocao by remember { mutableStateOf(false) }
    val emSelecao = selecionados.isNotEmpty()
    androidx.activity.compose.BackHandler(enabled = emSelecao) { selecionados = emptySet() }

    val abrirArquivo = rememberLauncherForActivityResult(AbrirVariosComEscrita()) { uris ->
        when {
            uris.isEmpty() -> {}
            uris.size == 1 -> vm.abrirEscolhido(uris[0])
            else -> {
                vm.adicionarVarios(uris)
                vm.aba.value = 0
            }
        }
    }
    // Sem permissão de escrita no original: guarda uma cópia com o novo nome na pasta do app, em Documentos.
    fun copiarParaApp(alvo: PdfItem, nomeNovo: String) {
        escopo.launch {
            val novo = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                copiarParaPastaDoApp(ctx, Uri.parse(alvo.uri), nomeNovo)
            }
            if (novo != null) {
                android.widget.Toast.makeText(ctx, "Salvo em Documentos/Leitor PDF", android.widget.Toast.LENGTH_SHORT).show()
                vm.juntar(novo)
            } else {
                android.widget.Toast.makeText(ctx, "Não foi possível salvar", android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }
    // Escanear: o ML Kit abre a câmera, corta e devolve um PDF; guardamos em Documentos/Leitor PDF e abrimos.
    val escanear = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { r ->
        if (r.resultCode == android.app.Activity.RESULT_OK) {
            val pdf = com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult.fromActivityResultIntent(r.data)?.pdf?.uri
            if (pdf != null) escopo.launch {
                val nome = "Scan " + SimpleDateFormat("dd-MM HH'h'mm", Locale.US).format(Date()) + ".pdf"
                val novo = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { copiarParaPastaDoApp(ctx, pdf, nome) }
                if (novo != null) vm.abrir(novo, persistir = false)
                else android.widget.Toast.makeText(ctx, "Não foi possível salvar", android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }
    // Novo PDF: uma folha em branco, que abre já com o lápis.
    var nomeNovo by remember { mutableStateOf<String?>(null) }
    nomeNovo?.let { inicial ->
        var texto by remember { mutableStateOf(inicial) }
        CaixaDialogo(
            "Novo PDF", onFechar = { nomeNovo = null }, textoAcao = "Adicionar",
            onAcao = {
                val nome = texto.trim().replace(Regex("[\\\\/:*?\"<>|]"), "-").ifBlank { inicial }
                escopo.launch {
                    val novo = withContext(Dispatchers.IO) { criarPdfEmBranco(ctx, nome) }
                    if (novo != null) {
                        vm.desenhar.value = novo.toString()
                        vm.abrir(novo, persistir = false)
                    } else {
                        android.widget.Toast.makeText(ctx, "Não foi possível salvar", android.widget.Toast.LENGTH_SHORT).show()
                    }
                }
            },
        ) {
            CampoNativo(texto) { texto = it }
        }
    }
    fun iniciarScan() {
        var a: android.content.Context = ctx
        while (a is android.content.ContextWrapper && a !is android.app.Activity) a = a.baseContext
        val atividade = a as? android.app.Activity ?: return
        val opcoes = com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions.Builder()
            .setGalleryImportAllowed(true)
            .setPageLimit(30)
            .setResultFormats(com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions.RESULT_FORMAT_PDF)
            .setScannerMode(com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions.SCANNER_MODE_FULL)
            .build()
        com.google.mlkit.vision.documentscanner.GmsDocumentScanning.getClient(opcoes)
            .getStartScanIntent(atividade)
            .addOnSuccessListener { escanear.launch(androidx.activity.result.IntentSenderRequest.Builder(it).build()) }
            .addOnFailureListener {
                android.widget.Toast.makeText(ctx, "Escanear indisponível neste aparelho", android.widget.Toast.LENGTH_SHORT).show()
            }
    }
    val abrirPasta = rememberLauncherForActivityResult(PastaComEscrita()) { uri ->
        uri?.let {
            vm.adicionarPasta(it)
            vm.aba.value = 2
        }
    }

    fun listaDaAba(i: Int): List<PdfItem> {
        val base = when (i) {
            0 -> itens.filter { it.abertoEm > 0 }.sortedByDescending { it.abertoEm }
            1 -> itens.filter { it.favorito }
            else -> todos
        }
        return base
            .filter { busca.isBlank() || it.nome.contains(busca, ignoreCase = true) }
            .let { l ->
                if (i == 0) l else when (ordem) {
                    1 -> l.sortedByDescending { if (it.data > 0) it.data else it.abertoEm }
                    2 -> l.sortedByDescending { it.tamanho }
                    else -> l.sortedBy { it.nome.lowercase() }
                }
            }
    }

    // Deslizar para o lado troca de aba; o toque nas pílulas e o deslize andam juntos.
    val pager = androidx.compose.foundation.pager.rememberPagerState(initialPage = aba) { abas.size }
    LaunchedEffect(aba) { if (pager.currentPage != aba) pager.animateScrollToPage(aba) }
    LaunchedEffect(pager) {
        androidx.compose.runtime.snapshotFlow { pager.settledPage }.collect { if (it != vm.aba.value) vm.aba.value = it }
    }
    var propriedades by remember { mutableStateOf<PdfItem?>(null) }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { pad ->
        Column(Modifier.fillMaxSize().padding(pad)) {
            // Topo
            Row(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp).height(64.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (emSelecao) {
                    IconButton(onClick = { selecionados = emptySet() }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Cancelar", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(
                        "${selecionados.size}",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { selecionados = listaDaAba(aba).map { it.uri }.toSet() }) {
                        Icon(Icons.Rounded.SelectAll, contentDescription = "Selecionar tudo", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = {
                        val marcados = listaDaAba(aba).filter { it.uri in selecionados }
                        selecionados = emptySet()
                        escopo.launch {
                            val texto = withContext(Dispatchers.IO) {
                                var salvos = 0
                                var falhas = 0
                                marcados.forEach { item ->
                                    val origem = Uri.parse(item.uri)
                                    if (jaNaPastaDestino(ctx, origem) || jaEstaEmDownload(ctx, origem, item.nome)) return@forEach
                                    if (salvarEmDownload(ctx, origem, item.nome)) salvos++ else falhas++
                                }
                                when {
                                    falhas > 0 -> "Não foi possível salvar $falhas"
                                    salvos == 0 -> "Já foi salvo"
                                    salvos == 1 -> "1 salvo em Download"
                                    else -> "$salvos salvos em Download"
                                }
                            }
                            android.widget.Toast.makeText(ctx, texto, android.widget.Toast.LENGTH_SHORT).show()
                        }
                    }) {
                        Icon(Icons.Rounded.Download, contentDescription = "Download", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { confirmarRemocao = true }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Remover", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else if (buscando) {
                    TextField(
                        value = busca,
                        onValueChange = { busca = it },
                        placeholder = { Text("Buscar") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions.Default,
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                        ),
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { buscando = false; busca = "" }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Fechar", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        IconeDoApp()
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "Leitor PDF",
                            style = MaterialTheme.typography.titleLarge,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    IconButton(onClick = { nomeNovo = "Nota " + SimpleDateFormat("dd-MM HH'h'mm", Locale.US).format(Date()) }) {
                        Icon(Icons.AutoMirrored.Rounded.NoteAdd, contentDescription = "Novo PDF", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { buscando = true }) {
                        Icon(Icons.Rounded.Search, contentDescription = "Buscar", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Box {
                        IconButton(onClick = { menuOrdem = true }) {
                            Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "Ordenar", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        DropdownMenu(expanded = menuOrdem, onDismissRequest = { menuOrdem = false }, shape = RoundedCornerShape(16.dp), containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                            listOf("Nome", "Data", "Tamanho").forEachIndexed { i, r ->
                                DropdownMenuItem(
                                    text = { Text(r, color = if (i == ordem) acento else MaterialTheme.colorScheme.onSurface) },
                                    onClick = { vm.definirOrdem(i); menuOrdem = false },
                                )
                            }
                        }
                    }
                    IconButton(onClick = onAjustes) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Configurações", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            // Ações: botões (padrão) ou cartões quadrados, conforme a escolha em Configurações
            val corAbrir = if (LocalSuave.current) LocalAcento.current else MaterialTheme.colorScheme.primary
            val corPasta = if (cfg?.destaque in listOf(1, 6)) Color(0xFF0E9F6E) else VermelhoPasta
            if ((cfg?.acoes ?: 0) >= 1) {
                val escuro = LocalEscuro.current
                val estilo = cfg?.acoes ?: 1
                val colorido = estilo == 2
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CartaoAcao("Abrir", R.drawable.acao_abrir, corAbrir, estilo, Modifier.weight(1f)) {
                        abrirArquivo.launch(arrayOf("application/pdf"))
                    }
                    CartaoAcao("Pasta", R.drawable.acao_pasta, corPasta, estilo, Modifier.weight(1f)) {
                        abrirPasta.launch(null)
                    }
                    CartaoAcao("Escanear", R.drawable.acao_escanear, if (escuro && (!colorido || LocalSuave.current)) Color(0xFFB4B7BD) else Color(0xFF44484F), estilo, Modifier.weight(1f)) {
                        iniciarScan()
                    }
                }
            } else {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    BotaoGrande("Abrir", R.drawable.acao_abrir, corAbrir, Modifier.weight(1f)) {
                        abrirArquivo.launch(arrayOf("application/pdf"))
                    }
                    BotaoGrande("Pasta", R.drawable.acao_pasta, corPasta, Modifier.weight(1f)) {
                        abrirPasta.launch(null)
                    }
                    BotaoGrande("Escanear", R.drawable.acao_escanear, if (LocalEscuro.current && LocalSuave.current) Color(0xFFB4B7BD) else Color(0xFF44484F), Modifier.weight(1f)) {
                        iniciarScan()
                    }
                }
            }

            // Abas
            // O indicador segue o dedo: posição contínua do pager (página + fração do arrasto).
            Segmentado(
                abas, pager.targetPage, Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                posicao = { pager.currentPage + pager.currentPageOffsetFraction }, compacto = true,
            ) { vm.aba.value = it }

            androidx.compose.foundation.pager.HorizontalPager(
                state = pager,
                modifier = Modifier.fillMaxSize(),
                userScrollEnabled = !emSelecao,
            ) { pagina ->
            val filtrada = listaDaAba(pagina)
            val atualizando by vm.atualizando.collectAsStateWithLifecycle()
            androidx.compose.material3.pulltorefresh.PullToRefreshBox(
                isRefreshing = atualizando,
                onRefresh = { vm.recarregar() },
                modifier = Modifier.fillMaxSize(),
            ) {
            if (filtrada.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.TopCenter) {
                    Text(
                        when {
                            busca.isNotBlank() -> "Nada encontrado"
                            pagina == 1 -> "Nenhum favorito"
                            else -> "Nenhum PDF"
                        },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                val colunas = if (LocalConfiguration.current.screenWidthDp >= 600) 3 else 2
                val gradeEstado = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
                Box(Modifier.fillMaxSize()) {
                LazyVerticalGrid(
                    state = gradeEstado,
                    columns = GridCells.Fixed(colunas),
                    modifier = Modifier.fillMaxSize().pointerInput(filtrada) {
                        // Segurar e arrastar marca em faixa; já em seleção, arrastar também marca (ou desmarca).
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            fun indiceEm(p: Offset): Int? = gradeEstado.layoutInfo.visibleItemsInfo.firstOrNull {
                                p.x >= it.offset.x && p.x < it.offset.x + it.size.width &&
                                    p.y >= it.offset.y && p.y < it.offset.y + it.size.height
                            }?.index
                            val inicio = indiceEm(down.position) ?: return@awaitEachGesture
                            // Lido no toque, antes de o cartão reagir ao segurar: senão o item já marcado por ele seria desmarcado aqui.
                            val base = selecionados
                            // Começando num item já marcado, a faixa desmarca.
                            val adicionar = filtrada[inicio].uri !in base
                            // Só segurar marca em faixa. Arrastar sem segurar passa direto e rola a página.
                            val pressao = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                                while (true) {
                                    val ev = awaitPointerEvent(PointerEventPass.Initial)
                                    val c = ev.changes.firstOrNull { it.id == down.id } ?: return@withTimeoutOrNull false
                                    if (!c.pressed || (c.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                                        return@withTimeoutOrNull false
                                    }
                                }
                                @Suppress("UNREACHABLE_CODE")
                                true
                            }
                            if (pressao != null) return@awaitEachGesture
                            var arrastando = true
                            selecionados = if (adicionar) base + filtrada[inicio].uri else base - filtrada[inicio].uri
                            var ultimo = inicio
                            val borda = 72.dp.toPx()
                            while (true) {
                                val ev = awaitPointerEvent(PointerEventPass.Initial)
                                val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                                if (!c.pressed) {
                                    if (arrastando) c.consume()
                                    break
                                }
                                if (!arrastando && (c.position - down.position).getDistance() > viewConfiguration.touchSlop) arrastando = true
                                if (!arrastando) continue
                                c.consume()
                                val idx = indiceEm(c.position) ?: ultimo
                                ultimo = idx
                                val faixa = filtrada.subList(min(inicio, idx), max(inicio, idx) + 1).map { it.uri }.toSet()
                                selecionados = if (adicionar) base + faixa else base - faixa
                                // Perto da borda, a tela rola sozinha.
                                when {
                                    c.position.y < borda -> gradeEstado.dispatchRawDelta(-24f)
                                    c.position.y > size.height - borda -> gradeEstado.dispatchRawDelta(24f)
                                }
                            }
                        }
                    },
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(filtrada, key = { it.uri }) { item ->
                        CartaoPdf(
                            item = item,
                            selecionado = item.uri in selecionados,
                            onAbrir = {
                                if (emSelecao) selecionados = if (item.uri in selecionados) selecionados - item.uri else selecionados + item.uri
                                else vm.abrirItem(item)
                            },
                            // Já em seleção, quem trata o segurar é o gesto da grade (marca ou desmarca em faixa).
                            onSelecionar = { if (!emSelecao) selecionados = selecionados + item.uri },
                            onFavorito = { vm.alternarFavorito(item) },
                            onRemover = { removerUm = item },
                            onRenomear = { renomear = item },
                            onPropriedades = { propriedades = item },
                            onSalvarDownload = {
                                escopo.launch {
                                    val texto = withContext(Dispatchers.IO) {
                                        val origem = Uri.parse(item.uri)
                                        when {
                                            jaEstaEmDownload(ctx, origem, item.nome) -> "Já foi salvo"
                                            salvarEmDownload(ctx, origem, item.nome) -> "Salvo em Download"
                                            else -> "Não foi possível salvar"
                                        }
                                    }
                                    android.widget.Toast.makeText(ctx, texto, android.widget.Toast.LENGTH_SHORT).show()
                                }
                            },
                            onCompartilhar = {
                                val envio = Intent(Intent.ACTION_SEND).apply {
                                    type = "application/pdf"
                                    putExtra(Intent.EXTRA_STREAM, Uri.parse(item.uri))
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                ctx.startActivity(Intent.createChooser(envio, null))
                            },
                        )
                    }
                }
                BarraRolagem(gradeEstado, colunas, Modifier.align(Alignment.TopEnd))
                }
            }
            }
            }
        }
    }

    propriedades?.let { alvo -> CaixaPropriedades(alvo) { propriedades = null } }

    removerUm?.let { alvo ->
        CaixaDialogo(
            titulo = "Remover?",
            onFechar = { removerUm = null },
            textoAcao = "Remover",
            onAcao = { vm.remover(alvo) },
        )
    }

    if (confirmarRemocao) {
        CaixaDialogo(
            titulo = if (selecionados.size == 1) "Remover?" else "Remover ${selecionados.size}?",
            onFechar = { confirmarRemocao = false },
            textoAcao = "Remover",
            destrutivo = true,
            onAcao = {
                vm.removerVarios(selecionados)
                selecionados = emptySet()
            },
        )
    }

    renomear?.let { alvo ->
        var novoNome by remember(alvo) { mutableStateOf(alvo.nome.removeSuffix(".pdf").removeSuffix(".PDF")) }
        fun confirmar() {
            val limpo = novoNome.trim().replace("/", "")
            if (limpo.isEmpty()) return
            // Arquivo da nuvem não é renomeado lá: vira uma cópia com o nome novo.
            if (ehNuvem(Uri.parse(alvo.uri))) { copiarParaApp(alvo, "$limpo.pdf"); return }
            escopo.launch {
                try {
                    val novo = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        renomearArquivo(ctx, Uri.parse(alvo.uri), "$limpo.pdf")
                    }
                    if (novo != null) {
                        vm.renomearItem(alvo.uri, novo, "$limpo.pdf")
                    } else {
                        copiarParaApp(alvo, "$limpo.pdf")
                    }
                } catch (e: Exception) {
                    copiarParaApp(alvo, "$limpo.pdf")
                }
            }
        }
        CaixaDialogo(
            titulo = "Renomear",
            onFechar = { renomear = null },
            textoAcao = "OK",
            onAcao = { confirmar() },
        ) {
            if (ehNuvem(Uri.parse(alvo.uri))) AvisoNuvem()
            CampoNativo(novoNome) { novoNome = it }
        }
    }
}

/** Linha da caixa Renomear para arquivo que está na nuvem. */
@Composable
fun AvisoNuvem() = Text(
    "Arquivo da nuvem: será criada uma cópia",
    textAlign = TextAlign.Center,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
)

/** Puxador de rolagem da lista: aparece ao rolar, some depois de parar e pode ser arrastado. */
@Composable
private fun BarraRolagem(
    estado: androidx.compose.foundation.lazy.grid.LazyGridState,
    colunas: Int,
    modifier: Modifier,
) {
    val escopo = androidx.compose.runtime.rememberCoroutineScope()
    var arrastando by remember { mutableStateOf(false) }
    var visivel by remember { mutableStateOf(false) }
    val rolavel by remember(estado) {
        androidx.compose.runtime.derivedStateOf { estado.canScrollForward || estado.canScrollBackward }
    }
    LaunchedEffect(estado.isScrollInProgress, arrastando) {
        if (estado.isScrollInProgress || arrastando) visivel = true
        else {
            kotlinx.coroutines.delay(1200)
            visivel = false
        }
    }
    // Quantas linhas ainda dá para rolar, e onde a lista está (em linhas, com a fração da primeira).
    fun linhas(): Float {
        val info = estado.layoutInfo
        val alturaLinha = info.visibleItemsInfo.firstOrNull()?.size?.height?.plus(info.mainAxisItemSpacing) ?: return 1f
        val total = (info.totalItemsCount + colunas - 1) / colunas
        return (total - info.viewportSize.height.toFloat() / alturaLinha).coerceAtLeast(0.01f)
    }
    val posicao by remember(estado, colunas) {
        androidx.compose.runtime.derivedStateOf {
            val altura = estado.layoutInfo.visibleItemsInfo.firstOrNull()?.size?.height ?: 1
            val linha = estado.firstVisibleItemIndex / colunas + estado.firstVisibleItemScrollOffset / altura.toFloat()
            if (!estado.canScrollForward) 1f else (linha / linhas()).coerceIn(0f, 1f)
        }
    }
    androidx.compose.animation.AnimatedVisibility(
        visible = visivel && rolavel,
        modifier = modifier,
        enter = androidx.compose.animation.fadeIn(),
        exit = androidx.compose.animation.fadeOut(),
    ) {
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize().wrapContentSize(Alignment.TopEnd)) {
            val densidade = androidx.compose.ui.platform.LocalDensity.current
            val alca = 56.dp
            val curso = with(densidade) { (maxHeight - alca).toPx() }.coerceAtLeast(1f)
            var y by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
            Box(
                Modifier
                    .offset { androidx.compose.ui.unit.IntOffset(0, ((if (arrastando) y else posicao * curso)).toInt()) }
                    .size(width = 24.dp, height = alca)
                    .pointerInput(curso, colunas) {
                        detectVerticalDragGestures(
                            onDragStart = { y = posicao * curso; arrastando = true },
                            onDragEnd = { arrastando = false },
                            onDragCancel = { arrastando = false },
                        ) { toque, delta ->
                            toque.consume()
                            y = (y + delta).coerceIn(0f, curso)
                            val alvo = y / curso * linhas()
                            val linha = alvo.toInt()
                            val altura = estado.layoutInfo.visibleItemsInfo.firstOrNull()?.size?.height ?: 0
                            escopo.launch { estado.scrollToItem(linha * colunas, ((alvo - linha) * altura).toInt()) }
                        }
                    },
                contentAlignment = Alignment.CenterEnd,
            ) {
                Box(
                    Modifier.padding(end = 4.dp).size(width = 6.dp, height = alca)
                        .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(3.dp)),
                )
            }
        }
    }
}

/**
 * Cartão quadrado de ação. Neutro: fundo do cartão e ícone colorido. Colorido: fundo chapado na cor da ação e ícone branco.
 * Suave: tom claro da cor no fundo (escuro no tema escuro) e ícone num tom forte, como o tonal do Material 3.
 */
@Composable
private fun CartaoAcao(
    texto: String,
    desenho: Int,
    cor: Color,
    estilo: Int,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val claro = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val forma = RoundedCornerShape(16.dp)
    val colorido = estilo == 2
    val leve = if (colorido && LocalSuave.current) tonal(cor, !claro) else null
    val fundo = leve?.first ?: if (colorido) cor else MaterialTheme.colorScheme.surfaceContainerHigh
    val tinta = leve?.second ?: if (colorido) Color.White else cor
    // Tablet: quadrado ficaria gigante. Vira um cartão baixo, com o ícone ao lado do nome.
    val largo = LocalConfiguration.current.screenWidthDp >= 600
    val base = (if (largo) modifier.height(96.dp) else modifier.aspectRatio(1f))
        .then(
            if (claro || colorido) Modifier.shadow(3.dp, forma)
            else Modifier.border(1.dp, Color.White.copy(alpha = 0.10f), forma)
        )
        .clip(forma)
        .background(fundo)
        .clickable(onClick = onClick)
    val icone: @Composable () -> Unit = {
        androidx.compose.foundation.Image(
            androidx.compose.ui.res.painterResource(desenho), contentDescription = null,
            modifier = Modifier.size(if (largo) 56.dp else 44.dp),
            colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(tinta),
        )
    }
    val nome: @Composable () -> Unit = {
        Text(
            texto, color = if (estilo == 1) MaterialTheme.colorScheme.onSurface else tinta,
            fontSize = if (largo) 18.sp else 12.sp, fontWeight = if (colorido) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = if (largo) Modifier.padding(start = 12.dp) else Modifier.padding(top = 4.dp, start = 4.dp, end = 4.dp),
        )
    }
    if (largo) {
        Row(base, horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) { icone(); nome() }
    } else {
        Column(base, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) { icone(); nome() }
    }
}

@Composable
private fun BotaoGrande(
    texto: String,
    desenho: Int,
    cor: Color,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val leve = if (LocalSuave.current) tonal(cor, MaterialTheme.colorScheme.background.luminance() <= 0.5f) else null
    val tinta = leve?.second ?: Color.White
    val cores = leve?.let { listOf(it.first, it.first) } ?: listOf(cor, androidx.compose.ui.graphics.lerp(cor, Color.White, 0.16f))
    Surface(
        onClick = onClick,
        color = Color.Transparent,
        contentColor = tinta,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier.height(48.dp),
    ) {
        // Três botões na linha: ícone ao lado do nome, com fonte um pouco menor para o nome caber inteiro.
        Row(
            Modifier.fillMaxSize()
                .background(androidx.compose.ui.graphics.Brush.horizontalGradient(cores))
                .padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(androidx.compose.ui.res.painterResource(desenho), contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(3.dp))
            Text(texto, color = tinta, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
private fun CartaoPdf(
    item: PdfItem,
    selecionado: Boolean,
    onSelecionar: () -> Unit,
    onAbrir: () -> Unit,
    onFavorito: () -> Unit,
    onRemover: () -> Unit,
    onRenomear: () -> Unit,
    onPropriedades: () -> Unit,
    onCompartilhar: () -> Unit,
    onSalvarDownload: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    // Miniatura e "pede senha" saem juntas: o registro de senha só existe depois de tentar gerar a miniatura.
    val resultado by produceState<Pair<android.graphics.Bitmap?, Boolean>>(null to Miniaturas.lembraSenha(item.uri), item.uri, item.tamanho, item.data, Miniaturas.versao) {
        // O cadeado sai antes da miniatura, que pode demorar (nuvem).
        val senha = withContext(Dispatchers.IO) { Miniaturas.protegido(ctx, item.uri) }
        value = value.first to senha
        value = withContext(Dispatchers.IO) {
            val b = Miniaturas.obter(ctx, item.uri)
            b to (b == null && Miniaturas.protegido(ctx, item.uri))
        }
    }
    val miniatura = resultado.first
    // PDF com senha não tem miniatura: o cartão mostra um cadeado no canto.
    val protegido = resultado.second
    val claro = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val forma = RoundedCornerShape(16.dp)
    Column(
        Modifier.fillMaxWidth()
            // Claro: sombra leve. Escuro: sombra some no fundo, então borda fina.
            .then(
                if (claro) Modifier.shadow(3.dp, forma)
                else Modifier.border(1.dp, Color.White.copy(alpha = 0.10f), forma)
            )
            .then(if (selecionado) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, forma) else Modifier)
            .clip(forma)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .combinedClickable(onClick = onAbrir, onLongClick = onSelecionar)
            .padding(8.dp),
    ) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(0.78f)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center,
        ) {
            val m = miniatura
            val proporcao = if (m != null) m.width.toFloat() / m.height else 0.78f
            // Caixa do tamanho exato da página: coração e menu ficam dentro dela, não na área cinza.
            Box(Modifier.fillMaxSize().wrapContentSize(Alignment.Center).aspectRatio(proporcao), contentAlignment = Alignment.Center) {
            if (m != null) {
                Image(
                    bitmap = m.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    androidx.compose.ui.res.painterResource(R.drawable.ic_launcher_monochrome), contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f), modifier = Modifier.size(96.dp),
                )
            }
            }
            // Menu: sempre na posição de uma folha A4 (canto de cima à direita), qualquer que seja o formato.
            // Se a miniatura cobre esse canto (retrato), a cor segue o fundo dela; senão (slide), segue o tema.
            val corPontos = remember(m) {
                if (m != null && m.width.toFloat() / m.height <= 0.8f) corSobre(m) else null
            } ?: MaterialTheme.colorScheme.onSurfaceVariant
            Box(Modifier.fillMaxSize().wrapContentSize(Alignment.Center).aspectRatio(0.707f)) {
            Box(Modifier.align(Alignment.TopEnd).offset(x = 9.dp, y = (-5).dp)) {
                IconButton(onClick = { menu = true }, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "Menu", tint = corPontos.copy(alpha = 0.55f), modifier = Modifier.size(20.dp))
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, shape = RoundedCornerShape(16.dp), containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                    DropdownMenuItem(text = { Text("Compartilhar") }, onClick = { menu = false; onCompartilhar() })
                    if (remember(item.uri) { descreverLocal(ctx, Uri.parse(item.uri)) } != "Download") {
                        DropdownMenuItem(text = { Text("Download") }, onClick = { menu = false; onSalvarDownload() })
                    }
                    DropdownMenuItem(text = { Text("Renomear") }, onClick = { menu = false; onRenomear() })
                    DropdownMenuItem(text = { Text("Propriedades") }, onClick = { menu = false; onPropriedades() })
                    DropdownMenuItem(text = { Text("Remover") }, onClick = { menu = false; onRemover() })
                }
            }
            }
            // Bolinha de seleção: sempre no mesmo canto do cartão, qualquer que seja o formato da página (A4 como base).
            if (selecionado) {
                Icon(
                    Icons.Rounded.CheckCircle,
                    contentDescription = "Selecionado",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.align(Alignment.TopStart).padding(start = 12.dp, top = 4.dp).size(28.dp)
                        .background(Color.White, RoundedCornerShape(50)),
                )
            }
            // Canto do cartão: cadeado à esquerda e menu à direita, sem mudar o tamanho.
            if (protegido && !selecionado) {
                Icon(
                    Icons.Rounded.Lock,
                    contentDescription = "Protegido por senha",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.TopStart).padding(2.dp).size(18.dp),
                )
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(start = 4.dp, top = 6.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    item.nome,
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (remember(item.uri) { ehNuvem(Uri.parse(item.uri)) }) Icon(
                        Icons.Rounded.Cloud,
                        contentDescription = "Arquivo da nuvem",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = 4.dp).size(14.dp),
                    )
                    Text(
                        dataDoItem(item),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            IconButton(onClick = onFavorito, modifier = Modifier.size(32.dp)) {
                Icon(
                    if (item.favorito) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = "Favoritar",
                    tint = if (item.favorito) LocalAcento.current else if (MaterialTheme.colorScheme.background.luminance() > 0.5f) Color(0xFF4A4A4A) else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}


private fun dataDoItem(item: PdfItem): String {
    val data = if (item.data > 0) item.data else item.abertoEm
    return if (data > 0) SimpleDateFormat("dd/MM/yyyy", Locale("pt", "BR")).format(Date(data)) else ""
}

private fun legenda(item: PdfItem): String {
    val data = if (item.data > 0) item.data else item.abertoEm
    val partes = mutableListOf<String>()
    if (item.tamanho > 0) partes += tamanhoLegivel(item.tamanho)
    if (data > 0) partes += SimpleDateFormat("dd/MM/yyyy", Locale("pt", "BR")).format(Date(data))
    return partes.joinToString(" · ")
}

fun tamanhoLegivel(b: Long): String = when {
    b >= 1_048_576 -> String.format(Locale("pt", "BR"), "%.1f MB", b / 1_048_576.0)
    else -> "${maxOf(1, b / 1024)} KB"
}

/** Cor dos três pontinhos: escura sobre miniatura clara, clara sobre miniatura escura (olha o canto de cima à direita). */
private fun corSobre(b: android.graphics.Bitmap): Color {
    var soma = 0f
    var n = 0
    for (i in 0 until 6) for (j in 0 until 6) {
        val x = (b.width * (0.80f + 0.18f * i / 5f)).toInt().coerceIn(0, b.width - 1)
        val y = (b.height * (0.02f + 0.12f * j / 5f)).toInt().coerceIn(0, b.height - 1)
        val p = b.getPixel(x, y)
        soma += 0.299f * android.graphics.Color.red(p) + 0.587f * android.graphics.Color.green(p) + 0.114f * android.graphics.Color.blue(p)
        n++
    }
    return if (soma / n > 140f) Color(0xFF3C4043) else Color(0xFFE8EAED)
}

/** O desenho do ícone do app, sem o fundo (a camada de frente tem margem, por isso a escala). */
@Composable
private fun IconeDoApp() {
    Image(
        painter = androidx.compose.ui.res.painterResource(R.drawable.ic_launcher_foreground),
        contentDescription = null,
        modifier = Modifier.size(36.dp).graphicsLayer(scaleX = 1.4f, scaleY = 1.4f),
    )
}
