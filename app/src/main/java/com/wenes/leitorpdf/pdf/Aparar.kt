package com.wenes.leitorpdf.pdf

// A conta da ferramenta Aparar: o que sobra de uma reta depois de tirar o trecho tocado, até o cruzamento mais perto
// de cada lado. Só números, sem Android, para poder testar.

/** Cruzamentos mais perto que isso (de 0 a 1) de uma ponta não dividem a reta. */
private const val FOLGA_DA_PONTA = 0.002f

/** Trecho mínimo, em pontos da página, que ainda vale guardar. */
private const val TRECHO_MINIMO = 1f

/** Um trecho que sobrou: de [de] até [ate], e se contém a primeira ou a última ponta da reta original. */
data class Trecho(val de: Pt, val ate: Pt, val temInicio: Boolean, val temFim: Boolean)

/**
 * Onde, de 0 a 1, a reta de [a] a [b] é cruzada pela linha [outra]. Uma ponta de [outra] que encosta na reta, a até
 * [folga] pontos dela, também conta: traço à mão quase nunca atravessa o outro, para um pouco antes ou em cima.
 */
fun posicoesDosCruzamentos(a: Pt, b: Pt, outra: List<Pt>, folga: Float = 0f): List<Float> {
    val v = b - a
    val q = v.x * v.x + v.y * v.y
    if (q < 0.0001f) return emptyList()
    val saida = ArrayList<Float>()
    if (folga > 0f) {
        listOf(outra.first(), outra.last()).forEach { ponta ->
            val pe = peDaPerpendicular(ponta, a, b) ?: return@forEach
            if (pe.second in 0f..1f && distancia(ponta, pe.first) <= folga) saida.add(pe.second)
        }
    }
    for (j in 0 until outra.size - 1) {
        val p = cruzamento(a, b, outra[j], outra[j + 1]) ?: continue
        saida.add(((p.x - a.x) * v.x + (p.y - a.y) * v.y) / q)
    }
    return saida
}

/**
 * Apara a reta de [a] a [b] no ponto [toque]: tira o trecho entre os dois cruzamentos que o cercam (ou entre o cruzamento e a
 * ponta). [outras] são as linhas das outras formas. Devolve o que sobra (um ou dois trechos), ou null se nada cruza a reta
 * (então não há até onde aparar).
 */
fun apararReta(a: Pt, b: Pt, toque: Pt, outras: List<List<Pt>>, folga: Float = 0f): List<Trecho>? {
    val v = b - a
    val q = v.x * v.x + v.y * v.y
    if (q < 0.0001f) return null
    val cortes = outras.flatMap { posicoesDosCruzamentos(a, b, it, folga) }
        .filter { it > FOLGA_DA_PONTA && it < 1f - FOLGA_DA_PONTA }
    if (cortes.isEmpty()) return null
    val t = (((toque.x - a.x) * v.x + (toque.y - a.y) * v.y) / q).coerceIn(0f, 1f)
    val antes = cortes.filter { it <= t }.maxOrNull()
    val depois = cortes.filter { it > t }.minOrNull()
    fun em(k: Float) = Pt(a.x + v.x * k, a.y + v.y * k)
    val saida = ArrayList<Trecho>()
    if (antes != null) saida.add(Trecho(a, em(antes), temInicio = true, temFim = false))
    if (depois != null) saida.add(Trecho(em(depois), b, temInicio = false, temFim = true))
    return saida.filter { distancia(it.de, it.ate) >= TRECHO_MINIMO }
}

/** Onde a linha [linha] é cruzada pelas [outras] (ou tocada, a até [folga] pontos): a posição contínua é o número do segmento mais a fração dele. */
private fun cortesDaLinha(linha: List<Pt>, outras: List<List<Pt>>, folga: Float): List<Float> {
    val ultimo = linha.size - 1
    val cortes = ArrayList<Float>()
    for (i in 0 until ultimo) {
        outras.forEach { o ->
            if (folga > 0f) {
                listOf(o.first(), o.last()).forEach { ponta ->
                    val pe = peDaPerpendicular(ponta, linha[i], linha[i + 1]) ?: return@forEach
                    if (pe.second in 0f..1f && distancia(ponta, pe.first) <= folga) cortes.add(i + pe.second)
                }
            }
            for (j in 0 until o.size - 1) {
                val p = cruzamento(linha[i], linha[i + 1], o[j], o[j + 1]) ?: continue
                val v = linha[i + 1] - linha[i]
                val q = v.x * v.x + v.y * v.y
                val u = if (q < 0.0001f) 0f else (((p.x - linha[i].x) * v.x + (p.y - linha[i].y) * v.y) / q).coerceIn(0f, 1f)
                cortes.add(i + u)
            }
        }
    }
    return cortes
}

