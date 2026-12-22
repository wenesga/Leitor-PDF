@file:SuppressLint("NewApi")
@file:OptIn(ExperimentalPdfApi::class, ExperimentalMaterial3Api::class)

package com.wenes.leitorpdf.leitor

import com.wenes.leitorpdf.dados.imprimirPdf
import com.wenes.leitorpdf.dados.Miniaturas
import com.wenes.leitorpdf.dados.copiarParaPastaDoApp
import com.wenes.leitorpdf.dados.criarEmDocumentos
import com.wenes.leitorpdf.dados.ehLocal
import com.wenes.leitorpdf.dados.ehNuvem
import com.wenes.leitorpdf.dados.lerModificado
import com.wenes.leitorpdf.dados.regravar
import com.wenes.leitorpdf.dados.renomearArquivo
import com.wenes.leitorpdf.leitor.Marca
import com.wenes.leitorpdf.leitor.areaDaLinha
import com.wenes.leitorpdf.pdf.Conteudo
import com.wenes.leitorpdf.pdf.definirSenhaPdf
import com.wenes.leitorpdf.pdf.gravarMarcas
import com.wenes.leitorpdf.pdf.guardarSumarioDe
import com.wenes.leitorpdf.pdf.lerConteudo
import com.wenes.leitorpdf.pdf.separarMarcas
import com.wenes.leitorpdf.pdf.temMarcas
import android.annotation.SuppressLint
import android.net.Uri
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.pdf.EditablePdfDocument
import androidx.pdf.ExperimentalPdfApi
import androidx.pdf.PdfDocument
import androidx.pdf.RenderParams
import androidx.pdf.SandboxedPdfLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// O arquivo do leitor: abrir, ler o sumário, entrar e sair da edição, salvar, copiar, renomear e senha.
// Toda leitura e gravação roda fora da thread principal: arquivo na nuvem sem internet travaria a tela.

/** Abre o documento. Roda de novo quando muda o arquivo ou a senha, ou quando algo soma um em [EstadoDoLeitor.recarga]. */
@Composable
internal fun EstadoDoLeitor.AbrirArquivo(entrada: EntradaDoLeitor) {
    val uri = entrada.uri
    val senha = senha
    LaunchedEffect(uri, recarga, senha) {
        if (!suportado) return@LaunchedEffect
        if (modificado <= 0) {
            modificado = withContext(Dispatchers.IO) { lerModificado(ctx, Uri.parse(uri)) }
        }
        // Tenta algumas vezes: um arquivo recém-criado pode demorar para ficar legível.
        for (tentativa in 1..3) {
            try {
                // Por padrão o componente não desenha anotações (marca-texto etc.): liga a renderização.
                val parametros = RenderParams(
                    renderMode = RenderParams.RENDER_MODE_FOR_DISPLAY,
                    renderFlags = RenderParams.FLAG_RENDER_HIGHLIGHT_ANNOTATIONS or
                        RenderParams.FLAG_RENDER_TEXT_ANNOTATIONS or
                        RenderParams.FLAG_RENDER_STAMP_ANNOTATIONS or
                        RenderParams.FLAG_RENDER_FREETEXT,
                )
                // Fora da thread principal: arquivo na nuvem sem internet trava aqui e dava "não está respondendo".
                suspend fun carregar(): PdfDocument {
                    val alvo = base?.let { Uri.fromFile(it) } ?: Uri.parse(uri)
                    val pfd = withContext(Dispatchers.IO) {
                        ctx.contentResolver.openFileDescriptor(alvo, "r")
                    } ?: throw java.io.IOException("sem acesso ao arquivo")
                    return pfd.use { SandboxedPdfLoader(ctx).openDocument(alvo, it, senha, parametros) }
                }
                doc = carregar()
                if (barra) pintarMarcas()
                withContext(Dispatchers.IO) {
                    if (senha != null) Miniaturas.marcarSenha(ctx, uri) else Miniaturas.semSenha(ctx, uri)
                }
                erro = null
                return@LaunchedEffect
            } catch (e: androidx.pdf.PdfPasswordException) {
                // Pede a senha numa janela; se já havia uma senha, ela estava errada.
                senhaErrada = senha != null
                pedirSenha = true
                // O documento que estava aberto antes não pode ficar na tela com o nome deste.
                doc = null
                // Na nuvem não há miniatura que descubra a senha: o cartão fica sabendo por aqui.
                withContext(Dispatchers.IO) { Miniaturas.marcarSenha(ctx, uri) }
                erro = null
                return@LaunchedEffect
            } catch (e: SecurityException) {
                android.util.Log.e("LeitorPdf", "sem permissão", e)
                erro = "Não foi possível abrir: sem permissão para abrir este PDF."
            } catch (e: java.io.FileNotFoundException) {
                android.util.Log.e("LeitorPdf", "arquivo não encontrado", e)
                erro = "Arquivo indisponível"
            } catch (e: kotlinx.coroutines.CancellationException) {
                // Trocou de arquivo enquanto abria: não é falha, não mostra aviso.
                throw e
            } catch (e: Exception) {
                android.util.Log.e("LeitorPdf", "falha ao abrir (tentativa $tentativa)", e)
                erro = "Não foi possível abrir este PDF."
            }
            doc = null
            delay(700)
        }
    }
}

