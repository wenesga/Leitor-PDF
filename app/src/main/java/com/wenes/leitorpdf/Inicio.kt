package com.wenes.leitorpdf

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.runtime.produceState
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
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

    LaunchedEffect(Unit) { vm.atualizar() }
    val escopo = androidx.compose.runtime.rememberCoroutineScope()
    var renomear by remember { mutableStateOf<PdfItem?>(null) }
    var selecionados by remember { mutableStateOf(setOf<String>()) }
    var confirmarRemocao by remember { mutableStateOf(false) }
    val emSelecao = selecionados.isNotEmpty()
    androidx.activity.compose.BackHandler(enabled = emSelecao) { selecionados = emptySet() }

    val abrirArquivo = rememberLauncherForActivityResult(AbrirVariosComEscrita()) { uris ->
        when {
            uris.isEmpty() -> {}
            uris.size == 1 -> vm.abrir(uris[0], persistir = true)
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
                vm.renomearItem(alvo.uri, novo, nomeNovo)
            } else {
                android.widget.Toast.makeText(ctx, "Não foi possível salvar", android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }
    val abrirPasta = rememberLauncherForActivityResult(PastaComEscrita()) { uri ->
        uri?.let {
            vm.adicionarPasta(it)
            vm.aba.value = 2
        }
    }

    val base = when (aba) {
        0 -> itens.filter { it.abertoEm > 0 }.sortedByDescending { it.abertoEm }
        1 -> itens.filter { it.favorito }
        else -> todos
    }
    val filtrada = base
        .filter { busca.isBlank() || it.nome.contains(busca, ignoreCase = true) }
        .let { l ->
            if (aba == 0) l else when (ordem) {
                1 -> l.sortedByDescending { if (it.data > 0) it.data else it.abertoEm }
                2 -> l.sortedByDescending { it.tamanho }
                else -> l.sortedBy { it.nome.lowercase() }
            }
        }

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
                        // Ícone do app: fundo + camada de frente (o ícone adaptativo não abre direto no Compose).
                        Box(
                            Modifier.size(30.dp).clip(RoundedCornerShape(8.dp))
                                .background(androidx.compose.ui.res.colorResource(R.color.icone_fundo)),
                        ) {
                            Image(
                                painter = androidx.compose.ui.res.painterResource(R.drawable.ic_launcher_foreground),
                                contentDescription = null,
                                modifier = Modifier.fillMaxSize().graphicsLayer(scaleX = 1.3f, scaleY = 1.3f),
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "Leitor PDF",
                            style = MaterialTheme.typography.titleLarge,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    IconButton(onClick = { buscando = true }) {
                        Icon(Icons.Rounded.Search, contentDescription = "Buscar", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Box {
                        IconButton(onClick = { menuOrdem = true }) {
                            Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "Ordenar", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        DropdownMenu(expanded = menuOrdem, onDismissRequest = { menuOrdem = false }) {
                            listOf("Nome", "Data", "Tamanho").forEachIndexed { i, r ->
                                DropdownMenuItem(
                                    text = { Text(r, color = if (i == ordem) acento else MaterialTheme.colorScheme.onSurface) },
                                    onClick = { vm.definirOrdem(i); menuOrdem = false },
                                )
                            }
                        }
                    }
                    IconButton(onClick = onAjustes) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Ajustes", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            // Botões grandes
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                BotaoGrande("Abrir", Icons.Rounded.FileOpen, MaterialTheme.colorScheme.primary, Modifier.weight(1f)) {
                    abrirArquivo.launch(arrayOf("application/pdf"))
                }
                BotaoGrande("Pasta", Icons.Rounded.FolderOpen, if (cfg?.destaque in listOf(1, 6, 7)) Color(0xFF0E9F6E) else VermelhoPasta, Modifier.weight(1f)) {
                    abrirPasta.launch(null)
                }
            }

            // Abas
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                abas.forEachIndexed { i, nome ->
                    FilterChip(
                        selected = aba == i,
                        onClick = { vm.aba.value = i },
                        label = {
                            Text(
                                nome,
                                maxLines = 1,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        },
                        modifier = Modifier.weight(1f).height(40.dp),
                        shape = RoundedCornerShape(50),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = Color.White,
                        ),
                    )
                }
            }

            if (filtrada.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.TopCenter) {
                    Text(
                        when {
                            busca.isNotBlank() -> "Nada encontrado"
                            aba == 0 -> "Nenhum PDF"
                            aba == 1 -> "Nenhum favorito"
                            else -> "Nenhum PDF"
                        },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                val colunas = if (LocalConfiguration.current.screenWidthDp >= 600) 3 else 2
                LazyVerticalGrid(
                    columns = GridCells.Fixed(colunas),
                    modifier = Modifier.fillMaxSize(),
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
                            onSelecionar = { selecionados = selecionados + item.uri },
                            onFavorito = { vm.alternarFavorito(item) },
                            onRemover = { vm.remover(item) },
                            onRenomear = { renomear = item },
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
            }
        }
    }

    if (confirmarRemocao) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirmarRemocao = false },
            title = { Text("Remover ${selecionados.size} da lista?") },
            text = { Text("Os arquivos continuam no aparelho.") },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    vm.removerVarios(selecionados)
                    selecionados = emptySet()
                    confirmarRemocao = false
                }) { Text("Remover", color = acento) }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { confirmarRemocao = false }) { Text("Cancelar", color = acento) }
            },
        )
    }

    renomear?.let { alvo ->
        var novoNome by remember(alvo) { mutableStateOf(alvo.nome.removeSuffix(".pdf").removeSuffix(".PDF")) }
        fun confirmar() {
            val limpo = novoNome.trim().replace("/", "")
            if (limpo.isEmpty()) return
            renomear = null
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
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { renomear = null },
            title = { Text("Renomear") },
            text = {
                androidx.compose.material3.OutlinedTextField(
                    value = novoNome,
                    onValueChange = { novoNome = it },
                    singleLine = true,
                )
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { confirmar() }) { Text("Renomear", color = acento) }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { renomear = null }) { Text("Cancelar", color = acento) }
            },
        )
    }
}

