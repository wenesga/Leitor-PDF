package com.wenes.leitorpdf.leitor

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.PointF
import android.graphics.RectF
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.pdf.ExperimentalPdfApi
import androidx.pdf.PdfDocument
import androidx.pdf.PdfPoint
import androidx.pdf.content.PdfPageTextContent
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

// Selecionar texto na página: alças, menu de copiar e as contas de onde a seleção começa e termina.

/** Texto selecionado numa página: pontos de início e fim, retângulos de cada trecho e o texto. */
class SelTexto(
    val pagina: Int,
    val ini: PdfPoint,
    val fim: PdfPoint,
    val retangulos: List<RectF>,
    val texto: String,
)

/** O ponto [a] vem antes de [b] na leitura (de cima para baixo, da esquerda para a direita)? */
private fun antes(a: PdfPoint, b: PdfPoint): Boolean =
    a.y < b.y - 4f || (abs(a.y - b.y) <= 4f && a.x <= b.x)

/** Seleção entre dois pontos da mesma página, já em ordem de leitura. */
@OptIn(ExperimentalPdfApi::class)
suspend fun selecaoEntre(d: PdfDocument, a: PdfPoint, b: PdfPoint): SelTexto? {
    if (a.pageNum != b.pageNum) return null
    val (ini, fim) = if (antes(a, b)) a to b else b to a
    val r = d.getSelectionBounds(ini.pageNum, PointF(ini.x, ini.y), PointF(fim.x, fim.y)) ?: return null
    val textos = r.selectedContents.filterIsInstance<PdfPageTextContent>()
    val retangulos = textos.flatMap { it.bounds }
    if (retangulos.isEmpty()) return null
    return SelTexto(ini.pageNum, ini, fim, retangulos, textos.joinToString(" ") { it.text })
}

/** Cria a seleção a partir dos retângulos que o próprio componente de PDF devolveu. */
fun selecaoDosRetangulos(pagina: Int, retangulos: List<RectF>, texto: String): SelTexto? {
    if (retangulos.isEmpty()) return null
    val primeiro = retangulos.first()
    val ultimo = retangulos.last()
    fun meio(r: RectF) = (r.top + r.bottom) / 2f
    return SelTexto(
        pagina,
        PdfPoint(pagina, min(primeiro.left, primeiro.right), meio(primeiro)),
        PdfPoint(pagina, max(ultimo.left, ultimo.right), meio(ultimo)),
        retangulos,
        texto,
    )
}

/**
 * Seleção de texto própria: destaque, duas alças para arrastar e um menu pequeno.
 * O componente de PDF do Google não mostra alças, então desenhamos tudo por cima.
 */
