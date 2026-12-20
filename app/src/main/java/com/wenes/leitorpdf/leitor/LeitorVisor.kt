@file:SuppressLint("NewApi")
@file:OptIn(ExperimentalPdfApi::class, ExperimentalMaterial3Api::class)

package com.wenes.leitorpdf.leitor

import com.wenes.tema.relevoBotao
import com.wenes.leitorpdf.R
import com.wenes.leitorpdf.componentes.LocalAcento
import com.wenes.leitorpdf.componentes.LocalEscuro
import com.wenes.leitorpdf.leitor.SelecaoTexto
import androidx.pdf.view.PdfView
import androidx.core.view.descendants
import android.view.ViewGroup
import android.annotation.SuppressLint
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.pdf.EditablePdfDocument
import androidx.pdf.ExperimentalPdfApi
import androidx.pdf.PdfDocument
import androidx.pdf.PdfPoint
import androidx.pdf.compose.PdfViewer
import androidx.pdf.compose.PdfViewerState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// O visor de PDF e o que fica em volta dele: sombra das folhas, filtros de cor, zoom e toques sem ferramenta.

/** Modo noturno: inverte as cores da página. */
internal val CORES_INVERTIDAS = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            -1f, 0f, 0f, 0f, 255f,
            0f, -1f, 0f, 0f, 255f,
            0f, 0f, -1f, 0f, 255f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
)

/** Modo de leitura: o tom de papel cobre a tela toda (barra, fundo entre as páginas e a página). */
internal val TOM_DE_PAPEL = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            // O branco vira #F4ECD8 e o preto continua preto.
            0.957f, 0f, 0f, 0f, 0f,
            0f, 0.925f, 0f, 0f, 0f,
            0f, 0f, 0.847f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
)

/** Desenha o conteúdo com o [filtro] de cor por cima; sem filtro, desenha direto. */
internal fun Modifier.comFiltro(filtro: ColorFilter?) = drawWithContent {
    if (filtro == null) {
        drawContent()
    } else {
        drawIntoCanvas { canvas ->
            val tinta = Paint().apply { colorFilter = filtro }
            canvas.saveLayer(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height), tinta)
            drawContent()
            canvas.restore()
        }
    }
}

/** O ponto do PDF no meio da tela; no vão entre duas folhas, um pouco abaixo dele. */
internal fun EstadoDoLeitor.meioDaTela(): PdfPoint? = listOf(0.5f, 0.56f, 0.44f).firstNotNullOfOrNull {
    naFolha(Offset(tamanhoPdf.width / 2f, tamanhoPdf.height * it))
} // Com a folha empurrada para o lado, o meio da tela pode estar fora dela.
    ?: if (usaFolha && folha.pronta) PdfPoint(paginaAtual, 0f, 0f) else null

/**
 * O visor com tudo o que vai por cima da folha. Só existe com o documento aberto: quando ele sai (recarregar, trocar),
 * esta parte sai junto e começa do zero com o próximo. Não manter montada: os campos do formulário somem da primeira página.
 */
