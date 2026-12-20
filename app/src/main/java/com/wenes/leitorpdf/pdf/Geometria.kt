package com.wenes.leitorpdf.pdf

import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

// As contas de geometria dos encaixes (tangente, perpendicular, cruzamento, círculo tangente, ângulos).
// Só números, sem Android, para poder testar; quem chama converte os pontos.

/** Ponto de uma conta. */
data class Pt(val x: Float, val y: Float) {
    operator fun minus(o: Pt) = Pt(x - o.x, y - o.y)
    operator fun plus(o: Pt) = Pt(x + o.x, y + o.y)
    operator fun times(k: Float) = Pt(x * k, y * k)
    val tam get() = hypot(x, y)
}

fun distancia(a: Pt, b: Pt) = hypot(a.x - b.x, a.y - b.y)

/**
 * Ângulos que a reta encaixa: horizontal, vertical, 45, 30 e 60 graus. Devolve o ponto final certo,
 * ou null se não está perto de nenhum. Perto: até 6 graus dos 45, 3,5 graus dos 30 e dos 60, 6 graus dos eixos.
 */
fun pontaNoAngulo(dx: Float, dy: Float): Pt? {
    val ax = abs(dx)
    val ay = abs(dy)
    if (ax == 0f && ay == 0f) return null
    val sx = if (dx < 0) -1f else 1f
    val sy = if (dy < 0) -1f else 1f
    return when {
        ay <= ax * 0.105f -> Pt(dx, 0f)
        ax <= ay * 0.105f -> Pt(0f, dy)
        // tangente de 39 e de 51 graus
        ay >= ax * 0.81f && ay <= ax * 1.235f -> ((ax + ay) / 2f).let { Pt(sx * it, sy * it) }
        // 26,5 a 33,5 graus: vira 30
        ay >= ax * 0.499f && ay <= ax * 0.662f -> hypot(ax, ay).let { Pt(sx * it * COS30, sy * it * 0.5f) }
        // 56,5 a 63,5 graus: vira 60
        ay >= ax * 1.511f && ay <= ax * 2.0f -> hypot(ax, ay).let { Pt(sx * it * 0.5f, sy * it * COS30) }
        else -> {
            // Os outros de 15 em 15 graus (15, 75...): folga de 2,5 graus.
            val graus = Math.toDegrees(kotlin.math.atan2(ay.toDouble(), ax.toDouble())).toFloat()
            val alvo = Math.round(graus / 15f) * 15f
            if (abs(graus - alvo) <= 2.5f) {
                val r = Math.toRadians(alvo.toDouble())
                val n = hypot(ax, ay)
                Pt(sx * n * kotlin.math.cos(r).toFloat(), sy * n * kotlin.math.sin(r).toFloat())
            } else null
        }
    }
}

private const val COS30 = 0.8660254f

/**
 * O ângulo para onde a forma gira: gruda nos de 15 em 15 graus quando chega perto. Nos principais (30, 45, 60, 90 e
 * seus múltiplos) a folga é de 5 graus; nos outros (15, 75, 105...), de 2,5 graus.
 */
fun anguloEncaixado(graus: Float): Float {
    val k = Math.round(graus / 15f)
    val principal = k % 2 == 0 || k % 3 == 0
    val alvo = k * 15f
    return if (abs(graus - alvo) <= if (principal) 5f else 2.5f) alvo else graus
}

/** A reta de [de] até [ate] está num dos ângulos que encaixam (para a guia tracejada). */
fun noAnguloExato(dx: Float, dy: Float, folga: Float = 0.05f): Boolean {
    val ax = abs(dx)
    val ay = abs(dy)
    val graus = Math.toDegrees(kotlin.math.atan2(ay.toDouble(), ax.toDouble())).toFloat()
    return ax < folga || ay < folga || abs(ax - ay) < folga ||
        abs(ay - ax * 0.57735f) < folga || abs(ay - ax * 1.73205f) < folga ||
        abs(graus - Math.round(graus / 15f) * 15f) < 0.1f
}

/** Elipse de lados paralelos aos eixos: centro e dois raios. O círculo tem os dois raios iguais. */
data class Elipse(val cx: Float, val cy: Float, val rx: Float, val ry: Float) {
    val centro get() = Pt(cx, cy)
}

/** Os pontos onde as retas que saem de [p] só encostam na elipse (0, 1 ou 2). Dentro dela não há. */
fun pontosDeTangencia(p: Pt, e: Elipse): List<Pt> {
    if (e.rx < 0.01f || e.ry < 0.01f) return emptyList()
    // Por escala a elipse vira o círculo de raio 1, e a tangência continua tangência.
    val u = Pt((p.x - e.cx) / e.rx, (p.y - e.cy) / e.ry)
    val d = u.tam
    if (d < 0.999f) return emptyList()
    if (d < 1.001f) return listOf(p)
    val fi = atan2(u.y, u.x)
    val a = acos(1f / d)
    return listOf(fi + a, fi - a).map { Pt(e.cx + e.rx * cos(it), e.cy + e.ry * sin(it)) }
}

