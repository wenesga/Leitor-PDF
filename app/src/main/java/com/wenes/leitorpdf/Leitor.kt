package com.wenes.leitorpdf

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.LineWeight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.luminance
import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PointF
import android.graphics.RectF
import android.net.Uri
import android.os.Build
import android.os.ext.SdkExtensions
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.BookmarkRemove
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FitScreen
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material.icons.rounded.FormatStrikethrough
import androidx.compose.material.icons.rounded.TextDecrease
import androidx.compose.material.icons.rounded.TextIncrease
import androidx.compose.material.icons.rounded.FormatBold
import androidx.compose.material.icons.rounded.FormatAlignLeft
import androidx.compose.material.icons.rounded.FormatAlignCenter
import androidx.compose.material.icons.rounded.FormatAlignRight
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.RoundedCorner
import androidx.compose.material.icons.rounded.CropSquare
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.FormatUnderlined
import androidx.compose.material.icons.rounded.Highlight
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Numbers
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.width
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.pdf.EditablePdfDocument
import androidx.pdf.ExperimentalPdfApi
import androidx.pdf.Highlight
import androidx.pdf.MutableEditsDraft
import androidx.pdf.PdfDocument
import androidx.pdf.PdfPoint
import androidx.pdf.PdfRect
import androidx.pdf.RenderParams
import androidx.pdf.SandboxedPdfLoader
import androidx.pdf.annotation.content.HighlightAnnotation
import androidx.pdf.annotation.content.PdfAnnotation
import androidx.pdf.annotation.content.StampAnnotation
import androidx.pdf.content.PdfPageTextContent
import androidx.pdf.compose.PdfViewer
import androidx.pdf.compose.PdfViewerState
import androidx.pdf.compose.rememberPdfViewerState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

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

/** Já houve um PDF aberto desde que o app iniciou. */
private var visorAquecido = false

private class Achado(val pagina: Int, val retangulos: List<RectF>)

/** Uma marcação já aplicada ao documento (para Desfazer, Refazer e Apagar). */
private class Marca(
    val ids: List<String>,
    val pagina: Int,
    /** Áreas da marcação na página (para achar qual apagar ao tocar). */
    val formas: List<RectF>,
    /** Cor usada para desenhar a marcação por cima da página enquanto se edita. */
    val visual: Int,
    val anotacoes: List<PdfAnnotation>,
    /** Só para texto e comentário: fica só na tela e entra no PDF ao salvar. */
    val caixa: Caixa? = null,
    /** Só para riscado e sublinhado: linhas vetoriais que ficam só na tela e entram no PDF ao salvar. */
    val linhas: List<LinhaPdf> = emptyList(),
    /** Só para desenho à mão: fica só na tela e entra no PDF ao salvar. */
    val traco: TracoPdf? = null,
)

/** Ajustes da caixa de texto ou comentário selecionada (faixa de formatação da barra de baixo). */
private class AcoesFormato(
    val comentario: Boolean,
    val negrito: Boolean,
    val alinhar: Int,
    val estilo: Int,
    val menos: () -> Unit,
    val mais: () -> Unit,
    val onNegrito: () -> Unit,
    val onAlinhar: () -> Unit,
    val onEstilo: () -> Unit,
)

/** Marca-texto em pé, de ponta chanfrada (diferente da borracha). */
private val IconeMarcador: ImageVector = ImageVector.Builder(
    defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f,
).apply {
    // corpo
    path(fill = SolidColor(Color.Black)) {
        moveTo(8f, 3f); curveTo(8f, 2.4f, 8.4f, 2f, 9f, 2f); lineTo(15f, 2f); curveTo(15.6f, 2f, 16f, 2.4f, 16f, 3f)
        lineTo(16f, 12f); lineTo(8f, 12f); close()
    }
    // gola
    path(fill = SolidColor(Color.Black)) {
        moveTo(7f, 13.5f); lineTo(17f, 13.5f); lineTo(15f, 17.5f); lineTo(9f, 17.5f); close()
    }
    // ponta
    path(fill = SolidColor(Color.Black)) {
        moveTo(10f, 18.7f); lineTo(14f, 18.7f); lineTo(14f, 20.3f); lineTo(10f, 22.5f); close()
    }
}.build()

/** Borracha: corpo inclinado dividido em duas partes, com uma linha embaixo. */
private val IconeBorracha: ImageVector = ImageVector.Builder(
    defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f,
).apply {
    path(fill = SolidColor(Color.Black)) {
        moveTo(13.2f, 3.2f); lineTo(20.8f, 10.8f); lineTo(16.84f, 14.76f); lineTo(9.24f, 7.16f); close()
    }
    path(fill = SolidColor(Color.Black)) {
        moveTo(8.18f, 8.22f); lineTo(15.78f, 15.82f); lineTo(12.0f, 19.6f); lineTo(4.4f, 12.0f); close()
    }
    path(fill = SolidColor(Color.Black)) {
        moveTo(3.0f, 21.2f); lineTo(21.0f, 21.2f); lineTo(21.0f, 23.0f); lineTo(3.0f, 23.0f); close()
    }
}.build()

enum class Ferramenta(val rotulo: String, val icone: ImageVector) {
    Marcar("Marcar", IconeMarcador),
    Sublinhar("Sublinhar", Icons.Rounded.FormatUnderlined),
    Riscar("Riscar", Icons.Rounded.FormatStrikethrough),
    Texto("Texto", Icons.Rounded.Title),
    Comentario("Comentário", Icons.Rounded.StickyNote2),
    Apagar("Borracha", IconeBorracha),
    Caneta("Caneta", Icons.Rounded.Edit),
    Marcador("Marcador", IconeMarcador),
    Formas("Formas", Icons.Rounded.Category),
}

private enum class Forma(val rotulo: String) {
    Reta("Reta"), Seta("Seta"), SetaDupla("Seta dupla"), Quadrado("Quadrado"), Circulo("Círculo"), Balao("Balão")
}

/** Contorno da forma entre o ponto onde o dedo desceu e onde está. Na diagonal, vira quadrado ou círculo exato. */
private fun pontosDaForma(forma: Forma, x1: Float, y1: Float, x2: Float, y2: Float): List<android.graphics.PointF> {
    if (forma == Forma.Reta || forma == Forma.Seta || forma == Forma.SetaDupla) return listOf(android.graphics.PointF(x1, y1), retaExata(x1, y1, x2, y2))
    val canto = cantoExato(x1, y1, x2, y2)
    val x = canto.x
    val y = canto.y
    if (forma == Forma.Balao) return contornoBalao(x1, y1, x2, y2)
    return if (forma == Forma.Quadrado) {
        listOf(x1 to y1, x to y1, x to y, x1 to y, x1 to y1).map { android.graphics.PointF(it.first, it.second) }
    } else {
        val cx = (x1 + x) / 2f
        val cy = (y1 + y) / 2f
        (0..72).map { i ->
            val a = i * (Math.PI * 2 / 72)
            android.graphics.PointF(cx + (x - x1) / 2f * kotlin.math.cos(a).toFloat(), cy + (y - y1) / 2f * kotlin.math.sin(a).toFloat())
        }
    }
}

/** Ferramentas da faixa "Marcar texto"; as de desenho ficam na faixa "Desenhar". */
private val ferramentasDeTexto = listOf(
    Ferramenta.Marcar, Ferramenta.Sublinhar, Ferramenta.Riscar, Ferramenta.Texto, Ferramenta.Comentario, Ferramenta.Apagar,
)

private val coresDesenho = listOf(
    Color(0xFF1A1C1E), Color(0xFFE53935), Color(0xFF1E88E5), Color(0xFF0E9F6E), Color(0xFFFDD835), Color(0xFFE040FB),
)

// Duas fileiras de 10: vivas em ordem de tom (vermelho ao roxo); depois claras, escuras e neutras.
private val gradeDesenho = listOf(
    0xFFB71C1C, 0xFFD81B60, 0xFFEC407A, 0xFFFF9800, 0xFFFFCA28, 0xFF66BB6A, 0xFF26A69A, 0xFF00BCD4, 0xFF1E88E5, 0xFFAB47BC,
    0xFFF8BBD0, 0xFFF06292, 0xFF4DD0E1, 0xFF64B5F6, 0xFF0D47A1, 0xFF3949AB, 0xFF5E35B1, 0xFF8D6E63, 0xFF757575, 0xFFFFFFFF,
).map { Color(it) }

/** O último traço à mão feito, para continuar se o contato voltar logo. */
private class UltimoTraco(val marca: Marca, val fim: Offset, val quando: Long, val ferramenta: Ferramenta)

/** Cor e espessura de cada uma: a caneta e o marcador guardam as suas. */
private class Pincel(val cor: Color, val grossura: Int)

/** Cores do marca-texto. */
private val coresMarcar = listOf(
    Color(0xFFFFEB3B), Color(0xFF00E676), Color(0xFFFF1744), Color(0xFF00E5FF), Color(0xFFE040FB),
)

/** Cores do sublinhado e do riscado. */
private val coresLinha = listOf(
    Color(0xFFE53935), Color(0xFF424242), Color(0xFFFB8C00), Color(0xFF1E88E5), Color(0xFFFDD835),
)

/** Marcar, sublinhar e riscar mexem no PDF pela API de edição, que pede a extensão 18 do sistema. */
fun edicaoSuportada(): Boolean =
    SdkExtensions.getExtensionVersion(Build.VERSION_CODES.S) >= 18

/** Retângulos das palavras entre os dois pontos (só dentro da mesma página). */
@OptIn(ExperimentalPdfApi::class)
private suspend fun retangulosDoTexto(d: PdfDocument, a: PdfPoint, b: PdfPoint, alinharLinha: Boolean = false): List<RectF> {
    if (a.pageNum != b.pageNum) return emptyList()
    val sel = d.getSelectionBounds(a.pageNum, PointF(a.x, a.y), PointF(b.x, b.y)) ?: return emptyList()
    val rs = sel.selectedContents.filterIsInstance<PdfPageTextContent>().flatMap { it.bounds }
    if (!alinharLinha) return rs
    // A altura da caixa depende das letras (acento, g, p, q): palavras da mesma linha davam alturas diferentes
    // e o risco/sublinhado mudava de lugar. Usa a altura da linha inteira e só a largura da seleção.
    return rs.map { r ->
        val y = (r.top + r.bottom) / 2f
        val linha = try {
            d.getSelectionBounds(a.pageNum, PointF(r.left - 3000f, y), PointF(r.right + 3000f, y))
                ?.selectedContents?.filterIsInstance<PdfPageTextContent>()?.flatMap { it.bounds }
                ?.filter { y >= min(it.top, it.bottom) && y <= max(it.top, it.bottom) }
        } catch (_: Exception) {
            null
        }
        if (linha.isNullOrEmpty()) r
        else RectF(
            r.left,
            linha.minOf { min(it.top, it.bottom) },
            r.right,
            linha.maxOf { max(it.top, it.bottom) },
        )
    }
}

/** Transforma os retângulos do texto na forma da ferramenta: bloco, linha embaixo ou linha no meio. */
private fun formaDaFerramenta(f: Ferramenta, retangulos: List<RectF>): List<RectF> = retangulos.map { r ->
    val alto = max(r.top, r.bottom)
    val baixo = min(r.top, r.bottom)
    val altura = alto - baixo
    val espessura = max(0.9f, altura * 0.09f)
    when (f) {
        Ferramenta.Marcar -> RectF(r.left, baixo, r.right, alto)
        Ferramenta.Sublinhar -> RectF(r.left, alto - espessura, r.right, alto)
        Ferramenta.Riscar -> {
            // A caixa do texto inclui o espaço de cima das letras altas; o meio das minúsculas fica mais embaixo.
            val meio = alto - altura * 0.40f
            RectF(r.left, meio - espessura / 2f, r.right, meio + espessura / 2f)
        }
        else -> RectF(r.left, baixo, r.right, alto)
    }
}

