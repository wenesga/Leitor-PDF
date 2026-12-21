@file:SuppressLint("NewApi")
@file:OptIn(ExperimentalPdfApi::class)

package com.wenes.leitorpdf.leitor

import android.annotation.SuppressLint
import androidx.pdf.ExperimentalPdfApi
import com.wenes.leitorpdf.pdf.Caixa
import com.wenes.leitorpdf.pdf.TracoPdf

// Agrupar e desagrupar os desenhos escolhidos. O grupo é um número guardado em cada desenho e texto (e no arquivo),
// então sobrevive a mover, girar, salvar e reabrir. Escolher um do grupo escolhe todos.

/** Os desenhos e textos que podem entrar em grupo. */
private val Marca.agrupavel get() = traco != null || caixa != null

/** [m] com todos os do mesmo grupo (ou só ele, sem grupo). */
internal fun EstadoDoLeitor.comOsDoGrupo(m: Marca): List<Marca> =
    if (m.grupo == 0) listOf(m) else marcas.filter { it.grupo == m.grupo }

/** Os escolhidos mais todos os que estão nos grupos deles. */
internal fun EstadoDoLeitor.expandirGrupos(lista: List<Marca>): List<Marca> {
    val grupos = lista.map { it.grupo }.filter { it != 0 }.toSet()
    if (grupos.isEmpty()) return lista
    return lista + marcas.filter { it.grupo in grupos && it !in lista }
}

/** Vale agrupar: dois ou mais, na mesma página, e ainda não todos no mesmo grupo. */
internal fun EstadoDoLeitor.podeAgrupar(): Boolean {
    val e = selVarias.filter { it in marcas && it.agrupavel }
    return e.size >= 2 && e.all { it.pagina == e[0].pagina } && !(e[0].grupo != 0 && e.all { it.grupo == e[0].grupo })
}

/** Algum dos escolhidos está num grupo. */
internal fun EstadoDoLeitor.podeDesagrupar(): Boolean = selVarias.any { it in marcas && it.grupo != 0 }

private fun Marca.noGrupo(g: Int): Marca = when {
    traco != null -> Marca(pagina, formas, visual, traco = traco.comGrupo(g))
    caixa != null -> caixaDaMarca(caixa.copia(grupo = g))
    else -> this
}

private fun EstadoDoLeitor.trocarGrupo(escolha: List<Marca>, g: Int) {
    guardar()
    val novos = escolha.map { m ->
        val nova = m.noGrupo(g)
        val i = marcas.indexOf(m)
        if (i >= 0) marcas[i] = nova
        nova
    }
    selVarias = novos
    pintarMarcas()
}

/** Junta os escolhidos num grupo novo (um passo só no desfazer). */
internal fun EstadoDoLeitor.agrupar() {
    if (!podeAgrupar()) return
    val novo = (marcas.maxOfOrNull { it.grupo } ?: 0) + 1
    trocarGrupo(selVarias.filter { it in marcas && it.agrupavel }, novo)
}

/** Desfaz os grupos dos escolhidos: cada um volta a ser solto. */
internal fun EstadoDoLeitor.desagrupar() {
    if (!podeDesagrupar()) return
    trocarGrupo(selVarias.filter { it in marcas && it.grupo != 0 }, 0)
}
