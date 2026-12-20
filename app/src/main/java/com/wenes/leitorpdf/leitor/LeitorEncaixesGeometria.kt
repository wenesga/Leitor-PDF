@file:SuppressLint("NewApi")
@file:OptIn(ExperimentalPdfApi::class)

package com.wenes.leitorpdf.leitor

import android.annotation.SuppressLint
import android.graphics.PointF
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.unit.dp
import androidx.pdf.ExperimentalPdfApi
import androidx.pdf.PdfPoint
import com.wenes.leitorpdf.pdf.Elipse
import com.wenes.leitorpdf.pdf.Pt
import com.wenes.leitorpdf.pdf.TracoPdf
import com.wenes.leitorpdf.pdf.cruzamentos
import com.wenes.leitorpdf.pdf.distancia
import com.wenes.leitorpdf.pdf.ladosTangentes
import com.wenes.leitorpdf.pdf.maisPertoDe
import com.wenes.leitorpdf.pdf.peDaPerpendicular
import com.wenes.leitorpdf.pdf.pontosDeTangencia
import com.wenes.leitorpdf.pdf.rumoDaTangente
import kotlin.math.abs
import kotlin.math.sign

// Encaixes de geometria exata, no estilo do Illustrator: cruzamento, contorno, tangente, perpendicular, círculo
// tangente, alinhar pelo centro e pelos lados e espaço igual. As contas puras ficam em pdf/Geometria.kt; aqui só
// se converte folha e tela e se escolhe o que encaixa. Tudo em pixels da tela; o encaixe pega igual em qualquer zoom.

private val Encaixes.raio get() = 7.dp.toPx()

private fun Encaixes.naTelaPt(q: PointF): Pt? {
    val p = pagina ?: return null
    val o = tela.naTela(PdfPoint(p, q.x, q.y))
    return if (o.isSpecified) Pt(o.x, o.y) else null
}

private fun Encaixes.naFolhaPt(q: Pt): PointF? {
    val f = tela.naFolha(Offset(q.x, q.y)) ?: return null
    return if (f.pageNum == pagina) PointF(f.x, f.y) else null
}

private fun Encaixes.marcarAnel(q: Pt) {
    val p = pagina ?: return
    val f = tela.naFolha(Offset(q.x, q.y)) ?: return
    if (f.pageNum == p) tela.imaAtivo = PdfPoint(p, f.x, f.y)
}

/** As formas da página cujo envelope passa a menos de [raio] px de [toque]. A que está sendo mexida ([fora]) não entra. */
internal fun Encaixes.vizinhas(toque: Offset, fora: Marca?, raio: Float): List<TracoPdf> {
    val pg = pagina ?: return emptyList()
    if (tela.escondido) return emptyList()
    val p = tela.naFolha(toque)?.takeIf { it.pageNum == pg } ?: return emptyList()
    val folga = raio / maxOf(tela.zoomAtual, 0.01f)
    return tela.marcas.mapNotNull { m ->
        val t = m.traco ?: return@mapNotNull null
        if (m === fora || m.pagina != pg || !t.forma) return@mapNotNull null
        val c = t.curva()
        val dentro = p.x >= c.minOf { it.x } - folga && p.x <= c.maxOf { it.x } + folga &&
            p.y >= c.minOf { it.y } - folga && p.y <= c.maxOf { it.y } + folga
        if (dentro) t else null
    }
}

private fun Encaixes.elipseNaTela(t: TracoPdf): Elipse? {
    val e = t.elipse() ?: return null
    val a = naTelaPt(PointF(e.cx - e.rx, e.cy - e.ry)) ?: return null
    val b = naTelaPt(PointF(e.cx + e.rx, e.cy + e.ry)) ?: return null
    return Elipse((a.x + b.x) / 2f, (a.y + b.y) / 2f, abs(b.x - a.x) / 2f, abs(b.y - a.y) / 2f)
}

private fun Encaixes.segmentosNaTela(t: TracoPdf): List<Pair<Pt, Pt>> = t.segmentos().mapNotNull { (a, b) ->
    val x = naTelaPt(a) ?: return@mapNotNull null
    val y = naTelaPt(b) ?: return@mapNotNull null
    x to y
}