@Composable
internal fun EstadoDoLeitor.Visor(entrada: EntradaDoLeitor, modifier: Modifier) {
    // Toque simples fora das alças e do menu fecha a seleção (sem consumir o toque).
    val toqueFecha = Modifier.pointerInput(selTexto != null) {
        if (selTexto == null) return@pointerInput
        awaitEachGesture {
            val d = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val up = waitForUpOrCancellation(PointerEventPass.Initial)
            if (up != null && (up.position - d.position).getDistance() < viewConfiguration.touchSlop &&
                zonasSel.none { it.contains(d.position) }
            ) selTexto = null
        }
    }
    // Tela cheia sem ferramenta: toque simples (sem consumir) esconde ou mostra os elementos.
    val toqueOculta = Modifier.pointerInput(cheia, ferramenta, apresentando) {
        if (!cheia || ferramenta != null || apresentando) return@pointerInput
        awaitEachGesture {
            val d = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val up = waitForUpOrCancellation(PointerEventPass.Initial)
            if (up != null && (up.position - d.position).getDistance() < viewConfiguration.touchSlop &&
                selTexto == null
            ) ocultar = !ocultar
        }
    }
    val raiz = androidx.compose.ui.platform.LocalView.current
    val claro = !entrada.noturno && MaterialTheme.colorScheme.background.luminance() > 0.5f
    val fundo = if (claro) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.background
    Box(
        modifier.comFiltro(if (entrada.noturno) CORES_INVERTIDAS else null)
            // Borda livre nos lados, igual à do topo: a pessoa vê onde a folha acaba. Fica por fora de tudo,
            // para o visor, as marcas e os toques medirem a partir do mesmo canto.
            .then(if (apresentando) Modifier else Modifier.background(fundo).padding(horizontal = FOLGA_DA_FOLHA))
            .then(liberarZoom(raiz)).then(gestoDeMarcacao()).then(toqueFecha).then(toqueOculta).onSizeChanged { tamanhoPdf = it },
    ) {
        // O visor pede o preenchimento automático (gerenciador de senhas) a cada toque num campo do
        // formulário, e o Android mostra "Não é possível preencher". Sem o serviço, ele não pede.
        val semAutofill = remember(ctx) {
            object : android.content.ContextWrapper(ctx) {
                override fun getSystemService(name: String): Any? =
                    if (name == "autofill") null else super.getSystemService(name)
            }
        }
        // Com o lápis, a folha é desenhada pela tela própria; sem ele, pelo visor do componente.
        val docFolha = doc
        if (usaFolha && docFolha != null) FolhaNaTela(entrada, docFolha) else {
            // No claro, o fundo escurece um pouco e cada folha ganha sombra, para separar uma da outra.
            if (!entrada.noturno && MaterialTheme.colorScheme.background.luminance() > 0.5f) {
                SombraDasPaginas(doc, estado, MaterialTheme.colorScheme.surfaceContainerHighest)
            }
            // O PdfViewer entrega o documento ao visor antes de ligar o formulário: a primeira página às vezes
            // carregava nesse intervalo e vinha sem os campos. Monta vazio, já ligado, e só então recebe o PDF.
            var visorPronto by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) { visorPronto = true }
            androidx.compose.runtime.CompositionLocalProvider(LocalContext provides semAutofill) { PdfViewer(
                pdfDocument = doc.takeIf { visorPronto },
                state = estado,
                // clipToBounds: com o espaçamento, a folha rolava por cima da barra do topo.
                modifier = Modifier.fillMaxSize().clipToBounds(),
                // Respiro entre a barra do topo e a primeira folha.
                contentPadding = androidx.compose.foundation.layout.PaddingValues(top = FOLGA_DA_FOLHA),
                // Campos de formulário (AcroForm): o componente detecta e deixa preencher.
                isFormFillingEnabled = true,
                // O visor só avisa: quem grava a mudança no documento é o app.
                onFormWidgetInfoUpdated = { info ->
                    formMudou = true
                    escopo.launch {
                        try {
                            (doc as? EditablePdfDocument)?.applyEdit(info)
                        } catch (e: Exception) {
                            android.util.Log.e("LeitorPdf", "formulário", e)
                        }
                    }
                },
                // Barra de rolagem: a bolinha vermelha. O número que anda junto com ela fica fora da tela
                // (o número da página é o fixo, embaixo no centro).
                fastScrollConfig = androidx.pdf.compose.FastScrollConfiguration.withDrawableIdsAndDp(
                    R.drawable.sem_indicador,
                    // Bolinha na cor de destaque (tom forte, por ser preenchida).
                    if (cheia && ocultar) R.drawable.sem_indicador else bolinhaDaRolagem(entrada.destaque),
                    (-400).dp, 4.dp,
                ),
                // O menu é o nosso (Selecao.kt): esconde o do componente para não piscar antes.
                filterContextMenuComponents = { false },
                onFirstContentLoad = {
                    // Os destaques postos antes de o documento recarregado aparecer se perdem.
                    if (barra) pintarMarcas()
                    if (zoomBase <= 0f && estado.zoom > 0f) zoomBase = estado.zoom
                    if (!restaurou) {
                        restaurou = true
                        val ponto = voltarPara
                        if (recarga == 0 && entrada.paginaInicial > 0) escopo.launch { estado.scrollToPage(entrada.paginaInicial) }
                        if (recarga > 0 && ponto != null) escopo.launch { estado.scrollToPosition(ponto) }
                    }
                },
            ) }
        }
        selTexto?.let { st ->
            doc?.let { d ->
                SelecaoTexto(
                    sel = st,
                    estado = estado,
                    doc = d,
                    cor = LocalAcento.current,
                    onSel = { selTexto = it },
                    onZonas = { zonasSel = it },
                    onFechar = { selTexto = null },
                )
            }
        }
        MarcacoesNaPagina()
    }
}