@SuppressLint("NewApi")
@OptIn(ExperimentalPdfApi::class, ExperimentalMaterial3Api::class)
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
    destaque: Int,
    onNoturno: (Boolean) -> Unit,
    onLeitura: (Boolean) -> Unit,
    suavidade: Int,
    onSuavidade: (Int) -> Unit,
    somenteCaneta: Boolean,
    onSomenteCaneta: (Boolean) -> Unit,
    onVoltar: () -> Unit,
) {
    val ctx = LocalContext.current
    val somenteCanetaAgora by androidx.compose.runtime.rememberUpdatedState(somenteCaneta)
    // O gesto do desenho vive mais que uma composição: lê sempre a suavidade de agora.
    val suavidadeAgora by androidx.compose.runtime.rememberUpdatedState(suavidade)
    val escopo = rememberCoroutineScope()
    val suportado = remember { SdkExtensions.getExtensionVersion(Build.VERSION_CODES.S) >= 13 }
    val editorOk = remember { edicaoSuportada() }
    var doc by remember { mutableStateOf<PdfDocument?>(null) }
    var erro by remember { mutableStateOf<String?>(null) }
    var recarga by remember { mutableIntStateOf(0) }
    val estado = rememberPdfViewerState()
    var restaurou by remember { mutableStateOf(false) }
    var dialogoPagina by remember { mutableStateOf(false) }
    var dialogoInfo by remember { mutableStateOf(false) }
    var dialogoSenha by remember { mutableStateOf(false) }
    var folhaMenu by remember { mutableStateOf(false) }
    var pontoTexto by remember { mutableStateOf<PdfPoint?>(null) }
    var selCaixa by remember { mutableStateOf<Marca?>(null) }
    var apresentando by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var senha by remember { mutableStateOf<String?>(null) }
    var pedirSenha by remember { mutableStateOf(false) }
    var senhaErrada by remember { mutableStateOf(false) }
    var editandoCaixa by remember { mutableStateOf<Marca?>(null) }
    var folhaVisual by remember { mutableStateOf(false) }
    var folhaMarcadores by remember { mutableStateOf(false) }
    var painelSumario by remember { mutableStateOf(false) }
    var sumario by remember { mutableStateOf<List<EntradaSumario>>(emptyList()) }
    var cheia by remember { mutableStateOf(false) }
    // Em tela cheia, um toque esconde ou mostra tudo o que cobre a folha.
    var ocultar by remember { mutableStateOf(false) }
    LaunchedEffect(cheia) { if (!cheia) ocultar = false }
    var zoomBase by remember { mutableStateOf(0f) }
    var recolhida by remember { mutableStateOf(false) }
    var confirmaLimpar by remember { mutableStateOf(false) }
    var tamanhoPdf by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
    var dialogoRenomear by remember { mutableStateOf(false) }
    var modificado by remember { mutableStateOf(data) }

    // Marcação
    var barra by remember { mutableStateOf(false) }
    var ferramenta by remember { mutableStateOf<Ferramenta?>(null) }
    // Seleção de texto própria (o componente de PDF não mostra alças)
    var selTexto by remember { mutableStateOf<SelTexto?>(null) }
    var zonasSel by remember { mutableStateOf(listOf<androidx.compose.ui.geometry.Rect>()) }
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
    var desenhando by remember { mutableStateOf(false) }
    var caneta by remember { mutableStateOf(Pincel(coresDesenho[1], 4)) }
    var marcador by remember { mutableStateOf(Pincel(coresDesenho[4], 24)) }
    // Painel de espessura e cores: some quando o desenho começa.
    var painelPincel by remember { mutableStateOf(false) }
    var escondido by remember { mutableStateOf(false) }
    var tracoAtual by remember { mutableStateOf<TracoPdf?>(null) }
    // Último traço à mão: se a caneta perde o contato por um instante e volta ao lado, o traço continua.
    val ultimoTraco = remember { arrayOfNulls<UltimoTraco>(1) }
    // Cada ferramenta guarda a sua cor.
    val coresEscolhidas = remember { androidx.compose.runtime.mutableStateMapOf<Ferramenta, Color>() }
    var pincelForma by remember { mutableStateOf(Pincel(coresDesenho[1], 4)) }
    var forma by remember { mutableStateOf(Forma.Quadrado) }
    // Forma escolhida para arrastar (a última feita ou a tocada).
    var selForma by remember { mutableStateOf<Marca?>(null) }
    var esticando by remember { mutableStateOf(false) }
    val desfazer = remember { mutableStateListOf<Marca>() }
    val refazer = remember { mutableStateListOf<Marca>() }
    // Linha de base e tamanho da fonte do texto, para o riscado e o sublinhado caírem no lugar certo.
    val medidor = remember(uri, recarga, senha) { Medidor(ctx, Uri.parse(uri), senha) }
    androidx.compose.runtime.DisposableEffect(medidor) { onDispose { medidor.fechar() } }
    // Linhas da marcação em andamento (enquanto o dedo arrasta).
    var previaLinhas by remember { mutableStateOf<List<LinhaPdf>>(emptyList()) }
    fun corDe(f: Ferramenta?): Color = coresEscolhidas[f]
        ?: if (f == Ferramenta.Marcar || f == Ferramenta.Comentario) coresMarcar[0] else coresLinha[0]
    val cor = corDe(ferramenta)
    var confirmaSair by remember { mutableStateOf(false) }
    // Formulário preenchido e ainda não salvo; ao sair, pergunta se salva ou descarta.
    var formMudou by remember { mutableStateOf(false) }
    var confirmaForm by remember { mutableStateOf(false) }
    var pendente by remember { mutableStateOf<EditablePdfDocument?>(null) }
    val ocupado = remember { booleanArrayOf(false) }
    // Último ponto do dedo que chegou enquanto a prévia anterior ainda era calculada.
    val proxima = remember { arrayOfNulls<Triple<Ferramenta, PdfPoint, PdfPoint>>(1) }
    val geracao = remember { intArrayOf(0) }

    // Busca
    var buscando by remember { mutableStateOf(false) }
    var consulta by remember { mutableStateOf("") }
    var achados by remember { mutableStateOf<List<Achado>>(emptyList()) }
    var atual by remember { mutableIntStateOf(0) }
    var buscou by remember { mutableStateOf(false) }
    val foco = remember { FocusRequester() }
    // Alfa baixo escurece o amarelo sobre o texto (fica verde-oliva), então os dois são bem opacos.
    val corOutros = Color(0xE6FFF176).toArgb()
    val corAtual = Color(0xFFFFD600).toArgb()

    fun aviso(t: String) = Toast.makeText(ctx, t, Toast.LENGTH_SHORT).show()

    /** O visualizador não redesenha na hora uma anotação nova: as marcações feitas aparecem como destaques. */
    fun marcasVisuais(): List<Highlight> = desfazer.filter { it.caixa == null && it.linhas.isEmpty() && it.traco == null }.flatMap { m ->
        m.formas.map { r -> Highlight(PdfRect(m.pagina, r.left, r.top, r.right, r.bottom), m.visual) }
    }

    fun pintarMarcas() {
        previaLinhas = emptyList()
        tracoAtual = null
        estado.setHighlights(marcasVisuais())
    }

    /** O visualizador só redesenha as páginas quando algo mexe nelas: dá um empurrãozinho de 1 pixel e volta. */
    fun atualizarVisor() {
        escopo.launch {
            delay(60)
            estado.zoomScroll {
                scrollBy(Offset(0f, 1f))
                scrollBy(Offset(0f, -1f))
            }
        }
    }

    fun pintar(lista: List<Achado>, indice: Int) {
        estado.setHighlights(
            lista.flatMapIndexed { i, a ->
                a.retangulos.map { r ->
                    Highlight(PdfRect(a.pagina, r.left, r.top, r.right, r.bottom), if (i == indice) corAtual else corOutros)
                }
            },
        )
    }

    suspend fun irPara(lista: List<Achado>, indice: Int) {
        atual = indice
        pintar(lista, indice)
        val r = lista[indice].retangulos.first()
        estado.scrollToPosition(PdfPoint(lista[indice].pagina, r.left, r.top))
    }

    fun buscar() {
        val d = doc ?: return
        if (consulta.isBlank()) return
        escopo.launch {
            val res = d.searchDocument(consulta, 0 until d.pageCount)
            val lista = mutableListOf<Achado>()
            for (k in 0 until res.size()) {
                val pg = res.keyAt(k)
                res.valueAt(k).forEach { m -> lista += Achado(pg, m.bounds) }
            }
            achados = lista
            buscou = true
            atual = 0
            if (lista.isNotEmpty()) irPara(lista, 0) else estado.setHighlights(emptyList())
        }
    }

    fun fecharBusca() {
        buscando = false
        consulta = ""
        achados = emptyList()
        buscou = false
        pintarMarcas()
    }

    // ---- Marcação ----

    fun corDaMarca(f: Ferramenta, preview: Boolean): Int {
        val alfa = if (f == Ferramenta.Marcar && !preview) 0xA0 else 0xFF
        return Color(cor.red, cor.green, cor.blue, alfa / 255f).toArgb()
    }

    fun ehLinha(f: Ferramenta) = f == Ferramenta.Riscar || f == Ferramenta.Sublinhar

    /** Linhas vetoriais do riscado ou sublinhado, na altura medida pela linha de base do texto. */
    suspend fun linhasDe(f: Ferramenta, pagina: Int, retangulos: List<RectF>): List<LinhaPdf> = withContext(Dispatchers.IO) {
        val argb = Color(cor.red, cor.green, cor.blue, 1f).toArgb()
        retangulos.map { r ->
            val m = medidor.medir(pagina, r)
            if (m != null) {
                val esp = max(0.5f, m.tam * 0.08f)
                val y = if (f == Ferramenta.Riscar) m.base - m.tam * 0.28f else m.base + m.tam * 0.12f
                LinhaPdf(pagina, m.x1, m.x2, y, esp, argb)
            } else {
                // Sem texto medido (página escaneada): usa a caixa da linha.
                val alto = max(r.top, r.bottom)
                val baixo = min(r.top, r.bottom)
                val h = alto - baixo
                val esp = max(0.9f, h * 0.09f)
                LinhaPdf(pagina, r.left, r.right, if (f == Ferramenta.Riscar) alto - h * 0.40f else alto - esp / 2f, esp, argb)
            }
        }
    }

    /** Blocos do marca-texto: altura igual em toda a linha (da linha de base), largura só das letras marcadas. */
    suspend fun formasMarca(pagina: Int, retangulos: List<RectF>): List<RectF> = withContext(Dispatchers.IO) {
        retangulos.map { r ->
            val m = medidor.medir(pagina, r)
            if (m != null) RectF(m.x1, m.base - m.tam * 0.85f, m.x2, m.base + m.tam * 0.22f)
            else RectF(r.left, min(r.top, r.bottom), r.right, max(r.top, r.bottom))
        }
    }

    fun previa(f: Ferramenta, a: PdfPoint, b: PdfPoint) {
        val d = doc ?: return
        if (ocupado[0]) {
            proxima[0] = Triple(f, a, b)
            return
        }
        ocupado[0] = true
        val g = geracao[0]
        escopo.launch {
            try {
                if (ehLinha(f)) {
                    val ls = linhasDe(f, a.pageNum, retangulosDoTexto(d, a, b))
                    if (g == geracao[0]) previaLinhas = ls
                    return@launch
                }
                val formas = formasMarca(a.pageNum, retangulosDoTexto(d, a, b))
                if (g == geracao[0]) {
                    estado.setHighlights(
                        marcasVisuais() +
                            formas.map { Highlight(PdfRect(a.pageNum, it.left, it.top, it.right, it.bottom), corDaMarca(f, true)) },
                    )
                }
            } finally {
                ocupado[0] = false
                val resto = proxima[0]
                proxima[0] = null
                if (resto != null && g == geracao[0]) previa(resto.first, resto.second, resto.third)
            }
        }
    }

    fun aplicar(f: Ferramenta, a: PdfPoint, b: PdfPoint) {
        val d = doc ?: return
        geracao[0]++
        proxima[0] = null
        escopo.launch {
            try {
                if (ehLinha(f)) {
                    val ls = linhasDe(f, a.pageNum, retangulosDoTexto(d, a, b, true))
                    if (ls.isNotEmpty()) {
                        val formas = ls.map { RectF(it.x1, it.y - 3f, it.x2, it.y + 3f) }
                        desfazer.add(Marca(emptyList(), a.pageNum, formas, ls[0].cor, emptyList(), null, ls))
                        refazer.clear()
                    }
                    pintarMarcas()
                    return@launch
                }
                val formas = formasMarca(a.pageNum, retangulosDoTexto(d, a, b, true))
                // Mostra a marca já, antes de o editor guardar: sem isso ela sumia e voltava.
                estado.setHighlights(
                    marcasVisuais() +
                        formas.map { Highlight(PdfRect(a.pageNum, it.left, it.top, it.right, it.bottom), corDaMarca(f, true)) },
                )
                val editavel = d as? EditablePdfDocument ?: return@launch
                if (formas.isEmpty()) return@launch
                val argb = corDaMarca(f, false)
                val anotacao = HighlightAnnotation(a.pageNum, formas, argb)
                val rascunho = MutableEditsDraft()
                rascunho.insert(anotacao)
                val ids = editavel.applyEdits(rascunho.toEditsDraft())
                val visual = Color(argb).copy(alpha = 1f).toArgb()
                desfazer.add(Marca(ids, a.pageNum, formas, visual, listOf(anotacao)))
                refazer.clear()
                pintarMarcas()
            } catch (e: Exception) {
                android.util.Log.e("LeitorPdf", "marcar", e)
                pintarMarcas()
                aviso("Não foi possível marcar")
            }
        }
    }

    fun desfazerUltima() {
        val ultima = desfazer.lastOrNull() ?: return
        val editavel = doc as? EditablePdfDocument ?: return
        escopo.launch {
            try {
                if (ultima.ids.isNotEmpty()) {
                    val rascunho = MutableEditsDraft()
                    ultima.ids.forEach { rascunho.remove(it, ultima.pagina) }
                    editavel.applyEdits(rascunho.toEditsDraft())
                }
                if (selCaixa === ultima) selCaixa = null
                desfazer.removeAt(desfazer.lastIndex)
                refazer.add(ultima)
                pintarMarcas()
                atualizarVisor()
            } catch (e: Exception) {
                android.util.Log.e("LeitorPdf", "desfazer", e)
                aviso("Não foi possível desfazer")
            }
        }
    }

    fun refazerUltima() {
        val marca = refazer.lastOrNull() ?: return
        val editavel = doc as? EditablePdfDocument ?: return
        escopo.launch {
            try {
                var ids = emptyList<String>()
                if (marca.anotacoes.isNotEmpty()) {
                    val rascunho = MutableEditsDraft()
                    marca.anotacoes.forEach { rascunho.insert(it) }
                    ids = editavel.applyEdits(rascunho.toEditsDraft())
                }
                refazer.removeAt(refazer.lastIndex)
                desfazer.add(Marca(ids, marca.pagina, marca.formas, marca.visual, marca.anotacoes, marca.caixa, marca.linhas, marca.traco))
                pintarMarcas()
                atualizarVisor()
            } catch (e: Exception) {
                android.util.Log.e("LeitorPdf", "refazer", e)
                aviso("Não foi possível refazer")
            }
        }
    }

    fun caixaDaMarca(c: Caixa): Marca {
        val (w, h) = medirCaixa(c)
        return Marca(emptyList(), c.pagina, listOf(RectF(c.x, c.y, c.x + w, c.y + h)), 0, emptyList(), c)
    }

    /** Texto e comentário ficam só na tela (podem ser movidos e redimensionados) e entram no PDF ao salvar. */
    fun adicionarTexto(f: Ferramenta, p: PdfPoint, texto: String) {
        val d = doc ?: return
        val comentario = f == Ferramenta.Comentario
        escopo.launch {
            try {
                val pagina = d.getPageInfo(p.pageNum)
                val (largura, altura) = medirCaixa(Caixa(p.pageNum, 0f, 0f, texto, comentario, cor.toArgb()))
                val esquerda = p.x.coerceIn(0f, max(0f, pagina.width - largura))
                // O comentário é um balão: o rabinho aponta para o ponto tocado, então o balão fica acima dele.
                val topoDesejado = if (comentario) p.y - altura else p.y
                val topo = topoDesejado.coerceIn(0f, max(0f, pagina.height - altura))
                val marca = caixaDaMarca(Caixa(p.pageNum, esquerda, topo, texto, comentario, cor.toArgb()))
                desfazer.add(marca)
                refazer.clear()
                selCaixa = marca
            } catch (e: Exception) {
                android.util.Log.e("LeitorPdf", "texto", e)
                aviso("Não foi possível adicionar")
            }
        }
    }

    /** Troca a caixa [antiga] por uma nova (mover, redimensionar, editar), mantendo a ordem do Desfazer. */
    fun trocarCaixa(antiga: Marca, nova: Caixa): Marca? {
        val i = desfazer.indexOf(antiga)
        if (i < 0) return null
        val marca = caixaDaMarca(nova)
        desfazer[i] = marca
        if (selCaixa === antiga) selCaixa = marca
        return marca
    }

    /** Caixa de texto sob o ponto (a de cima primeiro). */
    fun caixaEm(p: PdfPoint): Marca? = desfazer.lastOrNull { m ->
        m.caixa != null && m.pagina == p.pageNum && m.formas.first().let { r ->
            p.x in (r.left - 6f)..(r.right + 6f) && p.y in (r.top - 6f)..(r.bottom + 6f)
        }
    }

    /** Apaga de uma vez todas as marcações desta edição que ainda não foram salvas. */
    fun limparTudo() {
        if (desfazer.isEmpty()) return
        val editavel = doc as? EditablePdfDocument ?: return
        escopo.launch {
            try {
                val rascunho = MutableEditsDraft()
                desfazer.forEach { m -> m.ids.forEach { rascunho.remove(it, m.pagina) } }
                if (desfazer.any { it.ids.isNotEmpty() }) editavel.applyEdits(rascunho.toEditsDraft())
                selCaixa = null
                desfazer.clear()
                refazer.clear()
                pintarMarcas()
                atualizarVisor()
            } catch (e: Exception) {
                android.util.Log.e("LeitorPdf", "limpar", e)
                aviso("Não foi possível limpar")
            }
        }
    }

    /** Apaga a marcação que está sob o toque (só as feitas nesta edição). */
    fun apagarEm(p: PdfPoint) {
        val alvo = desfazer.lastOrNull { m ->
            m.pagina == p.pageNum && (
                // O que está escondido não pode ser apagado sem ver.
                (!escondido && m.traco?.toca(p.x, p.y) == true) || m.formas.any { r ->
                    p.x in (min(r.left, r.right) - 4f)..(max(r.left, r.right) + 4f) &&
                        p.y in (min(r.top, r.bottom) - 4f)..(max(r.top, r.bottom) + 4f)
                }
                )
        } ?: return
        val editavel = doc as? EditablePdfDocument ?: return
        // Sai da lista na hora: ao arrastar a borracha, a mesma marca não pode ser apagada duas vezes.
        if (selCaixa === alvo) selCaixa = null
        desfazer.remove(alvo)
        escopo.launch {
            try {
                if (alvo.ids.isNotEmpty()) {
                    val rascunho = MutableEditsDraft()
                    alvo.ids.forEach { rascunho.remove(it, alvo.pagina) }
                    editavel.applyEdits(rascunho.toEditsDraft())
                }
                pintarMarcas()
                atualizarVisor()
            } catch (e: Exception) {
                android.util.Log.e("LeitorPdf", "apagar", e)
                aviso("Não foi possível apagar")
            }
        }
    }

    /** Sai do modo de marcação. As marcações ficam só na memória do documento aberto: recarrega o arquivo. */
    fun fecharBarra() {
        barra = false
        recolhida = false
        ferramenta = null
        selCaixa = null
        escondido = false
        desfazer.clear()
        refazer.clear()
        formMudou = false
        estado.setHighlights(emptyList())
        doc = null
        erro = null
        restaurou = false
        recarga++
    }

    // Mantendo o nome, salva em cima do próprio arquivo; com outro nome, cria um arquivo novo.
    val sugestao = nome.removeSuffix(".pdf").removeSuffix(".PDF")
    var dialogoSalvar by remember { mutableStateOf(false) }
    // Enquanto grava, uma caixa trava a tela: um segundo toque em Salvar começava outra gravação junto.
    var salvando by remember { mutableStateOf(false) }
    // Grava no próprio arquivo (nome igual) ou num novo em Documentos/Leitor PDF (sem ".pdf": a extensão é posta aqui).
    fun gravar(nomeEscolhido: String) {
        val editavel = pendente
        pendente = null
        if (editavel == null || salvando) return
        salvando = true
        escopo.launch {
            var destino: Uri? = null
            val temps = ArrayList<java.io.File>()
            try {
                // Textos e comentários só entram no PDF agora, escritos como texto de verdade (PdfBox).
                val caixas = desfazer.mapNotNull { it.caixa }
                val linhas = desfazer.flatMap { it.linhas }
                val tracos = desfazer.mapNotNull { it.traco }
                // Sem marca-texto nem formulário, o arquivo original já serve: não precisa passar pelo editor (lento).
                // Arquivo na nuvem é sempre pelo editor: reler o original sem internet travaria o "Salvando".
                val peloEditor = formMudou || desfazer.any { it.ids.isNotEmpty() } || !ehLocal(ctx, Uri.parse(uri))
                val pronto = withContext(Dispatchers.IO) {
                    fun novoTemp() = java.io.File.createTempFile("salvar", ".pdf", ctx.cacheDir).also { temps.add(it) }
                    val copia = novoTemp()
                    if (peloEditor) {
                        android.os.ParcelFileDescriptor.open(
                            copia,
                            android.os.ParcelFileDescriptor.MODE_READ_WRITE or android.os.ParcelFileDescriptor.MODE_TRUNCATE,
                        ).use { pfd ->
                            val handle = editavel.createWriteHandle()
                            handle.writeTo(pfd)
                            handle.close()
                        }
                    } else {
                        val entrada = ctx.contentResolver.openInputStream(Uri.parse(uri))
                            ?: throw IllegalStateException("sem acesso ao arquivo")
                        entrada.use { i -> copia.outputStream().use { i.copyTo(it) } }
                    }
                    // Com senha, passa sempre pela PdfBox: é ela que protege de novo.
                    if (caixas.isEmpty() && linhas.isEmpty() && tracos.isEmpty() && senha == null) {
                        copia
                    } else {
                        novoTemp().also { f -> f.outputStream().use { gravarCaixas(ctx, copia, caixas, it, senha, linhas, tracos) } }
                    }
                }
                // O arquivo já está pronto no temporário: só então o original é tocado.
                val noOriginal = nomeEscolhido == sugestao.trim() && withContext(Dispatchers.IO) {
                    regravar(ctx, Uri.parse(uri), pronto, java.io.File.createTempFile("antes", ".pdf", ctx.cacheDir).also { temps.add(it) })
                }
                if (!noOriginal) {
                    withContext(Dispatchers.IO) {
                        val saidaUri = criarEmDocumentos(ctx, "$nomeEscolhido.pdf")
                            ?: throw IllegalStateException("sem acesso ao destino")
                        destino = saidaUri
                        val saida = ctx.contentResolver.openOutputStream(saidaUri, "wt")
                            ?: throw IllegalStateException("sem acesso ao destino")
                        saida.use { out -> pronto.inputStream().use { it.copyTo(out) } }
                    }
                }
                aviso(if (noOriginal) "Salvo" else "Salvo em Documentos/Leitor PDF")
                formMudou = false
                barra = false
                recolhida = false
                ferramenta = null
                selCaixa = null
                desfazer.clear()
                refazer.clear()
                val novo = destino
                if (novo != null) {
                    onSalvou(novo)
                } else {
                    // Mesmo arquivo: relê do disco, já com o que foi desenhado.
                    fecharBarra()
                    onArquivoMudou()
                }
            } catch (e: Exception) {
                android.util.Log.e("LeitorPdf", "salvar", e)
                // Não deixa um arquivo vazio para trás.
                destino?.let { try { ctx.contentResolver.delete(it, null, null) } catch (_: Exception) {} }
                aviso("Não foi possível salvar")
            } finally {
                temps.forEach { it.delete() }
                salvando = false
            }
        }
    }

    // Sem permissão de escrita no original (WhatsApp, Drive etc.): guarda uma cópia na pasta do app, em Documentos.
    fun copiarParaApp(nomeNovo: String, trocar: Boolean) {
        escopo.launch {
            val novo = withContext(Dispatchers.IO) { copiarParaPastaDoApp(ctx, Uri.parse(uri), nomeNovo) }
            if (novo != null) {
                aviso("Salvo em Documentos/Leitor PDF")
                if (trocar) onRenomeado(novo, nomeNovo)
            } else {
                aviso("Não foi possível salvar")
            }
        }
    }

    fun salvar() {
        val editavel = doc as? EditablePdfDocument ?: return
        if (salvando) return
        if (desfazer.isEmpty() && !formMudou) {
            fecharBarra()
            return
        }
        pendente = editavel
        dialogoSalvar = true
    }

    fun tentarSairDaBarra() {
        if (desfazer.isNotEmpty()) confirmaSair = true else fecharBarra()
    }

    val view = androidx.compose.ui.platform.LocalView.current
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

    // O componente conta o zoom a partir de outra base: mostramos 100% no ajuste inicial da página.
    val zoomRelativo = if (zoomBase > 0f) estado.zoom / zoomBase else 1f

    /** Muda o zoom mantendo o ponto [foco] (na tela) parado, e move a página por [mover] (pinça com dois dedos). */
    fun zoomEm(novo: Float, foco: Offset, mover: Offset = Offset.Zero) {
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

    val escuroTema = LocalEscuro.current
    androidx.compose.runtime.DisposableEffect(noturno, escuroTema) {
        val janela = (view.context as? android.app.Activity)?.window
        val controle = janela?.let { androidx.core.view.WindowCompat.getInsetsController(it, view) }
        controle?.isAppearanceLightStatusBars = !(noturno || escuroTema)
        onDispose { controle?.isAppearanceLightStatusBars = !escuroTema }
    }

    fun mudarZoom(fator: Float) {
        val base = if (zoomBase > 0f) zoomBase else 1f
        val centro = Offset(tamanhoPdf.width / 2f, tamanhoPdf.height / 2f)
        zoomEm(base * fator.coerceIn(0.25f, 6f), centro)
    }

    BackHandler(enabled = cheia) { cheia = false }
    BackHandler(enabled = buscando && !cheia) { fecharBusca() }
    BackHandler(enabled = barra && !buscando) { tentarSairDaBarra() }
    BackHandler(enabled = formMudou && !barra && !cheia && !buscando) { confirmaForm = true }

    LaunchedEffect(uri, recarga, senha) {
        if (!suportado) return@LaunchedEffect
        if (modificado <= 0) {
            modificado = withContext(Dispatchers.IO) { lerModificado(ctx, Uri.parse(uri)) }
        }
        // Tenta algumas vezes: um arquivo recém-criado pode demorar para ficar legível.
        for (tentativa in 1..3) {
            try {
                // Por padrão o componente não desenha anotações (marca-texto etc.): liga a renderização.
                val parametros = RenderParams(
                    renderMode = RenderParams.RENDER_MODE_FOR_DISPLAY,
                    renderFlags = RenderParams.FLAG_RENDER_HIGHLIGHT_ANNOTATIONS or
                        RenderParams.FLAG_RENDER_TEXT_ANNOTATIONS or
                        RenderParams.FLAG_RENDER_STAMP_ANNOTATIONS or
                        RenderParams.FLAG_RENDER_FREETEXT,
                )
                // Fora da thread principal: arquivo na nuvem sem internet trava aqui e dava "não está respondendo".
                suspend fun carregar(): PdfDocument {
                    val pfd = withContext(Dispatchers.IO) {
                        ctx.contentResolver.openFileDescriptor(Uri.parse(uri), "r")
                    } ?: throw java.io.IOException("sem acesso ao arquivo")
                    return pfd.use { SandboxedPdfLoader(ctx).openDocument(Uri.parse(uri), it, senha, parametros) }
                }
                // O primeiro PDF aberto depois que o app inicia vem sem os campos de formulário (o componente
                // do Android ainda está subindo). Abre uma vez antes, e só então a que vai para a tela.
                val aquecimento = if (visorAquecido) null else carregar()
                doc = try {
                    carregar()
                } finally {
                    aquecimento?.close()
                }
                visorAquecido = true
                if (senha != null) withContext(Dispatchers.IO) { Miniaturas.marcarSenha(ctx, uri) }
                erro = null
                return@LaunchedEffect
            } catch (e: androidx.pdf.PdfPasswordException) {
                // Pede a senha numa janela; se já havia uma senha, ela estava errada.
                senhaErrada = senha != null
                pedirSenha = true
                // Na nuvem não há miniatura que descubra a senha: o cartão fica sabendo por aqui.
                withContext(Dispatchers.IO) { Miniaturas.marcarSenha(ctx, uri) }
                erro = null
                return@LaunchedEffect
            } catch (e: SecurityException) {
                android.util.Log.e("LeitorPdf", "sem permissão", e)
                erro = "Não foi possível abrir: sem permissão para abrir este PDF."
            } catch (e: java.io.FileNotFoundException) {
                android.util.Log.e("LeitorPdf", "arquivo não encontrado", e)
                erro = "Arquivo indisponível"
            } catch (e: Exception) {
                android.util.Log.e("LeitorPdf", "falha ao abrir (tentativa $tentativa)", e)
                erro = "Não foi possível abrir este PDF."
            }
            delay(700)
        }
    }

    // Sumário do PDF: lido fora da tela principal, quando o arquivo termina de abrir.
    LaunchedEffect(doc != null, uri, senha) {
        sumario = if (doc == null) emptyList()
        else withContext(Dispatchers.IO) { lerSumario(ctx, Uri.parse(uri), senha) }
    }

    LaunchedEffect(buscando) { if (buscando) foco.requestFocus() }

    // Mede o texto da página antes do primeiro traço: na hora de marcar, isso demorava.
    LaunchedEffect(barra, estado.firstVisiblePage, medidor) {
        if (!barra) return@LaunchedEffect
        val primeira = estado.firstVisiblePage
        val total = doc?.pageCount ?: return@LaunchedEffect
        withContext(Dispatchers.IO) {
            for (p in primeira..min(primeira + 1, total - 1)) medidor.glifos(p)
        }
    }

    // Guarda a página atual quando a leitura para de mudar.
    LaunchedEffect(estado.firstVisiblePage, restaurou) {
        if (restaurou) {
            delay(500)
            onPagina(estado.firstVisiblePage)
        }
    }

    val cinza = MaterialTheme.colorScheme.onSurfaceVariant
    val normal = MaterialTheme.colorScheme.onSurface

    // Modo de leitura: o tom de papel cobre a tela toda (barra, fundo entre as páginas e a página).
    val tomLeitura = remember {
        ColorFilter.colorMatrix(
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
    }
    val aplicaTomLeitura = Modifier.drawWithContent {
        if (!leitura || noturno) {
            drawContent()
        } else {
            drawIntoCanvas { canvas ->
                val tinta = Paint().apply { colorFilter = tomLeitura }
                canvas.saveLayer(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height), tinta)
                drawContent()
                canvas.restore()
            }
        }
    }

    // Tela larga (tablet) tem espaço: a busca abre na barra sem esconder o resto.
    val larga = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 600

    /** Fechar, campo, contagem e setas da busca. */
    @Composable
    fun RowScope.CorpoBusca(normal: Color, cinza: Color) {
        IconButton(onClick = { fecharBusca() }) {
            Icon(Icons.Rounded.Close, contentDescription = "Fechar", tint = normal)
        }
        TextField(
            value = consulta,
            onValueChange = { consulta = it; buscou = false },
            placeholder = { Text("Buscar") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { buscar() }),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
            ),
            modifier = Modifier.weight(1f).focusRequester(foco),
        )
        if (buscou) {
            Text(
                if (achados.isEmpty()) "0" else "${atual + 1}/${achados.size}",
                color = cinza,
                style = MaterialTheme.typography.labelLarge,
            )
            IconButton(
                enabled = achados.isNotEmpty(),
                onClick = { escopo.launch { irPara(achados, (atual - 1 + achados.size) % achados.size) } },
            ) { Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Anterior", tint = normal) }
            IconButton(
                enabled = achados.isNotEmpty(),
                onClick = { escopo.launch { irPara(achados, (atual + 1) % achados.size) } },
            ) { Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Próximo", tint = normal) }
        } else {
            IconButton(onClick = { buscar() }) {
                Icon(Icons.Rounded.Search, contentDescription = "Buscar", tint = normal)
            }
        }
    }

    Box(
        Modifier.fillMaxSize().then(aplicaTomLeitura)
            .background(if (noturno) Color.Black else MaterialTheme.colorScheme.background),
    ) {
        if (!cheia) Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 4.dp).height(56.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // No modo noturno a barra fica sobre preto: letras e ícones claros.
            val normal = if (noturno) Color(0xFFE8E8EA) else normal
            val cinza = if (noturno) Color(0xFFB4B7BD) else cinza
            if (barra) {
                // Sai da edição (se houver marcações não salvas, pergunta antes).
                IconButton(onClick = { tentarSairDaBarra() }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Fechar", tint = normal)
                }
                Text(
                    "Salvar",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    modifier = Modifier
                        .padding(start = 12.dp)
                        .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp))
                        .clickable { salvar() }
                        .padding(horizontal = 18.dp, vertical = 8.dp),
                )
                Box(Modifier.weight(1f))
                IconButton(enabled = desfazer.isNotEmpty(), onClick = { desfazerUltima() }) {
                    Icon(
                        Icons.AutoMirrored.Rounded.Undo, contentDescription = "Desfazer",
                        tint = if (desfazer.isNotEmpty()) normal else cinza.copy(alpha = 0.4f),
                    )
                }
                IconButton(enabled = refazer.isNotEmpty(), onClick = { refazerUltima() }) {
                    Icon(
                        Icons.AutoMirrored.Rounded.Redo, contentDescription = "Refazer",
                        tint = if (refazer.isNotEmpty()) normal else cinza.copy(alpha = 0.4f),
                    )
                }
            } else if (buscando && !larga) {
                CorpoBusca(normal, cinza)
            } else {
                IconButton(onClick = {
                    if (barra) tentarSairDaBarra() else if (formMudou) confirmaForm = true else onVoltar()
                }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar", tint = normal)
                }
                if (buscando) {
                    // Tela larga (tablet): o campo abre no meio da barra, sem esconder os outros botões.
                    CorpoBusca(normal, cinza)
                } else {
                    Box(Modifier.weight(1f))
                    IconButton(onClick = { buscando = true }, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Rounded.Search, contentDescription = "Buscar", tint = cinza)
                    }
                }
                IconButton(onClick = { folhaVisual = true }, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Rounded.Visibility, contentDescription = "Visualização", tint = cinza)
                }
                IconButton(onClick = { cheia = true; apresentando = true }, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Rounded.Slideshow, contentDescription = "Apresentar", tint = cinza)
                }
                // Zoom
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.Transparent,
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.padding(horizontal = 2.dp),
                ) {
                    Row(Modifier.height(36.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(32.dp).clickable { mudarZoom(zoomRelativo - 0.25f) },
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Rounded.ZoomOut, contentDescription = "Diminuir", tint = normal, modifier = Modifier.size(20.dp)) }
                        Text(
                            "${(zoomRelativo * 100).roundToInt()}%",
                            color = normal,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.widthIn(min = 34.dp),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                        Box(
                            Modifier.size(32.dp).clickable { mudarZoom(zoomRelativo + 0.25f) },
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Rounded.ZoomIn, contentDescription = "Aumentar", tint = normal, modifier = Modifier.size(20.dp)) }
                    }
                }
                IconButton(onClick = { cheia = true }, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Rounded.Fullscreen, contentDescription = "Tela cheia", tint = cinza)
                }
                IconButton(onClick = { folhaMenu = true }, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "Menu", tint = cinza)
                }
            }
        }

        val corpo = if (cheia) Modifier.fillMaxSize() else Modifier.fillMaxSize().statusBarsPadding().padding(top = 56.dp)
        when {
            !suportado -> Mensagem("Este aparelho não tem o componente de PDF do Android (extensão 13).", corpo)
            erro != null && doc == null -> Box(corpo, contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(erro!!, color = cinza, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 32.dp, vertical = 12.dp))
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
                            onClick = onRemover,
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
            doc == null -> Mensagem("Abrindo…", corpo)
            else -> {
                // Com uma ferramenta ligada, um dedo só marca as palavras. Para rolar ou dar zoom,
                // toque na ferramenta de novo para desligar.
                val gestos = Modifier.pointerInput(ferramenta, cor) {
                    val f = ferramenta ?: return@pointerInput
                    val porToque = f == Ferramenta.Texto || f == Ferramenta.Comentario || f == Ferramenta.Apagar
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        // Modo caneta: o dedo não desenha; passa direto e o visor rola e dá zoom.
                        val desenhaAqui = f == Ferramenta.Caneta || f == Ferramenta.Marcador || f == Ferramenta.Formas
                        if (desenhaAqui && somenteCanetaAgora && down.type != androidx.compose.ui.input.pointer.PointerType.Stylus) {
                            return@awaitEachGesture
                        }
                        down.consume()
                        val inicio = estado.visibleOffsetToPdfPoint(down.position)
                        // Texto e comentário já colocados: arrastar move, a alça do canto muda o tamanho,
                        // tocar na caixa selecionada edita o texto.
                        if ((f == Ferramenta.Texto || f == Ferramenta.Comentario) && inicio != null) {
                            val sel = selCaixa
                            var alvo: Marca? = null
                            var redim = false
                            var lado = false
                            if (sel != null && sel.pagina == inicio.pageNum) {
                                val r = sel.formas.first()
                                val canto = estado.pdfPointToVisibleOffset(PdfPoint(sel.pagina, r.right, r.bottom))
                                val meioLado = estado.pdfPointToVisibleOffset(PdfPoint(sel.pagina, r.right, (r.top + r.bottom) / 2f))
                                if (canto.isSpecified && (canto - down.position).getDistance() < 28.dp.toPx()) {
                                    alvo = sel
                                    redim = true
                                } else if (meioLado.isSpecified && (meioLado - down.position).getDistance() < 28.dp.toPx()) {
                                    alvo = sel
                                    lado = true
                                }
                            }
                            if (alvo == null) alvo = caixaEm(inicio)
                            if (alvo != null) {
                                val orig = alvo.caixa!!
                                val larg0 = alvo.formas.first().width()
                                var atualM: Marca = alvo
                                var mexeu = false
                                var pinca = false
                                var distA = 0f
                                selCaixa = alvo
                                while (true) {
                                    val ev = awaitPointerEvent(PointerEventPass.Initial)
                                    val dedos = ev.changes.filter { it.pressed }
                                    if (dedos.size >= 2) {
                                        // Pinça com a caixa selecionada: muda o tamanho dela.
                                        val dist = (dedos[0].position - dedos[1].position).getDistance()
                                        val cx = atualM.caixa
                                        if (pinca && distA > 0f && cx != null) {
                                            trocarCaixa(atualM, cx.copia(escala = (cx.escala * dist / distA).coerceIn(0.4f, 6f)))?.let { atualM = it }
                                        }
                                        pinca = true
                                        mexeu = true
                                        distA = dist
                                        ev.changes.forEach { it.consume() }
                                        continue
                                    }
                                    if (pinca) {
                                        // Sobrou um dedo depois da pinça: ignora até soltar.
                                        ev.changes.forEach { it.consume() }
                                        if (dedos.isEmpty()) break else continue
                                    }
                                    val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                                    c.consume()
                                    if (!mexeu && (c.position - down.position).getDistance() > viewConfiguration.touchSlop) mexeu = true
                                    if (mexeu) {
                                        val pos = estado.visibleOffsetToPdfPoint(c.position)
                                        if (pos != null && pos.pageNum == orig.pagina) {
                                            val nova = if (redim) {
                                                val e = (orig.escala * (pos.x - orig.x) / larg0).coerceIn(0.4f, 6f)
                                                orig.copia(escala = e)
                                            } else if (lado) {
                                                // Só a largura: o texto quebra de novo dentro da nova largura.
                                                orig.copia(larg = ((pos.x - orig.x) / orig.escala).coerceIn(40f, 600f))
                                            } else {
                                                orig.copia(x = orig.x + (pos.x - inicio.x), y = orig.y + (pos.y - inicio.y))
                                            }
                                            trocarCaixa(atualM, nova)?.let { atualM = it }
                                        }
                                    }
                                    if (!c.pressed) break
                                }
                                if (!mexeu && !redim && !lado && sel === alvo) editandoCaixa = atualM
                                return@awaitEachGesture
                            }
                        }
                        var fim = inicio
                        // Desenho à mão: os pontos começam no toque e ficam na página onde começou.
                        val ehForma = f == Ferramenta.Formas
                        val desenho = ehForma || f == Ferramenta.Caneta || f == Ferramenta.Marcador
                        // Marcando, o painel de cores sai da frente.
                        if (f == Ferramenta.Marcar || f == Ferramenta.Sublinhar || f == Ferramenta.Riscar) painelPincel = false
                        val pontos = ArrayList<android.graphics.PointF>()
                        val pincel = when (f) {
                            Ferramenta.Marcador -> marcador
                            Ferramenta.Formas -> pincelForma
                            else -> caneta
                        }
                        // Traço à mão: média móvel exponencial dos pontos da tela, para alisar o tremor da caneta.
                        // Suavidade 0 não filtra; 10 alisa bastante (e o traço chega um pouco atrasado ao dedo).
                        // Dois estágios em cascata: o segundo alisa o que sobrou do primeiro.
                        val alfa = 1f - 0.094f * suavidadeAgora.coerceIn(0, 10)
                        var suave = Offset.Zero
                        var suave2 = Offset.Zero
                        var ultimoCru: Offset? = null
                        fun juntar(posicao: Offset) {
                            val alvo = if (ehForma) posicao else {
                                if (pontos.isEmpty()) {
                                    suave = posicao
                                    suave2 = posicao
                                } else {
                                    suave += (posicao - suave) * alfa
                                    suave2 += (suave - suave2) * alfa
                                }
                                suave2
                            }
                            val p = estado.visibleOffsetToPdfPoint(alvo) ?: return
                            if (inicio == null || p.pageNum != inicio.pageNum) return
                            if (ehForma) {
                                pontos.clear()
                                // Só um toque não vira forma.
                                if ((posicao - down.position).getDistance() > viewConfiguration.touchSlop) {
                                    pontos.addAll(pontosDaForma(forma, inicio.x, inicio.y, p.x, p.y))
                                }
                                return
                            }
                            val u = pontos.lastOrNull()
                            // Pontos quase em cima um do outro não mudam o desenho.
                            if (u == null || kotlin.math.hypot(p.x - u.x, p.y - u.y) > 0.6f) pontos.add(android.graphics.PointF(p.x, p.y))
                        }
                        fun tracoDe() = TracoPdf(
                            inicio!!.pageNum, pontos.toList(), pincel.grossura / 2f, pincel.cor.toArgb(), f == Ferramenta.Marcador, ehForma,
                            if (!ehForma) 0 else when (forma) { Forma.Seta -> 1; Forma.SetaDupla -> 2; else -> 0 },
                        )
                        // Tocar na forma escolhida (ou no contorno de outra) arrasta em vez de desenhar.
                        // Tocar numa alça da forma escolhida muda o tamanho dela.
                        val escolhida = selForma?.takeIf { ehForma && !escondido && it in desfazer }
                        val alca = escolhida?.traco?.let { t ->
                            t.alcas().map { estado.pdfPointToVisibleOffset(PdfPoint(t.pagina, it.x, it.y)) }
                                .indexOfFirst { it.isSpecified && (it - down.position).getDistance() < 24.dp.toPx() }
                        } ?: -1
                        esticando = false
                        val movendo: Marca? = if (alca >= 0) {
                            escolhida
                        } else if (ehForma && inicio != null && !escondido) {
                            selForma?.takeIf { it in desfazer && it.pagina == inicio.pageNum && it.traco?.envolve(inicio.x, inicio.y) == true }
                                ?: desfazer.lastOrNull {
                                    it.pagina == inicio.pageNum && it.traco?.forma == true && it.traco.toca(inicio.x, inicio.y)
                                }
                        } else {
                            null
                        }
                        var movida = movendo
                        if (ehForma) selForma = movendo
                        if (desenho && movendo == null && inicio != null) {
                            painelPincel = false
                            escondido = false
                            // Contato que voltou logo (menos de 150 ms) e perto de onde o traço parou: é o mesmo traço.
                            val ret = ultimoTraco[0]
                            if (!ehForma && ret != null && ret.ferramenta == f && desfazer.lastOrNull() === ret.marca &&
                                ret.marca.pagina == inicio.pageNum && down.uptimeMillis - ret.quando < 150 &&
                                (down.position - ret.fim).getDistance() < 40.dp.toPx()
                            ) {
                                desfazer.removeAt(desfazer.lastIndex)
                                pontos.addAll(ret.marca.traco!!.pontos)
                                suave = ret.fim
                                suave2 = ret.fim
                            }
                            ultimoTraco[0] = null
                            juntar(down.position)
                            if (pontos.isNotEmpty()) tracoAtual = tracoDe()
                        }
                        var anterior = down.position
                        // 0 aguardando, 1 marcando, 2 pinça (dois dedos)
                        var modo = 0
                        var distAnterior = 0f
                        var centroAnterior = Offset.Zero
                        while (true) {
                            val ev = awaitPointerEvent(PointerEventPass.Initial)
                            // Com a caneta, a palma da mão apoiada não vale como segundo dedo (nem pinça, nem rolagem).
                            val comCaneta = desenho && down.type == androidx.compose.ui.input.pointer.PointerType.Stylus
                            if (comCaneta) ev.changes.forEach { if (it.id != down.id) it.consume() }
                            val ativos = ev.changes.filter { it.pressed && (!comCaneta || it.id == down.id) }
                            if (ativos.size >= 2) {
                                val dist = (ativos[0].position - ativos[1].position).getDistance()
                                val centro = (ativos[0].position + ativos[1].position) / 2f
                                if (modo != 2) {
                                    modo = 2
                                    pintarMarcas() // cancela a marcação que estava em andamento
                                } else if (distAnterior > 0f) {
                                    val fator = dist / distAnterior
                                    val sp = selCaixa
                                    val cp = sp?.caixa
                                    if (sp != null && cp != null && (f == Ferramenta.Texto || f == Ferramenta.Comentario)) {
                                        // Com uma caixa selecionada, a pinça muda o tamanho dela (e não o zoom da página).
                                        trocarCaixa(sp, cp.copia(escala = (cp.escala * fator).coerceIn(0.4f, 6f)))
                                    } else {
                                        val mover = centro - centroAnterior
                                        val base = if (zoomBase > 0f) zoomBase else estado.zoom
                                        val novo = (estado.zoom * fator).coerceIn(base * 0.25f, base * 6f)
                                        zoomEm(novo, centro, mover)
                                    }
                                }
                                distAnterior = dist
                                centroAnterior = centro
                                ev.changes.forEach { it.consume() }
                                continue
                            }
                            if (modo == 2) {
                                // sobrou um dedo depois da pinça: ignora até soltar
                                ev.changes.forEach { it.consume() }
                                if (ativos.isEmpty()) break else continue
                            }
                            val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                            c.consume()
                            if (modo == 0 && (c.position - down.position).getDistance() > viewConfiguration.touchSlop) modo = 1
                            estado.visibleOffsetToPdfPoint(c.position)?.let { fim = it }
                            if (movendo != null) {
                                val p = estado.visibleOffsetToPdfPoint(c.position)
                                val de = movida
                                if (modo == 1 && p != null && de != null && inicio != null && p.pageNum == inicio.pageNum) {
                                    val i = desfazer.indexOf(de)
                                    if (i >= 0) {
                                        val nova = Marca(
                                            emptyList(), inicio.pageNum, emptyList(), 0, emptyList(),
                                            traco = if (alca >= 0) movendo.traco!!.esticado(alca, p.x, p.y)
                                            else movendo.traco!!.movido(p.x - inicio.x, p.y - inicio.y),
                                        )
                                        desfazer[i] = nova
                                        movida = nova
                                        selForma = nova
                                        esticando = alca >= 0
                                    }
                                }
                            } else if (desenho) {
                                if (inicio != null) {
                                    @OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
                                    c.historical.forEach { juntar(it.position) }
                                    juntar(c.position)
                                    ultimoCru = c.position
                                    if (pontos.isNotEmpty()) tracoAtual = tracoDe()
                                }
                            } else if (modo == 1 && !porToque && inicio != null) {
                                previa(f, inicio, fim ?: inicio)
                            }
                            if (modo == 1 && f == Ferramenta.Apagar) {
                                inicio?.let { apagarEm(it) }
                                // Dedo rápido pula pedaços: passa a borracha em todo o caminho.
                                val passos = ((c.position - anterior).getDistance() / 6.dp.toPx()).toInt().coerceIn(1, 40)
                                for (i in 1..passos) {
                                    estado.visibleOffsetToPdfPoint(anterior + (c.position - anterior) * (i / passos.toFloat()))
                                        ?.let { apagarEm(it) }
                                }
                                anterior = c.position
                            }
                            if (!c.pressed) break
                        }
                        esticando = false
                        if (modo == 2 || inicio == null || movendo != null) return@awaitEachGesture
                        if (desenho) {
                            // O filtro fica atrás do dedo: ao soltar, o traço anda até onde o dedo parou.
                            if (!ehForma && pontos.isNotEmpty()) ultimoCru?.let { u -> repeat(80) { juntar(u) } }
                            if (pontos.isNotEmpty()) {
                                val feita = Marca(emptyList(), inicio.pageNum, emptyList(), 0, emptyList(), traco = tracoDe())
                                desfazer.add(feita)
                                refazer.clear()
                                if (ehForma) selForma = feita
                                else ultimoCru?.let { ultimoTraco[0] = UltimoTraco(feita, it, android.os.SystemClock.uptimeMillis(), f) }
                            }
                            tracoAtual = null
                        } else if (!porToque) {
                            if (modo == 1) aplicar(f, inicio, fim ?: inicio)
                        } else if (modo == 0) {
                            if (f == Ferramenta.Apagar) apagarEm(inicio)
                            else if (selCaixa != null) selCaixa = null
                            else pontoTexto = inicio
                        }
                    }
                }
                val filtro: ColorFilter? = when {
                    noturno -> ColorFilter.colorMatrix(
                        ColorMatrix(
                            floatArrayOf(
                                -1f, 0f, 0f, 0f, 255f,
                                0f, -1f, 0f, 0f, 255f,
                                0f, 0f, -1f, 0f, 255f,
                                0f, 0f, 0f, 1f, 0f,
                            ),
                        ),
                    )
                    else -> null
                }
                val aplicaFiltro = Modifier.drawWithContent {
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
                Box(corpo.then(aplicaFiltro).then(gestos).then(toqueFecha).then(toqueOculta).onSizeChanged { tamanhoPdf = it }) {
                    // O visor pede o preenchimento automático (gerenciador de senhas) a cada toque num campo do
                    // formulário, e o Android mostra "Não é possível preencher". Sem o serviço, ele não pede.
                    val semAutofill = remember(ctx) {
                        object : android.content.ContextWrapper(ctx) {
                            override fun getSystemService(name: String): Any? =
                                if (name == "autofill") null else super.getSystemService(name)
                        }
                    }
                    // No claro, o fundo escurece um pouco e cada folha ganha sombra, para separar uma da outra.
                    if (!noturno && MaterialTheme.colorScheme.background.luminance() > 0.5f) {
                        SombraDasPaginas(doc, estado, MaterialTheme.colorScheme.surfaceContainerHighest)
                    }
                    androidx.compose.runtime.CompositionLocalProvider(LocalContext provides semAutofill) { PdfViewer(
                        pdfDocument = doc,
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
                            when {
                                cheia && ocultar -> R.drawable.sem_indicador
                                else -> when (destaque) {
                                0 -> R.drawable.thumb_rolagem_auto
                                1 -> R.drawable.thumb_rolagem_vermelho
                                2 -> if (LocalEscuro.current) R.drawable.thumb_rolagem_azul_escuro else R.drawable.thumb_rolagem_azul
                                3 -> R.drawable.thumb_rolagem_verde
                                4 -> R.drawable.thumb_rolagem_roxo
                                5 -> R.drawable.thumb_rolagem_turquesa
                                else -> R.drawable.thumb_rolagem_laranja
                                }
                            },
                            (-400).dp, 4.dp,
                        ),
                        // O menu é o nosso (Selecao.kt): esconde o do componente para não piscar antes.
                        filterContextMenuComponents = { false },
                        onFirstContentLoad = {
                            if (zoomBase <= 0f && estado.zoom > 0f) zoomBase = estado.zoom
                            if (!restaurou) {
                                restaurou = true
                                if (paginaInicial > 0 && recarga == 0) escopo.launch { estado.scrollToPage(paginaInicial) }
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
                    // Texto e comentário: o visualizador não os redesenha na hora, então vão por cima.
                    val acentoCaixa = MaterialTheme.colorScheme.primary
                    androidx.compose.foundation.Canvas(Modifier.fillMaxSize().clipToBounds()) {
                        // Lê o estado do visualizador para redesenhar ao rolar ou dar zoom.
                        @Suppress("UNUSED_VARIABLE") val acompanha =
                            estado.zoom + estado.firstVisiblePage + estado.firstVisiblePageOffset.x + estado.firstVisiblePageOffset.y + estado.visiblePagesCount
                        // Riscado e sublinhado: linhas vetoriais, nítidas em qualquer zoom.
                        (desfazer.flatMap { it.linhas } + previaLinhas).forEach { l ->
                            try {
                                val ini = estado.pdfPointToVisibleOffset(PdfPoint(l.pagina, l.x1, l.y))
                                val fimL = estado.pdfPointToVisibleOffset(PdfPoint(l.pagina, l.x2, l.y))
                                val abaixo = estado.pdfPointToVisibleOffset(PdfPoint(l.pagina, l.x1, l.y + 10f))
                                if (ini.isSpecified && fimL.isSpecified && abaixo.isSpecified) {
                                    val pxPorPt = (abaixo.y - ini.y) / 10f
                                    drawLine(Color(l.cor), ini, fimL, strokeWidth = max(1f, l.espessura * pxPorPt))
                                }
                            } catch (_: Exception) {
                            }
                        }
                        // Desenhos à mão: um caminho só por traço, para o marcador não escurecer nas emendas.
                        if (!escondido) (desfazer.mapNotNull { it.traco } + listOfNotNull(tracoAtual)).forEach { t ->
                            try {
                                val pxs = t.pontos.map { estado.pdfPointToVisibleOffset(PdfPoint(t.pagina, it.x, it.y)) }
                                val a = pxs.firstOrNull() ?: return@forEach
                                if (pxs.any { !it.isSpecified }) return@forEach
                                val b = estado.pdfPointToVisibleOffset(PdfPoint(t.pagina, t.pontos.first().x, t.pontos.first().y + 10f))
                                if (!b.isSpecified) return@forEach
                                val grossura = max(1f, t.espessura * (b.y - a.y) / 10f)
                                // A seta é uma figura cheia; os outros traços são linhas.
                                val linha = if (t.seta == 0) pxs else
                                    contornoSeta(pxs[0].x, pxs[0].y, pxs[1].x, pxs[1].y, grossura, t.seta == 2).map { Offset(it.x, it.y) }
                                val caminho = androidx.compose.ui.graphics.Path().apply {
                                    moveTo(linha[0].x, linha[0].y)
                                    if (linha.size == 1) lineTo(a.x + 0.1f, a.y)
                                    // Traço à mão: curva pelos pontos médios (a mesma gravada no PDF). Formas ficam com cantos.
                                    if (!t.forma && t.seta == 0 && linha.size >= 3) {
                                        for (i in 1 until linha.size - 1) {
                                            quadraticTo(
                                                linha[i].x, linha[i].y,
                                                (linha[i].x + linha[i + 1].x) / 2f, (linha[i].y + linha[i + 1].y) / 2f,
                                            )
                                        }
                                        lineTo(linha.last().x, linha.last().y)
                                    } else {
                                        for (i in 1 until linha.size) lineTo(linha[i].x, linha[i].y)
                                    }
                                    if (t.seta != 0) close()
                                }
                                drawPath(
                                    caminho,
                                    Color(t.cor).copy(alpha = if (t.marcador) ALFA_MARCADOR else 1f),
                                    style = if (t.seta != 0) androidx.compose.ui.graphics.drawscope.Fill
                                    else androidx.compose.ui.graphics.drawscope.Stroke(
                                        width = grossura,
                                        cap = androidx.compose.ui.graphics.StrokeCap.Round,
                                        join = androidx.compose.ui.graphics.StrokeJoin.Round,
                                    ),
                                    blendMode = if (t.marcador) androidx.compose.ui.graphics.BlendMode.Multiply
                                    else androidx.compose.ui.graphics.BlendMode.SrcOver,
                                )
                            } catch (_: Exception) {
                            }
                        }
                        // Guia tracejada de ponta a ponta quando a reta que está sendo puxada encaixa.
                        (tracoAtual ?: selForma?.traco?.takeIf { esticando })?.takeIf { it.ehReta }?.let { t ->
                            try {
                                val de = estado.pdfPointToVisibleOffset(PdfPoint(t.pagina, t.pontos[0].x, t.pontos[0].y))
                                val ate = estado.pdfPointToVisibleOffset(PdfPoint(t.pagina, t.pontos[1].x, t.pontos[1].y))
                                val ax = kotlin.math.abs(t.pontos[1].x - t.pontos[0].x)
                                val ay = kotlin.math.abs(t.pontos[1].y - t.pontos[0].y)
                                val encaixada = ax == 0f || ay == 0f || kotlin.math.abs(ax - ay) < 0.05f
                                if (de.isSpecified && ate.isSpecified && encaixada && ate != de) {
                                    val rumo = (ate - de) / (ate - de).getDistance() * (size.width + size.height)
                                    drawLine(
                                        acentoCaixa, de - rumo, de + rumo, strokeWidth = 1.dp.toPx(),
                                        pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 6.dp.toPx())),
                                    )
                                }
                            } catch (_: Exception) {
                            }
                        }
                        // A mesma guia, na diagonal, quando a forma está com os lados iguais.
                        (tracoAtual?.takeIf { it.forma } ?: selForma?.traco?.takeIf { esticando })?.takeIf { !it.ehReta }?.let { t ->
                            try {
                                val x0 = t.pontos.minOf { it.x }
                                val y0 = t.pontos.minOf { it.y }
                                val x1 = t.pontos.maxOf { it.x }
                                val y1 = t.pontos.maxOf { it.y }
                                val de = estado.pdfPointToVisibleOffset(PdfPoint(t.pagina, x0, y0))
                                val ate = estado.pdfPointToVisibleOffset(PdfPoint(t.pagina, x1, y1))
                                if (de.isSpecified && ate.isSpecified && ate != de && kotlin.math.abs((x1 - x0) - (y1 - y0)) < 0.5f) {
                                    val rumo = (ate - de) / (ate - de).getDistance() * (size.width + size.height)
                                    drawLine(
                                        acentoCaixa, de - rumo, de + rumo, strokeWidth = 1.dp.toPx(),
                                        pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 6.dp.toPx())),
                                    )
                                }
                            } catch (_: Exception) {
                            }
                        }
                        val escolhida = selForma
                        if (ferramenta == Ferramenta.Formas && !escondido && escolhida != null && escolhida in desfazer) {
                            val t = escolhida.traco!!
                            try {
                                val a = estado.pdfPointToVisibleOffset(PdfPoint(t.pagina, t.pontos.minOf { it.x }, t.pontos.minOf { it.y }))
                                val b = estado.pdfPointToVisibleOffset(PdfPoint(t.pagina, t.pontos.maxOf { it.x }, t.pontos.maxOf { it.y }))
                                if (a.isSpecified && b.isSpecified) {
                                    val folga = 8.dp.toPx()
                                    drawRoundRect(
                                        acentoCaixa,
                                        topLeft = a - Offset(folga, folga),
                                        size = androidx.compose.ui.geometry.Size(b.x - a.x + 2 * folga, b.y - a.y + 2 * folga),
                                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(8.dp.toPx()),
                                        style = androidx.compose.ui.graphics.drawscope.Stroke(
                                            1.5.dp.toPx(),
                                            pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())),
                                        ),
                                    )
                                }
                                // Alças para mudar o tamanho.
                                t.alcas().forEach {
                                    val p = estado.pdfPointToVisibleOffset(PdfPoint(t.pagina, it.x, it.y))
                                    if (p.isSpecified) {
                                        drawCircle(Color.White, 8.dp.toPx(), p)
                                        drawCircle(acentoCaixa, 6.dp.toPx(), p)
                                    }
                                }
                            } catch (_: Exception) {
                            }
                        }
                        desfazer.forEach { m ->
                            val c = m.caixa ?: return@forEach
                            val r = m.formas.first()
                            try {
                                val a = estado.pdfPointToVisibleOffset(PdfPoint(m.pagina, r.left, r.top))
                                val b = estado.pdfPointToVisibleOffset(PdfPoint(m.pagina, r.right, r.bottom))
                                if (a.isSpecified && b.isSpecified && r.width() > 0f) {
                                    // Desenhado em vetor a cada quadro: fica nítido em qualquer zoom.
                                    desenharCaixa(drawContext.canvas.nativeCanvas, c, a.x, a.y, (b.x - a.x) / r.width())
                                    if (m === selCaixa) {
                                        drawRect(
                                            acentoCaixa, topLeft = a,
                                            size = androidx.compose.ui.geometry.Size(b.x - a.x, b.y - a.y),
                                            style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()),
                                        )
                                        drawCircle(Color.White, 11.dp.toPx(), center = b)
                                        drawCircle(acentoCaixa, 8.dp.toPx(), center = b)
                                        // Alça do meio do lado direito: só a largura.
                                        val lado = estado.pdfPointToVisibleOffset(PdfPoint(m.pagina, r.right, (r.top + r.bottom) / 2f))
                                        if (lado.isSpecified) {
                                            drawCircle(Color.White, 9.dp.toPx(), center = lado)
                                            drawCircle(acentoCaixa, 6.dp.toPx(), center = lado)
                                        }
                                    }
                                }
                            } catch (_: Exception) {
                            }
                        }
                    }
                }
            }
        }

        // Número da página: fixo, embaixo no centro
        if ((!barra || recolhida) && !buscando && doc != null && !(cheia && ocultar)) {
            Row(
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 20.dp)
                    .shadow(6.dp, RoundedCornerShape(12.dp))
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primary)
                    // Tocar no contador abre o sumário (só se o PDF tiver). "Ir para a página" fica no menu.
                    .clickable(enabled = sumario.isNotEmpty()) { painelSumario = true }
                    .height(40.dp).padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.MenuBook, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                Text(
                    "${estado.firstVisiblePage + 1} / ${doc?.pageCount ?: 0}",
                    color = Color.White,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }

        // Ações rápidas e lápis: bolinhas flutuantes no canto de baixo
        if ((!barra || recolhida) && !buscando && !cheia && doc != null) {
            Column(
                Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                @Composable
                fun Bolinha(icone: ImageVector, descricao: String, forte: Boolean = false, acao: () -> Unit) {
                    Box(
                        Modifier.size(40.dp)
                            .shadow(6.dp, CircleShape)
                            .background(
                                if (forte) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                                CircleShape,
                            )
                            .clip(CircleShape)
                            .clickable(onClick = acao),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            icone, contentDescription = descricao,
                            tint = if (forte) Color.White else normal, modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Bolinha(Icons.Rounded.Edit, "Lápis", forte = true) {
                    if (editorOk) {
                        barra = true
                        recolhida = false
                        ferramenta = if (desenhando) Ferramenta.Caneta else Ferramenta.Marcar
                                        painelPincel = true
                    } else {
                        aviso("Indisponível neste aparelho")
                    }
                }
            }
        }

        if (cheia && !ocultar) {
            IconButton(
                onClick = { cheia = false },
                modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(8.dp)
                    .background(Color.Black.copy(alpha = 0.45f), CircleShape),
            ) { Icon(Icons.Rounded.FullscreenExit, contentDescription = "Sair", tint = Color.White) }
        }

        /** Muda a caixa selecionada (cor, tamanho do texto, negrito, alinhamento, rabinho). */
        fun alterarCaixa(mudar: (Caixa) -> Caixa) {
            val m = selCaixa ?: return
            val c = m.caixa ?: return
            trocarCaixa(m, mudar(c))
        }
        val selC = selCaixa?.caixa
        val formato = if (selC != null && (ferramenta == Ferramenta.Texto || ferramenta == Ferramenta.Comentario)) {
            AcoesFormato(
                comentario = selC.comentario, negrito = selC.negrito, alinhar = selC.alinhar, estilo = selC.estilo,
                menos = { alterarCaixa { it.copia(tam = (it.tam - 0.1f).coerceAtLeast(0.5f)) } },
                mais = { alterarCaixa { it.copia(tam = (it.tam + 0.1f).coerceAtMost(3f)) } },
                onNegrito = { alterarCaixa { it.copia(negrito = !it.negrito) } },
                onAlinhar = { alterarCaixa { it.copia(alinhar = (it.alinhar + 1) % 3) } },
                onEstilo = { alterarCaixa { it.copia(estilo = (it.estilo + 1) % 5) } },
            )
        } else null
        if (barra && !recolhida) {
            BarraDeMarcacao(
                formato = formato,
                ferramenta = ferramenta,
                desenhando = desenhando,
                onModo = { d ->
                    if (d != desenhando) {
                        desenhando = d
                        selCaixa = null
                        pintarMarcas()
                        ferramenta = if (d) Ferramenta.Caneta else Ferramenta.Marcar
                        painelPincel = true
                    }
                },
                onFerramenta = { f ->
                    val pincel = f != Ferramenta.Apagar
                    // Tocar de novo só recolhe ou reabre o painel. A ferramenta só desliga ao recolher a barra.
                    if (ferramenta != f) {
                        ferramenta = f
                        painelPincel = pincel
                    } else if (pincel) {
                        painelPincel = !painelPincel
                    }
                },
                caneta = caneta,
                marcador = marcador,
                onPincel = { p ->
                    when (ferramenta) {
                        Ferramenta.Marcador -> marcador = p
                        Ferramenta.Formas -> {
                            // Com uma forma escolhida, a grossura e a cor mudam nela também (só o que foi mexido).
                            val m = selForma
                            val i = if (m == null) -1 else desfazer.indexOf(m)
                            if (m != null && i >= 0) {
                                val t = m.traco!!
                                val nova = Marca(
                                    emptyList(), m.pagina, emptyList(), 0, emptyList(),
                                    traco = t.comEstilo(
                                        if (p.grossura != pincelForma.grossura) p.grossura / 2f else t.espessura,
                                        if (p.cor != pincelForma.cor) p.cor.toArgb() else t.cor,
                                    ),
                                )
                                desfazer[i] = nova
                                selForma = nova
                            }
                            pincelForma = p
                        }
                        else -> caneta = p
                    }
                },
                pincelForma = pincelForma,
                suavidade = suavidade,
                onSuavidade = onSuavidade,
                somenteCaneta = somenteCaneta,
                onSomenteCaneta = onSomenteCaneta,
                forma = forma,
                onForma = { forma = it },
                corDe = { corDe(it) },
                painelPincel = painelPincel,
                escondido = escondido,
                onEsconder = { escondido = !escondido },
                temDesfazer = desfazer.isNotEmpty(),
                temRefazer = refazer.isNotEmpty(),
                onDesfazer = { desfazerUltima() },
                onRefazer = { refazerUltima() },
                onCor = { c ->
                    ferramenta?.let { coresEscolhidas[it] = c }
                    if (ferramenta == Ferramenta.Texto || ferramenta == Ferramenta.Comentario) {
                        alterarCaixa { it.copia(cor = c.toArgb()) }
                    }
                },
                onLimpar = { if (desfazer.isNotEmpty()) confirmaLimpar = true },
                onRecolher = {
                    recolhida = true
                    ferramenta = null
                    pintarMarcas()
                },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }

        // Modo slide: cobre a tela toda. Ao sair, o leitor volta na pÃ¡gina em que a apresentaÃ§Ã£o parou.
        val docSlide = doc
        if (apresentando && docSlide != null) {
            Apresentacao(docSlide, estado.firstVisiblePage) { pagina ->
                apresentando = false
                cheia = false
                escopo.launch {
                    kotlinx.coroutines.delay(700)
                    estado.scrollToPage(pagina)
                }
            }
        }
    }

    if (folhaMenu) {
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
                                nome, style = MaterialTheme.typography.titleMedium, color = normal, maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            )
                            Text(
                                buildString {
                                    append("PDF")
                                    if (tamanho > 0) append(" · ").append(tamanhoLegivel(tamanho))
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
                        val envio = Intent(Intent.ACTION_SEND).apply {
                            type = "application/pdf"
                            putExtra(Intent.EXTRA_STREAM, Uri.parse(uri))
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        ctx.startActivity(Intent.createChooser(envio, null))
                    }
                    Rapida(Icons.Rounded.Print, "Imprimir") { imprimirPdf(ctx, Uri.parse(uri), nome) }
                    Rapida(Icons.Rounded.OpenInNew, "Abrir com") {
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
                    Rapida(Icons.Rounded.Info, "Propried.") { dialogoInfo = true }
                }

                val paginaAtual = estado.firstVisiblePage
                val temMarcador = paginaAtual in marcadores
                Secao("Marcadores")
                Cartao {
                    Item(
                        if (temMarcador) Icons.Rounded.BookmarkRemove else Icons.Rounded.BookmarkAdd,
                        if (temMarcador) "Remover marcador" else "Adicionar marcador",
                        divisor = false,
                    ) { onMarcador(paginaAtual) }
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
                        if (favorito) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        if (favorito) "Desfavoritar" else "Favoritar",
                        divisor = false,
                    ) { onFavorito() }
                    if (descreverLocal(Uri.parse(uri)) != "Download") {
                        Item(Icons.Rounded.Download, "Download") {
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
                    }
                    Item(Icons.Rounded.DriveFileRenameOutline, "Renomear") { dialogoRenomear = true }
                    Item(Icons.Rounded.Lock, if (senha != null) "Remover senha" else "Proteger com senha") {
                        if (desfazer.isNotEmpty()) aviso("Salve ou descarte as marcações antes") else dialogoSenha = true
                    }
                }
            }
        }
    }

    if (folhaVisual) {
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
                Opcao(Icons.Rounded.DarkMode, "Modo noturno", noturno, onNoturno)
                Opcao(Icons.Rounded.MenuBook, "Modo de leitura", leitura, onLeitura)
            }
        }
    }

    if (folhaMarcadores) {
        FolhaDeBaixo(fechar = { folhaMarcadores = false }) { sair ->
            Column(Modifier.padding(bottom = 32.dp)) {
                Text(
                    "Marcadores",
                    style = MaterialTheme.typography.titleLarge,
                    color = normal,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                )
                if (marcadores.isEmpty()) {
                    Text(
                        "Nenhum marcador neste arquivo",
                        color = cinza,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                    )
                }
                marcadores.forEach { p ->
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
                        IconButton(onClick = { onMarcador(p) }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Remover", tint = cinza)
                        }
                    }
                }
            }
        }
    }

    if (painelSumario) {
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
            Column(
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

    if (dialogoSalvar) {
        var nomeCopia by remember { mutableStateOf(sugestao) }
        CaixaDialogo(
            "Salvar",
            onFechar = { dialogoSalvar = false; pendente = null },
            textoAcao = "Salvar",
            onAcao = {
                // Se a pessoa digitar ".pdf", não duplica a extensão.
                val limpo = nomeCopia.trim().replace("/", "").removeSuffix(".pdf").removeSuffix(".PDF")
                if (limpo.isNotEmpty()) gravar(limpo)
            },
        ) {
            CampoNativo(nomeCopia) { nomeCopia = it }
        }
    }

    if (salvando) CaixaEspera("Salvando…")

    if (dialogoRenomear) {
        var novoNome by remember { mutableStateOf(nome.removeSuffix(".pdf").removeSuffix(".PDF")) }
        fun renomear() {
            val limpo = novoNome.trim().replace("/", "")
            if (limpo.isEmpty()) return
            dialogoRenomear = false
            escopo.launch {
                try {
                    val novo = withContext(Dispatchers.IO) {
                        renomearArquivo(ctx, Uri.parse(uri), "$limpo.pdf")
                    }
                    if (novo != null) onRenomeado(novo, "$limpo.pdf") else copiarParaApp("$limpo.pdf", trocar = true)
                } catch (e: Exception) {
                    android.util.Log.e("LeitorPdf", "renomear", e)
                    copiarParaApp("$limpo.pdf", trocar = true)
                }
            }
        }
        CaixaDialogo("Renomear", onFechar = { dialogoRenomear = false }, textoAcao = "OK", onAcao = { renomear() }) {
            CampoNativo(novoNome) { novoNome = it }
        }
    }

    if (pedirSenha) {
        var texto by remember { mutableStateOf("") }
        var enviou by remember { mutableStateOf(false) }
        CaixaDialogo(
            "Senha",
            onFechar = { pedirSenha = false; if (!enviou) erro = "PDF protegido por senha." },
            textoAcao = "Abrir",
            onAcao = { if (texto.isNotEmpty()) { enviou = true; senha = texto } },
        ) {
            CampoNativo(texto, dica = "Senha", senha = true, erro = senhaErrada, selecionar = false) { texto = it }
            if (senhaErrada) Text("Senha incorreta", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.fillMaxWidth().padding(start = 4.dp, top = 6.dp))
        }
    }

    editandoCaixa?.let { marca ->
        val c = marca.caixa ?: return@let
        var texto by remember(marca) { mutableStateOf(c.texto) }
        CaixaDialogo(
            "Editar", onFechar = { editandoCaixa = null }, textoAcao = "Alterar",
            onAcao = { if (texto.isNotBlank()) trocarCaixa(marca, c.copia(texto = texto.trim())) },
        ) {
            CampoNativo(texto, linhas = 3, selecionar = false) { texto = it }
        }
    }

    pontoTexto?.let { ponto ->
        var texto by remember(ponto) { mutableStateOf("") }
        CaixaDialogo(
            "Adicionar", onFechar = { pontoTexto = null }, textoAcao = "Adicionar",
            onAcao = {
                val f = ferramenta ?: Ferramenta.Texto
                if (texto.isNotBlank()) adicionarTexto(f, ponto, texto.trim())
            },
        ) {
            CampoNativo(texto, linhas = 3, selecionar = false) { texto = it }
        }
    }

    if (confirmaLimpar) {
        CaixaDialogo("Limpar?", onFechar = { confirmaLimpar = false }, textoAcao = "Apagar", destrutivo = true, onAcao = { limparTudo() }) {
            Text("Apagar as marcações não salvas?", textAlign = androidx.compose.ui.text.style.TextAlign.Center, color = cinza)
        }
    }

    if (confirmaSair) {
        CaixaDialogo("Descartar?", onFechar = { confirmaSair = false }, textoAcao = "Descartar", destrutivo = true, onAcao = { fecharBarra() }) {
            Text("As marcações não foram salvas.", textAlign = androidx.compose.ui.text.style.TextAlign.Center, color = cinza)
        }
    }

    if (confirmaForm) {
        CaixaDialogo(
            "Salvar alterações?",
            onFechar = { confirmaForm = false },
            textoAcao = "Salvar",
            onAcao = { salvar() },
            textoRecusa = "Descartar",
            onRecusa = { fecharBarra(); onVoltar() },
        ) {
            Text("O formulário foi preenchido.", textAlign = androidx.compose.ui.text.style.TextAlign.Center, color = cinza)
        }
    }

    if (dialogoPagina) {
        var texto by remember { mutableStateOf("") }
        val total = doc?.pageCount ?: 0
        CaixaDialogo(
            "Página", onFechar = { dialogoPagina = false }, textoAcao = "Ir",
            onAcao = {
                val n = texto.toIntOrNull()
                if (n != null && n in 1..max(total, 1)) escopo.launch { estado.scrollToPage(n - 1) }
            },
        ) {
            CampoNativo(texto, dica = "1 a $total", numerico = true, selecionar = false) { texto = it.filter(Char::isDigit).take(5) }
        }
    }

    if (dialogoSenha) {
        val tirar = senha != null
        var nova by remember { mutableStateOf("") }
        var confirma by remember { mutableStateOf("") }
        val diferente = confirma.isNotEmpty() && nova != confirma
        fun aplicar(nv: String?) {
            escopo.launch {
                val novo = withContext(Dispatchers.IO) { definirSenhaPdf(ctx, Uri.parse(uri), nome, senha, nv) }
                when {
                    novo == null -> aviso("Não foi possível salvar")
                    novo.toString() != uri -> { aviso("Salvo em Documentos/Leitor PDF"); onRenomeado(novo, nome) }
                    else -> {
                        // O cartão da lista não pode depender do tamanho lido do provedor, que pode vir atrasado.
                        withContext(Dispatchers.IO) {
                            Miniaturas.esquecer(ctx, uri)
                            if (nv != null) Miniaturas.marcarSenha(ctx, uri)
                        }
                        aviso(if (nv != null) "Senha definida" else "Senha removida"); senha = nv; recarga++; onArquivoMudou()
                    }
                }
            }
        }
        if (tirar) {
            CaixaDialogo("Remover senha?", onFechar = { dialogoSenha = false }, textoAcao = "Remover", destrutivo = true, onAcao = { aplicar(null) }) {
                Text("O PDF vai abrir sem senha.", textAlign = androidx.compose.ui.text.style.TextAlign.Center, color = cinza)
            }
        } else {
            CaixaDialogo(
                "Proteger com senha", onFechar = { dialogoSenha = false }, textoAcao = "Proteger",
                podeConfirmar = nova.isNotEmpty() && nova == confirma,
                onAcao = { aplicar(nova) },
            ) {
                CampoNativo(nova, dica = "Senha", senha = true, selecionar = false) { nova = it }
                Spacer(Modifier.height(10.dp))
                CampoNativo(confirma, dica = "Confirmar senha", senha = true, erro = diferente, foco = false, selecionar = false) { confirma = it }
                if (diferente) Text("As senhas são diferentes", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.fillMaxWidth().padding(start = 4.dp, top = 6.dp))
            }
        }
    }

    if (dialogoInfo) {
        val formato = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("pt", "BR")) }
        CaixaDialogo("Propriedades", onFechar = { dialogoInfo = false }) {
            LinhaInfo("Nome", nome)
            LinhaInfo("Local", descreverLocal(Uri.parse(uri)))
            if (tamanho > 0) LinhaInfo("Tamanho", tamanhoLegivel(tamanho))
            LinhaInfo("Formato", "pdf")
            LinhaInfo("Páginas", "${doc?.pageCount ?: 0}")
            if (modificado > 0) LinhaInfo("Modificação", formato.format(Date(modificado)))
        }
    }
}

