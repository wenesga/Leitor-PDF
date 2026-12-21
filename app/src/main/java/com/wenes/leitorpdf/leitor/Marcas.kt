package com.wenes.leitorpdf.leitor

import com.wenes.leitorpdf.pdf.ARCO
import com.wenes.leitorpdf.pdf.Caixa
import com.wenes.leitorpdf.pdf.ItemMarca
import com.wenes.leitorpdf.pdf.LinhaPdf
import com.wenes.leitorpdf.pdf.MarcaTexto
import com.wenes.leitorpdf.pdf.SETA_TRACEJADA
import com.wenes.leitorpdf.pdf.SETA_TRACEJADA_DUPLA
import com.wenes.leitorpdf.pdf.TRACEJADA
import com.wenes.leitorpdf.pdf.TracoPdf
import com.wenes.leitorpdf.pdf.cantoExato
import com.wenes.leitorpdf.pdf.ehSetaTracejada
import com.wenes.leitorpdf.pdf.meioDoArco
import com.wenes.leitorpdf.pdf.retaExata
import com.wenes.leitorpdf.pdf.tercos
import android.graphics.PointF
import android.graphics.RectF
import android.os.Build
import android.os.ext.SdkExtensions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.HighlightAlt
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FormatStrikethrough
import androidx.compose.material.icons.rounded.FormatUnderlined
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.material.icons.rounded.Title
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import androidx.pdf.ExperimentalPdfApi
import androidx.pdf.PdfDocument
import androidx.pdf.PdfPoint
import androidx.pdf.content.PdfPageTextContent
import kotlin.math.max
import kotlin.math.min

// As marcações do lápis: o que é cada uma, as ferramentas, as formas, as cores e a medida do texto marcado.
// Aqui não há tela nem gesto; os traços em si (TracoPdf, Caixa, LinhaPdf) ficam na pasta pdf.

/** Uma marcação na tela (para Desfazer, Refazer, Apagar e Salvar). Só entra no PDF ao salvar. */
internal class Marca(
    val pagina: Int,
    /** Áreas da marcação na página (para achar qual apagar ao tocar). */
    val formas: List<RectF>,
    /** Cor usada para desenhar a marcação por cima da página enquanto se edita. */
    val visual: Int,
    /** Só para texto e comentário. */
    val caixa: Caixa? = null,
    /** Só para riscado e sublinhado: linhas vetoriais. */
    val linhas: List<LinhaPdf> = emptyList(),
    /** Só para desenho à mão e formas. */
    val traco: TracoPdf? = null,
) {
    /** O grupo a que pertence (0 = nenhum); só texto, comentário e desenho entram em grupo. */
    val grupo: Int get() = traco?.grupo ?: caixa?.grupo ?: 0

    /** Sem caixa, linha nem traço, é marca-texto. */
    fun paraArquivo() = when {
        caixa != null -> ItemMarca(caixa = caixa)
        traco != null -> ItemMarca(traco = traco)
        linhas.isNotEmpty() -> ItemMarca(linhas = linhas)
        else -> ItemMarca(destaque = MarcaTexto(pagina, formas, (visual and 0x00FFFFFF) or (0xA0 shl 24)))
    }
}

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
internal val IconeBorracha: ImageVector = ImageVector.Builder(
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
    Aparar("Aparar", Icons.Rounded.ContentCut),
    Selecionar("Selecionar", Icons.Rounded.HighlightAlt),
}

/** [seta] é o valor gravado no traço. A ordem é a do painel: as linhas e figuras em cima, as setas embaixo. */
internal enum class Forma(val rotulo: String, val seta: Int = 0) {
    Reta("Reta"), Tracejada("Tracejada", TRACEJADA), Arco("Arco", ARCO), Quadrado("Quadrado"), Circulo("Círculo"), Cota("Cota", 5),
    Seta("Seta", 1), SetaDupla("Seta dupla", 2), SetaFina("Seta reta", 3), SetaFinaDupla("Seta reta dupla", 4),
    SetaTracejada("Seta tracejada", SETA_TRACEJADA), SetaTracejadaDupla("Seta tracejada dupla", SETA_TRACEJADA_DUPLA);

