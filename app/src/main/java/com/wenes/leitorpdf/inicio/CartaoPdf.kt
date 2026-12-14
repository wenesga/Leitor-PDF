package com.wenes.leitorpdf.inicio

import com.wenes.leitorpdf.R
import com.wenes.leitorpdf.componentes.LocalAcento
import com.wenes.leitorpdf.dados.Miniaturas
import com.wenes.leitorpdf.dados.PdfItem
import com.wenes.leitorpdf.dados.descreverLocal
import com.wenes.leitorpdf.dados.ehNuvem
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// O cartão de um arquivo na lista: miniatura, nome, data, coração, cadeado e menu.

@Composable
@OptIn(ExperimentalFoundationApi::class)
internal fun CartaoPdf(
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
    val resultado by produceState<Pair<Bitmap?, Boolean>>(null to Miniaturas.lembraSenha(item.uri), item.uri, item.tamanho, item.data, Miniaturas.versao) {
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
                    painterResource(R.drawable.ic_launcher_monochrome), contentDescription = null,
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

/** Cor dos três pontinhos: escura sobre miniatura clara, clara sobre miniatura escura (olha o canto de cima à direita). */
private fun corSobre(b: Bitmap): Color {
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
