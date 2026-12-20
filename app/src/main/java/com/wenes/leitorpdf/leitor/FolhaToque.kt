package com.wenes.leitorpdf.leitor

import android.content.Intent
import androidx.compose.ui.geometry.Offset
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

// O que um toque na folha faz além de mover: selecionar a palavra segurada, preencher o campo e abrir o link tocado.

internal fun EstadoDoLeitor.selecionarPalavra(onde: Offset) {
    val d = doc ?: return
    val p = folha.naFolha(onde) ?: return
    escopo.launch {
        try {
            selecaoEntre(d, p, p)?.let { selTexto = it }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.e("LeitorPdf", "selecionar", e)
        }
    }
}

/**
 * Toque simples: primeiro um campo de formulário, depois link para outra página ou para um site.
 * Com texto selecionado, o toque só fecha a seleção.
 */
internal fun EstadoDoLeitor.tocarNaFolha(onde: Offset) {
    if (selTexto != null) return
    val d = doc ?: return
    val p = folha.naFolha(onde) ?: return
    escopo.launch {
        try {
            if (!tocarCampo(d, p)) abrirLink(d, p)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.e("LeitorPdf", "toque", e)
        }
    }
}

private suspend fun EstadoDoLeitor.abrirLink(d: androidx.pdf.PdfDocument, p: androidx.pdf.PdfPoint) {
    val links = d.getPageLinks(p.pageNum)
    val interno = links.gotoLinks.firstOrNull { l -> l.bounds.any { it.contains(p.x, p.y) } }
    if (interno != null) {
        folha.irParaPagina(interno.destination.pageNumber)
        return
    }
    val site = links.externalLinks.firstOrNull { l -> l.bounds.any { it.contains(p.x, p.y) } }?.uri ?: return
    if (site.scheme != "http" && site.scheme != "https") return
    try {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, site).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {
    }
}