/**
 * Apara a linha quebrada [linha] (traço à mão) no ponto [toque]: tira o pedaço entre os dois cruzamentos que o cercam (ou
 * entre o cruzamento e a ponta). Devolve os pedaços que sobram, cada um com pelo menos dois pontos, ou null se nada cruza.
 */
fun apararLinha(linha: List<Pt>, toque: Pt, outras: List<List<Pt>>, folga: Float = 0f): List<List<Pt>>? {
    if (linha.size < 2) return null
    val ultimo = linha.size - 1
    val cortes = cortesDaLinha(linha, outras, folga)
    val uteis = cortes.filter { it > FOLGA_DA_PONTA && it < ultimo - FOLGA_DA_PONTA }
    if (uteis.isEmpty()) return null
    // Onde o toque cai na linha: o ponto mais perto.
    var tocado = 0f
    var menor = Float.MAX_VALUE
    for (i in 0 until ultimo) {
        val pe = peDaPerpendicular(toque, linha[i], linha[i + 1])
        val u = pe?.second?.coerceIn(0f, 1f) ?: 0f
        val c = Pt(linha[i].x + (linha[i + 1].x - linha[i].x) * u, linha[i].y + (linha[i + 1].y - linha[i].y) * u)
        val d = distancia(toque, c)
        if (d < menor) {
            menor = d
            tocado = i + u
        }
    }
    val antes = uteis.filter { it <= tocado }.maxOrNull()
    val depois = uteis.filter { it > tocado }.minOrNull()
    fun em(s: Float): Pt {
        val i = s.toInt().coerceIn(0, ultimo - 1)
        val u = s - i
        return Pt(linha[i].x + (linha[i + 1].x - linha[i].x) * u, linha[i].y + (linha[i + 1].y - linha[i].y) * u)
    }
    val saida = ArrayList<List<Pt>>()
    if (antes != null) saida.add(linha.subList(0, antes.toInt() + 1) + em(antes))
    if (depois != null) {
        val primeiro = depois.toInt() + 1
        saida.add(listOf(em(depois)) + linha.subList(primeiro.coerceAtMost(linha.size), linha.size))
    }
    return saida.filter { p -> p.size >= 2 && p.zipWithNext().sumOf { (a, b) -> distancia(a, b).toDouble() } >= TRECHO_MINIMO }
}

/** A linha [linha] com um ponto a cada [passo] pontos, mantendo os cantos: o traço à mão desenha curva por pontos médios, e assim os cantos ficam vivos. */
fun adensada(linha: List<Pt>, passo: Float = 1.2f): List<Pt> {
    if (linha.size < 2) return linha
    val saida = ArrayList<Pt>()
    saida.add(linha[0])
    for (i in 0 until linha.size - 1) {
        val a = linha[i]
        val b = linha[i + 1]
        val n = (distancia(a, b) / passo).toInt().coerceAtLeast(1)
        for (k in 1..n) saida.add(Pt(a.x + (b.x - a.x) * k / n, a.y + (b.y - a.y) * k / n))
    }
    return saida
}

/**
 * Apara uma figura fechada (quadrado, círculo): [anel] é o contorno, com o primeiro ponto repetido no fim. Tira o pedaço entre os dois
 * cruzamentos que cercam o [toque] e devolve o que sobra, numa linha só (aberta), ou null se menos de dois pontos a cortam.
 */
fun apararFigura(anel: List<Pt>, toque: Pt, outras: List<List<Pt>>, folga: Float = 0f): List<Pt>? {
    if (anel.size < 3) return null
    val fechado = if (anel.first() == anel.last()) anel else anel + anel.first()
    val cortes = cortesDaLinha(fechado, outras, folga).sorted()
    if (cortes.size < 2) return null
    // Gira o anel para começar no primeiro cruzamento: assim o pedaço que cobre a emenda não se parte em dois.
    val ultimo = fechado.size - 1
    val s0 = cortes.first()
    val i0 = s0.toInt().coerceIn(0, ultimo - 1)
    val u0 = s0 - i0
    val inicio = Pt(
        fechado[i0].x + (fechado[i0 + 1].x - fechado[i0].x) * u0,
        fechado[i0].y + (fechado[i0 + 1].y - fechado[i0].y) * u0,
    )
    val volta = ArrayList<Pt>()
    volta.add(inicio)
    for (k in i0 + 1..ultimo) volta.add(fechado[k])
    for (k in 1..i0) volta.add(fechado[k])
    volta.add(inicio)
    val pedacos = apararLinha(volta, toque, outras, folga) ?: return null
    return when (pedacos.size) {
        1 -> pedacos[0]
        // Os dois lados do pedaço tirado se encontram no ponto onde o anel foi aberto: viram uma linha só.
        else -> pedacos[1] + pedacos[0].drop(1)
    }
}
