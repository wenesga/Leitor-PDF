@file:SuppressLint("NewApi")
@file:OptIn(ExperimentalPdfApi::class)

package com.wenes.leitorpdf.leitor

import android.annotation.SuppressLint
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.pdf.ExperimentalPdfApi
import androidx.pdf.PdfDocument
import androidx.pdf.PdfPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlin.math.max
import kotlin.math.min

// A tela própria da folha: onde cada página está, o zoom e a posição. E a conversão única entre tela e folha,
// que escolhe entre ela e o visor do componente.

/** Borda livre no topo e nos lados, para a pessoa ver onde a folha acaba. */
internal val FOLGA_DA_FOLHA = 6.dp

/** Vão entre duas folhas, em pontos do PDF. */
private const val VAO = 8f

/**
 * As folhas empilhadas num "conteúdo" medido em pontos do PDF. Um ponto do conteúdo aparece na tela em
 * [desloc] + ponto * [zoom] (pixels por ponto, a mesma unidade do visor do componente).
 */
internal class FolhaPropria {
    var zoom by mutableFloatStateOf(0f)
        private set
    var desloc by mutableStateOf(Offset.Zero)
        private set
    var tela by mutableStateOf(IntSize.Zero)
    /** Tamanho de cada página, em pontos, como aparece na tela. */
    var paginas by mutableStateOf<List<Size>>(emptyList())
        private set
    private var xs = FloatArray(0)
    private var ys = FloatArray(0)
    private var largura = 0f
    private var altura = 0f
    /** [FOLGA_DA_FOLHA] em pixels. */
    var folga = 0f
    /** Com o lápis, a folha pode ser empurrada para longe da borda; na leitura, não. */
    var livre = false
    /** Rolagem solta ou zoom animado em andamento. */
    var inercia: Job? = null

    val pronta get() = zoom > 0f && paginas.isNotEmpty()

    fun parar() {
        inercia?.cancel()
        inercia = null
    }

    fun medir(tamanhos: List<Size>) {
        largura = tamanhos.maxOfOrNull { it.width } ?: 0f
        xs = FloatArray(tamanhos.size) { (largura - tamanhos[it].width) / 2f }
        var y = 0f
        ys = FloatArray(tamanhos.size) { i -> y.also { y += tamanhos[i].height + VAO } }
        altura = max(0f, y - VAO)
        paginas = tamanhos
    }

    /** O zoom em que a folha mais larga ocupa a tela, menos a folga dos lados. */
    fun ajuste() = if (largura > 0f) (tela.width - 2 * folga) / largura else 1f

    /** Primeira vez com as medidas prontas: põe a folha no lugar. */
    fun posicionar(paginaInicial: Int) {
        if (zoom > 0f || paginas.isEmpty() || tela == IntSize.Zero) return
        zoom = ajuste()
        val y = folga - ys[paginaInicial.coerceIn(paginas.indices)] * zoom
        desloc = Offset(folga, y.coerceIn(natural(zoom, tela.height, altura, folga)))
    }

    /** A janela mudou: girando o aparelho, a folha mantém a mesma proporção da largura. */
    fun medirTela(nova: IntSize) {
        if (nova == tela) return
        val antes = if (pronta && nova.width != tela.width) ajuste() else 0f
        tela = nova
        if (antes > 0f) {
            val r = ajuste() / antes
            zoom *= r
            desloc *= r
        }
        if (pronta && !livre) enquadrar()
    }

    /** Traz a folha de volta para os limites da leitura. */
    fun enquadrar() {
        if (!pronta) return
        desloc = Offset(
            desloc.x.coerceIn(natural(zoom, tela.width, largura, 0f)),
            desloc.y.coerceIn(natural(zoom, tela.height, altura, folga)),
        )
    }

    /** Quanto já se rolou, de 0 a 1; nulo quando o documento cabe na tela. */
    fun rolado(): Float? {
        if (!pronta) return null
        val sobra = altura * zoom + folga - tela.height
        return if (sobra <= 1f) null else ((folga - desloc.y) / sobra).coerceIn(0f, 1f)
    }

    fun rolarPara(f: Float) {
        if (!pronta) return
        parar()
        val sobra = altura * zoom + folga - tela.height
        if (sobra > 0f) desloc = Offset(desloc.x, folga - f.coerceIn(0f, 1f) * sobra)
    }

    private fun noConteudo(p: PdfPoint) = Offset(xs[p.pageNum] + p.x, ys[p.pageNum] + p.y)

    /** Canto da página [n] na tela. */
    fun cantoDe(n: Int) = desloc + Offset(xs[n], ys[n]) * zoom

    fun naTela(p: PdfPoint): Offset =
        if (!pronta || p.pageNum !in paginas.indices) Offset.Unspecified else desloc + noConteudo(p) * zoom

    fun naFolha(o: Offset): PdfPoint? {
        if (!pronta) return null
        val c = (o - desloc) / zoom
        for (i in paginas.indices) {
            val x = c.x - xs[i]
            val y = c.y - ys[i]
            if (x >= 0f && y >= 0f && x <= paginas[i].width && y <= paginas[i].height) return PdfPoint(i, x, y)
        }
        return null
    }

