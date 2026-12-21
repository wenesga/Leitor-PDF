@file:SuppressLint("NewApi")
@file:OptIn(ExperimentalPdfApi::class, ExperimentalMaterial3Api::class)

package com.wenes.leitorpdf.leitor

import com.wenes.leitorpdf.leitor.Ferramenta
import com.wenes.leitorpdf.pdf.ALFA_MARCADOR
import com.wenes.leitorpdf.pdf.ARCO
import com.wenes.leitorpdf.pdf.LETRA_DA_COTA
import com.wenes.leitorpdf.pdf.LinhaPdf
import com.wenes.leitorpdf.pdf.TRACEJADA
import com.wenes.leitorpdf.pdf.TRACO_CHEIO
import com.wenes.leitorpdf.pdf.TRACO_VAO
import com.wenes.leitorpdf.pdf.TracoPdf
import com.wenes.leitorpdf.pdf.contornoSeta
import com.wenes.leitorpdf.pdf.contornoCurvo
import com.wenes.leitorpdf.pdf.desenharCaixa
import com.wenes.leitorpdf.pdf.ehSetaTracejada
import com.wenes.leitorpdf.pdf.partesDaTracejada
import com.wenes.leitorpdf.pdf.pontosDaCurva
import com.wenes.leitorpdf.pdf.pontosDoArco
import android.annotation.SuppressLint
import android.graphics.PointF
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.pdf.ExperimentalPdfApi
import androidx.pdf.PdfPoint
import kotlin.math.max

// O que é desenhado por cima da página: as marcações, as guias dos encaixes e as alças do que está escolhido.
// O visor não redesenha na hora o que muda, então tudo isto fica numa tela própria, refeita ao rolar e dar zoom.
// O mesmo desenho, no arquivo, é feito por carimbar (pdf/Carimbo.kt): mudança num precisa ir para o outro.

@Composable
internal fun EstadoDoLeitor.MarcacoesNaPagina() {
    val acento = MaterialTheme.colorScheme.primary
    val tela = this
    androidx.compose.foundation.Canvas(Modifier.fillMaxSize().clipToBounds()) {
        // Lê a posição da folha para redesenhar ao rolar ou dar zoom.
        @Suppress("UNUSED_VARIABLE") val acompanha = folha.zoom + folha.desloc.x + folha.desloc.y
        destaques.forEach { desenharDestaque(tela, it) }
        (marcas.flatMap { it.linhas } + previaLinhas).forEach { desenharLinha(tela, it) }
        if (!escondido) (marcas.mapNotNull { it.traco } + listOfNotNull(tracoAtual)).forEach { desenharTraco(tela, it) }
        desenharNosCampos(tela)
        desenharGuias(tela, acento)
        desenharFormaEscolhida(tela, acento)
        desenharConjunto(tela)
        desenharCaixas(tela, acento)
    }
}

/** Bloco do marca-texto ou da busca na tela própria, escurecendo o papel sem apagar a letra. */
private fun DrawScope.desenharDestaque(tela: EstadoDoLeitor, h: androidx.pdf.Highlight) {
    val a = tela.naTela(PdfPoint(h.area.pageNum, h.area.left, h.area.top))
    val b = tela.naTela(PdfPoint(h.area.pageNum, h.area.right, h.area.bottom))
    if (a.isSpecified && b.isSpecified) {
        drawRect(
            Color(h.color), topLeft = Offset(minOf(a.x, b.x), minOf(a.y, b.y)),
            size = androidx.compose.ui.geometry.Size(kotlin.math.abs(b.x - a.x), kotlin.math.abs(b.y - a.y)),
            blendMode = androidx.compose.ui.graphics.BlendMode.Multiply,
        )
    }
}

/** Riscado e sublinhado: linhas vetoriais, nítidas em qualquer zoom. */
private fun DrawScope.desenharLinha(tela: EstadoDoLeitor, l: LinhaPdf) {
    try {
        val ini = tela.naTela(PdfPoint(l.pagina, l.x1, l.y))
        val fimL = tela.naTela(PdfPoint(l.pagina, l.x2, l.y2))
        val abaixo = tela.naTela(PdfPoint(l.pagina, l.x1, l.y + 10f))
        if (ini.isSpecified && fimL.isSpecified && abaixo.isSpecified) {
            val pxPorPt = (abaixo.y - ini.y) / 10f
            drawLine(Color(l.cor), ini, fimL, strokeWidth = max(1f, l.espessura * pxPorPt))
        }
    } catch (_: Exception) {
    }
}

