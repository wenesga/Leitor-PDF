package com.wenes.leitorpdf.inicio

import com.wenes.leitorpdf.Leitor
import com.wenes.leitorpdf.MainViewModel
import com.wenes.leitorpdf.copiarParaApp
import com.wenes.leitorpdf.dados.PdfItem
import com.wenes.leitorpdf.dados.copiarParaPastaDoApp
import com.wenes.leitorpdf.dados.ehNuvem
import com.wenes.leitorpdf.dados.jaEstaEmDownload
import com.wenes.leitorpdf.dados.jaNaPastaDestino
import com.wenes.leitorpdf.dados.renomearArquivo
import com.wenes.leitorpdf.dados.salvarEmDownload
import com.wenes.leitorpdf.pdf.criarPdfEmBranco
import com.wenes.leitorpdf.renomear
import com.wenes.leitorpdf.salvar
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.material.icons.rounded.Download
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// O estado da tela inicial e o que os botões dela fazem com os arquivos.

internal val abas = listOf("Recentes", "Favoritos", "Todos")

/** Nome com dia e hora, para arquivo que nasce no app: "Nota 14-12 15h56". */
internal fun nomeComHora(prefixo: String) = "$prefixo " + SimpleDateFormat("dd-MM HH'h'mm", Locale.US).format(Date())

@Composable
internal fun rememberEstadoDoInicio(vm: MainViewModel): EstadoDoInicio {
    val ctx = LocalContext.current
    val escopo = rememberCoroutineScope()
    // A busca continua aberta ao voltar de um arquivo.
    val buscando = rememberSaveable { mutableStateOf(false) }
    val busca = rememberSaveable { mutableStateOf("") }
    return remember(vm, ctx, escopo, buscando, busca) { EstadoDoInicio(vm, ctx, escopo, buscando, busca) }
}

/**
 * O que está aberto, marcado ou sendo digitado na tela inicial. Mapa dos arquivos:
 * [Inicio] monta a tela; InicioTopo, a linha de cima; InicioAcoes, Abrir, Pasta e Escanear; InicioGrade, a lista e o
 * gesto de marcar em faixa; CartaoPdf, cada arquivo; InicioCaixas, as caixas de diálogo.
 */
internal class EstadoDoInicio(
    val vm: MainViewModel,
    val ctx: Context,
    val escopo: CoroutineScope,
    buscando: MutableState<Boolean>,
    busca: MutableState<String>,
) {
    var buscando by buscando
    var busca by busca

    /** Endereços dos arquivos marcados. */
    var selecionados by mutableStateOf(setOf<String>())
    val emSelecao get() = selecionados.isNotEmpty()

    // Caixas abertas: cada uma guarda o arquivo de que trata.
    var renomear by mutableStateOf<PdfItem?>(null)
    var remover by mutableStateOf<PdfItem?>(null)
    var propriedades by mutableStateOf<PdfItem?>(null)
    var confirmarRemocao by mutableStateOf(false)

    /** Nome sugerido para o Novo PDF; null com a caixa fechada. */
    var nomeNovo by mutableStateOf<String?>(null)

    fun aviso(t: String) = Toast.makeText(ctx, t, Toast.LENGTH_SHORT).show()

    /** Os arquivos de uma aba, com a busca e a ordem escolhida. Recentes fica sempre na ordem em que foram abertos. */
    fun filtrar(aba: Int, itens: List<PdfItem>, todos: List<PdfItem>, ordem: Int): List<PdfItem> {
        val base = when (aba) {
            0 -> itens.filter { it.abertoEm > 0 }.sortedByDescending { it.abertoEm }
            1 -> itens.filter { it.favorito }
            else -> todos
        }
        return base
            .filter { busca.isBlank() || it.nome.contains(busca, ignoreCase = true) }
            .let { l ->
                if (aba == 0) l else when (ordem) {
                    1 -> l.sortedByDescending { if (it.data > 0) it.data else it.abertoEm }
                    2 -> l.sortedByDescending { it.tamanho }
                    else -> l.sortedBy { it.nome.lowercase() }
                }
            }
    }

    /** Cria a folha em branco e abre já com o lápis. */
    fun criarNovo(nome: String) {
        escopo.launch {
            val novo = withContext(Dispatchers.IO) { criarPdfEmBranco(ctx, nome) }
            if (novo != null) {
                vm.desenhar.value = novo.toString()
                vm.abrir(novo, persistir = false)
            } else {
                aviso("Não foi possível salvar")
            }
        }
    }

    /** Guarda em Documentos/Leitor PDF o que o escâner devolveu e abre. */
    fun guardarScan(pdf: Uri) {
        escopo.launch {
            val novo = withContext(Dispatchers.IO) { copiarParaPastaDoApp(ctx, pdf, nomeComHora("Scan") + ".pdf") }
            if (novo != null) vm.abrir(novo, persistir = false) else aviso("Não foi possível salvar")
        }
    }

    fun renomear(alvo: PdfItem, nome: String) {
        // Arquivo da nuvem não é renomeado lá: vira uma cópia com o nome novo.
        if (ehNuvem(Uri.parse(alvo.uri))) { copiarParaApp(alvo, nome); return }
        escopo.launch {
            try {
                val novo = withContext(Dispatchers.IO) { renomearArquivo(ctx, Uri.parse(alvo.uri), nome) }
                if (novo != null) vm.renomearItem(alvo.uri, novo, nome) else copiarParaApp(alvo, nome)
            } catch (_: Exception) {
                copiarParaApp(alvo, nome)
            }
        }
    }

    /** Sem permissão de escrita no original: guarda uma cópia com o novo nome na pasta do app, em Documentos. */
    private fun copiarParaApp(alvo: PdfItem, nome: String) {
        escopo.launch {
            val novo = withContext(Dispatchers.IO) { copiarParaPastaDoApp(ctx, Uri.parse(alvo.uri), nome) }
            if (novo != null) {
                aviso("Salvo em Documentos/Leitor PDF")
                vm.juntar(novo)
            } else {
                aviso("Não foi possível salvar")
            }
        }
    }

    /** Download pelo menu do cartão. */
    fun baixar(item: PdfItem) {
        escopo.launch {
            val texto = withContext(Dispatchers.IO) {
                val origem = Uri.parse(item.uri)
                when {
                    jaEstaEmDownload(ctx, origem, item.nome) -> "Já foi salvo"
                    salvarEmDownload(ctx, origem, item.nome) -> "Salvo em Download"
                    else -> "Não foi possível salvar"
                }
            }
            aviso(texto)
        }
    }

    /** Download dos marcados: pula os que já estão em Download ou na pasta do app. */
    fun baixarVarios(marcados: List<PdfItem>) {
        selecionados = emptySet()
        escopo.launch {
            val texto = withContext(Dispatchers.IO) {
                var salvos = 0
                var falhas = 0
                marcados.forEach { item ->
                    val origem = Uri.parse(item.uri)
                    if (jaNaPastaDestino(ctx, origem) || jaEstaEmDownload(ctx, origem, item.nome)) return@forEach
                    if (salvarEmDownload(ctx, origem, item.nome)) salvos++ else falhas++
                }
                when {
                    falhas > 0 -> "Não foi possível salvar $falhas"
                    salvos == 0 -> "Já foi salvo"
                    salvos == 1 -> "1 salvo em Download"
                    else -> "$salvos salvos em Download"
                }
            }
            aviso(texto)
        }
    }

    fun compartilhar(item: PdfItem) {
        val envio = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, Uri.parse(item.uri))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ctx.startActivity(Intent.createChooser(envio, null))
    }
}
