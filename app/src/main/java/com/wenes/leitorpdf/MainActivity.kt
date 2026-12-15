package com.wenes.leitorpdf

import com.wenes.leitorpdf.ajustes.Ajustes
import com.wenes.leitorpdf.componentes.TemaApp
import com.wenes.leitorpdf.inicio.Inicio
import com.wenes.leitorpdf.leitor.Leitor
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import androidx.lifecycle.compose.collectAsStateWithLifecycle

// A porta de entrada: recebe o PDF aberto por outro app e troca entre a lista, as Configurações e o leitor.
//
// Pastas: inicio (lista de arquivos), leitor (PDF aberto e lápis), ajustes (Configurações), componentes (peças de tela
// e tema), dados (arquivos do aparelho) e pdf (o que se lê e se grava dentro do PDF, sem nenhuma tela).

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
    // Lida só quando o arquivo muda: as duas coisas trocam juntas.
    val sessao = remember(aberto) { vm.sessao }
    val esperando by vm.esperando.collectAsStateWithLifecycle()
    val desenhar by vm.desenhar.collectAsStateWithLifecycle()
    val itens by vm.itens.collectAsStateWithLifecycle()
    val cfg by vm.config.collectAsStateWithLifecycle()
    var ajustes by rememberSaveable { mutableStateOf(false) }

    val alvo = aberto?.let { Tela.Pdf(it, sessao) } ?: if (ajustes) Tela.Ajustes else Tela.Inicio
    // Guarda a rolagem, a aba e a busca da lista enquanto outra tela está na frente.
    val guardado = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
    AnimatedContent(
        alvo,
        // Trocar de arquivo com o leitor aberto (cópia salva, renomear) não é trocar de tela.
        contentKey = { it.nivel },
        transitionSpec = {
            val entrando = targetState.nivel > initialState.nivel
            val desliza = tween<IntOffset>(320, easing = FastOutSlowInEasing)
            val some = tween<Float>(320, easing = FastOutSlowInEasing)
            val (entra, sai) = if (entrando) {
                (slideInHorizontally(desliza) { it } + fadeIn(tween(200))) to (slideOutHorizontally(desliza) { -it / 5 } + fadeOut(some))
            } else {
                // A de cima sai opaca: transparente, ela se mistura com a lista e parece uma piscada.
                (slideInHorizontally(desliza) { -it / 5 } + fadeIn(some)) to slideOutHorizontally(desliza) { it }
            }
            ContentTransform(entra, sai, targetContentZIndex = targetState.nivel.toFloat(), sizeTransform = SizeTransform(clip = false))
        },
        label = "tela",
    ) { tela ->
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            when (tela) {
                is Tela.Pdf -> {
                    val atual = tela.uri
                    BackHandler(enabled = aberto == atual) { vm.fechar() }
                    val item = itens.firstOrNull { it.uri == atual }
                    androidx.compose.runtime.key(tela.sessao) { Leitor(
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
                        destaque = cfg?.destaque ?: com.wenes.tema.CorDestaque.TURQUESA,
                        onNoturno = { vm.definirNoturno(it) },
                        onLeitura = { vm.definirLeitura(it) },
                        suavidade = cfg?.suavidade ?: 8,
                        onSuavidade = { vm.definirSuavidade(it) },
                        somenteCaneta = cfg?.somenteCaneta ?: false,
                        onSomenteCaneta = { vm.definirSomenteCaneta(it) },
                        onVoltar = { vm.fechar() },
                        desenharJa = desenhar == atual,
                        onDesenhou = { vm.desenhar.value = null },
                        outroEsperando = esperando != null && aberto == atual,
                        onAbrirOutro = { vm.abrirEsperando() },
                        onFicar = { vm.dispensarEsperando() },
                    ) }
                }
                Tela.Ajustes -> {
                    BackHandler(enabled = ajustes && aberto == null) { ajustes = false }
                    Surface(Modifier.statusBarsPadding(), color = MaterialTheme.colorScheme.background) {
                        Ajustes(vm, onVoltar = { ajustes = false })
                    }
                }
                Tela.Inicio -> guardado.SaveableStateProvider("inicio") { Inicio(vm, onAjustes = { ajustes = true }) }
            }
        }
    }
}

/** [nivel]: a de número maior fica por cima e entra pela direita. */
private sealed class Tela(val nivel: Int) {
    data object Inicio : Tela(0)
    data object Ajustes : Tela(1)
    data class Pdf(val uri: String, val sessao: Int) : Tela(2)
}
