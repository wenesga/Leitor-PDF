@file:SuppressLint("NewApi")
@file:OptIn(ExperimentalPdfApi::class, ExperimentalMaterial3Api::class)

package com.wenes.leitorpdf.leitor

import com.wenes.leitorpdf.componentes.destaques
import android.annotation.SuppressLint
import android.graphics.RectF
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Highlight
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.pdf.ExperimentalPdfApi
import androidx.pdf.Highlight
import androidx.pdf.PdfPoint
import androidx.pdf.PdfRect
import kotlinx.coroutines.launch

// A busca de texto no documento: o que ela faz e o campo na barra do topo.

/** Um trecho encontrado. */
internal class Achado(val pagina: Int, val retangulos: List<RectF>)

/** Destaca todos os achados na página, com o do [indice] mais forte. */
private fun EstadoDoLeitor.pintar(lista: List<Achado>, indice: Int) {
    // Alfa baixo escurece o amarelo sobre o texto (fica verde-oliva), então os dois são bem opacos.
    val corOutros = Color(0xE6FFF176).toArgb()
    val corAtual = Color(0xFFFFD600).toArgb()
    estado.setHighlights(
        lista.flatMapIndexed { i, a ->
            a.retangulos.map { r ->
                Highlight(PdfRect(a.pagina, r.left, r.top, r.right, r.bottom), if (i == indice) corAtual else corOutros)
            }
        },
    )
}

/** Passa para o achado do [indice] e leva a página até ele. */
private suspend fun EstadoDoLeitor.irPara(lista: List<Achado>, indice: Int) {
    atual = indice
    pintar(lista, indice)
    val r = lista[indice].retangulos.first()
    estado.scrollToPosition(PdfPoint(lista[indice].pagina, r.left, r.top))
}

/** Procura o que está no campo, no documento inteiro, e vai ao primeiro achado. */
internal fun EstadoDoLeitor.buscar() {
    val d = doc ?: return
    if (consulta.isBlank()) return
    escopo.launch {
        val res = d.searchDocument(consulta, 0 until d.pageCount)
        val lista = mutableListOf<Achado>()
        for (k in 0 until res.size()) {
            val pg = res.keyAt(k)
            res.valueAt(k).forEach { m -> lista += Achado(pg, m.bounds) }
        }
        achados = lista
        buscou = true
        atual = 0
        if (lista.isNotEmpty()) irPara(lista, 0) else estado.setHighlights(emptyList())
    }
}

/** Fecha a busca e devolve à página as marcações no lugar dos destaques. */
internal fun EstadoDoLeitor.fecharBusca() {
    buscando = false
    consulta = ""
    achados = emptyList()
    buscou = false
    pintarMarcas()
}

/** Fechar, campo, contagem e setas da busca, dentro da barra do topo. */
@Composable
internal fun RowScope.CampoDeBusca(tela: EstadoDoLeitor, normal: Color, cinza: Color) {
    IconButton(onClick = { tela.fecharBusca() }) {
        Icon(Icons.Rounded.Close, contentDescription = "Fechar", tint = normal)
    }
    TextField(
        value = tela.consulta,
        onValueChange = { tela.consulta = it; tela.buscou = false },
        placeholder = { Text("Buscar") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { tela.buscar() }),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
        modifier = Modifier.weight(1f).focusRequester(tela.foco),
    )
    if (tela.buscou) {
        Text(
            if (tela.achados.isEmpty()) "0" else "${tela.atual + 1}/${tela.achados.size}",
            color = cinza,
            style = MaterialTheme.typography.labelLarge,
        )
        IconButton(
            enabled = tela.achados.isNotEmpty(),
            onClick = { tela.escopo.launch { tela.irPara(tela.achados, (tela.atual - 1 + tela.achados.size) % tela.achados.size) } },
        ) { Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Anterior", tint = normal) }
        IconButton(
            enabled = tela.achados.isNotEmpty(),
            onClick = { tela.escopo.launch { tela.irPara(tela.achados, (tela.atual + 1) % tela.achados.size) } },
        ) { Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Próximo", tint = normal) }
    } else {
        IconButton(onClick = { tela.buscar() }) {
            Icon(Icons.Rounded.Search, contentDescription = "Buscar", tint = normal)
        }
    }
}
