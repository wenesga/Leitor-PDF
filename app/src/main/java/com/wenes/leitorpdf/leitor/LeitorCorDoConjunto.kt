@file:SuppressLint("NewApi")
@file:OptIn(ExperimentalPdfApi::class)

package com.wenes.leitorpdf.leitor

import android.annotation.SuppressLint
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.pdf.ExperimentalPdfApi

// Cor do conjunto: com a ferramenta Selecionar, escolher uma cor pinta de uma vez todos os desenhos e textos escolhidos.

/** A cor do primeiro desenho ou texto escolhido, para a barra mostrar qual está valendo; nada se não há escolha. */
internal fun EstadoDoLeitor.corDoConjunto(): Color? =
    selVarias.firstOrNull { it in marcas }?.let { m -> (m.traco?.cor ?: m.caixa?.cor)?.let { Color(it) } }

/** Pinta todos os escolhidos com [c] (um passo só no desfazer). */
internal fun EstadoDoLeitor.pintarConjunto(c: Color) {
    val alvo = selVarias.filter { it in marcas && (it.traco != null || it.caixa != null) }
    if (alvo.isEmpty()) return
    guardar()
    selVarias = alvo.map { m ->
        val nova = when {
            m.traco != null -> Marca(m.pagina, m.formas, m.visual, traco = m.traco.comEstilo(m.traco.espessura, c.toArgb()))
            else -> caixaDaMarca(m.caixa!!.copia(cor = c.copy(alpha = 1f).toArgb()))
        }
        val i = marcas.indexOf(m)
        if (i >= 0) marcas[i] = nova
        nova
    }
    pintarMarcas()
}
