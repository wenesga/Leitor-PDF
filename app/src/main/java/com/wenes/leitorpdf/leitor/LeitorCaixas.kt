@file:SuppressLint("NewApi")
@file:OptIn(ExperimentalPdfApi::class, ExperimentalMaterial3Api::class)

package com.wenes.leitorpdf.leitor

import com.wenes.leitorpdf.componentes.AvisoNuvem
import com.wenes.leitorpdf.componentes.CaixaDialogo
import com.wenes.leitorpdf.componentes.CaixaEspera
import com.wenes.leitorpdf.componentes.CaixaPropriedades
import com.wenes.leitorpdf.componentes.CampoNativo
import com.wenes.leitorpdf.componentes.LinhaInfo
import com.wenes.leitorpdf.dados.descreverLocal
import com.wenes.leitorpdf.dados.ehNuvem
import com.wenes.leitorpdf.dados.tamanhoLegivel
import com.wenes.leitorpdf.leitor.Ferramenta
import com.wenes.leitorpdf.leitor.Marca
import android.annotation.SuppressLint
import android.net.Uri
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.pdf.ExperimentalPdfApi
import androidx.pdf.PdfPoint
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlinx.coroutines.launch

// As caixas de diálogo do leitor. Cada uma mostra e chama a ação; o que ela faz está em LeitorArquivo.kt e LeitorMarcar.kt.

/** Mostra as caixas que estiverem abertas. */
@Composable
internal fun EstadoDoLeitor.CaixasDoLeitor(entrada: EntradaDoLeitor) {
    if (dialogoSalvar) CaixaSalvar()
    if (salvando) CaixaEspera("Salvando…")
    if (dialogoRenomear) CaixaRenomear(entrada)
    if (pedirSenha) CaixaPedirSenha()
    editandoCaixa?.let { CaixaEditarTexto(it) }
    pontoTexto?.let { CaixaNovoTexto(it) }
    CaixaDoCampo()
    editarCota?.let { CaixaDaCota(it) }
    if (confirmaLimpar) CaixaLimpar()
    if (confirmaSair) CaixaDescartar()
    if (entrada.outroEsperando && !salvando && !dialogoSalvar) CaixaOutroArquivo(entrada)
    if (confirmaForm) CaixaFormulario(entrada)
    if (dialogoPagina) CaixaIrParaPagina()
    if (dialogoSenha) CaixaDaSenha()
    if (dialogoInfo) CaixaPropriedades(entrada)
}

/** Pede o nome e grava ([gravar]). */
@Composable
private fun EstadoDoLeitor.CaixaSalvar() {
    var nomeCopia by remember { mutableStateOf(sugestao) }
    CaixaDialogo(
        "Salvar",
        onFechar = {
            dialogoSalvar = false
            pendente = null
            if (!salvando) entrada.onFicar()
        },
        textoAcao = "Salvar",
        onAcao = {
            // Se a pessoa digitar ".pdf", não duplica a extensão.
            val limpo = nomeCopia.trim().replace("/", "").removeSuffix(".pdf").removeSuffix(".PDF")
            if (limpo.isNotEmpty()) gravar(limpo)
        },
    ) {
        CampoNativo(nomeCopia) { nomeCopia = it }
    }
}

/** Novo nome do arquivo. */
@Composable
private fun EstadoDoLeitor.CaixaRenomear(entrada: EntradaDoLeitor) {
    var novoNome by remember { mutableStateOf(entrada.nome.removeSuffix(".pdf").removeSuffix(".PDF")) }
    CaixaDialogo("Renomear", onFechar = { dialogoRenomear = false }, textoAcao = "OK", onAcao = { dialogoRenomear = false; renomear(novoNome) }) {
        if (ehNuvem(Uri.parse(entrada.uri))) AvisoNuvem()
        CampoNativo(novoNome) { novoNome = it }
    }
}

