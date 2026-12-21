@file:SuppressLint("NewApi")
@file:OptIn(ExperimentalPdfApi::class)

package com.wenes.leitorpdf.leitor

import com.wenes.leitorpdf.leitor.Ferramenta
import com.wenes.leitorpdf.leitor.Marca
import com.wenes.leitorpdf.leitor.Pincel
import com.wenes.leitorpdf.leitor.areaDaLinha
import com.wenes.leitorpdf.leitor.retangulosDoTexto
import com.wenes.leitorpdf.pdf.Caixa
import com.wenes.leitorpdf.pdf.LinhaPdf
import com.wenes.leitorpdf.pdf.contem
import com.wenes.leitorpdf.pdf.medirCaixa
import android.annotation.SuppressLint
import android.graphics.RectF
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.rounded.Highlight
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.pdf.ExperimentalPdfApi
import androidx.pdf.Highlight
import androidx.pdf.PdfPoint
import androidx.pdf.PdfRect
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// A lógica das marcações: criar, trocar, apagar, desfazer e refazer. Nada aqui toca no arquivo:
// as marcações ficam só na tela até salvar (LeitorArquivo.kt).

/** O visualizador não redesenha na hora uma anotação nova: as marcações feitas aparecem como destaques. */
private fun EstadoDoLeitor.marcasVisuais(): List<Highlight> = marcas.filter { it.caixa == null && it.linhas.isEmpty() && it.traco == null }.flatMap { m ->
    m.formas.map { r -> Highlight(PdfRect(m.pagina, r.left, r.top, r.right, r.bottom), m.visual) }
}

/** Mostra as marcações prontas e tira da tela a prévia e o traço em andamento. */
internal fun EstadoDoLeitor.pintarMarcas() {
    previaLinhas = emptyList()
    tracoAtual = null
    destacar(marcasVisuais())
}

/** Põe os destaques na tela própria da folha. */
internal fun EstadoDoLeitor.destacar(lista: List<Highlight>) {
    destaques = lista
}

/** Cor do bloco: mais clara depois de pronta que na prévia. */
private fun EstadoDoLeitor.corDaMarca(f: Ferramenta, preview: Boolean): Int {
    val cor = corDe(f)
    val alfa = if (f == Ferramenta.Marcar && !preview) 0xA0 else 0xFF
    return Color(cor.red, cor.green, cor.blue, alfa / 255f).toArgb()
}

private fun ehLinha(f: Ferramenta) = f == Ferramenta.Riscar || f == Ferramenta.Sublinhar

