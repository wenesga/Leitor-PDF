@file:SuppressLint("NewApi")
@file:OptIn(ExperimentalPdfApi::class, ExperimentalMaterial3Api::class)

package com.wenes.leitorpdf.leitor

import com.wenes.leitorpdf.componentes.LocalEscuro
import com.wenes.leitorpdf.dados.naPastaDoApp
import com.wenes.leitorpdf.leitor.Apresentacao
import com.wenes.leitorpdf.leitor.selecaoDosRetangulos
import com.wenes.leitorpdf.pdf.Medidor
import android.annotation.SuppressLint
import android.graphics.RectF
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.pdf.ExperimentalPdfApi
import androidx.pdf.compose.rememberPdfViewerState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * A tela de leitura: abre o arquivo de [uri] e junta as partes dela. Aqui fica só a montagem; o mapa dos arquivos
 * em que cada assunto mora está em [EstadoDoLeitor].
 */
@Composable
fun Leitor(
    uri: String,
    nome: String,
    tamanho: Long,
    data: Long,
    abertoEm: Long,
    favorito: Boolean,
    paginaInicial: Int,
    onPagina: (Int) -> Unit,
    onFavorito: () -> Unit,
    onSalvou: (Uri) -> Unit,
    onRenomeado: (Uri, String) -> Unit,
    onArquivoMudou: () -> Unit,
    onRemover: () -> Unit,
    marcadores: List<Int>,
    onMarcador: (Int) -> Unit,
    noturno: Boolean,
    leitura: Boolean,
    destaque: com.wenes.tema.CorDestaque,
    onNoturno: (Boolean) -> Unit,
    onLeitura: (Boolean) -> Unit,
    suavidade: Int,
    onSuavidade: (Int) -> Unit,
    somenteCaneta: Boolean,
    onSomenteCaneta: (Boolean) -> Unit,
    onVoltar: () -> Unit,
    /** Abrir já com o lápis, em Desenhar. */
    desenharJa: Boolean = false,
    onDesenhou: () -> Unit = {},
    /** Outro app mandou um arquivo: abre depois de salvar ou descartar o que mudou neste. */
    outroEsperando: Boolean = false,
    onAbrirOutro: () -> Unit = {},
    onFicar: () -> Unit = {},
) {
    val ctx = LocalContext.current
    val escopo = rememberCoroutineScope()
    val estado = rememberPdfViewerState()
    val apresentando = androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val entrada = EntradaDoLeitor(
        uri, nome, tamanho, data, favorito, paginaInicial, onPagina, onFavorito, onSalvou, onRenomeado, onArquivoMudou,
        onRemover, marcadores, onMarcador, noturno, leitura, destaque, onNoturno, onLeitura, suavidade, onSuavidade,
        somenteCaneta, onSomenteCaneta, onVoltar, desenharJa, onDesenhou, outroEsperando, onAbrirOutro, onFicar,
    )
    val tela = remember { EstadoDoLeitor(ctx, escopo, estado, entrada, apresentando) }
    // Antes de qualquer leitura: daqui para baixo tudo já vê o arquivo e as preferências desta composição.
    tela.entrada = entrada
    tela.doArquivo = remember(uri) { DoArquivo(tela.senhasDasCopias[uri]) }
    val medidor = remember(uri, tela.recarga, tela.senha) { Medidor(ctx, Uri.parse(uri), tela.senha) }
    tela.medidor = medidor
    androidx.compose.runtime.DisposableEffect(medidor) { onDispose { medidor.fechar() } }

    tela.AcompanharSelecao()
    tela.AbrirDesenhando(entrada)
    tela.BarrasDoSistema(entrada)
    // Voltar: sai da tela cheia antes da busca, da busca antes da edição, e só então do arquivo.
    BackHandler(enabled = tela.cheia) { tela.cheia = false }
    BackHandler(enabled = tela.buscando && !tela.cheia) { tela.fecharBusca() }
    BackHandler(enabled = tela.barra && !tela.buscando) { tela.tentarSairDaBarra() }
    BackHandler(enabled = tela.formMudou && !tela.barra && !tela.cheia && !tela.buscando) { tela.confirmaForm = true }

    tela.AbrirArquivo(entrada)
    tela.PedirPaginasQueFaltam()
    tela.LerConteudo(entrada)
    tela.MedirTextoAntes(medidor)
    tela.GuardarPagina(entrada)
    LaunchedEffect(uri) { tela.daPasta = withContext(Dispatchers.IO) { naPastaDoApp(ctx, Uri.parse(uri)) } }
    LaunchedEffect(tela.cheia) { if (!tela.cheia) tela.ocultar = false }
    LaunchedEffect(tela.buscando) { if (tela.buscando) tela.foco.requestFocus() }

    Box(
        Modifier.fillMaxSize().comFiltro(if (leitura && !noturno) TOM_DE_PAPEL else null)
            .background(if (noturno) Color.Black else MaterialTheme.colorScheme.background),
    ) {
        if (!tela.cheia) tela.BarraDoTopo(entrada)

        val corpo = if (tela.cheia) Modifier.fillMaxSize() else Modifier.fillMaxSize().statusBarsPadding().padding(top = 56.dp)
        when {
            !tela.suportado -> Mensagem("Este aparelho não tem o componente de PDF do Android (extensão 13).", corpo)
            tela.erro != null && tela.doc == null -> tela.AvisoDeErro(entrada, corpo)
            tela.doc == null -> Mensagem("Abrindo…", corpo)
            else -> tela.Visor(entrada, corpo)
        }

        val semBarra = (!tela.barra || tela.recolhida) && !tela.buscando && tela.doc != null
        if (semBarra && !(tela.cheia && tela.ocultar)) tela.ContadorDePaginas(Modifier.align(Alignment.BottomCenter))
        if (semBarra && !tela.cheia) tela.BotaoDoLapis(Modifier.align(Alignment.BottomEnd))
        if (tela.cheia && !tela.ocultar) {
            IconButton(
                onClick = { tela.cheia = false },
                modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(8.dp)
                    .background(Color.Black.copy(alpha = 0.45f), CircleShape),
            ) { Icon(Icons.Rounded.FullscreenExit, contentDescription = "Sair", tint = Color.White) }
        }
        if (tela.barra && !tela.recolhida) tela.BarraDeEdicao(entrada, Modifier.align(Alignment.BottomCenter))

        // Modo slide: cobre a tela toda. Ao sair, o leitor volta na página em que a apresentação parou.
        val docSlide = tela.doc
        if (tela.apresentando && docSlide != null) {
            Apresentacao(docSlide, estado.firstVisiblePage) { pagina ->
                tela.apresentando = false
                tela.cheia = false
                escopo.launch {
                    kotlinx.coroutines.delay(700)
                    estado.scrollToPage(pagina)
                }
            }
        }
    }

    if (tela.folhaMenu) tela.FolhaDoMenu(entrada)
    if (tela.folhaVisual) tela.FolhaDaVisualizacao(entrada)
    if (tela.folhaMarcadores) tela.FolhaDosMarcadores(entrada)
    if (tela.painelSumario) tela.PainelDoSumario()
    tela.CaixasDoLeitor(entrada)
}

