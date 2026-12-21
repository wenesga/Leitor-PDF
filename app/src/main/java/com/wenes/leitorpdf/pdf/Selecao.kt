package com.wenes.leitorpdf.pdf

import kotlin.math.max
import kotlin.math.min

// As contas da seleção de vários desenhos: o que um retângulo alcança e se um ponto está dentro de uma figura.
// Só números, sem Android, para poder testar.

/** O segmento de [a] a [b] encosta no retângulo de ([x0], [y0]) a ([x1], [y1])? (Os cantos podem vir em qualquer ordem.) */
fun segmentoTocaRetangulo(a: Pt, b: Pt, x0: Float, y0: Float, x1: Float, y1: Float): Boolean {
    val xa = min(x0, x1)
    val xb = max(x0, x1)
    val ya = min(y0, y1)
    val yb = max(y0, y1)
    // Liang-Barsky: o trecho do segmento que está dentro das quatro bordas.
    var t0 = 0f
    var t1 = 1f
    val dx = b.x - a.x
    val dy = b.y - a.y
    val p = floatArrayOf(-dx, dx, -dy, dy)
    val q = floatArrayOf(a.x - xa, xb - a.x, a.y - ya, yb - a.y)
    for (i in 0..3) {
        if (p[i] == 0f) {
            if (q[i] < 0f) return false
        } else {
            val r = q[i] / p[i]
            if (p[i] < 0f) { if (r > t1) return false; if (r > t0) t0 = r }
            else { if (r < t0) return false; if (r < t1) t1 = r }
        }
    }
    return true
}

/** A linha quebrada [linha] (aberta ou fechada) encosta no retângulo? */
fun linhaTocaRetangulo(linha: List<Pt>, x0: Float, y0: Float, x1: Float, y1: Float): Boolean {
    if (linha.isEmpty()) return false
    if (linha.size == 1) return segmentoTocaRetangulo(linha[0], linha[0], x0, y0, x1, y1)
    return (0 until linha.size - 1).any { segmentoTocaRetangulo(linha[it], linha[it + 1], x0, y0, x1, y1) }
}

/** O ponto [p] está dentro do polígono [anel]? (Par ou ímpar: o anel pode ou não repetir o primeiro ponto no fim.) */
fun pontoDentro(p: Pt, anel: List<Pt>): Boolean {
    var dentro = false
    var j = anel.size - 1
    for (i in anel.indices) {
        if ((anel[i].y > p.y) != (anel[j].y > p.y) &&
            p.x < (anel[j].x - anel[i].x) * (p.y - anel[i].y) / (anel[j].y - anel[i].y) + anel[i].x
        ) dentro = !dentro
        j = i
    }
    return dentro
}

/** A mesma forma maior ou menor [k] vezes, em volta de ([cx], [cy]). A grossura do traço não muda. */
fun TracoPdf.escalado(k: Float, cx: Float, cy: Float): TracoPdf {
    fun e(l: List<android.graphics.PointF>) = l.map { android.graphics.PointF(cx + (it.x - cx) * k, cy + (it.y - cy) * k) }
    return TracoPdf(pagina, e(pontos), espessura, cor, marcador, forma, seta, rotulo, giro, preenche, outros.map(::e), grupo, semBorda)
}
