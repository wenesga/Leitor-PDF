package com.wenes.leitorpdf

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.FolderOpen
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

    var aba by rememberSaveable { mutableIntStateOf(0) }
    var buscando by rememberSaveable { mutableStateOf(false) }
    var busca by rememberSaveable { mutableStateOf("") }
    var menuOrdem by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { vm.atualizar() }
    val escopo = androidx.compose.runtime.rememberCoroutineScope()
    var renomear by remember { mutableStateOf<PdfItem?>(null) }

    val abrirArquivo = rememberLauncherForActivityResult(AbrirComEscrita()) { uri ->
        uri?.let { vm.abrir(it, persistir = true) }
    }
    val abrirPasta = rememberLauncherForActivityResult(PastaComEscrita()) { uri ->
        uri?.let {
            vm.adicionarPasta(it)
            aba = 2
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
                if (buscando) {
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
                    Text(
                        "PDF",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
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
                BotaoGrande("Pasta", Icons.Rounded.FolderOpen, VermelhoPasta, Modifier.weight(1f)) {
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
                        onClick = { aba = i },
                        label = {
                            Text(
                                nome,
                                maxLines = 1,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        },
                        modifier = Modifier.weight(1f).height(40.dp),
                        shape = RoundedCornerShape(14.dp),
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
                LazyColumn(Modifier.fillMaxSize()) {
                    items(filtrada, key = { it.uri }) { item ->
                        LinhaPdf(
                            item = item,
                            podeRemover = aba != 2,
                            onAbrir = { vm.abrirItem(item) },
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

    renomear?.let { alvo ->
        var novoNome by remember(alvo) { mutableStateOf(alvo.nome.removeSuffix(".pdf").removeSuffix(".PDF")) }
        fun confirmar() {
            val limpo = novoNome.trim().replace("/", "")
            if (limpo.isEmpty()) return
            renomear = null
            escopo.launch {
                try {
                    val novo = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        android.provider.DocumentsContract.renameDocument(ctx.contentResolver, Uri.parse(alvo.uri), "$limpo.pdf")
                    }
                    if (novo != null) {
                        vm.renomearItem(alvo.uri, novo, "$limpo.pdf")
                    } else {
                        android.widget.Toast.makeText(ctx, "Não foi possível renomear", android.widget.Toast.LENGTH_SHORT).show()
                    }
                } catch (e: Exception) {
                    android.widget.Toast.makeText(ctx, "Sem permissão para renomear este arquivo", android.widget.Toast.LENGTH_SHORT).show()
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
        color = cor,
        contentColor = Color.White,
        shape = RoundedCornerShape(20.dp),
        modifier = modifier.height(64.dp),
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(34.dp).background(Color.White.copy(alpha = 0.22f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) { Icon(icone, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp)) }
            Spacer(Modifier.width(12.dp))
            Text(texto, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

@Composable
private fun LinhaPdf(
    item: PdfItem,
    podeRemover: Boolean,
    onAbrir: () -> Unit,
    onFavorito: () -> Unit,
    onRemover: () -> Unit,
    onRenomear: () -> Unit,
    onCompartilhar: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    Column {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onAbrir).padding(start = 20.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(width = 40.dp, height = 48.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.background(Color(0xFFE53935), RoundedCornerShape(4.dp)).padding(horizontal = 5.dp, vertical = 2.dp)) {
                    Text("PDF", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    item.nome,
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    legenda(item),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Box {
                IconButton(onClick = { menu = true }) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "Menu", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text(if (item.favorito) "Desfavoritar" else "Favoritar") },
                        onClick = { menu = false; onFavorito() },
                    )
                    DropdownMenuItem(text = { Text("Compartilhar") }, onClick = { menu = false; onCompartilhar() })
                    DropdownMenuItem(text = { Text("Renomear") }, onClick = { menu = false; onRenomear() })
                    if (podeRemover) {
                        DropdownMenuItem(text = { Text("Remover") }, onClick = { menu = false; onRemover() })
                    }
                }
            }
        }
        HorizontalDivider(Modifier.padding(start = 76.dp, end = 20.dp), color = MaterialTheme.colorScheme.outlineVariant)
    }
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
