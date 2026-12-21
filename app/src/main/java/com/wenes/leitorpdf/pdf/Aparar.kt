package com.wenes.leitorpdf.pdf

// A conta da ferramenta Aparar: o que sobra de uma reta depois de tirar o trecho tocado, até o cruzamento mais perto
// de cada lado. Só números, sem Android, para poder testar.

/** Cruzamentos mais perto que isso (de 0 a 1) de uma ponta não dividem a reta. */
private const val FOLGA_DA_PONTA = 0.002f

/** Trecho mínimo, em pontos da página, que ainda vale guardar. */
private const val TRECHO_MINIMO = 1f

/** Um trecho que sobrou: de [de] até [ate], e se contém a primeira ou a última ponta da reta original. */
data class Trecho(val de: Pt, val ate: Pt, val temInicio: Boolean, val temFim: Boolean)

/** Onde, de 0 a 1, a reta de [a] a [b] é cruzada pela linha [outra]. */
fun posicoesDosCruzamentos(a: Pt, b: Pt, outra: List<Pt>): List<Float> {
    val v = b - a
    val q = v.x * v.x + v.y * v.y
    if (q < 0.0001f) return emptyList()
    val saida = ArrayList<Float>()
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
fun apararReta(a: Pt, b: Pt, toque: Pt, outras: List<List<Pt>>): List<Trecho>? {
    val v = b - a
    val q = v.x * v.x + v.y * v.y
    if (q < 0.0001f) return null
    val cortes = outras.flatMap { posicoesDosCruzamentos(a, b, it) }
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