@Composable
private fun BarraDeMarcacao(
    formato: AcoesFormato?,
    ferramenta: Ferramenta?,
    desenhando: Boolean,
    onModo: (Boolean) -> Unit,
    onFerramenta: (Ferramenta) -> Unit,
    caneta: Pincel,
    marcador: Pincel,
    onPincel: (Pincel) -> Unit,
    painelPincel: Boolean,
    escondido: Boolean,
    onEsconder: () -> Unit,
    temDesfazer: Boolean,
    temRefazer: Boolean,
    onDesfazer: () -> Unit,
    onRefazer: () -> Unit,
    onCor: (Color) -> Unit,
    pincelForma: Pincel,
    suavidade: Int,
    onSuavidade: (Int) -> Unit,
    somenteCaneta: Boolean,
    onSomenteCaneta: (Boolean) -> Unit,
    forma: Forma,
    onForma: (Forma) -> Unit,
    corDe: (Ferramenta) -> Color,
    onLimpar: () -> Unit,
    onRecolher: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cinza = MaterialTheme.colorScheme.onSurfaceVariant
    Column(modifier.fillMaxWidth()) {
        // Formatação da caixa selecionada (texto ou comentário): no mesmo cartão das cores, se ele estiver aberto.
        val linhaFormato: (@Composable () -> Unit)? = if (formato == null) null else { {
                Row(
                    Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    val cinza = MaterialTheme.colorScheme.onSurfaceVariant
                    @Composable
                    fun Botao(icone: ImageVector, descricao: String, ativo: Boolean, acao: () -> Unit) {
                        Box(
                            Modifier.size(40.dp)
                                .background(
                                    if (ativo) MaterialTheme.colorScheme.surfaceContainerHighest else Color.Transparent,
                                    RoundedCornerShape(10.dp),
                                )
                                .clickable(onClick = acao),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(icone, contentDescription = descricao, tint = if (ativo) LocalAcento.current else cinza, modifier = Modifier.size(22.dp))
                        }
                    }
                    Botao(Icons.Rounded.TextDecrease, "Texto menor", false, formato.menos)
                    Botao(Icons.Rounded.TextIncrease, "Texto maior", false, formato.mais)
                    Botao(Icons.Rounded.FormatBold, "Negrito", formato.negrito, formato.onNegrito)
                    Botao(
                        when (formato.alinhar) {
                            1 -> Icons.Rounded.FormatAlignCenter
                            2 -> Icons.Rounded.FormatAlignRight
                            else -> Icons.Rounded.FormatAlignLeft
                        },
                        "Alinhar", false, formato.onAlinhar,
                    )
                    if (formato.comentario) Botao(
                        when (formato.estilo) {
                            0 -> Icons.Rounded.ChatBubble
                            1 -> Icons.Rounded.RoundedCorner
                            2 -> Icons.Rounded.CropSquare
                            3 -> Icons.Rounded.StickyNote2
                            else -> Icons.Rounded.CheckBoxOutlineBlank
                        },
                        "Estilo", false, formato.onEstilo,
                    )
                }
        } }
        val comCores = painelPincel && ferramenta != null && ferramenta != Ferramenta.Apagar
        if (linhaFormato != null && !comCores) {
            Surface(
                modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 10.dp).fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shadowElevation = 6.dp,
            ) { linhaFormato() }
        }
        // Faixa escura com as cores, só enquanto uma ferramenta está ligada
        if (painelPincel && ferramenta != null && ferramenta != Ferramenta.Apagar) {
            when (ferramenta) {
                Ferramenta.Caneta, Ferramenta.Marcador, Ferramenta.Formas -> {
                    val p = when (ferramenta) {
                        Ferramenta.Marcador -> marcador
                        Ferramenta.Formas -> pincelForma
                        else -> caneta
                    }
                    PainelDeCores(
                        coresDesenho, p.cor, { onPincel(Pincel(it, p.grossura)) },
                        grossura = p.grossura, onGrossura = { onPincel(Pincel(p.cor, it)) },
                        // Forma tem cantos: só o traço à mão (caneta e marcador) ganha suavidade.
                        suavidade = if (ferramenta == Ferramenta.Formas) null else suavidade, onSuavidade = onSuavidade,
                        somenteCaneta = somenteCaneta, onSomenteCaneta = onSomenteCaneta,
                        forma = if (ferramenta == Ferramenta.Formas) forma else null, onForma = onForma,
                    )
                }
                else -> PainelDeCores(
                    if (ferramenta == Ferramenta.Marcar || ferramenta == Ferramenta.Comentario) coresMarcar else coresLinha,
                    corDe(ferramenta), onCor,
                    // Marca-texto e comentário ficam por baixo da letra: cor escura tamparia o texto.
                    grade = if (ferramenta == Ferramenta.Marcar || ferramenta == Ferramenta.Comentario) {
                        gradeDesenho.filter { it.luminance() > 0.25f }
                    } else gradeDesenho,
                    topo = linhaFormato,
                )
            }
        }
        // Barra de ferramentas
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            shadowElevation = 8.dp,
        ) {
            Column(Modifier.navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    if (desenhando) {
                        BotaoDaBarra(
                            Ferramenta.Caneta.icone, "Caneta", ferramenta == Ferramenta.Caneta, risco = caneta.cor,
                        ) { onFerramenta(Ferramenta.Caneta) }
                        BotaoDaBarra(
                            Ferramenta.Marcador.icone, "Marcador", ferramenta == Ferramenta.Marcador, risco = marcador.cor,
                        ) { onFerramenta(Ferramenta.Marcador) }
                        BotaoDaBarra(
                            Ferramenta.Formas.icone, "Formas", ferramenta == Ferramenta.Formas, risco = pincelForma.cor,
                        ) { onFerramenta(Ferramenta.Formas) }
                        BotaoDaBarra(IconeBorracha, "Borracha", ferramenta == Ferramenta.Apagar) { onFerramenta(Ferramenta.Apagar) }
                        BotaoDaBarra(Icons.AutoMirrored.Rounded.Undo, "Desfazer", ligado = temDesfazer, acao = onDesfazer)
                        BotaoDaBarra(Icons.AutoMirrored.Rounded.Redo, "Refazer", ligado = temRefazer, acao = onRefazer)
                        BotaoDaBarra(
                            if (escondido) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            if (escondido) "Mostrar desenhos" else "Esconder desenhos", escondido, acao = onEsconder,
                        )
                    } else {
                        ferramentasDeTexto.forEach { f ->
                            BotaoDaBarra(
                                f.icone, f.rotulo, ferramenta == f, risco = if (f == Ferramenta.Apagar) null else corDe(f),
                            ) { onFerramenta(f) }
                        }
                        BotaoDaBarra(Icons.Rounded.DeleteOutline, "Limpar", acao = onLimpar)
                    }
                    BotaoDaBarra(Icons.Rounded.KeyboardArrowDown, "Recolher", acao = onRecolher)
                }
                Segmentado(
                    listOf("Marcar texto", "Desenhar"), if (desenhando) 1 else 0,
                    Modifier.padding(top = 8.dp), compacto = true,
                ) { onModo(it == 1) }
            }
        }
    }
}