/** O arquivo está protegido: pede a senha e fica aberta até o arquivo abrir ou a pessoa cancelar. */
@Composable
private fun EstadoDoLeitor.CaixaPedirSenha() {
    var texto by remember { mutableStateOf("") }
    var vazio by remember { mutableStateOf(false) }
    val aviso = if (vazio) "Digite a senha" else if (senhaErrada) "Senha incorreta" else null
    CaixaDialogo(
        "Senha",
        onFechar = { pedirSenha = false; if (doc == null && erro == null) erro = ERRO_SENHA },
        textoAcao = "Abrir",
        acaoFecha = false,
        encerrar = doc != null || erro != null,
        onAcao = {
            vazio = texto.isEmpty()
            // A recarga abre de novo mesmo quando a senha digitada é igual à anterior.
            if (!vazio) { senhaErrada = false; senha = texto; recarga++ }
        },
    ) {
        CampoNativo(texto, dica = "Senha", senha = true, erro = aviso != null, selecionar = false) {
            if (it != texto) { texto = it; vazio = false; senhaErrada = false }
        }
        if (aviso != null) Text(aviso, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.fillMaxWidth().padding(start = 4.dp, top = 6.dp))
    }
}

/** Muda o texto de uma caixa já colocada na página. */
@Composable
private fun EstadoDoLeitor.CaixaEditarTexto(marca: Marca) {
    val c = marca.caixa ?: return
    var texto by remember(marca) { mutableStateOf(c.texto) }
    CaixaDialogo(
        "Editar", onFechar = { editandoCaixa = null }, textoAcao = "Alterar",
        onAcao = {
            if (texto.isNotBlank() && texto.trim() != c.texto) {
                guardar()
                trocarCaixa(marca, c.copia(texto = texto.trim()))
            }
        },
    ) {
        CampoNativo(texto, linhas = 3, selecionar = false) { texto = it }
    }
}

/** Texto ou comentário novo, no ponto tocado. */
@Composable
private fun EstadoDoLeitor.CaixaNovoTexto(ponto: PdfPoint) {
    var texto by remember(ponto) { mutableStateOf("") }
    CaixaDialogo(
        "Adicionar", onFechar = { pontoTexto = null }, textoAcao = "Adicionar",
        onAcao = {
            val f = ferramenta ?: Ferramenta.Texto
            if (texto.isNotBlank()) adicionarTexto(f, ponto, texto.trim())
        },
    ) {
        CampoNativo(texto, linhas = 3, selecionar = false) { texto = it }
    }
}

/** Texto da cota no lugar da medida. */
@Composable
private fun EstadoDoLeitor.CaixaDaCota(marca: Marca) {
    val t = marca.traco ?: return
    var texto by remember(marca) { mutableStateOf(t.escrito) }
    CaixaDialogo(
        "Editar", onFechar = { editarCota = null }, textoAcao = "Salvar",
        onAcao = { escreverCota(marca, texto) },
    ) {
        CampoNativo(texto) { texto = it }
    }
}

/** Confirma antes de apagar as marcações não salvas. */
@Composable
private fun EstadoDoLeitor.CaixaLimpar() {
    val cinza = MaterialTheme.colorScheme.onSurfaceVariant
    CaixaDialogo("Limpar?", onFechar = { confirmaLimpar = false }, textoAcao = "Apagar", destrutivo = true, onAcao = { limparTudo() }) {
        Text("Apagar as marcações não salvas?", textAlign = androidx.compose.ui.text.style.TextAlign.Center, color = cinza)
    }
}

/** Sair da edição com marcação não salva. */
@Composable
private fun EstadoDoLeitor.CaixaDescartar() {
    val cinza = MaterialTheme.colorScheme.onSurfaceVariant
    CaixaDialogo("Descartar?", onFechar = { confirmaSair = false }, textoAcao = "Descartar", destrutivo = true, onAcao = { fecharBarra() }) {
        Text("As marcações não foram salvas.", textAlign = androidx.compose.ui.text.style.TextAlign.Center, color = cinza)
    }
}

/** Outro app mandou um arquivo: com mudança não salva, pergunta antes de trocar; sem mudança, troca direto. */
@Composable
private fun EstadoDoLeitor.CaixaOutroArquivo(entrada: EntradaDoLeitor) {
    if (mudouMarcas() || formMudou) {
        // Salvar abre a caixa do nome por cima; sem ela (o documento ainda carregando), fica neste arquivo.
        var escolheu by remember { mutableStateOf(false) }
        CaixaDialogo(
            "Salvar alterações?",
            onFechar = { if (!escolheu) entrada.onFicar() },
            textoAcao = "Salvar",
            onAcao = { salvar(); escolheu = dialogoSalvar },
            textoRecusa = "Descartar",
            onRecusa = { escolheu = true; entrada.onAbrirOutro() },
        )
    } else {
        LaunchedEffect(Unit) { entrada.onAbrirOutro() }
    }
}

