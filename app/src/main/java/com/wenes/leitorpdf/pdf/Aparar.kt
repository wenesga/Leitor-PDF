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

/**
 * Apara a linha quebrada [linha] (traço à mão) no ponto [toque]: tira o pedaço entre os dois cruzamentos que o cercam (ou
 * entre o cruzamento e a ponta). Devolve os pedaços que sobram, cada um com pelo menos dois pontos, ou null se nada cruza.
 */
fun apararLinha(linha: List<Pt>, toque: Pt, outras: List<List<Pt>>, folga: Float = 0f): List<List<Pt>>? {
    if (linha.size < 2) return null
    val ultimo = linha.size - 1
    // Posição contínua na linha: o número do segmento mais a fração dele.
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
