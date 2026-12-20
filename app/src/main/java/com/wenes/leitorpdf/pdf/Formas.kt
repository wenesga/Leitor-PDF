package com.wenes.leitorpdf.pdf

import android.graphics.PointF

// As contas das formas: encaixe da reta e do quadrado, curva do arco e contorno das setas.

/** Ponta da reta: livre, mas encaixa na horizontal, na vertical, nos 45, nos 30 e nos 60 graus quando falta pouco (ver [pontaNoAngulo]). */
fun retaExata(x1: Float, y1: Float, x2: Float, y2: Float): PointF {
    val r = pontaNoAngulo(x2 - x1, y2 - y1) ?: return PointF(x2, y2)
    return PointF(x1 + r.x, y1 + r.y)
}

/** Canto da forma: livre, mas encaixa em lados iguais (quadrado e círculo) quando a diagonal está perto dos 45 graus. */
fun cantoExato(x1: Float, y1: Float, x2: Float, y2: Float): PointF {
    val dx = x2 - x1
    val dy = y2 - y1
    val ax = kotlin.math.abs(dx)
    val ay = kotlin.math.abs(dy)
    if (ay < ax * 0.81f || ay > ax * 1.235f) return PointF(x2, y2)
    val lado = (ax + ay) / 2f
    return PointF(x1 + kotlin.math.sign(dx) * lado, y1 + kotlin.math.sign(dy) * lado)
}

/** A curva que sai de [a], passa por [m] no meio e chega em [b]. */
fun pontosDoArco(a: PointF, m: PointF, b: PointF): List<PointF> {
    val cx = 2f * m.x - (a.x + b.x) / 2f
    val cy = 2f * m.y - (a.y + b.y) / 2f
    return (0..48).map {
        val t = it / 48f
        val u = 1f - t
        PointF(u * u * a.x + 2 * u * t * cx + t * t * b.x, u * u * a.y + 2 * u * t * cy + t * t * b.y)
    }
}

/** O meio de um arco recém-desenhado: a barriga fica para cima (na vertical, para a direita). */
fun meioDoArco(x1: Float, y1: Float, x2: Float, y2: Float): PointF {
    var nx = -(y2 - y1) * 0.22f
    var ny = (x2 - x1) * 0.22f
    if (ny > 0f || (ny == 0f && nx < 0f)) {
        nx = -nx
        ny = -ny
    }
    return PointF((x1 + x2) / 2f + nx, (y1 + y2) / 2f + ny)
}

/** As duas pontas e os dois pontos dos terços: a seta curvável ainda reta. */
fun tercos(a: PointF, b: PointF): List<PointF> =
    (0..3).map { PointF(a.x + (b.x - a.x) * it / 3f, a.y + (b.y - a.y) * it / 3f) }

/** A curva que sai de [a], passa por [m] e [n] (a um terço e a dois terços) e chega em [b]. */
fun pontosDaCurva(
    a: PointF, m: PointF, n: PointF, b: PointF,
): List<PointF> {
    val c1x = (-5f * a.x + 18f * m.x - 9f * n.x + 2f * b.x) / 6f
    val c1y = (-5f * a.y + 18f * m.y - 9f * n.y + 2f * b.y) / 6f
    val c2x = (2f * a.x - 9f * m.x + 18f * n.x - 5f * b.x) / 6f
    val c2y = (2f * a.y - 9f * m.y + 18f * n.y - 5f * b.y) / 6f
    return (0..48).map {
        val t = it / 48f
        val u = 1f - t
        PointF(
            u * u * u * a.x + 3 * u * u * t * c1x + 3 * u * t * t * c2x + t * t * t * b.x,
            u * u * u * a.y + 3 * u * u * t * c1y + 3 * u * t * t * c2y + t * t * t * b.y,
        )
    }
}

/** O caminho de uma curva medido pelo comprimento andado: o ponto a cada distância e o afastamento de lado. */
private class Trilha(val linha: List<PointF>) {
    val andado = linha.zipWithNext { a, b -> kotlin.math.hypot(b.x - a.x, b.y - a.y) }.runningFold(0f, Float::plus)
    val tam = maxOf(andado.last(), 0.1f)

    /** O ponto da curva à distância [d] do começo. */
    fun em(d: Float): PointF {
        val i = andado.indexOfFirst { it >= d }.let { if (it < 0) linha.lastIndex else maxOf(it, 1) }
        val parte = ((d - andado[i - 1]) / maxOf(andado[i] - andado[i - 1], 0.0001f)).coerceIn(0f, 1f)
        val a = linha[i - 1]
        val b = linha[i]
        return PointF(a.x + (b.x - a.x) * parte, a.y + (b.y - a.y) * parte)
    }