/** Ponto onde duas formas se cruzam, a até 7 dp do [toque]. */
internal fun Encaixes.cruzamentoPerto(toque: Offset, fora: Marca?): PointF? {
    val v = vizinhas(toque, fora, raio)
    if (v.size < 2) return null
    val linhas = v.map { t -> t.curva().mapNotNull { naTelaPt(it) } }
    val dedo = Pt(toque.x, toque.y)
    var melhor: Pt? = null
    var menor = raio
    for (i in v.indices) for (j in i + 1 until v.size) {
        cruzamentos(linhas[i], linhas[j]).forEach { c ->
            if (distancia(c, dedo) < menor) {
                menor = distancia(c, dedo)
                melhor = c
            }
        }
    }
    return melhor?.let { naFolhaPt(it) }
}

/** Ponto do contorno de outra forma (qualquer lugar da linha dela) a até 7 dp do [toque]. */
internal fun Encaixes.contornoPerto(toque: Offset, fora: Marca?): PointF? {
    val dedo = Pt(toque.x, toque.y)
    var melhor: Pt? = null
    var menor = raio
    vizinhas(toque, fora, raio).forEach { t ->
        maisPertoDe(dedo, t.curva().mapNotNull { naTelaPt(it) })?.let { (c, d) ->
            if (d < menor) {
                menor = d
                melhor = c
            }
        }
    }
    return melhor?.let { naFolhaPt(it) }
}

/**
 * A ponta que se puxa da reta, com a outra em [de] fixa: encaixa na tangente a um círculo, na perpendicular de
 * outra reta, ou no ponto da perpendicular que cai na outra reta. Devolve o ponto na folha, ou null.
 */
internal fun Encaixes.geometriaDaPonta(de: PointF, ate: Offset, fora: Marca?): PointF? {
    val origem = naTelaPt(de) ?: return null
    val e = Pt(ate.x, ate.y)
    val perto = vizinhas(ate, fora, 30.dp.toPx())
    val naOrigem = vizinhas(Offset(origem.x, origem.y), fora, 4.dp.toPx())
    val folga = 8.dp.toPx()
    var melhor: Pt? = null
    var menor = Float.MAX_VALUE
    fun candidato(q: Pt, d: Float) {
        if (d < menor) {
            menor = d
            melhor = q
        }
    }
    (perto + naOrigem).distinct().forEach { t ->
        elipseNaTela(t)?.let { el ->
            val tang = pontosDeTangencia(origem, el)
            if (tang.size == 2) {
                tang.forEach { tp ->
                    val v = tp - origem
                    val n = v.tam
                    if (n < 1f) return@forEach
                    val dir = Pt(v.x / n, v.y / n)
                    val s = (e - origem).x * dir.x + (e - origem).y * dir.y
                    if (s <= 0f) return@forEach
                    val pe = origem + dir * s
                    val dTocar = distancia(e, tp)
                    if (dTocar < 12.dp.toPx()) candidato(tp, dTocar)
                    else if (distancia(e, pe) < folga) candidato(pe, distancia(e, pe))
                }
            } else if (tang.size == 1) {
                // A ponta de partida está no círculo: a tangente ali.
                val dir = rumoDaTangente(origem, el)
                val s = (e - origem).x * dir.x + (e - origem).y * dir.y
                val pe = origem + dir * s
                if (distancia(e, pe) < folga) candidato(pe, distancia(e, pe))
            }
        }
        segmentosNaTela(t).forEach { (a, b) ->
            // Perpendicular que cai na reta: a ponta vai até o pé dela.
            peDaPerpendicular(origem, a, b)?.let { (pe, k) ->
                if (k in -0.02f..1.02f && distancia(origem, pe) > folga && distancia(e, pe) < 10.dp.toPx()) {
                    candidato(pe, distancia(e, pe))
                }
            }
            // A partida está na reta: sai em 90 graus dela.
            maisPertoDe(origem, listOf(a, b))?.let { (_, d) ->
                if (d < 2.dp.toPx()) {
                    val v = b - a
                    val n = v.tam
                    if (n < 1f) return@let
                    val dir = Pt(-v.y / n, v.x / n)
                    val s = (e - origem).x * dir.x + (e - origem).y * dir.y
                    val pe = origem + dir * s
                    if (distancia(e, pe) < folga) candidato(pe, distancia(e, pe))
                }
            }
        }
    }
    val alvo = melhor ?: return null
    marcarAnel(alvo)
    return naFolhaPt(alvo)
}

/**
 * A reta que parte de [de] até [ate]: se fica a menos de 4 graus de ser paralela ou perpendicular a um lado de forma
 * girada por perto (lado fora dos ângulos de 15 em 15, que já encaixam sozinhos), a ponta gira até ficar exata,
 * mantendo o comprimento. Devolve a ponta na folha, ou null.
 */
