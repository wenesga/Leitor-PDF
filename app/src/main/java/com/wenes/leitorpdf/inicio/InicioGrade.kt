package com.wenes.leitorpdf.inicio

import com.wenes.leitorpdf.dados.PdfItem
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

// A lista de arquivos de uma aba: a grade, o gesto de marcar em faixa e o puxador de rolagem.

/** Uma aba inteira: puxar para baixo atualiza. */
@Composable
internal fun ListaDePdfs(tela: EstadoDoInicio, aba: Int, lista: List<PdfItem>) {
    val atualizando by tela.vm.atualizando.collectAsStateWithLifecycle()
    PullToRefreshBox(isRefreshing = atualizando, onRefresh = { tela.vm.recarregar() }, modifier = Modifier.fillMaxSize()) {
        if (lista.isEmpty()) ListaVazia(tela, aba) else Grade(tela, lista)
    }
}

@Composable
private fun ListaVazia(tela: EstadoDoInicio, aba: Int) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.TopCenter) {
        Text(
            when {
                tela.busca.isNotBlank() -> "Nada encontrado"
                aba == 1 -> "Nenhum favorito"
                else -> "Nenhum PDF"
            },
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Grade(tela: EstadoDoInicio, lista: List<PdfItem>) {
    val colunas = if (LocalConfiguration.current.screenWidthDp >= 600) 3 else 2
    val grade = rememberLazyStaggeredGridState()
    // Lido aqui, e não dentro dos toques: segurar o único item marcado desmarca pelo gesto da grade, e o cartão,
    // que reage logo depois, não pode achar que a seleção ainda não tinha começado.
    val emSelecao = tela.emSelecao
    Box(Modifier.fillMaxSize()) {
        LazyVerticalStaggeredGrid(
            state = grade,
            columns = StaggeredGridCells.Fixed(colunas),
            modifier = Modifier.fillMaxSize().marcarEmFaixa(tela, grade, lista),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalItemSpacing = 12.dp,
        ) {
            items(lista, key = { it.uri }) { item ->
                CartaoPdf(
                    item = item,
                    selecionado = item.uri in tela.selecionados,
                    onAbrir = {
                        val marcados = tela.selecionados
                        if (emSelecao) tela.selecionados = if (item.uri in marcados) marcados - item.uri else marcados + item.uri
                        else tela.vm.abrirItem(item)
                    },
                    // Já em seleção, quem trata o segurar é o gesto da grade (marca ou desmarca em faixa).
                    onSelecionar = { if (!emSelecao) tela.selecionados += item.uri },
                    onFavorito = { tela.vm.alternarFavorito(item) },
                    onRemover = { tela.remover = item },
                    onRenomear = { tela.renomear = item },
                    onPropriedades = { tela.propriedades = item },
                    onSalvarDownload = { tela.baixar(item) },
                    onCompartilhar = { tela.compartilhar(item) },
                )
            }
        }
        BarraRolagem(grade, colunas, Modifier.align(Alignment.TopEnd))
    }
}

/** Segurar e arrastar marca do primeiro item até o dedo; começando num item já marcado, a faixa desmarca. */
private fun Modifier.marcarEmFaixa(tela: EstadoDoInicio, grade: LazyStaggeredGridState, lista: List<PdfItem>) = pointerInput(lista) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        fun indiceEm(p: Offset): Int? = grade.layoutInfo.visibleItemsInfo.firstOrNull {
            p.x >= it.offset.x && p.x < it.offset.x + it.size.width &&
                p.y >= it.offset.y && p.y < it.offset.y + it.size.height
        }?.index
        val inicio = indiceEm(down.position) ?: return@awaitEachGesture
        // Lido no toque, antes de o cartão reagir ao segurar: senão o item já marcado por ele seria desmarcado aqui.
        val base = tela.selecionados
        // Começando num item já marcado, a faixa desmarca.
        val adicionar = lista[inicio].uri !in base
        // Só segurar marca em faixa. Arrastar sem segurar passa direto e rola a página.
        val pressao = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
            while (true) {
                val ev = awaitPointerEvent(PointerEventPass.Initial)
                val c = ev.changes.firstOrNull { it.id == down.id } ?: return@withTimeoutOrNull false
                if (!c.pressed || (c.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                    return@withTimeoutOrNull false
                }
            }
            @Suppress("UNREACHABLE_CODE")
            true
        }
        if (pressao != null) return@awaitEachGesture
        tela.selecionados = if (adicionar) base + lista[inicio].uri else base - lista[inicio].uri
        var ultimo = inicio
        val borda = 72.dp.toPx()
        while (true) {
            val ev = awaitPointerEvent(PointerEventPass.Initial)
            val c = ev.changes.firstOrNull { it.id == down.id } ?: break
            if (!c.pressed) {
                c.consume()
                break
            }
            c.consume()
            val idx = indiceEm(c.position) ?: ultimo
            ultimo = idx
            val faixa = lista.subList(min(inicio, idx), max(inicio, idx) + 1).map { it.uri }.toSet()
            tela.selecionados = if (adicionar) base + faixa else base - faixa
            // Perto da borda, a tela rola sozinha.
            when {
                c.position.y < borda -> grade.dispatchRawDelta(-24f)
                c.position.y > size.height - borda -> grade.dispatchRawDelta(24f)
            }
        }
    }
}