/** Lê o sumário, os campos e as marcações do PDF, fora da tela principal, quando o arquivo termina de abrir. */
@Composable
internal fun EstadoDoLeitor.LerConteudo(entrada: EntradaDoLeitor) {
    val uri = entrada.uri
    val senha = senha
    LaunchedEffect(doc != null, uri, senha) {
        conteudo = null
        if (doc == null) return@LaunchedEffect
        // Preso a este efeito: se a pessoa já trocou de arquivo, o sumário do anterior não aparece no novo.
        val efeito = this
        val lido = withContext(Dispatchers.IO) {
            lerConteudo(ctx, Uri.parse(uri), senha) { guardado -> efeito.launch { if (conteudo == null) conteudo = Conteudo(guardado) } }
        }
        conteudo = lido
        // A pessoa tocou no contador antes de terminar a leitura e o arquivo não tem capítulos.
        if (painelSumario && lido.sumario.isEmpty()) {
            painelSumario = false
            aviso("Este PDF não tem sumário")
        }
    }
}

/** Grava em [destino] o documento como o visor o tem agora, com o formulário preenchido. Lento em arquivo grande. */
private suspend fun exportar(documento: EditablePdfDocument, destino: java.io.File) {
    android.os.ParcelFileDescriptor.open(
        destino,
        android.os.ParcelFileDescriptor.MODE_READ_WRITE or android.os.ParcelFileDescriptor.MODE_CREATE or
            android.os.ParcelFileDescriptor.MODE_TRUNCATE,
    ).use { pfd ->
        val handle = documento.createWriteHandle()
        handle.writeTo(pfd)
        handle.close()
    }
}

/** Manda imprimir o que está na tela: com as marcações e com o formulário, mesmo se ainda não foi salvo. */
internal fun EstadoDoLeitor.imprimir(nome: String) {
    val preenchido = (doc as? EditablePdfDocument)?.takeIf { formMudou }
    val alvo = Uri.parse(uri)
    imprimirPdf(ctx, nome, senha) { destino ->
        if (preenchido != null) {
            exportar(preenchido, destino)
        } else {
            (ctx.contentResolver.openInputStream(alvo) ?: throw IllegalStateException("sem acesso ao arquivo"))
                .use { i -> destino.outputStream().use { i.copyTo(it) } }
        }
    }
}

/** Se o arquivo tem marcações do app, o visor passa a mostrar uma cópia sem elas, e elas voltam a ser editáveis. */
internal fun EstadoDoLeitor.reabrirMarcas() {
    if (base != null) return
    val uri = uri
    val editavel = doc as? EditablePdfDocument ?: return
    // Nuvem (reler sem internet trava) e formulário preenchido: parte do que o visor já tem.
    val peloEditor = formMudou || !ehLocal(ctx, Uri.parse(uri))
    escopo.launch {
        try {
            val achadas = withContext(Dispatchers.IO) {
                val inicio = android.os.SystemClock.elapsedRealtime()
                val inteiro = java.io.File(ctx.cacheDir, "edicao-inteiro.pdf")
                val limpo = java.io.File(ctx.cacheDir, "edicao-base.pdf")
                try {
                    // Sem marcação do app (o caso comum), nem copia o arquivo.
                    if (!peloEditor && ctx.contentResolver.openInputStream(Uri.parse(uri))!!.use { !temMarcas(it) }) return@withContext null
                    if (peloEditor) {
                        exportar(editavel, inteiro)
                    } else {
                        ctx.contentResolver.openInputStream(Uri.parse(uri))!!.use { i -> inteiro.outputStream().use { i.copyTo(it) } }
                    }
                    separarMarcas(ctx, inteiro, senha, limpo)?.let { limpo to it }
                } finally {
                    inteiro.delete()
                    android.util.Log.i("LeitorPdf", "editar: ${android.os.SystemClock.elapsedRealtime() - inicio} ms")
                }
            } ?: return@launch
            if (!barra || base != null) return@launch
            congelarFolha()
            val antigas = achadas.second.map { item ->
                val c = item.caixa
                val t = item.traco
                val d = item.destaque
                when {
                    c != null -> caixaDaMarca(c)
                    t != null -> Marca(t.pagina, emptyList(), 0, traco = t)
                    d != null -> Marca(d.pagina, d.formas, d.cor or (0xFF shl 24))
                    else -> item.linhas.let { ls ->
                        Marca(ls[0].pagina, ls.map { areaDaLinha(it) }, ls[0].cor, linhas = ls)
                    }
                }
            }
            iniciais = antigas
            marcas.addAll(0, antigas)
            // O que foi feito enquanto carregava: o histórico também passa a contar com as antigas.
            for (i in passos.indices) passos[i] = antigas + passos[i]
            for (i in refazer.indices) refazer[i] = antigas + refazer[i]
            base = achadas.first
            voltarPara = meioDaTela()
            doc = null
            restaurou = false
            recarga++
        } catch (e: Exception) {
            android.util.Log.e("LeitorPdf", "reabrir marcas", e)
        }
    }
}