internal fun Encaixes.paraleloAoLado(de: PointF, ate: Offset, fora: Marca?): PointF? {
    val origem = naTelaPt(de) ?: return null
    val v = Pt(ate.x, ate.y) - origem
    val n = v.tam
    if (n < 1f) return null
    val pi = Math.PI.toFloat()
    val rumo = kotlin.math.atan2(v.y, v.x)
    var melhor: Float? = null
    var menor = Math.toRadians(4.0).toFloat()
    vizinhas(Offset(ate.x, ate.y), fora, 90.dp.toPx()).forEach { t ->
        segmentosNaTela(t).forEach { (a, b) ->
            val lado = b - a
            if (lado.tam < 1f) return@forEach
            val ang = kotlin.math.atan2(lado.y, lado.x)
            val graus = Math.toDegrees(ang.toDouble()).toFloat()
            // Lados nos ângulos de 15 em 15 graus já têm encaixe próprio.
            if (abs(graus - Math.round(graus / 15f) * 15f) < 0.5f) return@forEach
            listOf(0f, pi / 2f).forEach { giro ->
                var d = (rumo - (ang + giro)) % pi
                if (d < 0f) d += pi
                if (d > pi / 2f) d -= pi
                if (abs(d) < menor) {
                    menor = abs(d)
                    melhor = rumo - d
                }
            }
        }
    }
    val r = melhor ?: return null
    val cs = kotlin.math.cos(r)
    val sn = kotlin.math.sin(r)
    return naFolhaPt(Pt(origem.x + cs * n, origem.y + sn * n))
}

/**
 * A reta de [de] até [fim] (na tela) que fica paralela (a menos de 2 graus) a um lado de forma por perto: o comprimento
 * gruda na linha que sai de um canto dela em ângulo reto, a até 20 dp (a extensão da cota). Devolve a ponta na folha, ou null.
 */
internal fun Encaixes.colarNoCanto(de: PointF, fim: Offset, fora: Marca?): PointF? {
    val origem = naTelaPt(de) ?: return null
    val v = Pt(fim.x, fim.y) - origem
    val n = v.tam
    if (n < 24.dp.toPx()) return null
    val cs = v.x / n
    val sn = v.y / n
    var tam = n
    var canto: Pt? = null
    var folga = 20.dp.toPx()
    vizinhas(fim, fora, 110.dp.toPx()).forEach { t ->
        segmentosNaTela(t).forEach { (a, b) ->
            val lado = b - a
            if (lado.tam < 1f) return@forEach
            // Só lado paralelo à cota.
            if (abs(lado.x * sn - lado.y * cs) > lado.tam * 0.035f) return@forEach
            listOf(a, b).forEach { q ->
                val s = (q.x - origem.x) * cs + (q.y - origem.y) * sn
                if (s > 24.dp.toPx() && abs(s - n) < folga) {
                    folga = abs(s - n)
                    tam = s
                    canto = q
                }
            }
        }
    }
    val c = canto ?: return null
    val ponta = Pt(origem.x + cs * tam, origem.y + sn * tam)
    val pc = naFolhaPt(c)
    val pf = naFolhaPt(ponta) ?: return null
    if (pc != null && pagina != null) tela.guiaIgual = listOf(PdfPoint(pagina, pc.x, pc.y), PdfPoint(pagina, pf.x, pf.y))
    return pf
}

/**
 * Círculo que nasce no [canto] fixo e cresce até [ate]: se o lado dele chega perto de deixá-lo encostado numa reta,
 * num lado de quadrado ou noutro círculo, o canto de [ate] anda até o lado exato. Devolve o canto na folha, ou null.
 */