/** Puxador de rolagem da lista: aparece ao rolar, some depois de parar e pode ser arrastado. */
@Composable
private fun BarraRolagem(
    estado: LazyStaggeredGridState,
    colunas: Int,
    modifier: Modifier,
) {
    val escopo = rememberCoroutineScope()
    var arrastando by remember { mutableStateOf(false) }
    var visivel by remember { mutableStateOf(false) }
    val rolavel by remember(estado) {
        derivedStateOf { estado.canScrollForward || estado.canScrollBackward }
    }
    LaunchedEffect(estado.isScrollInProgress, arrastando) {
        if (estado.isScrollInProgress || arrastando) visivel = true
        else {
            delay(1200)
            visivel = false
        }
    }
    // No mosaico os cartões têm alturas diferentes: a barra trabalha com a altura média e o total de linhas estimado.
    fun alturaMedia(): Float {
        val info = estado.layoutInfo
        val itens = info.visibleItemsInfo
        if (itens.isEmpty()) return 1f
        return itens.map { it.size.height }.average().toFloat() + info.mainAxisItemSpacing
    }
    // Quanto ainda dá para rolar, em linhas médias.
    fun linhas(): Float {
        val info = estado.layoutInfo
        val total = (info.totalItemsCount + colunas - 1) / colunas
        return (total - info.viewportSize.height.toFloat() / alturaMedia()).coerceAtLeast(0.01f)
    }
    val posicao by remember(estado, colunas) {
        derivedStateOf {
            val linha = estado.firstVisibleItemIndex / colunas + estado.firstVisibleItemScrollOffset / alturaMedia()
            if (!estado.canScrollForward) 1f else (linha / linhas()).coerceIn(0f, 1f)
        }
    }
    AnimatedVisibility(
        visible = visivel && rolavel,
        modifier = modifier,
        enter = fadeIn(),
        exit = fadeOut(),
    ) {
        BoxWithConstraints(Modifier.fillMaxSize().wrapContentSize(Alignment.TopEnd)) {
            val densidade = LocalDensity.current
            val alca = 56.dp
            val curso = with(densidade) { (maxHeight - alca).toPx() }.coerceAtLeast(1f)
            var y by remember { mutableFloatStateOf(0f) }
            Box(
                Modifier
                    .offset { IntOffset(0, ((if (arrastando) y else posicao * curso)).toInt()) }
                    .size(width = 24.dp, height = alca)
                    .pointerInput(curso, colunas) {
                        detectVerticalDragGestures(
                            onDragStart = { y = posicao * curso; arrastando = true },
                            onDragEnd = { arrastando = false },
                            onDragCancel = { arrastando = false },
                        ) { toque, delta ->
                            toque.consume()
                            val antes = y
                            y = (y + delta).coerceIn(0f, curso)
                            // Rola em pixels, sem pular para um item: pular refaz a divisão dos cartões entre as colunas.
                            val px = (y - antes) / curso * linhas() * alturaMedia()
                            escopo.launch { estado.scrollBy(px) }
                        }
                    },
                contentAlignment = Alignment.CenterEnd,
            ) {
                Box(
                    Modifier.padding(end = 4.dp).size(width = 6.dp, height = alca)
                        .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(3.dp)),
                )
            }
        }
    }
}
