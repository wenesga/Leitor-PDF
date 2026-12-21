@file:SuppressLint("NewApi")
@file:OptIn(ExperimentalPdfApi::class)

package com.wenes.leitorpdf.leitor

import android.annotation.SuppressLint
import android.graphics.PointF
import androidx.pdf.ExperimentalPdfApi
import com.wenes.leitorpdf.pdf.OperacaoDeFormas
import com.wenes.leitorpdf.pdf.POLIGONO
import com.wenes.leitorpdf.pdf.Pt
import com.wenes.leitorpdf.pdf.TracoPdf
import com.wenes.leitorpdf.pdf.combinarFiguras

// O Pathfinder na tela: une, subtrai ou cruza as figuras fechadas escolhidas (ferramenta Selecionar). A conta está em pdf/Combinar.kt.

/** As escolhidas que podem entrar na conta: quadrado, círculo e figura composta, na ordem de baixo para cima. */
internal fun EstadoDoLeitor.figurasEscolhidas(): List<Marca> =
    marcas.filter { m -> m in selVarias && m.traco?.let { it.fechada || it.composta } == true }

/**
 * Combina as figuras escolhidas. Subtrair tira da de baixo todas as de cima (como o Pathfinder do Illustrator).
 * O resultado fica no lugar da de baixo, com a cor, a grossura e o preenchimento dela. Um passo só no desfazer.
 */
internal fun EstadoDoLeitor.combinarEscolhidas(operacao: OperacaoDeFormas) {
    val figuras = figurasEscolhidas()
    if (figuras.size < 2) {
        aviso("Escolha pelo menos duas figuras fechadas")
        return
    }
    val pagina = figuras.first().pagina
    if (figuras.any { it.pagina != pagina }) {
        aviso("As figuras precisam estar na mesma página")
        return
    }
    val contornos = combinarFiguras(
        operacao,
        figuras.map { m -> m.traco!!.contornos().map { c -> c.map { Pt(it.x, it.y) } } },
    )
    if (contornos == null) {
        aviso("Nada sobrou desta combinação")
        return
    }
    val base = figuras.first().traco!!
    val lista = contornos.map { c -> c.map { PointF(it.x, it.y) } }
    val nova = Marca(
        pagina, emptyList(), 0,
        traco = TracoPdf(pagina, lista.first(), base.espessura, base.cor, false, true, POLIGONO, "", 0f, base.preenche, lista.drop(1)),
    )
    guardar()
    val onde = marcas.indexOf(figuras.first())
    marcas.removeAll(figuras.toSet())
    marcas.add(onde.coerceIn(0, marcas.size), nova)
    giroSel = 0f
    selVarias = selVarias.filter { it in marcas } + nova
    pintarMarcas()
}
