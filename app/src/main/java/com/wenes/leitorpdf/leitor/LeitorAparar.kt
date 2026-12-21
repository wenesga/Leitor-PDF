@file:SuppressLint("NewApi")
@file:OptIn(ExperimentalPdfApi::class)

package com.wenes.leitorpdf.leitor

import android.annotation.SuppressLint
import android.graphics.PointF
import androidx.pdf.ExperimentalPdfApi
import androidx.pdf.PdfPoint
import com.wenes.leitorpdf.pdf.ARCO
import com.wenes.leitorpdf.pdf.COTA
import com.wenes.leitorpdf.pdf.Pt
import com.wenes.leitorpdf.pdf.SETA_TRACEJADA
import com.wenes.leitorpdf.pdf.SETA_TRACEJADA_DUPLA
import com.wenes.leitorpdf.pdf.TRACEJADA
import com.wenes.leitorpdf.pdf.Trecho
import com.wenes.leitorpdf.pdf.TracoPdf
import com.wenes.leitorpdf.pdf.adensada
import com.wenes.leitorpdf.pdf.apararFigura
import com.wenes.leitorpdf.pdf.apararLinha
import com.wenes.leitorpdf.pdf.apararReta
import com.wenes.leitorpdf.pdf.ehSetaTracejada
import com.wenes.leitorpdf.pdf.tercos

// A ferramenta Aparar: tocar num pedaço de reta ou seta apaga o trecho até a linha que cruza (como no AutoCAD).
// A conta está em pdf/Aparar.kt; aqui só se acha o traço, se montam os trechos que sobram e se troca na lista.

/** Até que distância, em pontos da página, a ponta de um traço que encosta em outro conta como cruzamento. */
private const val ENCOSTA = 5f

/** Reta, seta reta (tracejada inclusive), traço à mão, quadrado, círculo e arco podem ser aparados. Cota, seta curva e figura composta, não. */
private val TracoPdf.apara get() = !forma || seta == ARCO || (fechada && !composta) || (seta != COTA && (ehReta || semCurva))

/** As linhas que o traço desenha, para servirem de limite a outro: a figura fechada inclui o lado que fecha. */
private fun TracoPdf.linhas(): List<List<Pt>> =
    if (composta) contornos().map { c -> c.map { Pt(it.x, it.y) } }
    else listOf(curva().map { Pt(it.x, it.y) }.let { l -> if (fechada && l.first() != l.last()) l + l.first() else l })

/** Apara a reta ou seta que está em [p], até o cruzamento mais perto de cada lado. Não faz nada se nada a cruza. */
internal fun EstadoDoLeitor.apararEm(p: PdfPoint) {
    if (escondido) return
    val alvo = marcas.lastOrNull { it.pagina == p.pageNum && it.traco?.let { t -> t.apara && t.toca(p.x, p.y) } == true } ?: return
    val t = alvo.traco ?: return
    val outras = marcas.filter { it !== alvo && it.pagina == p.pageNum }.flatMap { it.traco?.linhas() ?: emptyList() }
    val i = marcas.indexOf(alvo)
    if (i < 0) return
    if (t.fechada) {
        // Quadrado e círculo: o que sobra é uma linha aberta só, que passa a ser traço à mão (sem o de dentro pintado).
        val anel = apararFigura(t.linhas()[0], Pt(p.x, p.y), outras, ENCOSTA) ?: return
        trocar(i, alvo, listOf(comoTracoAMao(t, adensada(anel))))
        return
    }
    if (t.seta == ARCO) {
        val pedacos = apararLinha(t.curva().map { Pt(it.x, it.y) }, Pt(p.x, p.y), outras, ENCOSTA) ?: return
        trocar(i, alvo, pedacos.map { comoTracoAMao(t, it) })
        return
    }
    if (!t.forma) {
        val pedacos = apararLinha(t.pontos.map { Pt(it.x, it.y) }, Pt(p.x, p.y), outras, ENCOSTA) ?: return
        trocar(i, alvo, pedacos.map { comoTracoAMao(t, it) })
        return
    }
    val a = t.pontos.first()
    val b = t.pontos.last()
    val sobras = apararReta(Pt(a.x, a.y), Pt(b.x, b.y), Pt(p.x, p.y), outras, ENCOSTA) ?: return
    trocar(i, alvo, sobras.map { trechoDe(t, it) })
}

/** A linha [l] como traço à mão, com a cor e a grossura de [t]. */
private fun comoTracoAMao(t: TracoPdf, l: List<Pt>) =
    TracoPdf(t.pagina, l.map { PointF(it.x, it.y) }, t.espessura, t.cor, t.marcador, false, 0, "", 0f, 0f)

/** Troca [alvo], que está em [i], pelos traços que sobraram. */
private fun EstadoDoLeitor.trocar(i: Int, alvo: Marca, novos: List<TracoPdf>) {
    marcas.removeAt(i)
    marcas.addAll(i, novos.map { Marca(alvo.pagina, emptyList(), 0, traco = it) })
    if (selForma === alvo) selForma = null
    pintarMarcas()
}

/**
 * O trecho [r] da linha [t]. A cabeça de seta só fica na ponta que ainda existe: a ponta nova, do corte, é lisa.
 * Seta dupla vira seta simples (virada para o lado certo); trecho sem nenhuma cabeça vira reta.
 */
private fun trechoDe(t: TracoPdf, r: Trecho): TracoPdf {
    val tracejada = t.seta == TRACEJADA || ehSetaTracejada(t.seta)
    val cabecaNoInicio = t.seta in setOf(2, 4, SETA_TRACEJADA_DUPLA)
    val cabecaNoFim = t.seta in setOf(1, 2, 3, 4, SETA_TRACEJADA, SETA_TRACEJADA_DUPLA)
    val comInicio = r.temInicio && cabecaNoInicio
    val comFim = r.temFim && cabecaNoFim
    val de = PointF(r.de.x, r.de.y)
    val ate = PointF(r.ate.x, r.ate.y)
    val simples = when {
        t.seta in 1..2 -> 1
        t.seta in 3..4 -> 3
        else -> SETA_TRACEJADA
    }
    val (seta, pontos) = when {
        comFim -> simples to tercos(de, ate)
        comInicio -> simples to tercos(ate, de) // cabeça no começo: a seta é guardada virada
        else -> (if (tracejada) TRACEJADA else 0) to listOf(de, ate)
    }
    return TracoPdf(t.pagina, pontos, t.espessura, t.cor, t.marcador, true, seta, "", 0f, 0f)
}
