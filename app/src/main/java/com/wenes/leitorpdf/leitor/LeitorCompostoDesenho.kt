@file:SuppressLint("NewApi")
@file:OptIn(ExperimentalPdfApi::class)

package com.wenes.leitorpdf.leitor

import android.annotation.SuppressLint
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.pdf.ExperimentalPdfApi
import androidx.pdf.PdfPoint
import com.wenes.leitorpdf.pdf.TracoPdf

// A figura composta (resultado do Pathfinder) na tela: todos os contornos num caminho só, de dentro pintado par ou ímpar
// (por isso os furos ficam vazios). O mesmo desenho, no arquivo, é feito por desenharComposta em pdf/Carimbo.kt.

internal fun DrawScope.desenharComposta(tela: EstadoDoLeitor, t: TracoPdf) {
    try {
        val a = tela.naTela(PdfPoint(t.pagina, t.pontos.first().x, t.pontos.first().y))
        val b = tela.naTela(PdfPoint(t.pagina, t.pontos.first().x, t.pontos.first().y + 10f))
        if (!a.isSpecified || !b.isSpecified) return
        val grossura = maxOf(1f, t.espessura * (b.y - a.y) / 10f)
        val caminho = Path().apply {
            fillType = PathFillType.EvenOdd
            t.contornos().forEach { c ->
                val pts = c.map { tela.naTela(PdfPoint(t.pagina, it.x, it.y)) }
                if (pts.size < 3 || pts.any { !it.isSpecified }) return@forEach
                moveTo(pts[0].x, pts[0].y)
                for (k in 1 until pts.size) lineTo(pts[k].x, pts[k].y)
                close()
            }
        }
        if (t.preenche > 0f) drawPath(caminho, Color(t.cor).let { it.copy(alpha = t.preenche * it.alpha) }, style = Fill)
        if (!t.soPreenche) drawPath(caminho, Color(t.cor), style = Stroke(width = grossura, cap = StrokeCap.Round, join = StrokeJoin.Round))
    } catch (_: Exception) {
    }
}