internal fun Encaixes.circuloTangente(canto: PointF, ate: Offset, fora: Marca?): PointF? {
    val p0 = naTelaPt(canto) ?: return null
    val dx = ate.x - p0.x
    val dy = ate.y - p0.y
    val ax = abs(dx)
    val ay = abs(dy)
    // Só vale quando ele sai quadrado (círculo exato).
    if (ax < 24.dp.toPx() || ay < ax * 0.81f || ay > ax * 1.235f) return null
    val sx = sign(dx)
    val sy = sign(dy)
    val lado = (ax + ay) / 2f
    val centro = Offset(p0.x + sx * lado / 2f, p0.y + sy * lado / 2f)
    val v = vizinhas(centro, fora, lado)
    val retas = v.flatMap { segmentosNaTela(it) }
    val circulos = v.mapNotNull { elipseNaTela(it) }.filter { abs(it.rx - it.ry) <= 0.03f * maxOf(it.rx, it.ry) }
    if (retas.isEmpty() && circulos.isEmpty()) return null
    val candidatos = ladosTangentes(p0, sx, sy, retas, circulos)
        .filter { abs(it - lado) < 10.dp.toPx() }
        .sortedBy { abs(it - lado) }
    candidatos.forEach { u ->
        val c = Pt(p0.x + sx * u / 2f, p0.y + sy * u / 2f)
        val r = u / 2f
        var contato: Pt? = null
        retas.forEach { (a, b) ->
            val pe = peDaPerpendicular(c, a, b) ?: return@forEach
            if (pe.second in -0.05f..1.05f && abs(distancia(c, pe.first) - r) < 0.75f) contato = pe.first
        }
        if (contato == null) circulos.forEach { el ->
            val d = distancia(c, el.centro)
            val raioDele = (el.rx + el.ry) / 2f
            val fora = abs(d - (r + raioDele)) < 0.75f
            val dentro = abs(d - abs(r - raioDele)) < 0.75f
            if ((fora || dentro) && d > 0.01f) {
                // Do centro dele para o meu; só no caso dele estar dentro de mim o contato fica do lado oposto.
                val sentido = if (dentro && r > raioDele) -1f else 1f
                contato = Pt(el.cx + sentido * (c.x - el.cx) / d * raioDele, el.cy + sentido * (c.y - el.cy) / d * raioDele)
            }
        }
        if (contato != null) {
            marcarAnel(contato!!)
            return naFolhaPt(Pt(p0.x + sx * u, p0.y + sy * u))
        }
    }
    return null
}

/** O que uma forma ocupa na tela: esquerda, em cima, direita e embaixo. */
private class Envelope(val l: Float, val t: Float, val r: Float, val b: Float) {
    val cx get() = (l + r) / 2f
    val cy get() = (t + b) / 2f
    val larg get() = r - l
    val alt get() = b - t
}

private fun Encaixes.caixaNaTela(t: TracoPdf): Envelope? {
    val a = naTelaPt(PointF(t.pontos.minOf { it.x }, t.pontos.minOf { it.y })) ?: return null
    val b = naTelaPt(PointF(t.pontos.maxOf { it.x }, t.pontos.maxOf { it.y })) ?: return null
    return Envelope(minOf(a.x, b.x), minOf(a.y, b.y), maxOf(a.x, b.x), maxOf(a.y, b.y))
}

private fun sobrepoe(a0: Float, a1: Float, b0: Float, b1: Float) = a0 < b1 && b0 < a1

/**
 * Espaço igual no eixo [h] (true: de lado a lado; false: de cima a baixo): duas formas vizinhas com um vão entre elas
 * e a que anda ([eu]) em fileira com elas. Devolve quanto [eu] anda e as linhas dos dois vãos, ou null.
 */
private fun Encaixes.espacoIgual(eu: Envelope, outras: List<Envelope>, h: Boolean): Pair<Float, (Envelope) -> List<Pair<Pt, Pt>>>? {
    fun ini(c: Envelope) = if (h) c.l else c.t
    fun fim(c: Envelope) = if (h) c.r else c.b
    fun iniO(c: Envelope) = if (h) c.t else c.l
    fun fimO(c: Envelope) = if (h) c.b else c.r
    fun meioO(c: Envelope) = if (h) c.cy else c.cx
    fun vao(de: Float, ate: Float, o: Float) = if (h) Pt(de, o) to Pt(ate, o) else Pt(o, de) to Pt(o, ate)
    val tam = fim(eu) - ini(eu)
    val folga = 8.dp.toPx()
    var melhor: Float? = null
    var guias: ((Envelope) -> List<Pair<Pt, Pt>>)? = null
    for (a in outras) for (b in outras) {
        if (a === b || fim(a) + 4.dp.toPx() > ini(b)) continue
        if (!sobrepoe(iniO(a), fimO(a), iniO(b), fimO(b))) continue
        if (!sobrepoe(iniO(eu), fimO(eu), iniO(a), fimO(a)) || !sobrepoe(iniO(eu), fimO(eu), iniO(b), fimO(b))) continue
        val g = ini(b) - fim(a)
        // Candidatos: depois de b, antes de a, ou no meio do vão, com o mesmo espaço dos dois lados.
        val opcoes = buildList {
            add(fim(b) + g)
            add(ini(a) - g - tam)
            if (g >= tam + 8.dp.toPx()) add(fim(a) + (g - tam) / 2f)
        }
        opcoes.forEach { novo ->
            val andar = novo - ini(eu)
            if (abs(andar) < folga && (melhor == null || abs(andar) < abs(melhor!!))) {
                melhor = andar
                guias = { c ->
                    val o = meioO(c)
                    val noMeio = novo > fim(a) && novo + tam < ini(b)
                    when {
                        noMeio -> listOf(vao(fim(a), novo, o), vao(novo + tam, ini(b), o))
                        novo > fim(b) -> listOf(vao(fim(a), ini(b), o), vao(fim(b), novo, o))
                        else -> listOf(vao(novo + tam, ini(a), o), vao(fim(a), ini(b), o))
                    }
                }
            }
        }
    }
    return melhor?.let { it to guias!! }
}

