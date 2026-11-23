package com.wenes.leitorpdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.util.LruCache
import java.io.File
import java.security.MessageDigest

/**
 * Miniatura da primeira página. A chave inclui tamanho e data de modificação,
 * então um arquivo trocado com o mesmo nome gera outra miniatura.
 */
object Miniaturas {
    private const val LARGURA = 420
    private val memoria = LruCache<String, Bitmap>(40)

    fun obter(ctx: Context, uri: String): Bitmap? {
        val u = Uri.parse(uri)
        val tam = lerInfo(ctx, u).tamanho
        val mod = lerModificado(ctx, u)
        val chave = sha(uri + "|" + tam + "|" + mod)
        memoria.get(chave)?.let { return it }
        val pasta = File(ctx.cacheDir, "miniaturas2").apply { mkdirs() }
        val arquivo = File(pasta, "$chave.png")
        if (arquivo.exists()) {
            BitmapFactory.decodeFile(arquivo.path)?.let { memoria.put(chave, it); return it }
        }
        val bmp = renderizar(ctx, u) ?: return null
        try {
            arquivo.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            // Remove miniaturas antigas do mesmo arquivo não é possível pela chave; limita o total.
            limpar(pasta)
        } catch (_: Exception) {
        }
        memoria.put(chave, bmp)
        return bmp
    }

    private fun renderizar(ctx: Context, uri: Uri): Bitmap? = try {
        ctx.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
            PdfRenderer(pfd).use { r ->
                if (r.pageCount == 0) return@use null
                r.openPage(0).use { p ->
                    val alt = (LARGURA * p.height.toFloat() / p.width).toInt().coerceAtLeast(1)
                    val b = Bitmap.createBitmap(LARGURA, alt, Bitmap.Config.ARGB_8888)
                    b.eraseColor(Color.WHITE)
                    p.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    b
                }
            }
        }
    } catch (e: Exception) {
        android.util.Log.e("LeitorPdf", "miniatura", e)
        null
    }

    private fun limpar(pasta: File) {
        val lista = pasta.listFiles() ?: return
        if (lista.size <= 300) return
        lista.sortedBy { it.lastModified() }.take(lista.size - 300).forEach { it.delete() }
    }

    private fun sha(s: String): String =
        MessageDigest.getInstance("SHA-1").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }
}