/** Desenhos à mão e formas: um caminho só por traço, para o marcador não escurecer nas emendas. */
private fun DrawScope.desenharTraco(tela: EstadoDoLeitor, t: TracoPdf) {
    if (t.composta) {
        desenharComposta(tela, t)
        return
    }
    try {
        val pxs = t.pontos.map { tela.naTela(PdfPoint(t.pagina, it.x, it.y)) }
        val a = pxs.firstOrNull() ?: return
        if (pxs.any { !it.isSpecified }) return
        val b = tela.naTela(PdfPoint(t.pagina, t.pontos.first().x, t.pontos.first().y + 10f))
        if (!b.isSpecified) return
        val grossura = max(1f, t.espessura * (b.y - a.y) / 10f)
        // A seta é uma figura cheia; os outros traços são linhas.
        // Seta tracejada: a haste é traço e a cabeça é cheia.
        val tracejada = if (!ehSetaTracejada(t.seta) || !t.curvavel) null else {
            val (ini, meio1, meio2, fimS) = pxs.map { android.graphics.PointF(it.x, it.y) }
            partesDaTracejada(pontosDaCurva(ini, meio1, meio2, fimS), grossura, t.seta)
        }
        val linha = when {
            tracejada != null -> tracejada.first.map { Offset(it.x, it.y) }
            t.curvavel -> {
                val (ini, meio1, meio2, fimS) = pxs.map { android.graphics.PointF(it.x, it.y) }
                contornoCurvo(pontosDaCurva(ini, meio1, meio2, fimS), grossura, t.seta).map { Offset(it.x, it.y) }
            }
            t.cheia -> contornoSeta(pxs[0].x, pxs[0].y, pxs[1].x, pxs[1].y, grossura, t.seta).map { Offset(it.x, it.y) }
            t.seta == ARCO -> {
                val (ini, meio, fimA) = pxs.map { android.graphics.PointF(it.x, it.y) }
                pontosDoArco(ini, meio, fimA).map { Offset(it.x, it.y) }
            }
            else -> pxs
        }
        val caminho = androidx.compose.ui.graphics.Path().apply {
            moveTo(linha[0].x, linha[0].y)
            if (linha.size == 1) lineTo(a.x + 0.1f, a.y)
            // Traço à mão: curva pelos pontos médios (a mesma gravada no PDF). Formas ficam com cantos.
            if (!t.forma && t.seta == 0 && linha.size >= 3) {
                for (i in 1 until linha.size - 1) {
                    quadraticTo(
                        linha[i].x, linha[i].y,
                        (linha[i].x + linha[i + 1].x) / 2f, (linha[i].y + linha[i + 1].y) / 2f,
                    )
                }
                lineTo(linha.last().x, linha.last().y)
            } else {
                for (i in 1 until linha.size) lineTo(linha[i].x, linha[i].y)
            }
            if (t.cheia) close()
        }
        if (t.preenche > 0f && t.fechada) drawPath(caminho, Color(t.cor).copy(alpha = t.preenche), style = androidx.compose.ui.graphics.drawscope.Fill)
        drawPath(
            caminho,
            Color(t.cor).copy(alpha = if (t.marcador) ALFA_MARCADOR else 1f),
            style = if (t.cheia) androidx.compose.ui.graphics.drawscope.Fill
            else androidx.compose.ui.graphics.drawscope.Stroke(
                width = grossura,
                cap = androidx.compose.ui.graphics.StrokeCap.Round,
                join = androidx.compose.ui.graphics.StrokeJoin.Round,
                pathEffect = if (t.seta != TRACEJADA && !ehSetaTracejada(t.seta)) null else androidx.compose.ui.graphics.PathEffect
                    .dashPathEffect(floatArrayOf(grossura * TRACO_CHEIO, grossura * TRACO_VAO)),
            ),
            blendMode = if (t.marcador) androidx.compose.ui.graphics.BlendMode.Multiply
            else androidx.compose.ui.graphics.BlendMode.SrcOver,
        )
        if (t.escrito.isNotEmpty() && pxs.size >= 2) {
            var (ini, fimT) = pxs.first() to pxs.last()
            // O texto nunca fica de cabeça para baixo.
            if (fimT.x < ini.x || (fimT.x == ini.x && fimT.y > ini.y)) ini = fimT.also { fimT = ini }
            val escala = grossura / t.espessura
            val meio = (ini + fimT) / 2f
            val graus = Math.toDegrees(kotlin.math.atan2(fimT.y - ini.y, fimT.x - ini.x).toDouble()).toFloat()
            drawContext.canvas.nativeCanvas.apply {
                save()
                rotate(graus, meio.x, meio.y)
                drawText(
                    t.escrito, meio.x, meio.y - t.folgaDoTexto * escala,
                    android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                        color = t.cor
                        textSize = LETRA_DA_COTA * escala
                        textAlign = android.graphics.Paint.Align.CENTER
                    },
                )
                restore()
            }
        }
        tracejada?.second?.forEach { ponta ->
            drawPath(
                androidx.compose.ui.graphics.Path().apply {
                    moveTo(ponta[0].x, ponta[0].y)
                    ponta.drop(1).forEach { lineTo(it.x, it.y) }
                    close()
                },
                Color(t.cor),
            )
        }
    } catch (_: Exception) {
    }
}

