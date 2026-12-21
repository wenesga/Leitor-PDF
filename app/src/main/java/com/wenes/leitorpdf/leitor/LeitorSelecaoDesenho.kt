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
    escolhidos.forEach { m ->
        if (m.traco == null) {
            // Texto ou comentário: o contorno da caixa.
            m.formas.forEach { r ->
                val a = tela.naTela(PdfPoint(m.pagina, r.left, r.top))
                val b = tela.naTela(PdfPoint(m.pagina, r.right, r.bottom))
                if (a.isSpecified && b.isSpecified) {
                    drawRect(VerdeDaSelecao, topLeft = a, size = androidx.compose.ui.geometry.Size(b.x - a.x, b.y - a.y), style = fina)
                }
            }
            return@forEach
        }
        val t = m.traco ?: return@forEach
        val pts = t.curva().map { tela.naTela(PdfPoint(t.pagina, it.x, it.y)) }.filter { it.isSpecified }
        if (pts.size < 2) return@forEach
        val caminho = Path().apply {
            moveTo(pts[0].x, pts[0].y)
            for (k in 1 until pts.size) lineTo(pts[k].x, pts[k].y)
        }
        drawPath(caminho, VerdeDaSelecao, style = fina)
    }
    // O quadro em volta de todos, inclinado como o conjunto.
    tela.quadroDoConjunto(8.dp.toPx())?.let { q ->
        val caixa = Path().apply {
            moveTo(q[0].x, q[0].y)
            for (k in 1..3) lineTo(q[k].x, q[k].y)
            close()
        }
        drawPath(caixa, VerdeDaSelecao, style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))))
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

/** A alça de tamanho, o botão de girar (o mesmo da forma única) e o traço que o liga ao quadro. */
private fun DrawScope.desenharAlcasDoConjunto(tela: EstadoDoLeitor) {
    val dp = 1.dp.toPx()
    val a = tela.alcasDoConjunto(dp) ?: return
    val q = tela.quadroDoConjunto(FOLGA_DA_CAIXA * dp)
    if (q != null) {
        val cima = (q[0] + q[1]) / 2f
        val baixo = (q[2] + q[3]) / 2f
        // O traço sai do lado do quadro que está mais perto do botão.
        val borda = if ((a.giro - cima).getDistance() <= (a.giro - baixo).getDistance()) cima else baixo
        drawLine(VerdeDaSelecao, borda, a.giro, 1.5.dp.toPx())
    }
    drawCircle(Color.White, 5.5.dp.toPx(), a.tamanho)
    drawCircle(VerdeDaSelecao, 5.5.dp.toPx(), a.tamanho, style = Stroke(1.5.dp.toPx()))
    desenharBotaoDeGirar(a.giro)
    desenharLixeira(a.lixeira)
}