    /** O ponto à distância [d], afastado [l] para o lado, em relação ao rumo da curva ali. */
    fun lado(d: Float, l: Float): PointF {
        val p = em(d)
        val de = em(maxOf(d - 0.5f, 0f))
        val ate = em(minOf(d + 0.5f, tam))
        val n = maxOf(kotlin.math.hypot(ate.x - de.x, ate.y - de.y), 0.0001f)
        return PointF(p.x - (ate.y - de.y) / n * l, p.y + (ate.x - de.x) / n * l)
    }
}

/**
 * Contorno cheio da seta de ponta fina (tipos 1 e 2) ao longo de [linha]: começa fina e engrossa até a cabeça;
 * na dupla, é fina no meio. Igual a [contornoSeta], mas seguindo a curva.
 */
fun contornoSetaAfilada(linha: List<PointF>, w: Float, dupla: Boolean): List<PointF> {
    val t = Trilha(linha)
    val tam = t.tam
    val cabeca = minOf(w * 6f, tam * if (dupla) 0.3f else 0.45f)
    val aba = cabeca * 0.6f
    val haste = cabeca * 0.24f
    val fina = minOf(w * if (dupla) 0.5f else 0.25f, haste)
    val b = tam - cabeca
    val meio = tam / 2f
    fun larg(d: Float): Float = when {
        !dupla -> fina + (haste - fina) * (d / maxOf(b, 0.0001f)).coerceIn(0f, 1f)
        d <= meio -> haste + (fina - haste) * ((d - cabeca) / maxOf(meio - cabeca, 0.0001f)).coerceIn(0f, 1f)
        else -> fina + (haste - fina) * ((d - meio) / maxOf(b - meio, 0.0001f)).coerceIn(0f, 1f)
    }
    val d0 = if (dupla) cabeca else 0f
    val passos = (listOf(d0) + (if (dupla) listOf(meio) else emptyList()) + t.andado.filter { it > d0 && it < b } + b)
        .distinct().sorted()
    fun borda(s: Float) = passos.map { d -> t.lado(d, s * larg(d)) }
    val fim = listOf(t.lado(b, aba), linha.last(), t.lado(b, -aba))
    val comeco = if (!dupla) emptyList() else listOf(t.lado(cabeca, -aba), linha.first(), t.lado(cabeca, aba))
    return borda(1f) + fim + borda(-1f).reversed() + comeco
}

/** O contorno da seta cheia que curva pelos dois pontos do meio, conforme o tipo (1 a 4). */
fun contornoCurvo(linha: List<PointF>, w: Float, tipo: Int): List<PointF> =
    if (tipo <= 2) contornoSetaAfilada(linha, w, tipo == 2) else contornoSetaCurva(linha, w, tipo == 4)

/** Contorno cheio da seta de haste igual ao longo de [linha]; a cabeça segue o rumo do fim da curva. */
fun contornoSetaCurva(linha: List<PointF>, w: Float, dupla: Boolean): List<PointF> {
    val andado = linha.zipWithNext { a, b -> kotlin.math.hypot(b.x - a.x, b.y - a.y) }.runningFold(0f, Float::plus)
    val tam = maxOf(andado.last(), 0.1f)
    val cabeca = minOf(w * 5f, tam * if (dupla) 0.3f else 0.45f)
    val aba = cabeca * 0.45f
    val haste = minOf(w / 2f, aba)
    fun em(d: Float): PointF {
        val i = andado.indexOfFirst { it >= d }.let { if (it < 0) linha.lastIndex else maxOf(it, 1) }
        val parte = ((d - andado[i - 1]) / maxOf(andado[i] - andado[i - 1], 0.0001f)).coerceIn(0f, 1f)
        val a = linha[i - 1]
        val b = linha[i]
        return PointF(a.x + (b.x - a.x) * parte, a.y + (b.y - a.y) * parte)
    }
    // Ponto afastado [l] de [p], de lado em relação ao rumo de [de] para [ate].
    fun lado(p: PointF, de: PointF, ate: PointF, l: Float): PointF {
        val n = maxOf(kotlin.math.hypot(ate.x - de.x, ate.y - de.y), 0.0001f)
        return PointF(p.x - (ate.y - de.y) / n * l, p.y + (ate.x - de.x) / n * l)
    }
    val d0 = if (dupla) cabeca else 0f
    val d1 = tam - cabeca
    val passos = listOf(d0) + andado.filter { it > d0 && it < d1 } + d1
    fun borda(l: Float) = passos.map { d -> lado(em(d), em(maxOf(d - 0.5f, 0f)), em(minOf(d + 0.5f, tam)), l) }
    val base = em(d1)
    val bico = linha.last()
    val fim = listOf(lado(base, base, bico, aba), bico, lado(base, base, bico, -aba))
    val comeco = if (!dupla) emptyList() else {
        val outra = em(d0)
        val ponta = linha.first()
        listOf(lado(outra, outra, ponta, aba), ponta, lado(outra, outra, ponta, -aba))
    }
    return borda(haste) + fim + borda(-haste).reversed() + comeco
}