/** Linhas vetoriais do riscado ou sublinhado, na altura medida pela linha de base do texto. */
private suspend fun EstadoDoLeitor.linhasDe(f: Ferramenta, pagina: Int, retangulos: List<RectF>): List<LinhaPdf> = withContext(Dispatchers.IO) {
    val cor = corDe(f)
    val argb = Color(cor.red, cor.green, cor.blue, 1f).toArgb()
    retangulos.map { r ->
        val m = medidor.medir(pagina, r)
        if (m != null) {
            val esp = max(0.5f, m.tam * 0.08f)
            val y = if (f == Ferramenta.Riscar) m.base - m.tam * 0.28f else m.base + m.tam * 0.12f
            val de = m.naTela(m.x1, y)
            val ate = m.naTela(m.x2, y)
            LinhaPdf(pagina, de.x, ate.x, de.y, esp, argb, ate.y)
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
private suspend fun EstadoDoLeitor.formasMarca(pagina: Int, retangulos: List<RectF>): List<RectF> = withContext(Dispatchers.IO) {
    retangulos.map { r ->
        val m = medidor.medir(pagina, r)
        if (m != null) {
            val a = m.naTela(m.x1, m.base - m.tam * 0.85f)
            val b = m.naTela(m.x2, m.base + m.tam * 0.22f)
            RectF(min(a.x, b.x), min(a.y, b.y), max(a.x, b.x), max(a.y, b.y))
        } else RectF(r.left, min(r.top, r.bottom), r.right, max(r.top, r.bottom))
    }
}

/** Marcação de texto em andamento, do ponto [a] ao ponto [b]: só na tela, sem entrar na lista. */
internal fun EstadoDoLeitor.previa(f: Ferramenta, a: PdfPoint, b: PdfPoint) {
    val d = doc ?: return
    if (ocupado) {
        proxima = Triple(f, a, b)
        return
    }
    ocupado = true
    val g = geracao
    escopo.launch {
        try {
            if (ehLinha(f)) {
                val ls = linhasDe(f, a.pageNum, retangulosDoTexto(d, a, b))
                if (g == geracao) previaLinhas = ls
                return@launch
            }
            val formas = formasMarca(a.pageNum, retangulosDoTexto(d, a, b))
            if (g == geracao) {
                destacar(
                    marcasVisuais() +
                        formas.map { Highlight(PdfRect(a.pageNum, it.left, it.top, it.right, it.bottom), corDaMarca(f, true)) },
                )
            }
        } finally {
            ocupado = false
            val resto = proxima
            proxima = null
            if (resto != null && g == geracao) previa(resto.first, resto.second, resto.third)
        }
    }
}

/** Guarda no histórico como as marcações estavam, antes de uma mudança. */
internal fun EstadoDoLeitor.guardar(antes: List<Marca> = marcas.toList()) {
    doEstilo = null
    passos.add(antes)
    if (passos.size > 100) passos.removeAt(0)
    refazer.clear()
}

/** Termina a marcação de texto: ela entra na lista e no histórico. */
internal fun EstadoDoLeitor.aplicar(f: Ferramenta, a: PdfPoint, b: PdfPoint) {
    val d = doc ?: return
    geracao++
    proxima = null
    escopo.launch {
        try {
            if (ehLinha(f)) {
                val ls = linhasDe(f, a.pageNum, retangulosDoTexto(d, a, b, true))
                if (ls.isNotEmpty()) {
                    val formas = ls.map { areaDaLinha(it) }
                    guardar()
                    marcas.add(Marca(a.pageNum, formas, ls[0].cor, linhas = ls))
                }
                pintarMarcas()
                return@launch
            }
            val formas = formasMarca(a.pageNum, retangulosDoTexto(d, a, b, true))
            if (formas.isNotEmpty()) {
                guardar()
                marcas.add(Marca(a.pageNum, formas, Color(corDaMarca(f, false)).copy(alpha = 1f).toArgb()))
            }
            pintarMarcas()
        } catch (e: Exception) {
            android.util.Log.e("LeitorPdf", "marcar", e)
            pintarMarcas()
            aviso("Não foi possível marcar")
        }
    }
}

/** Desfazer e Refazer: tira a última lista de um lado do histórico e guarda a atual no outro. */
internal fun EstadoDoLeitor.andar(de: MutableList<List<Marca>>, para: MutableList<List<Marca>>) {
    if (de.isEmpty()) return
    val lista = de.removeAt(de.lastIndex)
    doEstilo = null
    giroSel = 0f
    para.add(marcas.toList())
    selCaixa = null
    selForma = null
    marcas.clear()
    marcas.addAll(lista)
    pintarMarcas()
}

/** Texto ou comentário como marcação, com a área medida. */
internal fun caixaDaMarca(c: Caixa): Marca {
    val (w, h) = medirCaixa(c)
    return Marca(c.pagina, listOf(RectF(c.x, c.y, c.x + w, c.y + h)), 0, caixa = c)
}

/** Texto e comentário ficam só na tela (podem ser movidos e redimensionados) e entram no PDF ao salvar. */
internal fun EstadoDoLeitor.adicionarTexto(f: Ferramenta, p: PdfPoint, texto: String) {
    val d = doc ?: return
    val comentario = f == Ferramenta.Comentario
    val cor = cor
    escopo.launch {
        try {
            val pagina = d.getPageInfo(p.pageNum)
            val (largura, altura) = medirCaixa(Caixa(p.pageNum, 0f, 0f, texto, comentario, cor.toArgb()))
            val esquerda = p.x.coerceIn(0f, max(0f, pagina.width - largura))
            // O comentário é um balão: o rabinho aponta para o ponto tocado, então o balão fica acima dele.
            val topoDesejado = if (comentario) p.y - altura else p.y
            val topo = topoDesejado.coerceIn(0f, max(0f, pagina.height - altura))
            val marca = caixaDaMarca(Caixa(p.pageNum, esquerda, topo, texto, comentario, cor.toArgb()))
            guardar()
            marcas.add(marca)
            selCaixa = marca
        } catch (e: Exception) {
            android.util.Log.e("LeitorPdf", "texto", e)
            aviso("Não foi possível adicionar")
        }
    }
}

/** Troca a caixa [antiga] por uma nova (mover, redimensionar, editar), mantendo a ordem do Desfazer. */
internal fun EstadoDoLeitor.trocarCaixa(antiga: Marca, nova: Caixa): Marca? {
    val i = marcas.indexOf(antiga)
    if (i < 0) return null
    val marca = caixaDaMarca(nova)
    marcas[i] = marca
    if (selCaixa === antiga) selCaixa = marca
    return marca
}

/** Caixa de texto sob o ponto (a de cima primeiro). */
internal fun EstadoDoLeitor.caixaEm(p: PdfPoint): Marca? = marcas.lastOrNull { m ->
    m.caixa != null && m.pagina == p.pageNum && m.caixa.contem(p.x, p.y, 6f)
}

/** Volta o arquivo a como estava ao começar a edição. */
internal fun EstadoDoLeitor.limparTudo() {
    selCaixa = null
    selForma = null
    guardar()
    marcas.clear()
    marcas.addAll(iniciais)
    pintarMarcas()
}

/** Apaga a marcação que está sob o toque (só as feitas pelo app). */
internal fun EstadoDoLeitor.apagarEm(p: PdfPoint) {
    val alvo = marcas.lastOrNull { m ->
        m.pagina == p.pageNum && (
            // O que está escondido não pode ser apagado sem ver.
            (!escondido && m.traco?.toca(p.x, p.y) == true) || m.formas.any { r ->
                p.x in (min(r.left, r.right) - 4f)..(max(r.left, r.right) + 4f) &&
                    p.y in (min(r.top, r.bottom) - 4f)..(max(r.top, r.bottom) + 4f)
            }
            )
    } ?: return
    if (selCaixa === alvo) selCaixa = null
    marcas.remove(alvo)
    pintarMarcas()
}

/** Apaga a forma escolhida (a lixeira). Guarda antes, para o desfazer. */
internal fun EstadoDoLeitor.apagarForma(marca: Marca) {
    if (marca !in marcas) return
    guardar()
    marcas.remove(marca)
    if (selForma === marca) selForma = null
    pintarMarcas()
}

/** Muda a caixa selecionada (cor, tamanho do texto, negrito, alinhamento, rabinho). */
internal fun EstadoDoLeitor.alterarCaixa(mudar: (Caixa) -> Caixa) {
    val m = selCaixa ?: return
    val c = m.caixa ?: return
    guardar()
    trocarCaixa(m, mudar(c))
}

/** Troca o texto da cota. Vazio ou igual à medida, volta a acompanhar o tamanho da linha. */
internal fun EstadoDoLeitor.escreverCota(marca: Marca, texto: String) {
    val t = marca.traco ?: return
    val i = marcas.indexOf(marca)
    val novo = texto.trim().takeIf { it != t.medida }.orEmpty()
    if (i < 0 || novo == t.rotulo) return
    val nova = Marca(marca.pagina, emptyList(), 0, traco = t.comRotulo(novo))
    guardar()
    marcas[i] = nova
    if (selForma === marca) selForma = nova
}

/** Liga ou desliga o preenchimento: vale para as próximas formas e para a escolhida, se for quadrado ou círculo. */
internal fun EstadoDoLeitor.mudarPreencher(liga: Boolean) {
    preencher = liga
    aplicarPreenchimento(if (liga) forcaPreenche else 0f)
}

/** Liga ou desliga a borda das formas preenchidas: vale para as próximas e para a escolhida. */
internal fun EstadoDoLeitor.mudarBorda(liga: Boolean) {
    comBorda = liga
    val m = selForma ?: return
    val i = marcas.indexOf(m)
    val t = m.traco ?: return
    if (i < 0 || !t.preenchivel || t.semBorda == !liga) return
    guardar()
    val nova = Marca(m.pagina, emptyList(), 0, traco = t.comBorda(liga))
    marcas[i] = nova
    selForma = nova
}

/** Nova força do preenchimento: vale para as próximas formas e para a escolhida que já está pintada. */
internal fun EstadoDoLeitor.mudarForcaPreenche(forca: Float) {
    forcaPreenche = forca
    if (preencher) aplicarPreenchimento(forca)
}

private fun EstadoDoLeitor.aplicarPreenchimento(opacidade: Float) {
    val m = selForma ?: return
    val i = marcas.indexOf(m)
    val t = m.traco ?: return
    if (i < 0 || !t.preenchivel || t.preenche == opacidade) return
    if (m !== doEstilo) guardar()
    val nova = Marca(m.pagina, emptyList(), 0, traco = t.comPreenchimento(opacidade))
    doEstilo = nova
    marcas[i] = nova
    selForma = nova
}

/** Nova cor ou grossura na ferramenta ligada. Com uma forma escolhida, muda nela também (só o que foi mexido). */
internal fun EstadoDoLeitor.mudarPincel(p: Pincel) {
    when (ferramenta) {
        Ferramenta.Marcador -> marcador = p
        Ferramenta.Formas -> {
            val m = selForma
            val i = if (m == null) -1 else marcas.indexOf(m)
            if (m != null && i >= 0) {
                val t = m.traco!!
                val nova = Marca(
                    m.pagina, emptyList(), 0,
                    traco = t.comEstilo(
                        if (p.grossura != pincelForma.grossura) p.grossura / 2f else t.espessura,
                        if (p.cor != pincelForma.cor) p.cor.toArgb() else t.cor,
                    ),
                )
                if (m !== doEstilo) guardar()
                doEstilo = nova
                marcas[i] = nova
                selForma = nova
            }
            pincelForma = p
        }
        else -> caneta = p
    }
}

/** Nova cor nas ferramentas sem grossura (marca-texto, sublinhado, riscado, texto e comentário). */
internal fun EstadoDoLeitor.mudarCor(c: Color) {
    if (ferramenta == Ferramenta.Selecionar) { pintarConjunto(c); return }
    ferramenta?.let { coresEscolhidas[it] = c }
    if (ferramenta == Ferramenta.Texto || ferramenta == Ferramenta.Comentario) {
        alterarCaixa { it.copia(cor = c.toArgb()) }
    }
}