/** Sai do modo de marcação. As marcações ficam só na memória do documento aberto: recarrega o arquivo. */
internal fun EstadoDoLeitor.fecharBarra() {
    // O ponto do meio tem que ser lido antes de sair da tela própria.
    val meio = meioDaTela()
    congelarFolha()
    barra = false
    recolhida = false
    ferramenta = null
    selCaixa = null
    escondido = false
    marcas.clear()
    passos.clear()
    refazer.clear()
    iniciais = emptyList()
    base = null
    formMudou = false
    voltarPara = meio
    destacar(emptyList())
    doc = null
    erro = null
    restaurou = false
    recarga++
}

/** O X da edição: com marcação não salva, pergunta antes. */
internal fun EstadoDoLeitor.tentarSairDaBarra() {
    if (mudouMarcas()) confirmaSair = true else fecharBarra()
}

/** O botão Salvar: sem mudança, só sai da edição; com mudança, abre a caixa do nome (que chama [gravar]). */
internal fun EstadoDoLeitor.salvar() {
    val editavel = doc as? EditablePdfDocument ?: return
    if (salvando) return
    if (!mudouMarcas() && !formMudou) {
        fecharBarra()
        return
    }
    pendente = editavel
    dialogoSalvar = true
}

/** Grava no próprio arquivo (nome igual) ou num novo em Documentos/Leitor PDF (sem ".pdf": a extensão é posta aqui). */
internal fun EstadoDoLeitor.gravar(nomeEscolhido: String) {
    val uri = uri
    val editavel = pendente
    pendente = null
    if (editavel == null || salvando) return
    salvando = true
    escopo.launch {
        var destino: Uri? = null
        val temps = ArrayList<java.io.File>()
        try {
            val itens = marcas.map { it.paraArquivo() }
            // Sem formulário preenchido, o arquivo original já serve: não precisa passar pelo editor (lento).
            // Arquivo na nuvem é sempre pelo editor: reler o original sem internet travaria o "Salvando".
            val peloEditor = formMudou || !ehLocal(ctx, Uri.parse(uri))
            val inicio = android.os.SystemClock.elapsedRealtime()
            fun tempo(etapa: String) = android.util.Log.i("LeitorPdf", "salvar: $etapa ${android.os.SystemClock.elapsedRealtime() - inicio} ms")
            val pronto = withContext(Dispatchers.IO) {
                fun novoTemp() = java.io.File.createTempFile("salvar", ".pdf", ctx.cacheDir).also { temps.add(it) }
                val copia = novoTemp()
                if (peloEditor) {
                    exportar(editavel, copia)
                } else {
                    val entrada = base?.inputStream() ?: ctx.contentResolver.openInputStream(Uri.parse(uri))
                        ?: throw IllegalStateException("sem acesso ao arquivo")
                    entrada.use { i -> copia.outputStream().use { i.copyTo(it) } }
                }
                tempo(if (peloEditor) "editor" else "cópia")
                // Com senha, passa sempre pela PdfBox: é ela que protege de novo.
                if (itens.isEmpty() && senha == null) {
                    copia
                } else {
                    novoTemp().also { f -> gravarMarcas(ctx, copia, itens, f, senha) }
                }
            }
            tempo("PdfBox")
            val capitulos = conteudo?.sumario
            if (!capitulos.isNullOrEmpty() && senha == null) withContext(Dispatchers.IO) { guardarSumarioDe(ctx, pronto, capitulos) }
            // O arquivo já está pronto no temporário: só então o original é tocado.
            val noOriginal = nomeEscolhido == nomeAtual && withContext(Dispatchers.IO) {
                regravar(ctx, Uri.parse(uri), pronto, java.io.File.createTempFile("antes", ".pdf", ctx.cacheDir).also { temps.add(it) })
            }
            if (!noOriginal) {
                withContext(Dispatchers.IO) {
                    val saidaUri = criarEmDocumentos(ctx, "$nomeEscolhido.pdf")
                        ?: throw IllegalStateException("sem acesso ao destino")
                    destino = saidaUri
                    val saida = ctx.contentResolver.openOutputStream(saidaUri, "wt")
                        ?: throw IllegalStateException("sem acesso ao destino")
                    saida.use { out -> pronto.inputStream().use { it.copyTo(out) } }
                }
            }
            tempo("arquivo")
            aviso(if (noOriginal) "Salvo" else "Salvo em Documentos/Leitor PDF")
            congelarFolha()
            formMudou = false
            recolhida = false
            ferramenta = null
            selCaixa = null
            marcas.clear()
            passos.clear()
            refazer.clear()
            val novo = destino
            if (novo != null) {
                barra = false
                senhasDasCopias[novo.toString()] = senha
                entrada.onSalvou(novo)
            } else {
                // Mesmo arquivo: relê do disco, já com o que foi desenhado.
                fecharBarra()
                entrada.onArquivoMudou()
            }
        } catch (e: Exception) {
            android.util.Log.e("LeitorPdf", "salvar", e)
            // Não deixa um arquivo vazio para trás.
            destino?.let { try { ctx.contentResolver.delete(it, null, null) } catch (_: Exception) {} }
            aviso("Não foi possível salvar")
            entrada.onFicar()
        } finally {
            temps.forEach { it.delete() }
            salvando = false
        }
    }
}