@Composable
private fun BotaoGrande(
    texto: String,
    icone: androidx.compose.ui.graphics.vector.ImageVector,
    cor: Color,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        color = Color.Transparent,
        contentColor = Color.White,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.height(54.dp),
    ) {
        Row(
            Modifier.fillMaxSize()
                .background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(cor, androidx.compose.ui.graphics.lerp(cor, Color.White, 0.16f))))
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(30.dp).background(Color.White.copy(alpha = 0.22f), RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center,
            ) { Icon(icone, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp)) }
            Spacer(Modifier.width(12.dp))
            Text(texto, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1)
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
    onCompartilhar: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    // Miniatura e "pede senha" saem juntas: o registro de senha só existe depois de tentar gerar a miniatura.
    val resultado by produceState<Pair<android.graphics.Bitmap?, Boolean>>(null to false, item.uri, item.tamanho, item.data) {
        value = withContext(Dispatchers.IO) {
            val b = Miniaturas.obter(ctx, item.uri)
            b to (b == null && Miniaturas.protegido(ctx, item.uri))
        }
    }
    val miniatura = resultado.first
    // PDF com senha não tem miniatura: o cartão mostra um cadeado no canto.
    val protegido = resultado.second
    val claro = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val forma = RoundedCornerShape(14.dp)
    Column(
        Modifier.fillMaxWidth()
            // Claro: sombra leve. Escuro: sombra some no fundo, então borda fina.
            .then(
                if (claro) Modifier.shadow(3.dp, forma)
                else Modifier.border(1.dp, Color.White.copy(alpha = 0.10f), forma)
            )
            .then(if (selecionado) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, forma) else Modifier)
            .clip(forma)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .combinedClickable(onClick = onAbrir, onLongClick = onSelecionar)
            .padding(8.dp),
    ) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(0.78f)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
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
                Box(Modifier.background(Color(0xFFE53935), RoundedCornerShape(4.dp)).padding(horizontal = 8.dp, vertical = 3.dp)) {
                    Text("PDF", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }
            if (protegido && !selecionado) {
                Icon(
                    Icons.Rounded.Lock,
                    contentDescription = "Protegido por senha",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.TopStart).padding(6.dp)
                        .background(MaterialTheme.colorScheme.surfaceContainer, androidx.compose.foundation.shape.CircleShape)
                        .padding(5.dp).size(16.dp),
                )
            }
            if (selecionado) {
                Icon(
                    Icons.Rounded.CheckCircle,
                    contentDescription = "Selecionado",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.align(Alignment.TopStart).padding(4.dp).size(28.dp)
                        .background(Color.White, RoundedCornerShape(50)),
                )
            }
            Box(Modifier.align(Alignment.BottomEnd).padding(4.dp)) {
                IconButton(
                    onClick = { menu = true },
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "Menu", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Compartilhar") }, onClick = { menu = false; onCompartilhar() })
                    DropdownMenuItem(text = { Text("Renomear") }, onClick = { menu = false; onRenomear() })
                    DropdownMenuItem(text = { Text("Remover") }, onClick = { menu = false; onRemover() })
                }
            }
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
                Text(
                    dataDoItem(item),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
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