/**
 * A forma [t] (já com o movimento do dedo) alinha o centro ou um lado com os de outra forma, ou fica com o mesmo vão
 * entre três formas. Devolve quanto andar na tela e as guias tracejadas (em pixels), ou null.
 */
internal fun Encaixes.alinharCaixa(t: TracoPdf, fora: Marca?): Pair<Offset, List<Pair<Pt, Pt>>>? {
    val pg = pagina ?: return null
    if (tela.escondido) return null
    val eu = caixaNaTela(t) ?: return null
    val outras = tela.marcas.filter { it !== fora && it.pagina == pg }
        .mapNotNull { m -> m.traco?.takeIf { it.forma }?.let { caixaNaTela(it) } }
    if (outras.isEmpty()) return null
    val folga = 8.dp.toPx()
    var ddx = 0f
    var ddy = 0f
    var alvoX: Pair<Envelope, Float>? = null
    var alvoY: Pair<Envelope, Float>? = null
    var menorX = folga
    var menorY = folga
    for (o in outras) {
        for (fe in listOf(eu.l, eu.cx, eu.r)) for (fo in listOf(o.l, o.cx, o.r)) {
            if (abs(fo - fe) < menorX) {
                menorX = abs(fo - fe)
                ddx = fo - fe
                alvoX = o to fo
            }
        }
        for (fe in listOf(eu.t, eu.cy, eu.b)) for (fo in listOf(o.t, o.cy, o.b)) {
            if (abs(fo - fe) < menorY) {
                menorY = abs(fo - fe)
                ddy = fo - fe
                alvoY = o to fo
            }
        }
    }
    val guias = ArrayList<Pair<Pt, Pt>>()
    var usouEspacoX = false
    var usouEspacoY = false
    var espacoX: ((Envelope) -> List<Pair<Pt, Pt>>)? = null
    var espacoY: ((Envelope) -> List<Pair<Pt, Pt>>)? = null
    espacoIgual(eu, outras, true)?.let { (andar, g) ->
        if (alvoX == null || abs(andar) <= menorX) {
            ddx = andar
            usouEspacoX = true
            espacoX = g
        }
    }
    espacoIgual(eu, outras, false)?.let { (andar, g) ->
        if (alvoY == null || abs(andar) <= menorY) {
            ddy = andar
            usouEspacoY = true
            espacoY = g
        }
    }
    if (alvoX == null && alvoY == null && !usouEspacoX && !usouEspacoY) return null
    val fim = Envelope(eu.l + ddx, eu.t + ddy, eu.r + ddx, eu.b + ddy)
    if (!usouEspacoX) alvoX?.let { (o, x) ->
        guias.add(Pt(x, minOf(fim.t, o.t)) to Pt(x, maxOf(fim.b, o.b)))
    }
    if (!usouEspacoY) alvoY?.let { (o, y) ->
        guias.add(Pt(minOf(fim.l, o.l), y) to Pt(maxOf(fim.r, o.r), y))
    }
    espacoX?.let { if (usouEspacoX) guias.addAll(it(fim)) }
    espacoY?.let { if (usouEspacoY) guias.addAll(it(fim)) }
    return Offset(ddx, ddy) to guias
}

/** As guias em pixels viram pontos da folha, dois a dois, para o [EstadoDoLeitor.guiaIgual]. */
internal fun Encaixes.guiasNaFolha(pares: List<Pair<Pt, Pt>>): List<PdfPoint> {
    val pg = pagina ?: return emptyList()
    return pares.flatMap { (a, b) ->
        val fa = tela.naFolha(Offset(a.x, a.y))?.takeIf { it.pageNum == pg }
        val fb = tela.naFolha(Offset(b.x, b.y))?.takeIf { it.pageNum == pg }
        if (fa != null && fb != null) listOf(PdfPoint(pg, fa.x, fa.y), PdfPoint(pg, fb.x, fb.y)) else emptyList()
    }
}
