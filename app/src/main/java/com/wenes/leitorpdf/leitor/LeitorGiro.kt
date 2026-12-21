@file:SuppressLint("NewApi")
@file:OptIn(ExperimentalPdfApi::class)

package com.wenes.leitorpdf.leitor

import android.annotation.SuppressLint
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.pdf.ExperimentalPdfApi
import androidx.pdf.PdfPoint
import com.wenes.leitorpdf.pdf.TracoPdf

// A bolinha de girar da forma escolhida: onde ela fica. O gesto (LeitorGestos.kt) e o desenho (LeitorDesenho.kt)
// perguntam aqui, para os dois concordarem.

/** Quanto a bolinha fica afastada da forma, em dp. */
internal const val DISTANCIA_DO_GIRO = 42f

/**
 * Onde, na tela, fica a bolinha de girar de [t]: acima do meio do topo (reta e seta: além da última ponta). Se a forma está colada no alto da tela,
 * a bolinha vai para baixo dela. [umDp] é quantos pixels vale 1 dp.
 */
internal fun EstadoDoLeitor.bolinhaDoGiro(t: TracoPdf, umDp: Float): Offset? {
    if (t.fechada) {
        // Quadrado e círculo: a bolinha fica acima do meio do lado de cima da moldura (inclinada, se girado).
        val m = molduraNaTela(t, meiaGrossura(t) + 0.6f * umDp) ?: return null
        val cima = (m[0] + m[1]) / 2f
        val baixo = (m[2] + m[3]) / 2f
        val d = cima - baixo
        if (d.getDistance() < 1f) return null
        return cima + d / d.getDistance() * (DISTANCIA_DO_GIRO * umDp)
    }
    if (t.ehReta || t.curvavel) {
        // Reta e seta: a bolinha fica além da última ponta, no rumo da linha; ela gira pela primeira.
        val a = naTela(PdfPoint(t.pagina, t.pontos.first().x, t.pontos.first().y))
        val b = naTela(PdfPoint(t.pagina, t.pontos.last().x, t.pontos.last().y))
        if (!a.isSpecified || !b.isSpecified || (b - a).getDistance() < 1f) return null
        val rumo = (b - a) / (b - a).getDistance()
        return b + rumo * (DISTANCIA_DO_GIRO * umDp)
    }
    val c = t.curva()
    val meio = (c.minOf { it.x } + c.maxOf { it.x }) / 2f
    val topo = naTela(PdfPoint(t.pagina, meio, c.minOf { it.y }))
    val base = naTela(PdfPoint(t.pagina, meio, c.maxOf { it.y }))
    if (!topo.isSpecified || !base.isSpecified) return null
    val acima = Offset(topo.x, topo.y - DISTANCIA_DO_GIRO * umDp)
    return if (acima.y >= 24f * umDp) acima else Offset(base.x, base.y + DISTANCIA_DO_GIRO * umDp)
}

/**
 * Os cantos, na tela, da moldura inclinada de uma forma fechada girada (cima à esquerda, cima à direita,
 * baixo à direita, baixo à esquerda), afastados [folga] pixels para fora.
 */
internal fun EstadoDoLeitor.molduraNaTela(t: TracoPdf, folga: Float): List<Offset>? {
    val c = t.moldura().map { naTela(PdfPoint(t.pagina, it.x, it.y)) }
    if (c.any { !it.isSpecified }) return null
    val u = c[1] - c[0]
    val v = c[3] - c[0]
    if (u.getDistance() < 1f || v.getDistance() < 1f) return null
    val eu = u / u.getDistance() * folga
    val ev = v / v.getDistance() * folga
    return listOf(c[0] - eu - ev, c[1] + eu - ev, c[2] + eu + ev, c[3] - eu + ev)
}

/** Metade da grossura do traço de [t], em pixels da tela: a moldura da seleção fica na borda de fora do traço. */
internal fun EstadoDoLeitor.meiaGrossura(t: TracoPdf): Float {
    val a = naTela(PdfPoint(t.pagina, t.pontos.first().x, t.pontos.first().y))
    val b = naTela(PdfPoint(t.pagina, t.pontos.first().x, t.pontos.first().y + 10f))
    if (!a.isSpecified || !b.isSpecified) return 0f
    return maxOf(1f, t.espessura * (b.y - a.y) / 10f) / 2f
}

/** Onde fica a lixeira da forma escolhida: ao lado do botão de girar (para a esquerda; para a direita se faltar espaço). */
internal fun EstadoDoLeitor.lixeiraDaForma(t: TracoPdf, umDp: Float): Offset? {
    val g = bolinhaDoGiro(t, umDp) ?: return null
    val passo = 40f * umDp
    // "Para o lado" segue a inclinação da forma: assim a lixeira nunca cai na forma nem nas alças quando ela está girada.
    var lado = Offset(-1f, 0f)
    if (t.fechada) {
        val m = molduraNaTela(t, 0f)
        if (m != null) {
            val u = m[1] - m[0]
            if (u.getDistance() >= 1f) lado = -(u / u.getDistance())
        }
    } else if (t.ehReta || t.curvavel) {
        val a = naTela(PdfPoint(t.pagina, t.pontos.first().x, t.pontos.first().y))
        val b = naTela(PdfPoint(t.pagina, t.pontos.last().x, t.pontos.last().y))
        if (a.isSpecified && b.isSpecified && (b - a).getDistance() >= 1f) {
            val rumo = (b - a) / (b - a).getDistance()
            lado = Offset(rumo.y, -rumo.x) // perpendicular ao rumo da linha
        }
    }
    val minimo = 20f * umDp
    val um = g + lado * passo
    if (um.x >= minimo && um.y >= minimo) return um
    return g - lado * passo
}