/** A haste (para tracejar) e as cabeças (para preencher) da seta tracejada ao longo de [linha]. */
fun partesDaTracejada(
    linha: List<PointF>, w: Float, seta: Int,
): Pair<List<PointF>, List<List<PointF>>> {
    // Do contorno da seta de haste igual: a haste é o meio entre as duas bordas; cada cabeça são três pontos.
    val dupla = seta == SETA_TRACEJADA_DUPLA
    val c = contornoSetaCurva(linha, w, dupla)
    val n = (c.size - if (dupla) 6 else 3) / 2
    val volta = n * 2 + 2
    val haste = (0 until n).map { PointF((c[it].x + c[volta - it].x) / 2f, (c[it].y + c[volta - it].y) / 2f) }
    val fim = c.subList(n, n + 3)
    return haste to if (dupla) listOf(fim, c.takeLast(3)) else listOf(fim)
}

/** Contorno cheio da seta entre (x1, y1) e (x2, y2), para a grossura w. Os tipos são os de [TracoPdf.seta]. */
fun contornoSeta(x1: Float, y1: Float, x2: Float, y2: Float, w: Float, tipo: Int): List<PointF> {
    val tam = maxOf(kotlin.math.hypot(x2 - x1, y2 - y1), 0.1f)
    val ux = (x2 - x1) / tam
    val uy = (y2 - y1) / tam
    // d: distância ao longo da seta; l: afastamento para o lado.
    fun p(d: Float, l: Float) = PointF(x1 + ux * d - uy * l, y1 + uy * d + ux * l)

    if (tipo >= 3) {
        // Haste igual do começo ao fim e cabeça pequena.
        val cabeca = minOf(w * 5f, tam * if (tipo == 3) 0.45f else 0.3f)
        val aba = cabeca * 0.45f
        val haste = minOf(w / 2f, aba)
        val b = tam - cabeca
        if (tipo == 3) {
            return listOf(p(0f, haste), p(b, haste), p(b, aba), p(tam, 0f), p(b, -aba), p(b, -haste), p(0f, -haste))
        }
        // Na cota, as cabeças encostam num risco atravessado em cada ponta.
        val risco = if (tipo == 5) minOf(w, tam * 0.05f) else 0f
        val alto = maxOf(w * 4.5f, aba * 1.575f)
        val e = risco + cabeca
        val d = tam - risco - cabeca
        val cima = listOf(p(e, aba), p(e, haste), p(d, haste), p(d, aba), p(tam - risco, 0f))
        val baixo = listOf(p(d, -aba), p(d, -haste), p(e, -haste), p(e, -aba), p(risco, 0f))
        return if (tipo != 5) {
            listOf(p(0f, 0f)) + cima + baixo.dropLast(1)
        } else {
            listOf(p(0f, alto), p(risco, alto), p(risco, 0f)) + cima +
                listOf(p(tam - risco, alto), p(tam, alto), p(tam, -alto), p(tam - risco, -alto), p(tam - risco, 0f)) +
                baixo + listOf(p(risco, -alto), p(0f, -alto))
        }
    }

    // Começa fina e engrossa até a cabeça; na dupla, é fina no meio.
    val dupla = tipo == 2
    val cabeca = minOf(w * 6f, tam * if (dupla) 0.3f else 0.45f)
    val aba = cabeca * 0.6f
    val haste = cabeca * 0.24f
    val fina = minOf(w * if (dupla) 0.5f else 0.25f, haste)
    val b = tam - cabeca
    val ponta = listOf(p(b, haste), p(b, aba), p(tam, 0f), p(b, -aba), p(b, -haste))
    return if (!dupla) {
        listOf(p(0f, fina)) + ponta + p(0f, -fina)
    } else {
        listOf(p(0f, 0f), p(cabeca, aba), p(cabeca, haste), p(tam / 2f, fina)) + ponta +
            listOf(p(tam / 2f, -fina), p(cabeca, -haste), p(cabeca, -aba))
    }
}
