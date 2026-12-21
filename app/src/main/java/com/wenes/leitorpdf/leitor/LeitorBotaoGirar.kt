// O botão de girar, igual para a forma única (LeitorDesenho.kt) e para o conjunto escolhido (LeitorSelecaoDesenho.kt):
// círculo branco de borda cinza-escuro com uma seta que dá a volta.

package com.wenes.leitorpdf.leitor

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

internal fun DrawScope.desenharBotaoDeGirar(g: Offset) {
    val cinza = Color(0xFF3A3F47)
    drawCircle(Color.White, 11.dp.toPx(), g)
    drawCircle(cinza, 11.dp.toPx(), g, style = Stroke(1.5.dp.toPx()))
    val raio = 5.dp.toPx()
    drawArc(
        cinza, startAngle = 20f, sweepAngle = 290f, useCenter = false,
        topLeft = g - Offset(raio, raio), size = Size(2 * raio, 2 * raio),
        style = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round),
    )
    val fim = Math.toRadians(310.0)
    val cs = kotlin.math.cos(fim).toFloat()
    val sn = kotlin.math.sin(fim).toFloat()
    val ponta = g + Offset(cs, sn) * raio
    val seta = Path().apply {
        moveTo(ponta.x - sn * 4.dp.toPx(), ponta.y + cs * 4.dp.toPx())
        lineTo(ponta.x + cs * 3.dp.toPx(), ponta.y + sn * 3.dp.toPx())
        lineTo(ponta.x + sn * 4.dp.toPx(), ponta.y - cs * 4.dp.toPx())
        close()
    }
    drawPath(seta, cinza)
}
