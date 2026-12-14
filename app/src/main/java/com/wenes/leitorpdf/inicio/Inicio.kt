package com.wenes.leitorpdf.inicio

import com.wenes.leitorpdf.MainViewModel
import com.wenes.leitorpdf.componentes.Segmentado
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle

// A tela inicial. Aqui só se monta a tela; o estado está em InicioEstado.kt, com o mapa dos outros arquivos.

@Composable
fun Inicio(vm: MainViewModel, onAjustes: () -> Unit) {
    val cfg by vm.config.collectAsStateWithLifecycle()
    val itens by vm.itens.collectAsStateWithLifecycle()
    val todos by vm.todos.collectAsStateWithLifecycle()
    val aba by vm.aba.collectAsStateWithLifecycle()
    val ordem = cfg?.ordem ?: 0
    val tela = rememberEstadoDoInicio(vm)

    // Relê as pastas ao abrir e sempre que o app volta para a frente (arquivo novo aparece sem refazer a pasta).
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.atualizar() }
    BackHandler(enabled = tela.emSelecao) { tela.selecionados = emptySet() }

    // Deslizar para o lado troca de aba; o toque nas pílulas e o deslize andam juntos.
    val pager = rememberPagerState(initialPage = aba) { abas.size }
    LaunchedEffect(aba) { if (pager.currentPage != aba) pager.animateScrollToPage(aba) }
    LaunchedEffect(pager) { snapshotFlow { pager.settledPage }.collect { if (it != vm.aba.value) vm.aba.value = it } }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { pad ->
        Column(Modifier.fillMaxSize().padding(pad)) {
            TopoDoInicio(tela, ordem, daAba = { tela.filtrar(aba, itens, todos, ordem) }, onAjustes)
            AcoesDoInicio(tela, cfg)
            // O indicador segue o dedo: posição contínua do pager (página + fração do arrasto).
            Segmentado(
                abas, pager.targetPage, Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                posicao = { pager.currentPage + pager.currentPageOffsetFraction }, compacto = true,
            ) { vm.aba.value = it }
            HorizontalPager(state = pager, modifier = Modifier.fillMaxSize(), userScrollEnabled = !tela.emSelecao) { pagina ->
                ListaDePdfs(tela, pagina, tela.filtrar(pagina, itens, todos, ordem))
            }
        }
    }

    CaixasDoInicio(tela)
}