@OptIn(ExperimentalPdfApi::class)
@Composable
internal fun SelecaoTexto(
    sel: SelTexto,
    leitor: EstadoDoLeitor,
    doc: PdfDocument,
    cor: Color,
    onSel: (SelTexto) -> Unit,
    onZonas: (List<Rect>) -> Unit,
    onFechar: () -> Unit,
) {
    val ctx = LocalContext.current
    val dens = LocalDensity.current
    val escopo = rememberCoroutineScope()
    val selAtual by rememberUpdatedState(sel)
    val onSelAtual by rememberUpdatedState(onSel)

    // Lê o estado do visualizador para redesenhar ao rolar ou dar zoom.
    @Suppress("UNUSED_VARIABLE")
    val estado = leitor.estado
    @Suppress("UNUSED_VARIABLE")
    val acompanha2 = leitor.zoomAtual
    @Suppress("UNUSED_VARIABLE")
    val acompanha = estado.zoom + estado.firstVisiblePage + estado.firstVisiblePageOffset.x +
        estado.firstVisiblePageOffset.y + estado.visiblePagesCount

    // Retângulos na tela
    val telas = sel.retangulos.mapNotNull { r ->
        try {
            val a = leitor.naTela(PdfPoint(sel.pagina, min(r.left, r.right), min(r.top, r.bottom)))
            val b = leitor.naTela(PdfPoint(sel.pagina, max(r.left, r.right), max(r.top, r.bottom)))
            if (a.isSpecified && b.isSpecified) Rect(a, b) else null
        } catch (_: Exception) {
            null
        }
    }
    if (telas.isEmpty()) return
    val primeiro = telas.first()
    val ultimo = telas.last()
    val alcaIni = Offset(primeiro.left, primeiro.bottom)
    val alcaFim = Offset(ultimo.right, ultimo.bottom)
    val meiaLinha = (ultimo.height / 2f).coerceAtLeast(4f)

    var zonaMenu by remember { mutableStateOf(Rect.Zero) }
    val lado = with(dens) { 44.dp.toPx() }
    onZonas(
        listOf(
            zonaMenu,
            Rect(alcaIni.x - lado / 2, alcaIni.y, alcaIni.x + lado / 2, alcaIni.y + lado),
            Rect(alcaFim.x - lado / 2, alcaFim.y, alcaFim.x + lado / 2, alcaFim.y + lado),
        ),
    )

    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            telas.forEach { r ->
                drawRect(cor.copy(alpha = 0.30f), topLeft = r.topLeft, size = Size(r.width, r.height))
            }
        }

        val jobRef = remember { arrayOfNulls<Job>(1) }
        @Composable
        fun Alca(ponto: Offset, esquerda: Boolean) {
            val pontoAtual by rememberUpdatedState(ponto)
            Box(
                Modifier
                    .offset { IntOffset((ponto.x - lado / 2).roundToInt(), ponto.y.roundToInt()) }
                    .size(44.dp)
                    .pointerInput(esquerda) {
                        var alvo = Offset.Zero
                        detectDragGestures(
                            onDragStart = { alvo = pontoAtual },
                            onDrag = { c, d ->
                                c.consume()
                                alvo += d
                                // O dedo fica embaixo da linha; o ponto de seleção é o meio da linha acima.
                                val p = leitor.naFolha(Offset(alvo.x, alvo.y - meiaLinha))
                                if (p != null) {
                                    val atual = selAtual
                                    val a = if (esquerda) p else atual.ini
                                    val b = if (esquerda) atual.fim else p
                                    jobRef[0]?.cancel()
                                    jobRef[0] = escopo.launch { selecaoEntre(doc, a, b)?.let { onSelAtual(it) } }
                                }
                            },
                        )
                    },
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    val raio = 9.dp.toPx()
                    val centro = Offset(size.width / 2, raio + 3.dp.toPx())
                    drawCircle(cor, radius = raio, center = centro)
                    // Cantinho reto em cima, apontando para o texto (como as alças do Android)
                    drawRect(
                        cor,
                        topLeft = Offset(if (esquerda) centro.x else centro.x - raio, centro.y - raio),
                        size = Size(raio, raio),
                    )
                }
            }
        }
        Alca(alcaIni, esquerda = true)
        Alca(alcaFim, esquerda = false)

        // Menu pequeno: acima da seleção, ou abaixo se não couber
        val altoMenu = with(dens) { 52.dp.toPx() }
        val yMenu = if (primeiro.top - altoMenu - 12f >= 0f) primeiro.top - altoMenu - 12f
        else ultimo.bottom + with(dens) { 56.dp.toPx() }
        Box(
            Modifier.fillMaxWidth().offset { IntOffset(0, yMenu.roundToInt()) },
            contentAlignment = Alignment.TopCenter,
        ) {
            Row(
                Modifier
                    .onGloballyPositioned { zonaMenu = Rect(it.boundsInParent().left, yMenu, it.boundsInParent().right, yMenu + altoMenu) }
                    .background(Color(0xFF2C2C2E), RoundedCornerShape(12.dp))
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ItemMenuSel("Copiar") {
                    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("PDF", sel.texto))
                    Toast.makeText(ctx, "Copiado", Toast.LENGTH_SHORT).show()
                    onFechar()
                }
                ItemMenuSel("Enviar") {
                    val envio = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, sel.texto)
                    }
                    ctx.startActivity(Intent.createChooser(envio, null))
                    onFechar()
                }
            }
        }
    }
}

@Composable
private fun ItemMenuSel(texto: String, onClick: () -> Unit) {
    Text(
        texto,
        color = Color.White,
        fontSize = 15.sp,
        modifier = Modifier.clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 14.dp),
    )
}
