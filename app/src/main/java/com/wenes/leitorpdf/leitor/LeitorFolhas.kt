@file:SuppressLint("NewApi")
@file:OptIn(ExperimentalPdfApi::class, ExperimentalMaterial3Api::class)

package com.wenes.leitorpdf

import com.wenes.leitorpdf.componentes.FolhaDeBaixo
import com.wenes.leitorpdf.componentes.LocalAcento
import com.wenes.leitorpdf.componentes.PainelLateral
import com.wenes.leitorpdf.dados.descreverLocal
import com.wenes.leitorpdf.dados.imprimirPdf
import com.wenes.leitorpdf.dados.jaEstaEmDownload
import com.wenes.leitorpdf.dados.salvarEmDownload
import com.wenes.leitorpdf.dados.tamanhoLegivel
import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.BookmarkRemove
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.FitScreen
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Numbers
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.pdf.ExperimentalPdfApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// As folhas que sobem de baixo (menu, visualização, marcadores) e o painel lateral do sumário.

/** O menu ⋮: cabeçalho do arquivo, ações rápidas e os grupos Marcadores, Leitura e Arquivo. */
@Composable
internal fun EstadoDoLeitor.FolhaDoMenu(entrada: EntradaDoLeitor) {
    val cinza = MaterialTheme.colorScheme.onSurfaceVariant
    val normal = MaterialTheme.colorScheme.onSurface
    val acento = LocalAcento.current
    FolhaDeBaixo(fechar = { folhaMenu = false }) { sair ->
        Column(Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
            val forma = RoundedCornerShape(16.dp)
            @Composable
            fun Cartao(conteudo: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
                Column(
                    Modifier.fillMaxWidth()
                        .shadow(3.dp, forma)
                        .clip(forma)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    content = conteudo,
                )
            }
            @Composable
            fun Secao(titulo: String) {
                Text(titulo, style = MaterialTheme.typography.titleSmall, color = normal, modifier = Modifier.padding(top = 18.dp, bottom = 8.dp))
            }
            @Composable
            fun Item(icone: ImageVector, texto: String, divisor: Boolean = true, seta: Boolean = false, acao: () -> Unit) {
                if (divisor) androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    Modifier.fillMaxWidth().clickable { sair { acao() } }.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(icone, contentDescription = null, tint = cinza)
                    Text(texto, style = MaterialTheme.typography.bodyLarge, color = normal, modifier = Modifier.weight(1f).padding(start = 16.dp))
                    if (seta) Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = cinza)
                }
            }

            // Cabeçalho do arquivo
            Cartao {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(width = 44.dp, height = 52.dp)
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(Modifier.background(Color(0xFFE53935), RoundedCornerShape(4.dp)).padding(horizontal = 5.dp, vertical = 2.dp)) {
                            Text("PDF", color = Color.White, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Column(Modifier.padding(start = 16.dp)) {
                        Text(
                            entrada.nome, style = MaterialTheme.typography.titleMedium, color = normal, maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        )
                        Text(
                            buildString {
                                append("PDF")
                                if (entrada.tamanho > 0) append(" · ").append(tamanhoLegivel(entrada.tamanho))
                                append(" · ").append(doc?.pageCount ?: 0).append(" págs.")
                            },
                            style = MaterialTheme.typography.bodyMedium, color = cinza,
                        )
                    }
                }
            }

            // Ações rápidas: ícone e nome, cada uma num botão de cantos de 8 dp
            Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                @Composable
                fun Rapida(icone: ImageVector, rotulo: String, acao: () -> Unit) {
                    val f = RoundedCornerShape(8.dp)
                    Column(
                        Modifier.weight(1f)
                            .shadow(3.dp, f)
                            .clip(f)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .clickable { sair { acao() } }
                            .padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(icone, contentDescription = null, tint = acento)
                        Text(rotulo, style = MaterialTheme.typography.labelMedium, color = normal, maxLines = 1, modifier = Modifier.padding(top = 4.dp))
                    }
                }
                Rapida(Icons.Rounded.Share, "Compart.") {
                    compartilhar()
                }
                Rapida(Icons.Rounded.Print, "Imprimir") { imprimirPdf(ctx, Uri.parse(entrada.uri), entrada.nome) }
                Rapida(Icons.Rounded.OpenInNew, "Abrir com") {
                    abrirComOutroApp()
                }
                Rapida(Icons.Rounded.Info, "Propried.") { dialogoInfo = true }
            }

            val paginaAtual = estado.firstVisiblePage
            val temMarcador = paginaAtual in entrada.marcadores
            Secao("Marcadores")
            Cartao {
                Item(
                    if (temMarcador) Icons.Rounded.BookmarkRemove else Icons.Rounded.BookmarkAdd,
                    if (temMarcador) "Remover marcador" else "Adicionar marcador",
                    divisor = false,
                ) { entrada.onMarcador(paginaAtual) }
                Item(Icons.Rounded.Bookmarks, "Marcadores", seta = true) { folhaMarcadores = true }
            }

            Secao("Leitura")
            Cartao {
                if (sumario.isNotEmpty()) Item(Icons.AutoMirrored.Rounded.FormatListBulleted, "Sumário", divisor = false, seta = true) { painelSumario = true }
                Item(Icons.Rounded.Numbers, "Ir para a página", divisor = sumario.isNotEmpty()) { dialogoPagina = true }
                Item(Icons.Rounded.Fullscreen, "Tela cheia") { cheia = true }
                Item(Icons.Rounded.Slideshow, "Apresentar") { cheia = true; apresentando = true }
                Item(Icons.Rounded.FitScreen, "Resetar zoom") { mudarZoom(1f) }
                Item(Icons.Rounded.Visibility, "Visualização", seta = true) { folhaVisual = true }
            }

            Secao("Arquivo")
            Cartao {
                Item(
                    if (entrada.favorito) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                    if (entrada.favorito) "Desfavoritar" else "Favoritar",
                    divisor = false,
                ) { entrada.onFavorito() }
                if (remember(entrada.uri) { descreverLocal(ctx, Uri.parse(entrada.uri)) } != "Download") {
                    Item(Icons.Rounded.Download, "Download") {
                        baixar()
                    }
                }
                Item(Icons.Rounded.DriveFileRenameOutline, "Renomear") { dialogoRenomear = true }
                Item(Icons.Rounded.Lock, if (senha != null) "Remover senha" else "Proteger com senha") {
                    if (mudouMarcas()) aviso("Salve ou descarte as marcações antes") else dialogoSenha = true
                }
            }
        }
    }
}

