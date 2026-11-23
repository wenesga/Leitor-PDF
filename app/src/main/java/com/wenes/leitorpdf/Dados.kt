package com.wenes.leitorpdf

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.pdf.annotation.content.getPathInputsFromPath
import org.json.JSONArray
import org.json.JSONObject

data class PdfItem(
    val uri: String,
    val nome: String,
    val tamanho: Long,
    val data: Long,
    val favorito: Boolean = false,
    val abertoEm: Long = 0,
    val pagina: Int = 0,
    val marcadores: List<Int> = emptyList(),
)

data class Config(
    val tema: Int = 0,      // 0 sistema, 1 claro, 2 escuro
    val fundo: Int = 2,     // índice em [fundos]
    val destaque: Int = 1,  // índice em [destaques]
    val ordem: Int = 0,     // 0 nome, 1 data, 2 tamanho
    val noturno: Boolean = false,
    val leitura: Boolean = false,
)

fun List<PdfItem>.paraJson(): String = JSONArray().also { arr ->
    forEach {
        arr.put(
            JSONObject()
                .put("u", it.uri).put("n", it.nome).put("t", it.tamanho).put("d", it.data)
                .put("f", it.favorito).put("a", it.abertoEm).put("p", it.pagina)
                .put("m", JSONArray(it.marcadores)),
        )
    }
}.toString()

fun String?.paraItens(): List<PdfItem> {
    if (isNullOrBlank()) return emptyList()
    return try {
        val arr = JSONArray(this)
        List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            PdfItem(
                uri = o.getString("u"), nome = o.getString("n"), tamanho = o.optLong("t"),
                data = o.optLong("d"), favorito = o.optBoolean("f"), abertoEm = o.optLong("a"),
                pagina = o.optInt("p"),
                marcadores = o.optJSONArray("m")?.let { a -> List(a.length()) { i -> a.getInt(i) } } ?: emptyList(),
            )
        }
    } catch (_: Exception) {
        emptyList()
    }
}

fun List<String>.paraJsonTexto(): String = JSONArray(this).toString()

fun String?.paraTextos(): List<String> {
    if (isNullOrBlank()) return emptyList()
    return try {
        val arr = JSONArray(this)
        List(arr.length()) { arr.getString(it) }
    } catch (_: Exception) {
        emptyList()
    }
}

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
    } catch (_: Exception) {
    }
    return PdfItem(uri.toString(), nome, tam, 0)
}

/** Texto legível do lugar onde o arquivo está (o Android não dá o caminho completo para todos os apps). */
fun descreverLocal(uri: Uri): String {
    try {
        val autoridade = uri.authority ?: return "Desconhecido"
        when {
            autoridade == "com.android.externalstorage.documents" -> {
                val id = DocumentsContract.getDocumentId(uri)
                val volume = id.substringBefore(':')
                val caminho = id.substringAfter(':', "").substringBeforeLast('/', "")
                val raiz = if (volume == "primary") "Armazenamento interno" else "Cartão SD"
                return if (caminho.isEmpty()) raiz else "$raiz/$caminho"
            }
            autoridade == "com.android.providers.downloads.documents" -> return "Downloads"
            autoridade == "com.android.providers.media.documents" -> return "Armazenamento interno (mídia)"
            autoridade.startsWith("com.google.android.apps.docs") -> return "Google Drive"
        }
        return "Recebido de outro app"
    } catch (_: Exception) {
        return "Desconhecido"
    }
}