/**
 * Sem permissão de escrita no original (WhatsApp, Drive etc.): guarda uma cópia na pasta do app, em Documentos.
 * Com [trocar], o leitor passa para a cópia.
 */
internal fun EstadoDoLeitor.copiarParaApp(nomeNovo: String, trocar: Boolean) {
    val uri = uri
    escopo.launch {
        val novo = withContext(Dispatchers.IO) { copiarParaPastaDoApp(ctx, Uri.parse(uri), nomeNovo) }
        if (novo != null) {
            aviso("Salvo em Documentos/Leitor PDF")
            if (trocar) { senhasDasCopias[novo.toString()] = senha; entrada.onSalvou(novo) }
        } else {
            aviso("Não foi possível salvar")
        }
    }
}

/** Renomeia no próprio lugar. Se não der, guarda uma cópia com o nome novo. */
internal fun EstadoDoLeitor.renomear(novoNome: String) {
    val uri = uri
    val limpo = novoNome.trim().replace("/", "")
    if (limpo.isEmpty()) return
    dialogoRenomear = false
    // Arquivo da nuvem não é renomeado lá: vira uma cópia com o nome novo, e o original fica na lista.
    if (ehNuvem(Uri.parse(uri))) { copiarParaApp("$limpo.pdf", trocar = true); return }
    escopo.launch {
        try {
            val novo = withContext(Dispatchers.IO) {
                renomearArquivo(ctx, Uri.parse(uri), "$limpo.pdf")
            }
            if (novo != null) { senhasDasCopias[novo.toString()] = senha; entrada.onRenomeado(novo, "$limpo.pdf") } else copiarParaApp("$limpo.pdf", trocar = true)
        } catch (e: Exception) {
            android.util.Log.e("LeitorPdf", "renomear", e)
            copiarParaApp("$limpo.pdf", trocar = true)
        }
    }
}

/** Põe a senha [nv], ou tira (null). Fora da pasta do app, o resultado é uma cópia e o original não muda. */
internal fun EstadoDoLeitor.mudarSenha(nv: String?) {
    val uri = uri
    escopo.launch {
        val base = nomeAtual.removeSuffix(" (com senha)").removeSuffix(" (sem senha)")
        val nomeCopia = base + (if (nv != null) " (com senha)" else " (sem senha)") + ".pdf"
        val novo = withContext(Dispatchers.IO) { definirSenhaPdf(ctx, Uri.parse(uri), nomeCopia, senha, nv) }
        when {
            novo == null -> aviso("Não foi possível salvar")
            novo.toString() != uri -> {
                if (nv != null) withContext(Dispatchers.IO) { Miniaturas.marcarSenha(ctx, novo.toString()) }
                senhasDasCopias[novo.toString()] = nv
                aviso("Salvo em Documentos/Leitor PDF"); entrada.onSalvou(novo)
            }
            else -> {
                // O cartão da lista não pode depender do tamanho lido do provedor, que pode vir atrasado.
                withContext(Dispatchers.IO) {
                    Miniaturas.esquecer(ctx, uri)
                    if (nv != null) Miniaturas.marcarSenha(ctx, uri)
                }
                aviso(if (nv != null) "Senha definida" else "Senha removida"); senha = nv; recarga++; entrada.onArquivoMudou()
            }
        }
    }
}
