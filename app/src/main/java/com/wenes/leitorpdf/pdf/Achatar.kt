package com.wenes.leitorpdf.pdf

import android.content.Context
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotation
import com.tom_roush.pdfbox.util.Matrix
import java.io.File

// Fixar na página o que fica por cima dela (marcações e campos de formulário).
//
// Serve para a impressão: o Android imprime só o conteúdo da página e deixa as anotações de fora.

/**
 * Grava em [saida] o PDF de [entrada] com as marcações e os campos desenhados na própria página, e sem senha.
 * Falso quando não há o que mudar, ou quando o autor não permite imprimir: aí vale o arquivo como está.
 */
fun achatarParaImprimir(ctx: Context, entrada: File, senha: String?, saida: File): Boolean {
    PDFBoxResourceLoader.init(ctx)
    if (senha == null && !temAnotacoes(entrada)) return false
    PDDocument.load(entrada, senha ?: "").use { doc ->
        if (!doc.currentAccessPermission.canPrint()) return false
        doc.pages.forEach { achatar(doc, it) }
        doc.isAllSecurityToBeRemoved = true
        saida.outputStream().buffered(1 shl 16).use { doc.save(it) }
    }
    return true
}

/** Alguma página tem marcação ou campo. Leitura rápida; em dúvida, sim. */
private fun temAnotacoes(arquivo: File): Boolean = try {
    PdfLeve.abrir(arquivo, null).use { leve ->
        leve.doc.pages.any { p -> p.annotations.any { it.subtype != "Link" && it.subtype != "Popup" } }
    }
} catch (_: Exception) {
    true
}

/** Passa para o conteúdo da página o desenho das anotações que se imprimem, na ordem em que aparecem. */
private fun achatar(doc: PDDocument, pagina: PDPage) {
    val todas = pagina.annotations
    val fixar = todas.filter { seImprime(it) }
    if (fixar.isEmpty()) return
    // O último true isola o que a página já tinha, para o desenho novo não herdar a posição nem a cor dele.
    PDPageContentStream(doc, pagina, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
        fixar.forEach { a ->
            cs.saveGraphicsState()
            cs.transform(encaixe(a))
            cs.drawForm(a.normalAppearanceStream)
            cs.restoreGraphicsState()
        }
    }
    val ficam = todas.filter { it !in fixar }
    if (ficam.isEmpty()) pagina.cosObject.removeItem(COSName.ANNOTS) else pagina.annotations = ficam
}

private fun seImprime(a: PDAnnotation): Boolean {
    if (a.isHidden || !a.isPrinted || a.subtype == "Popup" || a.rectangle == null) return false
    val area = a.normalAppearanceStream?.bBox ?: return false
    return area.width > 0 && area.height > 0
}

/** Leva o desenho da anotação para o lugar dela na página (PDF 32000, 12.5.5). */
private fun encaixe(a: PDAnnotation): Matrix {
    val desenho = a.normalAppearanceStream
    val de = desenho.bBox.transform(desenho.matrix).run {
        android.graphics.RectF().also { computeBounds(it, true) }
    }
    val para = a.rectangle
    val sx = if (de.width() > 0) para.width / de.width() else 1f
    val sy = if (de.height() > 0) para.height / de.height() else 1f
    return Matrix(sx, 0f, 0f, sy, para.lowerLeftX - de.left * sx, para.lowerLeftY - de.top * sy)
}