    /** Desenhada de ponta a ponta, como a reta. */
    val deLinha get() = this == Reta || this == Tracejada || ehSetaTracejada(seta) || seta in 1..5

    /** Os pontos guardados de uma forma de linha, das duas pontas. */
    fun linha(a: android.graphics.PointF, b: android.graphics.PointF) =
        if (seta in 1..4 || ehSetaTracejada(seta)) tercos(a, b) else listOf(a, b)
}

/** Contorno da forma entre o ponto onde o dedo desceu e onde está. Na diagonal, vira quadrado ou círculo exato. */
internal fun pontosDaForma(forma: Forma, x1: Float, y1: Float, x2: Float, y2: Float): List<android.graphics.PointF> {
    if (forma.deLinha) return forma.linha(android.graphics.PointF(x1, y1), retaExata(x1, y1, x2, y2))
    if (forma == Forma.Arco) {
        return listOf(android.graphics.PointF(x1, y1), meioDoArco(x1, y1, x2, y2), android.graphics.PointF(x2, y2))
    }
    val canto = cantoExato(x1, y1, x2, y2)
    val x = canto.x
    val y = canto.y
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
internal val ferramentasDeTexto = listOf(
    Ferramenta.Marcar, Ferramenta.Sublinhar, Ferramenta.Riscar, Ferramenta.Texto, Ferramenta.Comentario, Ferramenta.Apagar,
)

/** Cores do traço, do texto, do sublinhado e do riscado: uma linha só, sem tons parecidos. */
internal val coresDesenho = listOf(
    0xFF1A1C1E, 0xFFE53935, 0xFFFB8C00, 0xFFFDD835, 0xFF0E9F6E, 0xFF00BCD4, 0xFF1E88E5, 0xFF0D47A1, 0xFF8E24AA, 0xFFEC407A, 0xFFFFFFFF,
).map { Color(it) }

/** O último traço à mão feito, para continuar se o contato voltar logo. */
internal class UltimoTraco(val marca: Marca, val fim: Offset, val quando: Long, val ferramenta: Ferramenta)

/** Cor e espessura de cada uma: a caneta e o marcador guardam as suas. */
internal class Pincel(val cor: Color, val grossura: Int)

/** Cores do marca-texto e do comentário: só claras, porque ficam sobre a letra. */
internal val coresMarcar = listOf(
    0xFFFFEB3B, 0xFFFFB74D, 0xFFFF1744, 0xFFFF8A80, 0xFFFF80AB, 0xFFE040FB, 0xFFB388FF, 0xFF64B5F6, 0xFF00E5FF, 0xFF00E676, 0xFFC6FF00,
).map { Color(it) }

/** Marcar, sublinhar e riscar mexem no PDF pela API de edição, que pede a extensão 18 do sistema. */
fun edicaoSuportada(): Boolean =
    SdkExtensions.getExtensionVersion(Build.VERSION_CODES.S) >= 18

/** Retângulos das palavras entre os dois pontos (só dentro da mesma página). */
@OptIn(ExperimentalPdfApi::class)
internal suspend fun retangulosDoTexto(d: PdfDocument, a: PdfPoint, b: PdfPoint, alinharLinha: Boolean = false): List<RectF> {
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

/** Área de toque do riscado ou sublinhado, para a borracha. */
internal fun areaDaLinha(l: LinhaPdf) =
    if (l.y == l.y2) RectF(l.x1, l.y - 3f, l.x2, l.y + 3f)
    else RectF(min(l.x1, l.x2) - 3f, min(l.y, l.y2), max(l.x1, l.x2) + 3f, max(l.y, l.y2))
