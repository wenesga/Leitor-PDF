@file:SuppressLint("NewApi")
@file:OptIn(ExperimentalPdfApi::class, ExperimentalMaterial3Api::class)

package com.wenes.leitorpdf

import com.wenes.leitorpdf.componentes.Fundo
import com.wenes.leitorpdf.componentes.LocalAcento
import com.wenes.leitorpdf.componentes.LocalEscuro
import com.wenes.leitorpdf.leitor.SelecaoTexto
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
    estado.visibleOffsetToPdfPoint(Offset(tamanhoPdf.width / 2f, tamanhoPdf.height * it))
}

/** Muda o zoom mantendo o ponto [foco] (na tela) parado, e move a página por [mover] (pinça com dois dedos). */
internal fun EstadoDoLeitor.zoomEm(novo: Float, foco: Offset, mover: Offset = Offset.Zero) {
    escopo.launch {
        estado.zoomScroll {
            val ponto = estado.visibleOffsetToPdfPoint(foco)
            zoomTo(novo)
            val depois = ponto?.let { estado.pdfPointToVisibleOffset(it) }
            val ajuste = if (depois != null && depois.isSpecified) depois - foco else Offset.Zero
            scrollBy(ajuste - mover)
        }
    }
}

/** Muda o zoom para [fator] vezes o ajuste inicial da página, a partir do meio da tela. */
internal fun EstadoDoLeitor.mudarZoom(fator: Float) {
    val base = if (zoomBase > 0f) zoomBase else 1f
    val centro = Offset(tamanhoPdf.width / 2f, tamanhoPdf.height / 2f)
    zoomEm(base * fator.coerceIn(0.25f, 6f), centro)
}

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
    Box(
        modifier.comFiltro(if (entrada.noturno) CORES_INVERTIDAS else null)
            .then(gestoDeMarcacao()).then(toqueFecha).then(toqueOculta).onSizeChanged { tamanhoPdf = it },
    ) {
        // O visor pede o preenchimento automático (gerenciador de senhas) a cada toque num campo do
        // formulário, e o Android mostra "Não é possível preencher". Sem o serviço, ele não pede.
        val semAutofill = remember(ctx) {
            object : android.content.ContextWrapper(ctx) {
                override fun getSystemService(name: String): Any? =
                    if (name == "autofill") null else super.getSystemService(name)
            }
        }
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
            contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 4.dp),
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

/** A bolinha da barra de rolagem, na cor de destaque (tom forte, por ser preenchida). */
@Composable
private fun bolinhaDaRolagem(destaque: Int) = when (destaque) {
    0 -> R.drawable.thumb_rolagem_auto
    1 -> R.drawable.thumb_rolagem_vermelho
    2 -> if (LocalEscuro.current) R.drawable.thumb_rolagem_azul_escuro else R.drawable.thumb_rolagem_azul
    3 -> R.drawable.thumb_rolagem_verde
    4 -> R.drawable.thumb_rolagem_roxo
    5 -> R.drawable.thumb_rolagem_turquesa
    else -> R.drawable.thumb_rolagem_laranja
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
            drawContext.canvas.nativeCanvas.drawRect(a.x, a.y, b.x, b.y, pincel)
        }
    }
}

/**
 * Às vezes o visor não pede a imagem da última página visível ao abrir (ainda estava medindo as páginas) e
 * ela fica em branco até rolar. Um passo de 1 px, ida e volta no mesmo quadro, faz o visor pedir o que falta.
 */
@Composable
internal fun EstadoDoLeitor.PedirPaginasQueFaltam() {
    LaunchedEffect(doc, restaurou) {
        if (doc == null || !restaurou) return@LaunchedEffect
        for (espera in longArrayOf(400, 1200)) {
            delay(espera)
            if (estado.gestureState != PdfViewerState.GESTURE_STATE_IDLE) continue
            estado.zoomScroll {
                val passo = listOf(1f, -1f).firstOrNull { scrollBy(Offset(0f, it)).y != 0f }
                if (passo != null) {
                    scrollBy(Offset(0f, -passo))
                } else {
                    // O documento inteiro cabe na tela: não há o que rolar.
                    val z = estado.zoom
                    zoomTo(z * 1.001f)
                    zoomTo(z)
                }
            }
        }
    }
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
                    modifier = Modifier.height(48.dp),
                ) {
                    Box(Modifier.padding(horizontal = 20.dp), contentAlignment = Alignment.Center) {
                        Text("Tentar de novo", color = Color.White, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                    }
                }
                Surface(
                    onClick = entrada.onRemover,
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier.height(48.dp),
                ) {
                    Box(Modifier.padding(horizontal = 20.dp), contentAlignment = Alignment.Center) {
                        Text("Remover", color = MaterialTheme.colorScheme.error, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                    }
                }
            }
        }
    }
}
