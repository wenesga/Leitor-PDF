@file:SuppressLint("NewApi")
@file:OptIn(ExperimentalPdfApi::class)

package com.wenes.leitorpdf.leitor

import android.annotation.SuppressLint
import android.graphics.PointF
import androidx.pdf.ExperimentalPdfApi
import androidx.pdf.PdfPoint
import com.wenes.leitorpdf.pdf.COTA
import com.wenes.leitorpdf.pdf.Pt
import com.wenes.leitorpdf.pdf.SETA_TRACEJADA
import com.wenes.leitorpdf.pdf.SETA_TRACEJADA_DUPLA
import com.wenes.leitorpdf.pdf.TRACEJADA
import com.wenes.leitorpdf.pdf.Trecho
import com.wenes.leitorpdf.pdf.TracoPdf
import com.wenes.leitorpdf.pdf.apararReta
import com.wenes.leitorpdf.pdf.ehSetaTracejada
import com.wenes.leitorpdf.pdf.tercos

// A ferramenta Aparar: tocar num pedaço de reta ou seta apaga o trecho até a linha que cruza (como no AutoCAD).
// A conta está em pdf/Aparar.kt; aqui só se acha o traço, se montam os trechos que sobram e se troca na lista.

/** Reta ou seta reta (tracejada inclusive) pode ser aparada. Cota, arco, seta curva e figuras fechadas, não. */
private val TracoPdf.apara get() = forma && seta != COTA && (ehReta || semCurva)

/** Apara a reta ou seta que está em [p], até o cruzamento mais perto de cada lado. Não faz nada se nada a cruza. */
internal fun EstadoDoLeitor.apararEm(p: PdfPoint) {
    if (escondido) return
    val alvo = marcas.lastOrNull { it.pagina == p.pageNum && it.traco?.let { t -> t.apara && t.toca(p.x, p.y) } == true } ?: return
    val t = alvo.traco ?: return
    val outras = marcas.filter { it !== alvo && it.pagina == p.pageNum }
        .mapNotNull { it.traco?.curva()?.map { q -> Pt(q.x, q.y) } }
    val a = t.pontos.first()
    val b = t.pontos.last()
    val sobras = apararReta(Pt(a.x, a.y), Pt(b.x, b.y), Pt(p.x, p.y), outras) ?: return
    val i = marcas.indexOf(alvo)
    if (i < 0) return
    marcas.removeAt(i)
    marcas.addAll(i, sobras.map { Marca(alvo.pagina, emptyList(), 0, traco = trechoDe(t, it)) })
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
