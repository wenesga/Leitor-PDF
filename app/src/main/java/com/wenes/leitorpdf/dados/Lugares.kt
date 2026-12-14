package com.wenes.leitorpdf.dados

import com.wenes.leitorpdf.Leitor
import com.wenes.leitorpdf.gravar
import com.wenes.leitorpdf.salvar
import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.MediaStore

// Onde um arquivo está: pasta, nuvem ou cópia do app. E a lista dos PDFs de uma pasta escolhida.

/** Texto legível do lugar onde o arquivo está (o Android não dá o caminho completo para todos os apps). */
fun descreverLocal(ctx: Context, uri: Uri): String {
    try {
        val autoridade = uri.authority ?: return "Desconhecido"
        when {
            autoridade == "com.android.externalstorage.documents" -> {
                // Caminho a partir da raiz do usuário, sem "storage/emulated/0".
                val id = DocumentsContract.getDocumentId(uri)
                val volume = id.substringBefore(':')
                val caminho = id.substringAfter(':', "").substringBeforeLast('/', "")
                val base = if (volume == "primary") "" else "Cartão SD/"
                return (base + caminho).trimEnd('/').ifEmpty { "Raiz" }
            }
            autoridade == "com.android.providers.downloads.documents" -> {
                val id = DocumentsContract.getDocumentId(uri)
                if (id.startsWith("raw:")) {
                    val caminho = id.removePrefix("raw:").substringAfter("/storage/emulated/0/", "Download").substringBeforeLast('/', "")
                    return caminho.ifEmpty { "Download" }
                }
                return "Download"
            }
            // Arquivo criado pelo app ou do índice de arquivos do Android.
            autoridade == MediaStore.AUTHORITY -> pastaNoIndice(ctx, uri)?.let { return it }
            autoridade == "com.android.providers.media.documents" -> return "-"
            autoridade.startsWith("com.google.android.apps.docs") -> return "Google Drive"
        }
        return "Recebido de outro app"
    } catch (_: Exception) {
        return "Desconhecido"
    }
}

/** Caminho de uma pasta escolhida (endereço de árvore), a partir da raiz do usuário. Null quando o provedor não diz. */
fun caminhoPasta(arvore: Uri): String? {
    try {
        val id = DocumentsContract.getTreeDocumentId(arvore)
        return when (arvore.authority) {
            "com.android.externalstorage.documents" -> {
                if (!id.contains(':')) return null
                val base = if (id.substringBefore(':') == "primary") "" else "Cartão SD/"
                (base + id.substringAfter(':')).trimEnd('/').ifEmpty { null }
            }
            "com.android.providers.downloads.documents" -> when {
                id.startsWith("raw:") -> id.removePrefix("raw:").substringAfter("/storage/emulated/0/", "").ifEmpty { null }
                id == "downloads" -> "Download"
                else -> null
            }
            else -> null
        }
    } catch (_: Exception) {
        return null
    }
}

/** Pasta de um arquivo do índice do Android (MediaStore), a partir da raiz do usuário. */
internal fun pastaNoIndice(ctx: Context, uri: Uri): String? = ctx.contentResolver.query(
    uri, arrayOf(MediaStore.MediaColumns.RELATIVE_PATH), null, null, null,
)?.use { c -> if (c.moveToFirst()) c.getString(0)?.trimEnd('/')?.ifEmpty { null } else null }

/** O arquivo já está em Documentos/Leitor PDF: é cópia do app, e salvar pode gravar nele mesmo. */
fun naPastaDoApp(ctx: Context, uri: Uri): Boolean = try {
    when (uri.authority) {
        MediaStore.AUTHORITY -> pastaNoIndice(ctx, uri) == "Documents/Leitor PDF"
        "com.android.externalstorage.documents" ->
            DocumentsContract.getDocumentId(uri).startsWith("primary:Documents/Leitor PDF/")
        else -> false
    }
} catch (_: Exception) {
    false
}

/** Arquivo guardado no aparelho (a nuvem, como o Drive, baixa o arquivo inteiro só para abrir). */
fun ehLocal(ctx: Context, uri: Uri): Boolean {
    val autoridade = uri.authority ?: return true
    return autoridade.startsWith(ctx.packageName) ||
        autoridade in setOf(
            "com.android.externalstorage.documents",
            "com.android.providers.downloads.documents",
            "com.android.providers.media.documents",
            "media",
        )
}

/**
 * Nuvem conhecida (Drive, OneDrive, Dropbox...): abrir o arquivo baixa ele inteiro, então não geramos miniatura dele.
 * Qualquer outro provedor (gerenciador de arquivos, outro app) tem o arquivo no aparelho.
 */
fun ehNuvem(uri: Uri): Boolean {
    val autoridade = uri.authority ?: return false
    return listOf(
        "com.google.android.apps.docs", "com.google.android.apps.photos", "com.dropbox", "com.microsoft",
        "com.box", "com.nextcloud", "com.owncloud", "com.mega", "com.pcloud",
    ).any { autoridade.startsWith(it) }
}

/** Lista os PDFs de uma pasta escolhida pelo usuário, entrando nas subpastas (até 4 níveis). */
fun varrerPasta(ctx: Context, arvore: Uri): List<PdfItem> {
    val saida = mutableListOf<PdfItem>()
    fun varrer(docId: String, nivel: Int) {
        val filhos = DocumentsContract.buildChildDocumentsUriUsingTree(arvore, docId)
        val subpastas = mutableListOf<String>()
        try {
            ctx.contentResolver.query(
                filhos,
                arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE,
                    DocumentsContract.Document.COLUMN_SIZE,
                    DocumentsContract.Document.COLUMN_LAST_MODIFIED,
                ),
                null, null, null,
            )?.use { c ->
                while (c.moveToNext()) {
                    val id = c.getString(0)
                    val nome = c.getString(1) ?: continue
                    val mime = c.getString(2) ?: ""
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        subpastas += id
                    } else if (mime == "application/pdf" || nome.endsWith(".pdf", ignoreCase = true)) {
                        saida += PdfItem(
                            uri = DocumentsContract.buildDocumentUriUsingTree(arvore, id).toString(),
                            nome = nome,
                            tamanho = if (c.isNull(3)) 0 else c.getLong(3),
                            data = if (c.isNull(4)) 0 else c.getLong(4),
                        )
                    }
                }
            }
        } catch (_: Exception) {
        }
        if (nivel < 4) subpastas.forEach { varrer(it, nivel + 1) }
    }
    try {
        varrer(DocumentsContract.getTreeDocumentId(arvore), 0)
    } catch (_: Exception) {
    }
    return saida
}