    /** As páginas que aparecem na tela. */
    fun visiveis(): IntRange {
        if (!pronta) return IntRange.EMPTY
        val cima = -desloc.y / zoom
        val baixo = cima + tela.height / zoom
        val primeira = paginas.indices.firstOrNull { ys[it] + paginas[it].height > cima } ?: paginas.lastIndex
        var ultima = primeira
        while (ultima < paginas.lastIndex && ys[ultima + 1] < baixo) ultima++
        return primeira..ultima
    }

    /** Até onde a folha vai, numa direção, só rolando: centrada se cabe, senão de uma borda à outra. */
    private fun natural(z: Float, janela: Int, conteudo: Float, respiro: Float): ClosedFloatingPointRange<Float> {
        val total = conteudo * z
        return if (total <= janela - respiro) {
            val meio = (janela - total) / 2f
            meio..meio
        } else (janela - total)..respiro
    }

    /** Com dois dedos a borda da folha pode chegar até o meio da tela, para desenhar na margem. */
    private fun comFolga(v: Float, z: Float, janela: Int, conteudo: Float) =
        v.coerceIn(janela / 2f - conteudo * z, janela / 2f)

    /** Um dedo: rola. Não empurra para mais longe da borda do que já está, mas não puxa de volta sozinho. */
    fun arrastar(d: Offset) {
        if (!pronta) return
        val x = natural(zoom, tela.width, largura, 0f)
        val y = natural(zoom, tela.height, altura, folga)
        desloc = Offset(
            (desloc.x + d.x).coerceIn(min(x.start, desloc.x), max(x.endInclusive, desloc.x)),
            (desloc.y + d.y).coerceIn(min(y.start, desloc.y), max(y.endInclusive, desloc.y)),
        )
    }

    /**
     * Um gesto só: o que estava embaixo de [foco] - [mover] passa a ficar embaixo de [foco], no zoom [novo].
     * [base] é o 100%.
     */
    fun zoomEm(novo: Float, foco: Offset, mover: Offset, base: Float) {
        if (!pronta) return
        val z = novo.coerceIn(base * 0.25f, base * ZOOM_MAXIMO)
        val d = foco - (foco - mover - desloc) * (z / zoom)
        zoom = z
        desloc = Offset(comFolga(d.x, z, tela.width, largura), comFolga(d.y, z, tela.height, altura))
        if (!livre) enquadrar()
    }

    /** Leva o ponto para o meio da tela. */
    fun irPara(p: PdfPoint) {
        if (!pronta || p.pageNum !in paginas.indices) return
        parar()
        val d = Offset(tela.width / 2f, tela.height / 2f) - noConteudo(p) * zoom
        desloc = Offset(
            d.x.coerceIn(natural(zoom, tela.width, largura, 0f)),
            d.y.coerceIn(natural(zoom, tela.height, altura, folga)),
        )
    }

    /** Onde a folha fica ao voltar para o zoom [z]: centrada na largura, com o ponto [foco] na mesma altura. */
    fun ajustadaEm(z: Float, foco: Offset) = Offset(
        (tela.width - largura * z) / 2f,
        (foco.y - (foco.y - desloc.y) * (z / zoom)).coerceIn(natural(z, tela.height, altura, folga)),
    )

    fun por(z: Float, d: Offset) {
        zoom = z
        desloc = d
    }

    fun irParaPagina(n: Int) {
        if (!pronta) return
        parar()
        val y = folga - ys[n.coerceIn(paginas.indices)] * zoom
        desloc = Offset(desloc.x, y.coerceIn(natural(zoom, tela.height, altura, folga)))
    }
}

// ---- A conversão única: tudo o que desenha ou toca na folha passa por aqui

/** A tela própria vale na leitura e na edição, menos em PDF com campo para preencher. */
internal val EstadoDoLeitor.usaFolha: Boolean
    get() = doc != null && temCampos == false

/**
 * O PDF tem campo para preencher? Muitos se dizem formulário sem ter campo nenhum, então vale o que está nas
 * páginas. Na dúvida, fica com o visor do componente.
 */
internal suspend fun procurarCampos(d: PdfDocument): Boolean = try {
    d.formType != PdfDocument.PDF_FORM_TYPE_NONE && (0 until d.pageCount).any { d.getFormWidgetInfos(it).isNotEmpty() }
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    android.util.Log.e("LeitorPdf", "campos", e)
    true
}

internal fun EstadoDoLeitor.naTela(p: PdfPoint): Offset =
    if (usaFolha) folha.naTela(p) else estado.pdfPointToVisibleOffset(p)

internal fun EstadoDoLeitor.naFolha(o: Offset): PdfPoint? =
    if (usaFolha) folha.naFolha(o) else estado.visibleOffsetToPdfPoint(o)

internal val EstadoDoLeitor.zoomAtual: Float
    get() = if (usaFolha) folha.zoom else estado.zoom

internal val EstadoDoLeitor.paginaAtual: Int
    get() = if (usaFolha && folha.pronta) folha.visiveis().first else estado.firstVisiblePage

internal suspend fun EstadoDoLeitor.irParaPagina(n: Int) {
    if (usaFolha) folha.irParaPagina(n) else estado.scrollToPage(n)
}

internal suspend fun EstadoDoLeitor.irParaPonto(p: PdfPoint) {
    if (usaFolha) folha.irPara(p) else estado.scrollToPosition(p)
}
