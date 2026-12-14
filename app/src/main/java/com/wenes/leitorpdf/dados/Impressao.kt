package com.wenes.leitorpdf.dados

import com.wenes.leitorpdf.salvar
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import java.io.FileOutputStream

// Mandar o PDF para a impressão do Android.

/** Manda o PDF para a impressão do Android (imprimir ou salvar como PDF). */
fun imprimirPdf(ctx: Context, uri: Uri, nome: String) {
    val gerente = ctx.getSystemService(Context.PRINT_SERVICE) as PrintManager
    gerente.print(
        nome,
        object : PrintDocumentAdapter() {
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
                try {
                    ctx.contentResolver.openInputStream(uri)?.use { entrada ->
                        FileOutputStream(destino.fileDescriptor).use { saida -> entrada.copyTo(saida) }
                    }
                    retorno.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    retorno.onWriteFailed(e.message)
                }
            }
        },
        null,
    )
}
