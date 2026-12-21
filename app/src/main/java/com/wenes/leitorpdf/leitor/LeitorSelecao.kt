@file:SuppressLint("NewApi")
@file:OptIn(ExperimentalPdfApi::class)

package com.wenes.leitorpdf.leitor

import android.annotation.SuppressLint
import android.graphics.RectF
import androidx.compose.ui.geometry.Offset
import androidx.pdf.ExperimentalPdfApi
import androidx.pdf.PdfPoint
import com.wenes.leitorpdf.pdf.Pt
import com.wenes.leitorpdf.pdf.TracoPdf
import com.wenes.leitorpdf.pdf.linhaTocaRetangulo
import com.wenes.leitorpdf.pdf.pontoDentro

// A ferramenta Selecionar: escolher vários desenhos de uma vez (tocando ou puxando um retângulo) para mexer neles juntos.
// O gesto chama estas funções (LeitorGestos.kt); o desenho do que está escolhido é LeitorSelecaoDesenho.kt e a barra, LeitorSelecaoBarra.kt.

/** O toque em ([x], [y]) está em cima do traço, ou dentro dele se for uma figura fechada? */
private fun TracoPdf.acerta(x: Float, y: Float): Boolean =
    toca(x, y, 10f) || (fechada && pontoDentro(Pt(x, y), curva().map { Pt(it.x, it.y) }))

/** O toque em ([x], [y]) está em cima desta marcação? Desenho, texto ou comentário (a caixa inteira conta). */
internal fun Marca.acerta(x: Float, y: Float): Boolean =
    traco?.acerta(x, y) ?: (caixa != null && formas.any { it.contains(x, y) })

/** O desenho mais de cima na página [pagina] que está em ([x], [y]). */
private fun EstadoDoLeitor.desenhoEm(pagina: Int, x: Float, y: Float): Marca? =
    marcas.lastOrNull { it.pagina == pagina && it.acerta(x, y) }

/** Começa um gesto com a ferramenta: se desceu num desenho já escolhido, o arrasto leva todos. */
internal fun EstadoDoLeitor.selecaoComecar(inicio: PdfPoint?, posicao: Offset, umDp: Float) {
    arrastoSel = null
    acaoSel = AcaoDoConjunto.Mover
    giroSelPartida = giroSel
    retanguloSel = null
    selVarias = selVarias.filter { it in marcas }
    if (inicio == null || escondido) return
    // Uma das alças do conjunto (tamanho ou giro) leva todos, mesmo fora de cima dos desenhos.
    alcaEm(posicao, umDp)?.let { acaoSel = it; arrastoSel = selVarias; return }
    if (selVarias.any { it.pagina == inicio.pageNum && it.acerta(inicio.x, inicio.y) }) arrastoSel = selVarias
}

/** O dedo andou: leva os escolhidos junto, ou estica o retângulo de escolha. */
internal fun EstadoDoLeitor.selecaoAndar(inicio: PdfPoint, fim: PdfPoint) {
    if (fim.pageNum != inicio.pageNum) return
    val originais = arrastoSel
    if (originais == null) {
        retanguloSel = inicio to fim
        return
    }
    if (acaoSel == AcaoDoConjunto.Apagar) return
    val mexido = transformarConjunto(acaoSel, originais, giroSelPartida, inicio, fim) ?: return
    val novos = mexido.marcas
    giroSel = mexido.graus
    // [selVarias] guarda as versões de agora, na mesma ordem dos [originais].
    selVarias.forEachIndexed { k, atual ->
        val i = marcas.indexOf(atual)
        if (i >= 0) marcas[i] = novos[k]
    }
    selVarias = novos
}

/** Soltou. Um toque marca ou desmarca o desenho embaixo (ou limpa, se não há); um retângulo escolhe o que ele alcança. */
internal fun EstadoDoLeitor.selecaoSoltar(inicio: PdfPoint?, toque: Boolean, fim: PdfPoint?) {
    val retangulo = retanguloSel
    retanguloSel = null
    if (acaoSel == AcaoDoConjunto.Apagar && arrastoSel != null) {
        // A lixeira do conjunto: só um toque apaga.
        arrastoSel = null
        acaoSel = AcaoDoConjunto.Mover
        if (toque) apagarVarias()
        return
    }
    val movia = arrastoSel != null
    arrastoSel = null
    if (inicio == null || escondido) return
    if (toque) {
        giroSel = 0f
        val m = desenhoEm(inicio.pageNum, inicio.x, inicio.y)
        selVarias = when {
            m == null -> emptyList()
            m in selVarias -> selVarias - m
            else -> selVarias + m
        }
        return
    }
    if (movia || retangulo == null || fim == null || fim.pageNum != inicio.pageNum) return
    val (a, b) = retangulo
    giroSel = 0f
    selVarias = marcas.filter { m ->
        m.pagina == inicio.pageNum && (
            m.traco?.let { t -> linhaTocaRetangulo(t.curva().map { Pt(it.x, it.y) }, a.x, a.y, b.x, b.y) }
                ?: m.formas.any { r -> m.caixa != null && RectF.intersects(r, RectF(minOf(a.x, b.x), minOf(a.y, b.y), maxOf(a.x, b.x), maxOf(a.y, b.y))) }
            )
    }
}

/** Apaga os escolhidos. Um passo só no desfazer. */
internal fun EstadoDoLeitor.apagarVarias() {
    val vivos = selVarias.filter { it in marcas }
    if (vivos.isEmpty()) return
    guardar()
    marcas.removeAll(vivos.toSet())
    selVarias = emptyList()
    pintarMarcas()
}
