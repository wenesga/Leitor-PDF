@file:SuppressLint("NewApi")
@file:OptIn(ExperimentalPdfApi::class)

package com.wenes.leitorpdf.leitor

import android.annotation.SuppressLint
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.pdf.ExperimentalPdfApi
import androidx.pdf.PdfPoint

// O que a ferramenta Selecionar mostra por cima da página: o contorno de cada desenho escolhido, a caixa em volta de todos
// e o retângulo que o dedo está puxando.

private val VerdeDaSelecao = Color(0xFF2BE36B)

internal fun DrawScope.desenharConjunto(tela: EstadoDoLeitor) {
    if (tela.ferramenta != Ferramenta.Selecionar || tela.escondido) return
    val escolhidos = tela.selVarias.filter { it in tela.marcas }
    val fina = Stroke(1.dp.toPx())
    var esq = Float.MAX_VALUE
    var cima = Float.MAX_VALUE
    var dir = -Float.MAX_VALUE
    var baixo = -Float.MAX_VALUE
    escolhidos.forEach { m ->
        val t = m.traco ?: return@forEach
        val pts = t.curva().map { tela.naTela(PdfPoint(t.pagina, it.x, it.y)) }.filter { it.isSpecified }
        if (pts.size < 2) return@forEach
        val caminho = Path().apply {
            moveTo(pts[0].x, pts[0].y)
            for (k in 1 until pts.size) lineTo(pts[k].x, pts[k].y)
        }
        drawPath(caminho, VerdeDaSelecao, style = fina)
        pts.forEach { p ->
            esq = minOf(esq, p.x); cima = minOf(cima, p.y); dir = maxOf(dir, p.x); baixo = maxOf(baixo, p.y)
        }
    }
    if (esq < dir || cima < baixo) {
        val folga = 8.dp.toPx()
        drawRect(
            VerdeDaSelecao, topLeft = Offset(esq - folga, cima - folga),
            size = androidx.compose.ui.geometry.Size(dir - esq + 2 * folga, baixo - cima + 2 * folga),
            style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))),
        )
    }
    desenharAlcasDoConjunto(tela)
    tela.retanguloSel?.let { (a, b) ->
        val pa = tela.naTela(PdfPoint(a.pageNum, a.x, a.y))
        val pb = tela.naTela(PdfPoint(b.pageNum, b.x, b.y))
        if (pa.isSpecified && pb.isSpecified) {
            val topo = Offset(minOf(pa.x, pb.x), minOf(pa.y, pb.y))
            val tam = androidx.compose.ui.geometry.Size(kotlin.math.abs(pb.x - pa.x), kotlin.math.abs(pb.y - pa.y))
            drawRect(VerdeDaSelecao.copy(alpha = 0.12f), topLeft = topo, size = tam)
            drawRect(VerdeDaSelecao, topLeft = topo, size = tam, style = fina)
        }
    }
}

/** A alça de tamanho (bolinha branca de borda verde) e o botão de girar (cinza-escuro, com uma seta curva) do conjunto. */
private fun DrawScope.desenharAlcasDoConjunto(tela: EstadoDoLeitor) {
    val dp = 1.dp.toPx()
    val a = tela.alcasDoConjunto(dp) ?: return
    drawCircle(Color.White, radius = 8 * dp, center = a.tamanho)
    drawCircle(VerdeDaSelecao, radius = 8 * dp, center = a.tamanho, style = Stroke(2 * dp))
    drawCircle(Color(0xFF3A3F47), radius = 16 * dp, center = a.giro)
    val r = 7 * dp
    drawArc(
        Color.White, startAngle = -60f, sweepAngle = 290f, useCenter = false,
        topLeft = Offset(a.giro.x - r, a.giro.y - r), size = androidx.compose.ui.geometry.Size(2 * r, 2 * r),
        style = Stroke(2 * dp, cap = androidx.compose.ui.graphics.StrokeCap.Round),
    )
    // A ponta da seta, no começo do arco.
    val rad = Math.toRadians(-60.0)
    val ponta = Offset(a.giro.x + r * Math.cos(rad).toFloat(), a.giro.y + r * Math.sin(rad).toFloat())
    val seta = Path().apply {
        moveTo(ponta.x - 4 * dp, ponta.y - 5 * dp)
        lineTo(ponta.x + 1 * dp, ponta.y + 1 * dp)
        lineTo(ponta.x + 5 * dp, ponta.y - 4 * dp)
    }
    drawPath(seta, Color.White, style = Stroke(2 * dp, cap = androidx.compose.ui.graphics.StrokeCap.Round))
}