/** Sair do arquivo com o formulário preenchido e não salvo. */
@Composable
private fun EstadoDoLeitor.CaixaFormulario(entrada: EntradaDoLeitor) {
    val cinza = MaterialTheme.colorScheme.onSurfaceVariant
    CaixaDialogo(
        "Salvar alterações?",
        onFechar = { confirmaForm = false },
        textoAcao = "Salvar",
        onAcao = { salvar() },
        textoRecusa = "Descartar",
        onRecusa = { fecharBarra(); entrada.onVoltar() },
    ) {
        Text("O formulário foi preenchido.", textAlign = androidx.compose.ui.text.style.TextAlign.Center, color = cinza)
    }
}

/** Vai para a página digitada. */
@Composable
private fun EstadoDoLeitor.CaixaIrParaPagina() {
    var texto by remember { mutableStateOf("") }
    val total = doc?.pageCount ?: 0
    CaixaDialogo(
        "Página", onFechar = { dialogoPagina = false }, textoAcao = "Ir",
        onAcao = {
            val n = texto.toIntOrNull()
            if (n != null && n in 1..max(total, 1)) escopo.launch { irParaPagina(n - 1) }
        },
    ) {
        CampoNativo(texto, dica = "1 a $total", numerico = true, selecionar = false) { texto = it.filter(Char::isDigit).take(5) }
    }
}

/** Põe a senha no arquivo, ou tira a que ele tem. */
@Composable
private fun EstadoDoLeitor.CaixaDaSenha() {
    val cinza = MaterialTheme.colorScheme.onSurfaceVariant
    val tirar = senha != null
    var nova by remember { mutableStateOf("") }
    var confirma by remember { mutableStateOf("") }
    val diferente = confirma.isNotEmpty() && nova != confirma
    if (tirar) {
        CaixaDialogo("Remover senha?", onFechar = { dialogoSenha = false }, textoAcao = "Remover", destrutivo = true, onAcao = { mudarSenha(null) }) {
            Text(if (daPasta) "O PDF vai abrir sem senha." else "O original continua com senha", textAlign = androidx.compose.ui.text.style.TextAlign.Center, color = cinza)
        }
    } else {
        CaixaDialogo(
            "Proteger com senha", onFechar = { dialogoSenha = false }, textoAcao = "Proteger",
            podeConfirmar = nova.isNotEmpty() && nova == confirma,
            onAcao = { mudarSenha(nova) },
        ) {
            if (!daPasta) Text("O original continua sem senha", textAlign = androidx.compose.ui.text.style.TextAlign.Center, color = cinza, modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp))
            CampoNativo(nova, dica = "Senha", senha = true, selecionar = false) { nova = it }
            Spacer(Modifier.height(10.dp))
            CampoNativo(confirma, dica = "Confirmar senha", senha = true, erro = diferente, foco = false, selecionar = false) { confirma = it }
            if (diferente) Text("As senhas são diferentes", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.fillMaxWidth().padding(start = 4.dp, top = 6.dp))
        }
    }
}

/** Nome, local, tamanho, páginas e data do arquivo. */
@Composable
private fun EstadoDoLeitor.CaixaPropriedades(entrada: EntradaDoLeitor) {
    val formato = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("pt", "BR")) }
    val local = remember(entrada.uri) { descreverLocal(ctx, Uri.parse(entrada.uri)) }
    CaixaDialogo("Propriedades", onFechar = { dialogoInfo = false }) {
        LinhaInfo("Nome", entrada.nome)
        LinhaInfo("Local", local)
        if (entrada.tamanho > 0) LinhaInfo("Tamanho", tamanhoLegivel(entrada.tamanho))
        LinhaInfo("Formato", "pdf")
        LinhaInfo("Páginas", "${doc?.pageCount ?: 0}")
        if (modificado > 0) LinhaInfo("Modificação", formato.format(Date(modificado)))
    }
}