/** A bolinha da barra de rolagem, na cor pura do destaque (a cor de origem do módulo do tema). */
private fun bolinhaDaRolagem(destaque: com.wenes.tema.CorDestaque) = when (destaque) {
    com.wenes.tema.CorDestaque.AUTOMATICA -> R.drawable.thumb_rolagem_auto
    com.wenes.tema.CorDestaque.AZUL_ACO -> R.drawable.thumb_rolagem_azul_aco
    com.wenes.tema.CorDestaque.AZUL -> R.drawable.thumb_rolagem_azul
    com.wenes.tema.CorDestaque.TURQUESA -> R.drawable.thumb_rolagem_turquesa
    com.wenes.tema.CorDestaque.VINHO -> R.drawable.thumb_rolagem_vinho
    com.wenes.tema.CorDestaque.SALVIA -> R.drawable.thumb_rolagem_salvia
    com.wenes.tema.CorDestaque.MARROM -> R.drawable.thumb_rolagem_marrom
    com.wenes.tema.CorDestaque.CINZA -> R.drawable.thumb_rolagem_cinza
    else -> R.drawable.thumb_rolagem_azul_aco // cor nova do módulo: bolinha neutra até ganhar a sua
}

/** Fundo da área de leitura e a sombra de cada folha visível, desenhados por baixo do visor. */
@kotlin.OptIn(androidx.pdf.ExperimentalPdfApi::class)
@Composable
private fun SombraDasPaginas(doc: PdfDocument?, estado: PdfViewerState, fundo: Color) {
    val medidas = remember(doc) { androidx.compose.runtime.mutableStateMapOf<Int, Pair<Float, Float>>() }
    LaunchedEffect(doc, estado.firstVisiblePage, estado.visiblePagesCount) {
        val d = doc ?: return@LaunchedEffect
        for (n in estado.firstVisiblePage until estado.firstVisiblePage + estado.visiblePagesCount) {
            if (n < 0 || n >= d.pageCount || n in medidas) continue
            val info = d.getPageInfo(n)
            medidas[n] = info.width.toFloat() to info.height.toFloat()
        }
    }
    val pincel = remember { android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG) }
    androidx.compose.foundation.Canvas(Modifier.fillMaxSize().clipToBounds()) {
        drawRect(fundo)
        pincel.color = android.graphics.Color.WHITE
        pincel.setShadowLayer(6.dp.toPx(), 0f, 1.5.dp.toPx(), 0x40000000)
        // Lê o estado do visualizador para redesenhar ao rolar ou dar zoom.
        val zoom = estado.zoom
        @Suppress("UNUSED_VARIABLE") val acompanha = estado.firstVisiblePageOffset
        for (n in estado.firstVisiblePage until estado.firstVisiblePage + estado.visiblePagesCount) {
            val (largura, altura) = medidas[n] ?: continue
            val cima = estado.pdfPointToVisibleOffset(PdfPoint(n, 0f, 0f))
            val baixo = estado.pdfPointToVisibleOffset(PdfPoint(n, largura, altura))
            // Com a folha cortada pela tela, um dos cantos pode não vir: calcula pelo outro e pelo zoom.
            val a = cima ?: baixo?.let { Offset(it.x - largura * zoom, it.y - altura * zoom) } ?: continue
            val b = baixo ?: Offset(a.x + largura * zoom, a.y + altura * zoom)
            // Só a sombra, do lado de fora: na pinça este desenho atrasa em relação ao visor e o miolo aparecia
            // como uma faixa branca no vão entre as folhas. O branco da folha quem pinta é o visor.
            val tela = drawContext.canvas.nativeCanvas
            tela.save()
            tela.clipOutRect(a.x, a.y, b.x, b.y)
            tela.drawRect(a.x, a.y, b.x, b.y, pincel)
            tela.restore()
        }
    }
}