/** O visor desenha os campos de formulário por cima das marcações salvas: dentro deles, elas vão de novo. */
private fun DrawScope.desenharNosCampos(tela: EstadoDoLeitor) {
    if (tela.base == null) tela.conteudo?.campos?.groupBy { it.pagina }?.forEach { (pagina, campos) ->
        val recorte = androidx.compose.ui.graphics.Path()
        campos.forEach {
            val a = tela.naTela(PdfPoint(pagina, it.area.left, it.area.top))
            val b = tela.naTela(PdfPoint(pagina, it.area.right, it.area.bottom))
            if (a.isSpecified && b.isSpecified) recorte.addRect(androidx.compose.ui.geometry.Rect(a, b))
        }
        if (!recorte.isEmpty) clipPath(recorte) {
            tela.conteudo?.marcas?.forEach { m ->
                m.linhas.filter { it.pagina == pagina }.forEach { desenharLinha(tela, it) }
                m.traco?.takeIf { it.pagina == pagina }?.let { desenharTraco(tela, it) }
                m.caixa?.takeIf { it.pagina == pagina }?.let { c ->
                    val a = tela.naTela(PdfPoint(pagina, c.x, c.y))
                    val b = tela.naTela(PdfPoint(pagina, c.x, c.y + 10f))
                    if (a.isSpecified && b.isSpecified) desenharCaixa(drawContext.canvas.nativeCanvas, c, a.x, a.y, (b.y - a.y) / 10f)
                }
            }
        }
    }
}

/** As guias tracejadas e o anel do ímã, enquanto uma forma é feita ou puxada. */
private fun DrawScope.desenharGuias(tela: EstadoDoLeitor, cor: Color) {
    // De ponta a ponta quando a reta que está sendo puxada encaixa.
    (tela.tracoAtual ?: tela.selForma?.traco?.takeIf { tela.esticando })?.takeIf { it.ehReta || it.semCurva }?.let { t ->
        try {
            val de = tela.naTela(PdfPoint(t.pagina, t.pontos[0].x, t.pontos[0].y))
            val ate = tela.naTela(PdfPoint(t.pagina, t.pontos.last().x, t.pontos.last().y))
            val ax = kotlin.math.abs(t.pontos.last().x - t.pontos[0].x)
            val ay = kotlin.math.abs(t.pontos.last().y - t.pontos[0].y)
            val encaixada = com.wenes.leitorpdf.pdf.noAnguloExato(ax, ay)
            if (de.isSpecified && ate.isSpecified && encaixada && ate != de) {
                guiaDePontaAPonta(de, ate, cor)
            }
        } catch (_: Exception) {
        }
    }
    // A mesma guia, na diagonal, quando a forma está com os lados iguais.
    (tela.tracoAtual?.takeIf { it.forma } ?: tela.selForma?.traco?.takeIf { tela.esticando && it.forma })?.takeIf { !it.ehReta && !it.curvavel && it.seta != ARCO }?.let { t ->
        try {
            val x0 = t.pontos.minOf { it.x }
            val y0 = t.pontos.minOf { it.y }
            val x1 = t.pontos.maxOf { it.x }
            val y1 = t.pontos.maxOf { it.y }
            val de = tela.naTela(PdfPoint(t.pagina, x0, y0))
            val ate = tela.naTela(PdfPoint(t.pagina, x1, y1))
            if (de.isSpecified && ate.isSpecified && ate != de && kotlin.math.abs((x1 - x0) - (y1 - y0)) < 0.5f) {
                guiaDePontaAPonta(de, ate, cor)
            }
        } catch (_: Exception) {
        }
    }
    tela.guiaIgual?.let { g ->
        val o = g.map { tela.naTela(it) }
        if (o.all { it.isSpecified }) {
            val tracado = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))
            for (i in 0 until o.size step 2) {
                drawLine(cor, o[i], o[i + 1], 1.dp.toPx(), pathEffect = tracado)
            }
        }
    }
    tela.imaAtivo?.let {
        val o = tela.naTela(it)
        if (o.isSpecified) {
            drawCircle(cor, 9.dp.toPx(), o, style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
        }
    }
}