fun lerModificado(ctx: Context, uri: Uri): Long = try {
    ctx.contentResolver.query(
        uri, arrayOf(DocumentsContract.Document.COLUMN_LAST_MODIFIED), null, null, null,
    )?.use { c -> if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else 0L } ?: 0L
} catch (_: Exception) {
    0L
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

/** Manda o PDF para a impressão do Android (imprimir ou salvar como PDF). */
fun imprimirPdf(ctx: Context, uri: Uri, nome: String) {
    val gerente = ctx.getSystemService(Context.PRINT_SERVICE) as android.print.PrintManager
    gerente.print(
        nome,
        object : android.print.PrintDocumentAdapter() {
            override fun onLayout(
                antigos: android.print.PrintAttributes?,
                novos: android.print.PrintAttributes?,
                cancelamento: android.os.CancellationSignal?,
                retorno: LayoutResultCallback,
                extras: android.os.Bundle?,
            ) {
                if (cancelamento?.isCanceled == true) {
                    retorno.onLayoutCancelled()
                    return
                }
                retorno.onLayoutFinished(
                    android.print.PrintDocumentInfo.Builder(nome)
                        .setContentType(android.print.PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                        .setPageCount(android.print.PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                        .build(),
                    true,
                )
            }

            override fun onWrite(
                paginas: Array<android.print.PageRange>,
                destino: android.os.ParcelFileDescriptor,
                cancelamento: android.os.CancellationSignal?,
                retorno: WriteResultCallback,
            ) {
                try {
                    ctx.contentResolver.openInputStream(uri)?.use { entrada ->
                        java.io.FileOutputStream(destino.fileDescriptor).use { saida -> entrada.copyTo(saida) }
                    }
                    retorno.onWriteFinished(arrayOf(android.print.PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    retorno.onWriteFailed(e.message)
                }
            }
        },
        null,
    )
}

/** Grava uma cópia do PDF na pasta Download do aparelho (não precisa de permissão no Android 10 ou mais novo). */
fun salvarEmDownload(ctx: Context, uri: Uri, nome: String): Boolean = try {
    val valores = android.content.ContentValues().apply {
        put(android.provider.MediaStore.Downloads.DISPLAY_NAME, nome)
        put(android.provider.MediaStore.Downloads.MIME_TYPE, "application/pdf")
        put(android.provider.MediaStore.Downloads.RELATIVE_PATH, android.os.Environment.DIRECTORY_DOWNLOADS)
    }
    val destino = ctx.contentResolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, valores)
    if (destino == null) {
        false
    } else {
        val entrada = ctx.contentResolver.openInputStream(uri)
        val saida = ctx.contentResolver.openOutputStream(destino)
        if (entrada == null || saida == null) {
            entrada?.close()
            saida?.close()
            false
        } else {
            entrada.use { i -> saida.use { o -> i.copyTo(o) } }
            true
        }
    }
} catch (e: Exception) {
    android.util.Log.e("LeitorPdf", "salvar em Download", e)
    false
}

/** Altura do rabinho do balão de comentário, em pontos do PDF. */
private const val RABINHO = 8f

/**
 * Desenha um texto, ou um comentário (balão com rabinho), numa imagem transparente usada só para mostrar
 * na tela enquanto se edita. Devolve a imagem e o tamanho em pontos do PDF (3 pixels por ponto).
 */
fun desenharTexto(texto: String, comentario: Boolean, cor: Int): Triple<android.graphics.Bitmap, Float, Float> {
    val escala = 3f
    val pincel = android.text.TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 12f * escala
        color = if (comentario) 0xFF1A1A1A.toInt() else cor
    }
    val margem = if (comentario) 6f * escala else 0f
    val rabo = if (comentario) RABINHO * escala else 0f
    val layout = android.text.StaticLayout.Builder.obtain(texto, 0, texto.length, pincel, (220f * escala).toInt()).build()
    var largura = 0f
    for (i in 0 until layout.lineCount) largura = maxOf(largura, layout.getLineWidth(i))
    val w = kotlin.math.ceil(largura + 2 * margem).toInt().coerceAtLeast(1)
    val corpo = (layout.height + 2 * margem).toInt().coerceAtLeast(1)
    val imagem = android.graphics.Bitmap.createBitmap(w, corpo + rabo.toInt(), android.graphics.Bitmap.Config.ARGB_8888)
    val tela = android.graphics.Canvas(imagem)
    if (comentario) {
        val enchimento = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            this.color = (cor and 0x00FFFFFF) or (0xA6 shl 24)
        }
        val forma = android.graphics.Path().apply {
            addRoundRect(0f, 0f, w.toFloat(), corpo.toFloat(), 4f * escala, 4f * escala, android.graphics.Path.Direction.CW)
        }
        val rabinho = android.graphics.Path().apply {
            moveTo(8f * escala, corpo.toFloat())
            lineTo(5f * escala, corpo + rabo)
            lineTo(16f * escala, corpo.toFloat())
            close()
        }
        tela.drawPath(forma, enchimento)
        tela.drawPath(rabinho, enchimento)
    }
    tela.translate(margem, margem)
    layout.draw(tela)
    return Triple(imagem, w / escala, (corpo + rabo) / escala)
}

/**
 * Texto ou comentário como traços do PDF (o componente só aceita caminhos nos carimbos, não imagens).
 * As letras viram contornos com um traço da espessura de uma haste, o que as deixa cheias.
 * O comentário é um balão: fundo preenchido com linhas finas, borda e um rabinho embaixo.
 */
@androidx.pdf.ExperimentalPdfApi
fun objetosDeTexto(
    texto: String,
    comentario: Boolean,
    cor: Int,
    esquerda: Float,
    topo: Float,
): List<androidx.pdf.annotation.content.PdfObject> {
    // O contorno é calculado 10 vezes maior e reduzido depois: o conversor de caminhos usa uma tolerância fixa,
    // então assim as curvas das letras ficam bem mais suaves e o espaçamento sai certo.
    val k = 10f
    val pincel = android.text.TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { textSize = 12f * k }
    val margem = if (comentario) 6f else 0f
    val layout = android.text.StaticLayout.Builder.obtain(texto, 0, texto.length, pincel, (220f * k).toInt()).build()
    var largura = 0f
    for (i in 0 until layout.lineCount) largura = maxOf(largura, layout.getLineWidth(i))
    val larguraTotal = kotlin.math.ceil(largura / k + 2 * margem)
    val alturaCorpo = layout.height / k + 2 * margem

    val objetos = mutableListOf<androidx.pdf.annotation.content.PdfObject>()
    if (comentario) {
        // Rabinho do balão: um triângulo cheio, do mesmo amarelo do fundo. Contornos fechados são preenchidos
        // com a cor do traço, então não há borda. O fundo é uma marcação de destaque feita fora daqui.
        val baixo = topo + alturaCorpo
        val rabo = android.graphics.Path().apply {
            moveTo(esquerda + 8f, baixo - 0.5f)
            lineTo(esquerda + 5f, baixo + RABINHO)
            lineTo(esquerda + 16f, baixo - 0.5f)
            close()
        }
        objetos += androidx.pdf.annotation.content.PathPdfObject(
            brushColor = (cor and 0x00FFFFFF) or (0xA6 shl 24), brushWidth = 0.2f, inputs = rabo.getPathInputsFromPath(),
        )
    }
    val caminho = android.graphics.Path()
    for (i in 0 until layout.lineCount) {
        pincel.getTextPath(
            texto, layout.getLineStart(i), layout.getLineEnd(i), 0f, layout.getLineBaseline(i).toFloat(), caminho,
        )
    }
    val origemX = esquerda + margem
    val origemY = topo + margem
    val contorno = caminho.getPathInputsFromPath().map {
        androidx.pdf.annotation.content.PathPdfObject.PathInput(origemX + it.x / k, origemY + it.y / k, it.command)
    }
    objetos += androidx.pdf.annotation.content.PathPdfObject(
        brushColor = if (comentario) 0xFF1A1A1A.toInt() else cor,
        brushWidth = 0.9f,
        inputs = contorno,
    )
    return objetos
}