/**
 * O visor não pede a imagem de uma página enquanto ainda mede as folhas, e às vezes esquece de pedir depois: ela fica
 * em branco até a pessoa rolar. Pedimos de novo enquanto nenhuma apareceu ([restaurou] só liga com a primeira), e mais
 * duas vezes depois, por causa da última página visível.
 */
@Composable
internal fun EstadoDoLeitor.PedirPaginasQueFaltam() {
    val raiz = androidx.compose.ui.platform.LocalView.current
    LaunchedEffect(doc, restaurou) {
        if (doc == null) return@LaunchedEffect
        val esperas = if (restaurou) longArrayOf(400, 1200) else longArrayOf(100, 100, 200, 300, 500, 800, 1000, 2000, 5000)
        for (espera in esperas) {
            delay(espera)
            if (estado.gestureState != PdfViewerState.GESTURE_STATE_IDLE) continue
            (raiz as? ViewGroup)?.descendants?.filterIsInstance<PdfView>()?.forEach { pedirDeNovo(it) }
        }
    }
}

/**
 * Faz o visor rever as páginas na tela e pedir as que faltam. Vai e volta no mesmo quadro, então nada se mexe.
 * Sem passar pelo zoom: mudar o zoom cancela as imagens que já estavam a caminho e começa tudo de novo.
 */
private fun pedirDeNovo(visor: PdfView) {
    val y = visor.scrollY
    for (passo in intArrayOf(1, -1)) {
        visor.scrollBy(0, passo)
        if (visor.scrollY != y) {
            visor.scrollTo(visor.scrollX, y)
            return
        }
    }
    // A folha inteira cabe na tela e não rola (um escaneado, por exemplo): sobe para o alto e volta para o meio.
    val alinhamento = visor.verticalAlignment
    visor.verticalAlignment = PdfView.VERTICAL_ALIGNMENT_TOP
    visor.scrollTo(visor.scrollX, 0)
    visor.verticalAlignment = alinhamento
    visor.scrollTo(visor.scrollX, y)
}

/** Aviso no lugar da página (abrindo, aparelho sem suporte). */
@Composable
internal fun Mensagem(texto: String, modifier: Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Text(texto, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(32.dp))
    }
}

/** O arquivo não abriu: o motivo, Tentar de novo e Remover. */
@Composable
internal fun EstadoDoLeitor.AvisoDeErro(entrada: EntradaDoLeitor, modifier: Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(erro!!, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 32.dp, vertical = 12.dp))
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    onClick = { erro = null; recarga++ },
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.height(48.dp).relevoBotao(RoundedCornerShape(8.dp)),
                ) {
                    Box(Modifier.padding(horizontal = 20.dp), contentAlignment = Alignment.Center) {
                        Text("Tentar de novo", color = Color.White, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                    }
                }
                Surface(
                    onClick = entrada.onRemover,
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier.height(48.dp).relevoBotao(RoundedCornerShape(8.dp)),
                ) {
                    Box(Modifier.padding(horizontal = 20.dp), contentAlignment = Alignment.Center) {
                        Text("Remover", color = MaterialTheme.colorScheme.error, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                    }
                }
            }
        }
    }
}