/** Botão da barra: o escolhido ganha fundo; caneta e marcador mostram a cor num risco embaixo. */
@Composable
private fun BotaoDaBarra(
    icone: ImageVector,
    descricao: String,
    ativo: Boolean = false,
    risco: Color? = null,
    ligado: Boolean = true,
    acao: () -> Unit,
) {
    val esquema = MaterialTheme.colorScheme
    val tinta = if (ativo) esquema.onPrimaryContainer else esquema.onSurfaceVariant
    Column(
        Modifier.size(width = 42.dp, height = 50.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (ativo) esquema.primaryContainer else Color.Transparent)
            .clickable(enabled = ligado, onClick = acao),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(icone, contentDescription = descricao, tint = if (ligado) tinta else tinta.copy(alpha = 0.35f), modifier = Modifier.size(24.dp))
        if (risco != null) {
            Box(
                Modifier.padding(top = 3.dp).size(width = 22.dp, height = 5.dp)
                    .background(risco, RoundedCornerShape(3.dp))
                    .border(0.5.dp, esquema.outline.copy(alpha = 0.4f), RoundedCornerShape(3.dp)),
            )
        }
    }
}

/** Painel de cores das duas faixas; no desenho tem também a espessura e, nas formas, a escolha da forma. */
@Composable
private fun PainelDeCores(
    cores: List<Color>,
    escolhida: Color,
    onCor: (Color) -> Unit,
    grossura: Int? = null,
    onGrossura: (Int) -> Unit = {},
    suavidade: Int? = null,
    onSuavidade: (Int) -> Unit = {},
    somenteCaneta: Boolean? = null,
    onSomenteCaneta: (Boolean) -> Unit = {},
    forma: Forma? = null,
    onForma: (Forma) -> Unit = {},
    grade: List<Color> = gradeDesenho,
    /** Linha de cima do mesmo cartão (formatação do texto). */
    topo: (@Composable () -> Unit)? = null,
) {
    val esquema = MaterialTheme.colorScheme
    var todas by remember { mutableStateOf(false) }
    // O gesto da faixa vive mais que uma composição: usa sempre os valores de agora.
    val agora by androidx.compose.runtime.rememberUpdatedState(grossura)
    val mudar by androidx.compose.runtime.rememberUpdatedState(onGrossura)
    val suaveAgora by androidx.compose.runtime.rememberUpdatedState(suavidade)
    val mudarSuave by androidx.compose.runtime.rememberUpdatedState(onSuavidade)

    @Composable
    fun Bolinha(c: Color, tamanho: Modifier = Modifier.size(34.dp)) {
        Box(
            // Quadradinho de cantos suaves; a cor escolhida ganha um contorno por fora.
            tamanho
                .border(2.dp, if (c == escolhida) esquema.onSurface else Color.Transparent, RoundedCornerShape(9.dp))
                .padding(3.dp)
                .background(c, RoundedCornerShape(6.dp))
                .border(0.5.dp, esquema.outline.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                .clip(RoundedCornerShape(6.dp))
                .clickable { onCor(c) },
        )
    }

    Surface(
        // Em tela larga (tablet) o painel não estica: fica com largura de celular, centralizado.
        modifier = Modifier.fillMaxWidth().wrapContentWidth(Alignment.CenterHorizontally).widthIn(max = 520.dp)
            .padding(horizontal = 16.dp).padding(bottom = 10.dp).fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = esquema.surfaceContainerHigh,
        shadowElevation = 6.dp,
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            if (topo != null) {
                topo()
                androidx.compose.material3.HorizontalDivider(
                    Modifier.padding(top = 4.dp, bottom = 10.dp), color = esquema.outlineVariant,
                )
            }
            if (forma != null) {
                Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    Forma.entries.forEach { fo ->
                        val ativa = fo == forma
                        val tinta = if (ativa) esquema.onPrimaryContainer else esquema.onSurfaceVariant
                        Column(
                            Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                                .background(if (ativa) esquema.primaryContainer else Color.Transparent)
                                .clickable { onForma(fo) }.padding(vertical = 12.dp)
                                // Sem nome na tela: o desenho já diz qual é; o leitor de tela ouve o nome.
                                .semantics { contentDescription = fo.rotulo },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            androidx.compose.foundation.Canvas(Modifier.size(width = 30.dp, height = 22.dp)) {
                                val traco = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx())
                                val alto = size.height
                                val canto = Offset((size.width - alto) / 2f, 0f)
                                val area = androidx.compose.ui.geometry.Size(alto, alto)
                                if (fo == Forma.Reta) {
                                    drawLine(
                                        tinta, Offset(size.width * 0.1f, alto), Offset(size.width * 0.9f, 0f), 2.dp.toPx(),
                                        androidx.compose.ui.graphics.StrokeCap.Round,
                                    )
                                } else if (fo == Forma.Seta || fo == Forma.SetaDupla) {
                                    val pontas = contornoSeta(
                                        size.width * 0.05f, alto, size.width * 0.95f, 0f, 2.dp.toPx(), fo == Forma.SetaDupla,
                                    )
                                    drawPath(
                                        androidx.compose.ui.graphics.Path().apply {
                                            moveTo(pontas[0].x, pontas[0].y)
                                            pontas.drop(1).forEach { lineTo(it.x, it.y) }
                                            close()
                                        },
                                        tinta,
                                    )
                                } else if (fo == Forma.Balao) {
                                    val pontos = contornoBalao((size.width - alto * 1.2f) / 2f, 0f, (size.width + alto * 1.2f) / 2f, alto)
                                    drawPath(
                                        androidx.compose.ui.graphics.Path().apply {
                                            moveTo(pontos[0].x, pontos[0].y)
                                            pontos.drop(1).forEach { lineTo(it.x, it.y) }
                                        },
                                        tinta, style = traco,
                                    )
                                } else if (fo == Forma.Quadrado) {
                                    drawRect(tinta, canto, area, style = traco)
                                } else {
                                    drawOval(tinta, canto, area, style = traco)
                                }
                            }
                        }
                    }
                }
            }
            if (grossura != null) Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.LineWeight, contentDescription = null, tint = esquema.onSurfaceVariant, modifier = Modifier.size(22.dp))
                val trilho = esquema.surfaceContainerHighest
                val cheio = esquema.primary
                androidx.compose.foundation.Canvas(
                    Modifier.weight(1f).height(36.dp).padding(horizontal = 12.dp).pointerInput(Unit) {
                        fun ir(x: Float) {
                            val n = 1 + (39f * (x / size.width).coerceIn(0f, 1f)).roundToInt()
                            if (n != agora) mudar(n)
                        }
                        awaitEachGesture {
                            val d = awaitFirstDown()
                            ir(d.position.x)
                            while (true) {
                                val c = awaitPointerEvent().changes.firstOrNull { it.id == d.id } ?: break
                                c.consume()
                                ir(c.position.x)
                                if (!c.pressed) break
                            }
                        }
                    },
                ) {
                    val y = size.height / 2f
                    val x = size.width * (grossura - 1) / 39f
                    val ponta = androidx.compose.ui.graphics.StrokeCap.Round
                    drawLine(trilho, Offset(0f, y), Offset(size.width, y), 6.dp.toPx(), ponta)
                    drawLine(cheio, Offset(0f, y), Offset(x, y), 6.dp.toPx(), ponta)
                    drawCircle(cheio, 10.dp.toPx(), Offset(x, y))
                }
                Text(
                    grossura.toString(),
                    style = MaterialTheme.typography.labelLarge, color = esquema.onSurface,
                    textAlign = androidx.compose.ui.text.style.TextAlign.End, modifier = Modifier.width(24.dp),
                )
            }
            if (suavidade != null) Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Gesture, contentDescription = "Suavidade", tint = esquema.onSurfaceVariant, modifier = Modifier.size(22.dp))
                val trilho = esquema.surfaceContainerHighest
                val cheio = esquema.primary
                androidx.compose.foundation.Canvas(
                    Modifier.weight(1f).height(36.dp).padding(horizontal = 12.dp).pointerInput(Unit) {
                        fun ir(x: Float) {
                            val n = (10f * (x / size.width).coerceIn(0f, 1f)).roundToInt()
                            if (n != suaveAgora) mudarSuave(n)
                        }
                        awaitEachGesture {
                            val d = awaitFirstDown()
                            ir(d.position.x)
                            while (true) {
                                val c = awaitPointerEvent().changes.firstOrNull { it.id == d.id } ?: break
                                c.consume()
                                ir(c.position.x)
                                if (!c.pressed) break
                            }
                        }
                    },
                ) {
                    val y = size.height / 2f
                    val x = size.width * suavidade / 10f
                    val ponta = androidx.compose.ui.graphics.StrokeCap.Round
                    drawLine(trilho, Offset(0f, y), Offset(size.width, y), 6.dp.toPx(), ponta)
                    drawLine(cheio, Offset(0f, y), Offset(x, y), 6.dp.toPx(), ponta)
                    drawCircle(cheio, 10.dp.toPx(), Offset(x, y))
                }
                Text(
                    suavidade.toString(),
                    style = MaterialTheme.typography.labelLarge, color = esquema.onSurface,
                    textAlign = androidx.compose.ui.text.style.TextAlign.End, modifier = Modifier.width(24.dp),
                )
            }
            if (somenteCaneta != null) {
                val tinta = if (somenteCaneta) esquema.onPrimary else esquema.onSurfaceVariant
                Box(
                    Modifier.padding(top = 2.dp, bottom = 4.dp).clip(RoundedCornerShape(12.dp))
                        .background(if (somenteCaneta) esquema.primary else esquema.surfaceContainerHighest)
                        .clickable { onSomenteCaneta(!somenteCaneta) }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, tint = tinta, modifier = Modifier.size(18.dp))
                        Text("Só caneta", style = MaterialTheme.typography.labelLarge, color = tinta)
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                // Mesmas colunas do mosaico de baixo: as cores ficam juntas, à esquerda, alinhadas com ele.
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                cores.forEach { Bolinha(it, Modifier.weight(1f).aspectRatio(1f)) }
                Box(
                    Modifier.weight(1f).aspectRatio(1f).padding(3.dp).clip(RoundedCornerShape(6.dp))
                        .background(if (todas) esquema.primaryContainer else Color.Transparent)
                        .border(1.dp, esquema.outline, RoundedCornerShape(6.dp))
                        .clickable { todas = !todas },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Mais cores", tint = esquema.onSurface, modifier = Modifier.size(16.dp))
                }
                repeat((10 - cores.size - 1).coerceAtLeast(0)) { Spacer(Modifier.weight(1f)) }
            }
            androidx.compose.animation.AnimatedVisibility(todas) {
                Column {
                    // Mosaico compacto: 10 por fileira, todas do mesmo tamanho e coladas.
                    grade.chunked(10).forEach { fileira ->
                        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            fileira.forEach { Bolinha(it, Modifier.weight(1f).aspectRatio(1f)) }
                            repeat(10 - fileira.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Mensagem(texto: String, modifier: Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Text(texto, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(32.dp))
    }
}
