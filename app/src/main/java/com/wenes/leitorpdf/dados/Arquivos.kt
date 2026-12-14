package com.wenes.leitorpdf.dados

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Log
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest

// Ler, comparar, copiar, regravar e renomear um arquivo, pelo endereço que o Android dá.

fun lerInfo(ctx: Context, uri: Uri): PdfItem {
    var nome = uri.lastPathSegment?.substringAfterLast('/') ?: "arquivo.pdf"
    var tam = 0L
    try {
        ctx.contentResolver.query(
            uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null,
        )?.use { c ->
            if (c.moveToFirst()) {
                c.getString(0)?.let { nome = it }
                if (!c.isNull(1)) tam = c.getLong(1)
            }
        }
        // Logo depois de gravar, o índice do Android ainda informa zero ou o tamanho antigo: vale o do arquivo.
        if (uri.authority == MediaStore.AUTHORITY) {
            ctx.contentResolver.openFileDescriptor(uri, "r")?.use { if (it.statSize > 0) tam = it.statSize }
        }
    } catch (_: Exception) {
    }
    return PdfItem(uri.toString(), nome, tam, 0)
}

fun lerModificado(ctx: Context, uri: Uri): Long = try {
    ctx.contentResolver.query(
        uri, arrayOf(DocumentsContract.Document.COLUMN_LAST_MODIFIED), null, null, null,
    )?.use { c -> if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else 0L } ?: 0L
} catch (_: Exception) {
    0L
}

/** MD5 do conteúdo, em texto. Com [copia], grava lá o que leu: uma leitura só para as duas coisas. */
internal fun md5De(entrada: InputStream, copia: OutputStream? = null): String {
    val md = MessageDigest.getInstance("MD5")
    val bloco = ByteArray(1 shl 16)
    while (true) {
        val n = entrada.read(bloco)
        if (n < 0) break
        md.update(bloco, 0, n)
        copia?.write(bloco, 0, n)
    }
    return md.digest().joinToString("") { "%02x".format(it) }
}

/** Os dois endereços têm os mesmos bytes? Falso se algum não puder ser lido. */
fun mesmoConteudo(ctx: Context, a: Uri, b: Uri): Boolean = try {
    fun resumo(u: Uri) = ctx.contentResolver.openInputStream(u)?.use { md5De(it) }
    val ra = resumo(a)
    ra != null && ra == resumo(b)
} catch (_: Exception) {
    false
}

/** Copia um arquivo para outro endereço; serve quando não há permissão de escrita no original. */
fun copiarArquivo(ctx: Context, origem: Uri, destino: Uri): Boolean = try {
    val entrada = ctx.contentResolver.openInputStream(origem)
    val saida = ctx.contentResolver.openOutputStream(destino, "wt")
    if (entrada == null || saida == null) {
        entrada?.close()
        saida?.close()
        false
    } else {
        entrada.use { i -> saida.use { o -> i.copyTo(o) } }
        true
    }
} catch (e: Exception) {
    Log.e("LeitorPdf", "copiar", e)
    false
}

/**
 * Escreve [pronto] por cima de [origem]. Falso quando o app não pode escrever nele (WhatsApp, Drive etc.),
 * sem mexer em nada. Se a escrita parar no meio, devolve o conteúdo de antes (guardado em [antes]).
 */
fun regravar(ctx: Context, origem: Uri, pronto: File, antes: File): Boolean {
    // Arquivo recebido de outro app e o guia são cópias internas: gravar neles ninguém veria fora daqui.
    if (origem.authority == ctx.packageName + ".arquivos") return false
    val saida = try {
        // Sem a cópia de antes não há como desfazer: então não mexe.
        ctx.contentResolver.openInputStream(origem)!!.use { i -> antes.outputStream().use { i.copyTo(it) } }
        ctx.contentResolver.openOutputStream(origem, "wt") ?: return false
    } catch (_: Exception) {
        return false
    }
    try {
        saida.use { o -> pronto.inputStream().use { it.copyTo(o) } }
    } catch (e: Exception) {
        ctx.contentResolver.openOutputStream(origem, "wt")?.use { o -> antes.inputStream().use { it.copyTo(o) } }
        throw e
    }
    return true
}

/** Renomeia pelo documento (SAF) ou, se for arquivo do próprio app em Documentos, pelo MediaStore. */
fun renomearArquivo(ctx: Context, uri: Uri, novoNome: String): Uri? =
    if (uri.authority == MediaStore.AUTHORITY) {
        val v = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, novoNome)
        }
        if (ctx.contentResolver.update(uri, v, null, null) > 0) uri else null
    } else {
        DocumentsContract.renameDocument(ctx.contentResolver, uri, novoNome)
    }