/** Linha tracejada que passa pelos dois pontos e atravessa a tela. */
private fun DrawScope.guiaDePontaAPonta(de: Offset, ate: Offset, cor: Color) {
    val rumo = (ate - de) / (ate - de).getDistance() * (size.width + size.height)
    drawLine(
        cor, de - rumo, de + rumo, strokeWidth = 1.dp.toPx(),
        pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 6.dp.toPx())),
    )
}

/** A cor da seleção: um verde vivo, igual em todos os temas, para nunca sumir (ao contrário da cor de destaque). */
private val CorDaSelecao = Color(0xFF2BE36B)

/** Moldura e alças da forma escolhida. A cor do tema não vale aqui: a seleção usa [CorDaSelecao]. */
@Suppress("UNUSED_PARAMETER")
private fun DrawScope.desenharFormaEscolhida(tela: EstadoDoLeitor, corDoTema: Color) {
    val cor = CorDaSelecao
    val escolhida = tela.selForma
    if (tela.ferramenta == Ferramenta.Formas && !tela.escondido && escolhida != null && escolhida in tela.marcas) {
        val t = escolhida.traco!!
        try {
            val area = t.curva() + t.alcas()
            val a = tela.naTela(PdfPoint(t.pagina, area.minOf { it.x }, area.minOf { it.y }))
            val b = tela.naTela(PdfPoint(t.pagina, area.maxOf { it.x }, area.maxOf { it.y }))
            val girada = if (t.fechada) tela.molduraNaTela(t, tela.meiaGrossura(t) + 0.6.dp.toPx()) else null
            if (girada != null) {
                val moldura = androidx.compose.ui.graphics.Path().apply {
                    moveTo(girada[0].x, girada[0].y)
                    for (k in 1..3) lineTo(girada[k].x, girada[k].y)
                    close()
                }
                drawPath(
                    moldura, cor,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(0.8.dp.toPx()),
                )
            } else {
                // Reta, seta, cota e arco: uma linha fina de seleção sobre a própria forma, sem caixa em volta.
                val ptsTela = t.curva().map { tela.naTela(PdfPoint(t.pagina, it.x, it.y)) }.filter { it.isSpecified }
                if (ptsTela.size >= 2) {
                    val caminho = androidx.compose.ui.graphics.Path().apply {
                        moveTo(ptsTela[0].x, ptsTela[0].y)
                        for (k in 1 until ptsTela.size) lineTo(ptsTela[k].x, ptsTela[k].y)
                    }
                    drawPath(caminho, cor, style = androidx.compose.ui.graphics.drawscope.Stroke(0.8.dp.toPx()))
                }
            }
            // A bolinha de girar, acima da forma, ligada à moldura por um traço.
            tela.bolinhaDoGiro(t, 1.dp.toPx())?.let { g ->
                if (t.ehReta || t.curvavel) {
                    // Reta e seta giram pela primeira ponta: a linha vai dela até a bolinha.
                    tela.naTela(PdfPoint(t.pagina, t.pontos.first().x, t.pontos.first().y)).takeIf { it.isSpecified }
                        ?.let { drawLine(cor, it, g, 1.dp.toPx(), alpha = 0.5f) }
                } else if (girada != null) {
                    drawLine(cor, (girada[0] + girada[1]) / 2f, g, 1.5.dp.toPx())
                } else {
                    val borda = if (a.isSpecified && g.y < a.y) Offset(g.x, a.y - 8.dp.toPx()) else null
                    if (borda != null) drawLine(cor, borda, g, 1.5.dp.toPx())
                }
                // O botão de girar: círculo com uma seta que dá a volta.
                drawCircle(Color.White, 11.dp.toPx(), g)
                drawCircle(Color(0xFF3A3F47), 11.dp.toPx(), g, style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx()))
                val raio = 5.dp.toPx()
                val setinha = Color(0xFF3A3F47)
                drawArc(
                    setinha, startAngle = 20f, sweepAngle = 290f, useCenter = false,
                    topLeft = g - Offset(raio, raio), size = androidx.compose.ui.geometry.Size(2 * raio, 2 * raio),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(1.8.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round),
                )
                val fim = Math.toRadians(310.0)
                val cs = kotlin.math.cos(fim).toFloat()
                val sn = kotlin.math.sin(fim).toFloat()
                val ponta = g + Offset(cs, sn) * raio
                val seta = androidx.compose.ui.graphics.Path().apply {
                    moveTo(ponta.x - sn * 4.dp.toPx(), ponta.y + cs * 4.dp.toPx())
                    lineTo(ponta.x + cs * 3.dp.toPx(), ponta.y + sn * 3.dp.toPx())
                    lineTo(ponta.x + sn * 4.dp.toPx(), ponta.y - cs * 4.dp.toPx())
                    close()
                }
                drawPath(seta, setinha)
                // A lixeira, ao lado do botão de girar.
                tela.lixeiraDaForma(t, 1.dp.toPx())?.let { l ->
                    val cinza = Color(0xFF3A3F47)
                    val tr = androidx.compose.ui.graphics.drawscope.Stroke(1.3.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
                    val u = 1.dp.toPx()
                    drawCircle(Color.White, 11.dp.toPx(), l)
                    drawCircle(cinza, 11.dp.toPx(), l, style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx()))
                    drawLine(cinza, l + Offset(-4.5f * u, -3f * u), l + Offset(4.5f * u, -3f * u), 1.3.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
                    drawLine(cinza, l + Offset(-1.5f * u, -3f * u), l + Offset(-1.5f * u, -5f * u), 1.3.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
                    drawLine(cinza, l + Offset(1.5f * u, -3f * u), l + Offset(1.5f * u, -5f * u), 1.3.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
                    drawLine(cinza, l + Offset(-1.5f * u, -5f * u), l + Offset(1.5f * u, -5f * u), 1.3.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
                    val corpo = androidx.compose.ui.graphics.Path().apply {
                        moveTo(l.x - 3.5f * u, l.y - 1.2f * u)
                        lineTo(l.x + 3.5f * u, l.y - 1.2f * u)
                        lineTo(l.x + 3f * u, l.y + 5f * u)
                        lineTo(l.x - 3f * u, l.y + 5f * u)
                        close()
                    }
                    drawPath(corpo, cinza, style = tr)
                }
                tela.anguloGiro?.let { graus ->
                    drawContext.canvas.nativeCanvas.drawText(
                        "${kotlin.math.round(graus).toInt()}°", g.x + 22.dp.toPx(), g.y + 5.dp.toPx(),
                        android.graphics.Paint().apply {
                            color = cor.toArgb()
                            textSize = 15.dp.toPx()
                            isAntiAlias = true
                            isFakeBoldText = true
                        },
                    )
                }
            }
            // Alças para mudar o tamanho.
            // Nas figuras fechadas as alças ficam nos cantos e meios da moldura, na borda de fora do traço.
            val pontasDeAlca = if (girada != null) {
                fun meio(i: Int, j: Int) = (girada[i] + girada[j]) / 2f
                listOf(girada[2], girada[0], girada[1], girada[3], meio(0, 1), meio(2, 3), meio(3, 0), meio(1, 2))
            } else t.alcas().map { tela.naTela(PdfPoint(t.pagina, it.x, it.y)) }
            pontasDeAlca.forEach { p ->
                if (p.isSpecified) {
                    // Nó: bolinha branca de borda fina.
                    drawCircle(Color.White, 5.5.dp.toPx(), p)
                    drawCircle(cor, 5.5.dp.toPx(), p, style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx()))
                }
            }
        } catch (_: Exception) {
        }
    }
}

/** Textos e comentários; a caixa escolhida ganha contorno e as duas alças. */
private fun DrawScope.desenharCaixas(tela: EstadoDoLeitor, cor: Color) {
    tela.marcas.forEach { m ->
        val c = m.caixa ?: return@forEach
        val r = m.formas.first()
        try {
            val a = tela.naTela(PdfPoint(m.pagina, r.left, r.top))
            val b = tela.naTela(PdfPoint(m.pagina, r.right, r.bottom))
            if (a.isSpecified && b.isSpecified && r.width() > 0f) {
                // Desenhado em vetor a cada quadro: fica nítido em qualquer zoom.
                desenharCaixa(drawContext.canvas.nativeCanvas, c, a.x, a.y, (b.x - a.x) / r.width())
                if (m === tela.selCaixa) {
                    drawRect(
                        cor, topLeft = a,
                        size = androidx.compose.ui.geometry.Size(b.x - a.x, b.y - a.y),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()),
                    )
                    drawCircle(Color.White, 11.dp.toPx(), center = b)
                    drawCircle(cor, 8.dp.toPx(), center = b)
                    // Alça do meio do lado direito: só a largura.
                    val lado = tela.naTela(PdfPoint(m.pagina, r.right, (r.top + r.bottom) / 2f))
                    if (lado.isSpecified) {
                        drawCircle(Color.White, 9.dp.toPx(), center = lado)
                        drawCircle(cor, 6.dp.toPx(), center = lado)
                    }
                }
            }
        } catch (_: Exception) {
        }
    }
}
