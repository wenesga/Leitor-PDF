package com.wenes.leitorpdf.dados

import android.content.Context
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.util.Log
import com.wenes.leitorpdf.pdf.achatarParaImprimir
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.Executors
import kotlinx.coroutines.runBlocking

// Mandar o PDF para a impressão do Android.

/**
 * Manda o PDF para a impressão do Android (imprimir ou salvar como PDF).
 * [copiar] põe num temporário o PDF como está na tela; vai para a impressão com as marcações fixadas na página.
 */
fun imprimirPdf(ctx: Context, nome: String, senha: String?, copiar: suspend (File) -> Unit) {
    val gerente = ctx.getSystemService(Context.PRINT_SERVICE) as PrintManager
    gerente.print(nome, PdfParaImprimir(ctx.applicationContext, nome, senha, copiar), null)
}

private class PdfParaImprimir(
    private val ctx: Context,
    private val nome: String,
    private val senha: String?,
    private val copiar: suspend (File) -> Unit,
) : PrintDocumentAdapter() {
    // Fora da thread principal, um pedido por vez: preparar um arquivo grande demora.
    private val fila = Executors.newSingleThreadExecutor()

    /** Preparado no primeiro pedido e aproveitado nos outros (a pessoa muda o papel, as páginas...). */
    private var pronto: File? = null

    override fun onLayout(
        antigos: PrintAttributes?,
        novos: PrintAttributes?,
        cancelamento: CancellationSignal?,
        retorno: LayoutResultCallback,
        extras: Bundle?,
    ) {
        if (cancelamento?.isCanceled == true) {
            retorno.onLayoutCancelled()
            return
        }
        retorno.onLayoutFinished(
            PrintDocumentInfo.Builder(nome)
                .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                .build(),
            true,
        )
    }

    override fun onWrite(
        paginas: Array<PageRange>,
        destino: ParcelFileDescriptor,
        cancelamento: CancellationSignal?,
        retorno: WriteResultCallback,
    ) {
        fila.execute {
            try {
                val arquivo = pronto ?: preparar().also { pronto = it }
                if (cancelamento?.isCanceled == true) {
                    retorno.onWriteCancelled()
                    return@execute
                }
                arquivo.inputStream().use { i -> FileOutputStream(destino.fileDescriptor).use { i.copyTo(it) } }
                retorno.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
            } catch (e: Throwable) {
                Log.e("LeitorPdf", "imprimir", e)
                retorno.onWriteFailed(e.message)
            }
        }
    }

    override fun onFinish() {
        fila.execute { pronto?.delete() }
        fila.shutdown()
    }

    private fun preparar(): File {
        val copia = File.createTempFile("imprimir", ".pdf", ctx.cacheDir)
        val fixado = File.createTempFile("imprimir", ".pdf", ctx.cacheDir)
        var usado: File? = null
        try {
            runBlocking { copiar(copia) }
            usado = try {
                if (achatarParaImprimir(ctx, copia, senha, fixado)) fixado else copia
            } catch (e: Throwable) {
                // Arquivo que a PdfBox não lê, ou grande demais para a memória: imprime sem as marcações.
                Log.w("LeitorPdf", "imprimir: arquivo como está", e)
                copia
            }
            return usado
        } finally {
            if (usado !== copia) copia.delete()
            if (usado !== fixado) fixado.delete()
        }
    }
}
