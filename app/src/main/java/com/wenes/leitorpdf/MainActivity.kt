package com.wenes.leitorpdf

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) tratar(intent)
        setContent {
            val cfg by vm.config.collectAsStateWithLifecycle()
            val c = cfg
            if (c != null) {
                TemaApp(c) {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        Raiz(vm)
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        tratar(intent)
    }

    /** "Abrir com" ou "Compartilhar" de outro app. */
    private fun tratar(i: Intent?) {
        val uri: Uri? = when (i?.action) {
            Intent.ACTION_VIEW -> i.data
            Intent.ACTION_SEND -> i.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
            else -> null
        }
        uri?.let { vm.abrirExterno(it) }
    }
}

@androidx.compose.runtime.Composable
private fun Raiz(vm: MainViewModel) {
    val aberto by vm.aberto.collectAsStateWithLifecycle()
    val itens by vm.itens.collectAsStateWithLifecycle()
    val cfg by vm.config.collectAsStateWithLifecycle()
    var ajustes by rememberSaveable { mutableStateOf(false) }

    val atual = aberto
    when {
        atual != null -> {
            BackHandler { vm.fechar() }
            val item = itens.firstOrNull { it.uri == atual }
            Leitor(
                uri = atual,
                nome = item?.nome ?: "PDF",
                tamanho = item?.tamanho ?: 0,
                data = item?.data ?: 0,
                abertoEm = item?.abertoEm ?: 0,
                favorito = item?.favorito ?: false,
                paginaInicial = item?.pagina ?: 0,
                onPagina = { vm.salvarPagina(atual, it) },
                onFavorito = { item?.let { vm.alternarFavorito(it) } },
                onSalvou = { copia -> vm.abrir(copia, persistir = true) },
                onRenomeado = { novo, nome -> vm.renomeado(atual, novo, nome) },
                onArquivoMudou = { vm.arquivoMudou(atual) },
                onRemover = { item?.let { vm.remover(it) }; vm.fechar() },
                marcadores = item?.marcadores ?: emptyList(),
                onMarcador = { vm.alternarMarcador(atual, it) },
                noturno = cfg?.noturno ?: false,
                leitura = cfg?.leitura ?: false,
                destaque = cfg?.destaque ?: 5,
                onNoturno = { vm.definirNoturno(it) },
                onLeitura = { vm.definirLeitura(it) },
                suavidade = cfg?.suavidade ?: 8,
                onSuavidade = { vm.definirSuavidade(it) },
                somenteCaneta = cfg?.somenteCaneta ?: false,
                onSomenteCaneta = { vm.definirSomenteCaneta(it) },
                onVoltar = { vm.fechar() },
            )
        }
        ajustes -> {
            BackHandler { ajustes = false }
            Surface(Modifier.statusBarsPadding(), color = MaterialTheme.colorScheme.background) {
                Ajustes(vm, onVoltar = { ajustes = false })
            }
        }
        else -> Inicio(vm, onAjustes = { ajustes = true })
    }
}
