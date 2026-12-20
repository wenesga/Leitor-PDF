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
internal const val DISTANCIA_DO_GIRO = 34f

/**
 * Onde, na tela, fica a bolinha de girar de [t]: acima do meio do topo (reta e seta: além da última ponta). Se a forma está colada no alto da tela,
 * a bolinha vai para baixo dela. [umDp] é quantos pixels vale 1 dp.
 */
internal fun EstadoDoLeitor.bolinhaDoGiro(t: TracoPdf, umDp: Float): Offset? {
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