/** A seleção feita pelo componente de PDF vira a nossa, que tem alças e menu próprios. */
@Composable
private fun EstadoDoLeitor.AcompanharSelecao() {
    val selecaoDoComponente = estado.currentSelection
    LaunchedEffect(selecaoDoComponente) {
        val cs = selecaoDoComponente
        if (cs is androidx.pdf.selection.model.TextSelection && ferramenta == null && cs.bounds.isNotEmpty()) {
            val pagina = cs.bounds.first().pageNum
            val retangulos = cs.bounds.filter { it.pageNum == pagina }.map { RectF(it.left, it.top, it.right, it.bottom) }
            selTexto = selecaoDosRetangulos(pagina, retangulos, cs.text.toString())
            estado.clearCurrentSelection()
        }
    }
    LaunchedEffect(ferramenta) { if (ferramenta != null) selTexto = null }
}

/** Tela cheia sem as barras do Android, ícones do topo legíveis no modo noturno, e o teclado fechado ao trocar de documento. */
@Composable
private fun EstadoDoLeitor.BarrasDoSistema(entrada: EntradaDoLeitor) {
    val view = androidx.compose.ui.platform.LocalView.current
    // O teclado de um campo do formulário não continua aberto no documento seguinte (salvo, recarregado ou outro).
    LaunchedEffect(doc) {
        val janela = (view.context as? android.app.Activity)?.window ?: return@LaunchedEffect
        if (doc != null) androidx.core.view.WindowCompat.getInsetsController(janela, view).hide(androidx.core.view.WindowInsetsCompat.Type.ime())
    }
    androidx.compose.runtime.DisposableEffect(cheia) {
        val janela = (view.context as? android.app.Activity)?.window
        val controle = janela?.let { androidx.core.view.WindowCompat.getInsetsController(it, view) }
        if (cheia) {
            controle?.systemBarsBehavior =
                androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controle?.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
        } else {
            controle?.show(androidx.core.view.WindowInsetsCompat.Type.systemBars())
        }
        onDispose { controle?.show(androidx.core.view.WindowInsetsCompat.Type.systemBars()) }
    }
    val escuroTema = LocalEscuro.current
    androidx.compose.runtime.DisposableEffect(entrada.noturno, escuroTema) {
        val janela = (view.context as? android.app.Activity)?.window
        val controle = janela?.let { androidx.core.view.WindowCompat.getInsetsController(it, view) }
        controle?.isAppearanceLightStatusBars = !(entrada.noturno || escuroTema)
        onDispose { controle?.isAppearanceLightStatusBars = !escuroTema }
    }
}

/** Guarda a página atual quando a leitura para de mudar. */
@Composable
private fun EstadoDoLeitor.GuardarPagina(entrada: EntradaDoLeitor) {
    LaunchedEffect(estado.firstVisiblePage, restaurou) {
        if (restaurou) {
            delay(500)
            entrada.onPagina(estado.firstVisiblePage)
        }
    }
}