/** O rumo da tangente à elipse num ponto [p] dela (qualquer dos dois sentidos). */
fun rumoDaTangente(p: Pt, e: Elipse): Pt {
    val u = Pt((p.x - e.cx) / e.rx, (p.y - e.cy) / e.ry)
    val r = Pt(-u.y * e.rx, u.x * e.ry)
    val t = maxOf(r.tam, 0.0001f)
    return Pt(r.x / t, r.y / t)
}

/** O pé da perpendicular de [p] na reta de [a] até [b]: o ponto e onde ele cai (0 em [a], 1 em [b]). */
fun peDaPerpendicular(p: Pt, a: Pt, b: Pt): Pair<Pt, Float>? {
    val v = b - a
    val q = v.x * v.x + v.y * v.y
    if (q < 0.0001f) return null
    val t = ((p.x - a.x) * v.x + (p.y - a.y) * v.y) / q
    return Pt(a.x + v.x * t, a.y + v.y * t) to t
}

/** O ponto da linha quebrada [linha] mais perto de [p] e a distância até ele. */
fun maisPertoDe(p: Pt, linha: List<Pt>): Pair<Pt, Float>? {
    var melhor: Pt? = null
    var menor = Float.MAX_VALUE
    for (i in 0 until linha.size - 1) {
        val a = linha[i]
        val b = linha[i + 1]
        val pe = peDaPerpendicular(p, a, b)
        val c = if (pe == null) a else {
            val t = pe.second.coerceIn(0f, 1f)
            Pt(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)
        }
        val d = distancia(p, c)
        if (d < menor) {
            menor = d
            melhor = c
        }
    }
    return melhor?.let { it to menor }
}

/** Onde o segmento de [a] a [b] cruza o de [c] a [d], se cruza. */
fun cruzamento(a: Pt, b: Pt, c: Pt, d: Pt): Pt? {
    val r = b - a
    val s = d - c
    val den = r.x * s.y - r.y * s.x
    if (abs(den) < 1e-6f) return null
    val t = ((c.x - a.x) * s.y - (c.y - a.y) * s.x) / den
    val u = ((c.x - a.x) * r.y - (c.y - a.y) * r.x) / den
    if (t < 0f || t > 1f || u < 0f || u > 1f) return null
    return Pt(a.x + r.x * t, a.y + r.y * t)
}

/** Todos os cruzamentos entre duas linhas quebradas. */
fun cruzamentos(x: List<Pt>, y: List<Pt>): List<Pt> {
    val saida = ArrayList<Pt>()
    for (i in 0 until x.size - 1) for (j in 0 until y.size - 1) {
        cruzamento(x[i], x[i + 1], y[j], y[j + 1])?.let { saida.add(it) }
    }
    return saida
}

/**
 * Círculo que nasce no canto fixo [p0] e cresce na diagonal [sx], [sy] (cada um 1 ou -1), com o lado [lado] (positivo).
 * Devolve os lados em que ele encosta (tangente) na reta de [a] a [b] ou no círculo [outro], por onde o lado atual passa perto.
 */
fun ladosTangentes(p0: Pt, sx: Float, sy: Float, retas: List<Pair<Pt, Pt>>, circulos: List<Elipse>): List<Float> {
    val saida = ArrayList<Float>()
    // Centro = p0 + (sx, sy) * lado / 2, raio = lado / 2.
    val v = Pt(sx / 2f, sy / 2f)
    retas.forEach { (a, b) ->
        val dir = b - a
        val n = dir.tam
        if (n < 0.01f) return@forEach
        val nx = -dir.y / n
        val ny = dir.x / n
        // Distância com sinal do centro até a reta: A + lado * B.
        val ca = (p0.x - a.x) * nx + (p0.y - a.y) * ny
        val cb = v.x * nx + v.y * ny
        for (sinal in listOf(0.5f, -0.5f)) {
            val den = sinal - cb
            if (abs(den) > 1e-6f) saida.add(ca / den)
        }
    }
    circulos.forEach { e ->
        val raio = (e.rx + e.ry) / 2f
        val dx = p0.x - e.cx
        val dy = p0.y - e.cy
        val aa = v.x * v.x + v.y * v.y - 0.25f
        val bb = 2f * (dx * v.x + dy * v.y)
        val cc = dx * dx + dy * dy - raio * raio
        for (s in listOf(1f, -1f)) {
            val b2 = bb - s * raio
            if (abs(aa) < 1e-6f) continue
            val disc = b2 * b2 - 4f * aa * cc
            if (disc < 0f) continue
            val raiz = sqrt(disc)
            saida.add((-b2 + raiz) / (2f * aa))
            saida.add((-b2 - raiz) / (2f * aa))
        }
    }
    return saida.filter { it > 1f }
}