private fun EstadoDoLeitor.compartilhar() {
    val envio = Intent(Intent.ACTION_SEND).apply {
        type = "application/pdf"
        putExtra(Intent.EXTRA_STREAM, Uri.parse(uri))
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    ctx.startActivity(Intent.createChooser(envio, null))
}

private fun EstadoDoLeitor.abrirComOutroApp() {
    val ver = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(Uri.parse(uri), "application/pdf")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    try {
        ctx.startActivity(Intent.createChooser(ver, null))
    } catch (_: Exception) {
        aviso("Nenhum app para abrir")
    }
}

/** Guarda uma cópia em Download; sem acesso a essa pasta, guarda na do app. */
private fun EstadoDoLeitor.baixar() {
    val uri = uri
    val nome = nome
    escopo.launch {
        val ja = withContext(Dispatchers.IO) { jaEstaEmDownload(ctx, Uri.parse(uri), nome) }
        if (ja) {
            aviso("Já foi salvo")
            return@launch
        }
        val ok = withContext(Dispatchers.IO) { salvarEmDownload(ctx, Uri.parse(uri), nome) }
        if (ok) aviso("Salvo em Download") else copiarParaApp(nome, trocar = false)
    }
}

/** Modo noturno e modo de leitura. */
@Composable
internal fun EstadoDoLeitor.FolhaDaVisualizacao(entrada: EntradaDoLeitor) {
    val cinza = MaterialTheme.colorScheme.onSurfaceVariant
    val normal = MaterialTheme.colorScheme.onSurface
    FolhaDeBaixo(fechar = { folhaVisual = false }) { _ ->
        Column(Modifier.padding(bottom = 32.dp)) {
            Text(
                "Visualização",
                style = MaterialTheme.typography.titleLarge,
                color = normal,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            )
            @Composable
            fun Opcao(icone: ImageVector, texto: String, ligado: Boolean, mudou: (Boolean) -> Unit) {
                Row(
                    Modifier.fillMaxWidth().clickable { mudou(!ligado) }.padding(horizontal = 24.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(icone, contentDescription = null, tint = cinza)
                    Text(texto, style = MaterialTheme.typography.bodyLarge, color = normal, modifier = Modifier.weight(1f).padding(start = 20.dp))
                    androidx.compose.material3.Switch(checked = ligado, onCheckedChange = mudou)
                }
            }
            Opcao(Icons.Rounded.DarkMode, "Modo noturno", entrada.noturno, entrada.onNoturno)
            Opcao(Icons.Rounded.MenuBook, "Modo de leitura", entrada.leitura, entrada.onLeitura)
        }
    }
}

/** As páginas marcadas: tocar vai até ela, o X remove. */
@Composable
internal fun EstadoDoLeitor.FolhaDosMarcadores(entrada: EntradaDoLeitor) {
    val cinza = MaterialTheme.colorScheme.onSurfaceVariant
    val normal = MaterialTheme.colorScheme.onSurface
    FolhaDeBaixo(fechar = { folhaMarcadores = false }) { sair ->
        Column(Modifier.padding(bottom = 32.dp)) {
            Text(
                "Marcadores",
                style = MaterialTheme.typography.titleLarge,
                color = normal,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            )
            if (entrada.marcadores.isEmpty()) {
                Text(
                    "Nenhum marcador neste arquivo",
                    color = cinza,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                )
            }
            entrada.marcadores.forEach { p ->
                Row(
                    Modifier.fillMaxWidth()
                        .clickable { sair { escopo.launch { estado.scrollToPage(p) } } }
                        .padding(start = 24.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Bookmark, contentDescription = null, tint = LocalAcento.current)
                    Text(
                        "Página ${p + 1}",
                        style = MaterialTheme.typography.bodyLarge,
                        color = normal,
                        modifier = Modifier.weight(1f).padding(start = 20.dp),
                    )
                    IconButton(onClick = { entrada.onMarcador(p) }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Remover", tint = cinza)
                    }
                }
            }
        }
    }
}

/** Os capítulos do PDF. Pode abrir antes de o arquivo ser lido: mostra a espera até chegarem. */
@Composable
internal fun EstadoDoLeitor.PainelDoSumario() {
    val cinza = MaterialTheme.colorScheme.onSurfaceVariant
    val normal = MaterialTheme.colorScheme.onSurface
    PainelLateral(fechar = { painelSumario = false }) { sair ->
        Text(
            "Sumário",
            style = MaterialTheme.typography.titleLarge,
            color = normal,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
        )
        // Capítulo em que você está: a última entrada que começa até a página atual.
        val paginaAgora = estado.firstVisiblePage
        val indiceAtual = sumario.indexOfLast { it.pagina <= paginaAgora }
        val formaCartao = RoundedCornerShape(16.dp)
        if (conteudo == null) Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            androidx.compose.material3.CircularProgressIndicator(color = LocalAcento.current)
        } else Column(
            Modifier.weight(1f).padding(horizontal = 16.dp).padding(bottom = 4.dp)
                .verticalScroll(androidx.compose.foundation.rememberScrollState()),
        ) {
            Column(
                Modifier.fillMaxWidth().shadow(3.dp, formaCartao).clip(formaCartao)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            ) {
                sumario.forEachIndexed { i, e ->
                    if (i > 0) androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    val atual = i == indiceAtual
                    Row(
                        Modifier.fillMaxWidth()
                            .clickable { sair { escopo.launch { estado.scrollToPage(e.pagina) } } }
                            .padding(start = (16 + e.nivel * 16).dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            e.titulo,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (e.nivel == 0) androidx.compose.ui.text.font.FontWeight.SemiBold else androidx.compose.ui.text.font.FontWeight.Normal,
                            color = if (atual) LocalAcento.current else if (e.nivel == 0) normal else cinza,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            "${e.pagina + 1}",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (atual) MaterialTheme.colorScheme.onPrimaryContainer else cinza,
                            modifier = Modifier
                                .padding(start = 12.dp)
                                .background(
                                    if (atual) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceContainerHighest,
                                    RoundedCornerShape(8.dp),
                                )
                                .padding(horizontal = 10.dp, vertical = 3.dp),
                        )
                    }
                }
            }
        }
    }
}
