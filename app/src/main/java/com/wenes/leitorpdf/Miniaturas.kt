package com.wenes.leitorpdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.util.LruCache
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import java.io.File
import java.security.MessageDigest

/**
 * Miniatura da primeira página. A chave inclui tamanho e data de modificação,
 * então um arquivo trocado com o mesmo nome gera outra miniatura.
 */
object Miniaturas {
    private const val LARGURA = 420
    private val memoria = LruCache<String, Bitmap>(40)
    // Poucas miniaturas ao mesmo tempo: pasta grande abre centenas de cartões de uma vez.
    private val limite = java.util.concurrent.Semaphore(2)

    private fun pastaDe(ctx: Context) = File(ctx.cacheDir, "miniaturas2").apply { mkdirs() }

    private fun chaveDe(ctx: Context, uri: String): String {
        val u = Uri.parse(uri)
        return sha(uri + "|" + lerInfo(ctx, u).tamanho + "|" + lerModificado(ctx, u))
    }

    /** O PDF pediu senha ao gerar a miniatura (fica marcado para mostrar o cadeado). */
    fun protegido(ctx: Context, uri: String): Boolean =
        File(pastaDe(ctx), chaveDe(ctx, uri) + ".senha").exists()
            .also { if (it) comSenha.add(uri) else comSenha.remove(uri) }

    /** Sobe quando o cache é descartado: os cartões refazem miniatura e cadeado. */
    var versao by androidx.compose.runtime.mutableIntStateOf(0)
        private set

    /** Descarta miniatura e marca de senha deste arquivo (senha posta ou tirada), qualquer que seja o tamanho lido. */
    fun esquecer(ctx: Context, uri: String) {
        val chave = chaveDe(ctx, uri)
        File(pastaDe(ctx), "$chave.png").delete()
        File(pastaDe(ctx), "$chave.senha").delete()
        memoria.remove(chave)
        comSenha.remove(uri)
        versao++
    }

    /** Puxar para atualizar: tudo é lido de novo do arquivo. */
    fun esquecerTudo(ctx: Context) {
        pastaDe(ctx).listFiles()?.forEach { it.delete() }
        memoria.evictAll()
        comSenha.clear()
        versao++
    }

    /** O que já se sabe sem consultar o arquivo: o cadeado aparece junto com o cartão. */
    fun lembraSenha(uri: String) = uri in comSenha

    private val comSenha = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    /** Guarda que o arquivo pede senha (quem abriu descobriu antes da miniatura). */
    fun marcarSenha(ctx: Context, uri: String) {
        comSenha.add(uri)
        try { File(pastaDe(ctx), chaveDe(ctx, uri) + ".senha").createNewFile() } catch (_: Exception) {}
    }

    fun obter(ctx: Context, uri: String): Bitmap? {
        val u = Uri.parse(uri)
        // Na nuvem (Drive) abrir o PDF baixa o arquivo inteiro: pede ao próprio provedor a imagem pequena
        // que ele já tem pronta. Fica só na memória; sem ela, o cartão mostra o selo PDF.
        if (!ehLocal(ctx, u)) {
            memoria.get(uri)?.let { return it }
            val img = try {
                limite.acquire()
                try {
                    android.provider.DocumentsContract.getDocumentThumbnail(
                        ctx.contentResolver, u, android.graphics.Point(LARGURA, LARGURA * 4 / 3), null,
                    )
                } finally {
                    limite.release()
                }
            } catch (_: Exception) {
                null
            }
            if (img != null) {
                memoria.put(uri, img)
                return img
            }
            if (ehNuvem(u)) return null
            // Provedor que não dá miniatura e não é nuvem (gerenciador de arquivos, outro app): gera do próprio arquivo.
        }
        val tam = lerInfo(ctx, u).tamanho
        val mod = lerModificado(ctx, u)
        val chave = sha(uri + "|" + tam + "|" + mod)
        memoria.get(chave)?.let { return it }
        val pasta = File(ctx.cacheDir, "miniaturas2").apply { mkdirs() }
        val arquivo = File(pasta, "$chave.png")
        if (arquivo.exists()) {
            BitmapFactory.decodeFile(arquivo.path)?.let { memoria.put(chave, it); return it }
        }
        val bmp = try {
            limite.acquire()
            try { renderizar(ctx, u) } finally { limite.release() }
        } catch (e: SecurityException) {
            // PDF com senha: não há miniatura, e o cartão mostra um cadeado.
            try { File(pasta, "$chave.senha").createNewFile() } catch (_: Exception) {}
            null
        } ?: return null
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
    } catch (e: SecurityException) {
        throw e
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
