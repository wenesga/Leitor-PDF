package com.wenes.leitorpdf.dados

import com.wenes.leitorpdf.Leitor
import com.wenes.leitorpdf.gravar
import com.wenes.leitorpdf.renomear
import com.wenes.leitorpdf.salvar
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.util.Log

// Guardar arquivos em Documentos/Leitor PDF e em Download.

/** Cria um PDF vazio em Documentos/Leitor PDF e devolve o endereço para gravar (nome repetido ganha " (1)"). */
fun criarEmDocumentos(ctx: Context, nome: String): Uri? = try {
    val valores = ContentValues().apply {
        put(MediaStore.Files.FileColumns.DISPLAY_NAME, nome)
        put(MediaStore.Files.FileColumns.MIME_TYPE, "application/pdf")
        put(MediaStore.Files.FileColumns.RELATIVE_PATH, Environment.DIRECTORY_DOCUMENTS + "/Leitor PDF")
    }
    ctx.contentResolver.insert(MediaStore.Files.getContentUri("external"), valores)
} catch (e: Exception) {
    Log.e("LeitorPdf", "criar em documentos", e)
    null
}

/** Copia para a pasta própria do app (Documentos/Leitor PDF). Não exige permissão e o app pode renomear depois. */
fun copiarParaPastaDoApp(ctx: Context, origem: Uri, nome: String): Uri? = try {
    val destino = criarEmDocumentos(ctx, nome)
    if (destino != null && copiarArquivo(ctx, origem, destino)) destino else {
        destino?.let { ctx.contentResolver.delete(it, null, null) }
        null
    }
} catch (e: Exception) {
    Log.e("LeitorPdf", "copiar para pasta do app", e)
    null
}

/** O próprio arquivo já está em Download ou na pasta do Leitor (aí não há o que copiar). */
fun jaNaPastaDestino(ctx: Context, uri: Uri): Boolean {
    val local = descreverLocal(ctx, uri)
    return local == "Download" || local.startsWith("Download/") || local.endsWith("/Leitor PDF")
}

/** Diz se já há em Download um arquivo com o mesmo nome e o mesmo conteúdo. */
fun jaEstaEmDownload(ctx: Context, uri: Uri, nome: String): Boolean = try {
    val colecao = MediaStore.Downloads.EXTERNAL_CONTENT_URI
    ctx.contentResolver.query(
        colecao,
        arrayOf(MediaStore.Downloads._ID),
        "${MediaStore.Downloads.DISPLAY_NAME} = ?",
        arrayOf(nome),
        null,
    )?.use { c ->
        var achou = false
        while (!achou && c.moveToNext()) {
            achou = mesmoConteudo(ctx, uri, ContentUris.withAppendedId(colecao, c.getLong(0)))
        }
        achou
    } ?: false
} catch (e: Exception) {
    Log.e("LeitorPdf", "procurar em Download", e)
    false
}

/** Grava uma cópia do PDF na pasta Download do aparelho (não precisa de permissão no Android 10 ou mais novo). */
fun salvarEmDownload(ctx: Context, uri: Uri, nome: String): Boolean = try {
    val valores = ContentValues().apply {
        put(MediaStore.Downloads.DISPLAY_NAME, nome)
        put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
        put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
    }
    val destino = ctx.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, valores)
    destino != null && copiarArquivo(ctx, uri, destino)
} catch (e: Exception) {
    Log.e("LeitorPdf", "salvar em Download", e)
    false
}
