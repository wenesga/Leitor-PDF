package com.wenes.leitorpdf

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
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
    val tema: Int = 1,     // 0 sistema, 1 claro, 2 escuro
    val fundo: Int = 2,     // índice em [fundos]
    val destaque: Int = 5,  // índice em [destaques]
    val ordem: Int = 0,     // 0 nome, 1 data, 2 tamanho
    val noturno: Boolean = false,
    val leitura: Boolean = false,
    val acoes: Int = 0,     // 0 botões, 1 cartões neutros, 2 cartões coloridos (Abrir, Pasta, Escanear)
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
            autoridade == "com.android.providers.media.documents" -> return "-"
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

/** Texto ou comentário colocado na página. Fica só na tela até salvar; [escala] muda o tamanho. */
class Caixa(
    val pagina: Int,
    val x: Float,
    val y: Float,
    val texto: String,
    val comentario: Boolean,
    val cor: Int,
    val escala: Float = 1f,
)

// O texto é medido e desenhado 10 vezes maior e reduzido depois: as letras ficam nítidas em qualquer zoom.
private const val K = 10f

private fun layoutDaCaixa(c: Caixa): Pair<android.text.StaticLayout, android.text.TextPaint> {
    val pincel = android.text.TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 12f * K * c.escala
        color = if (c.comentario) 0xFF1A1A1A.toInt() else c.cor
    }
    val layout = android.text.StaticLayout.Builder.obtain(
        c.texto, 0, c.texto.length, pincel, (220f * K * c.escala).toInt(),
    ).build()
    return layout to pincel
}

private fun larguraDoTexto(l: android.text.StaticLayout): Float {
    var largura = 0f
    for (i in 0 until l.lineCount) largura = maxOf(largura, l.getLineWidth(i))
    return largura
}

/** Largura e altura da caixa, em pontos do PDF (o balão inclui o rabinho). */
fun medirCaixa(c: Caixa): Pair<Float, Float> {
    val (layout, _) = layoutDaCaixa(c)
    val margem = if (c.comentario) 6f * K * c.escala else 0f
    val rabo = if (c.comentario) RABINHO * K * c.escala else 0f
    val w = kotlin.math.ceil(larguraDoTexto(layout) + 2 * margem)
    return (w / K).coerceAtLeast(1f) to ((layout.height + 2 * margem + rabo) / K)
}

/** Desenha a caixa na tela com o canto de cima à esquerda em ([esq], [topo]); [pxPorPonto] é o zoom atual. */
fun desenharCaixa(tela: android.graphics.Canvas, c: Caixa, esq: Float, topo: Float, pxPorPonto: Float) {
    val (layout, _) = layoutDaCaixa(c)
    val e = c.escala
    val margem = if (c.comentario) 6f * K * e else 0f
    val rabo = if (c.comentario) RABINHO * K * e else 0f
    val w = kotlin.math.ceil(larguraDoTexto(layout) + 2 * margem)
    val corpo = layout.height + 2 * margem
    tela.save()
    tela.translate(esq, topo)
    tela.scale(pxPorPonto / K, pxPorPonto / K)
    if (c.comentario) {
        val enchimento = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = (c.cor and 0x00FFFFFF) or (0xA6 shl 24)
        }
        tela.drawRoundRect(0f, 0f, w, corpo, 4f * K * e, 4f * K * e, enchimento)
        val rabinho = android.graphics.Path().apply {
            moveTo(8f * K * e, corpo)
            lineTo(5f * K * e, corpo + rabo)
            lineTo(16f * K * e, corpo)
            close()
        }
        tela.drawPath(rabinho, enchimento)
    }
    tela.translate(margem, margem)
    layout.draw(tela)
    tela.restore()
}


/**
 * Grava as caixas no PDF como texto de verdade (a PdfBox escreve na página, em vetor): nítido em qualquer zoom.
 * [entrada] é o PDF já salvo pelo editor (com marca-texto, sublinhado e riscado); o resultado vai para [saida].
 */
fun gravarCaixas(ctx: Context, entrada: java.io.File, caixas: List<Caixa>, saida: java.io.OutputStream, senha: String? = null) {
    com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(ctx)
    com.tom_roush.pdfbox.pdmodel.PDDocument.load(entrada, senha ?: "").use { doc ->
        val fonte = com.tom_roush.pdfbox.pdmodel.font.PDType1Font.HELVETICA
        caixas.groupBy { it.pagina }.forEach { (n, lista) ->
            val pagina = doc.getPage(n)
            val area = pagina.cropBox
            // Os pontos da caixa contam do canto de cima à esquerda; o PDF conta de baixo.
            fun px(x: Float) = area.lowerLeftX + x
            fun py(y: Float) = area.upperRightY - y
            com.tom_roush.pdfbox.pdmodel.PDPageContentStream(
                doc, pagina, com.tom_roush.pdfbox.pdmodel.PDPageContentStream.AppendMode.APPEND, true, true,
            ).use { cs ->
                lista.forEach { c ->
                    val e = c.escala
                    val (layout, _) = layoutDaCaixa(c)
                    val margem = if (c.comentario) 6f * e else 0f
                    if (c.comentario) {
                        val w = medirCaixa(c).first
                        val corpo = layout.height / K + 2 * margem
                        val gs = com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState()
                        gs.nonStrokingAlphaConstant = 0.65f
                        cs.saveGraphicsState()
                        cs.setGraphicsStateParameters(gs)
                        cs.setNonStrokingColor((c.cor shr 16) and 0xFF, (c.cor shr 8) and 0xFF, c.cor and 0xFF)
                        val r = 4f * e
                        val x0 = px(c.x)
                        val x1 = px(c.x + w)
                        val yTopo = py(c.y)
                        val yBase = py(c.y + corpo)
                        cs.moveTo(x0 + r, yBase)
                        cs.lineTo(x1 - r, yBase)
                        cs.curveTo(x1, yBase, x1, yBase, x1, yBase + r)
                        cs.lineTo(x1, yTopo - r)
                        cs.curveTo(x1, yTopo, x1, yTopo, x1 - r, yTopo)
                        cs.lineTo(x0 + r, yTopo)
                        cs.curveTo(x0, yTopo, x0, yTopo, x0, yTopo - r)
                        cs.lineTo(x0, yBase + r)
                        cs.curveTo(x0, yBase, x0, yBase, x0 + r, yBase)
                        cs.fill()
                        cs.moveTo(px(c.x + 8f * e), yBase + 0.5f)
                        cs.lineTo(px(c.x + 5f * e), py(c.y + corpo + RABINHO * e))
                        cs.lineTo(px(c.x + 16f * e), yBase + 0.5f)
                        cs.closePath()
                        cs.fill()
                        cs.restoreGraphicsState()
                    }
                    val corTexto = if (c.comentario) 0x1A1A1A else c.cor
                    cs.setNonStrokingColor((corTexto shr 16) and 0xFF, (corTexto shr 8) and 0xFF, corTexto and 0xFF)
                    for (i in 0 until layout.lineCount) {
                        val linha = c.texto.substring(layout.getLineStart(i), layout.getLineEnd(i)).trimEnd('\n', '\r')
                        if (linha.isBlank()) continue
                        // A fonte padrão do PDF só tem letras do alfabeto latino: o resto vira "?".
                        val seguro = buildString {
                            linha.forEach { ch ->
                                try { fonte.encode(ch.toString()); append(ch) } catch (_: Exception) { append('?') }
                            }
                        }
                        cs.beginText()
                        cs.setFont(fonte, 12f * e)
                        cs.newLineAtOffset(px(c.x + margem), py(c.y + margem + layout.getLineBaseline(i) / K))
                        cs.showText(seguro)
                        cs.endText()
                    }
                }
            }
        }
        // PDF aberto com senha: regrava protegido com a mesma senha.
        if (senha != null) {
            val politica = com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy(
                senha, senha, com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission(),
            )
            politica.encryptionKeyLength = 128
            politica.isPreferAES = true
            doc.protect(politica)
        }
        doc.save(saida)
    }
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
    android.util.Log.e("LeitorPdf", "copiar", e)
    false
}

/** Copia para a pasta própria do app (Documentos/Leitor PDF). Não exige permissão e o app pode renomear depois. */
fun copiarParaPastaDoApp(ctx: Context, origem: Uri, nome: String): Uri? = try {
    val valores = android.content.ContentValues().apply {
        put(android.provider.MediaStore.Files.FileColumns.DISPLAY_NAME, nome)
        put(android.provider.MediaStore.Files.FileColumns.MIME_TYPE, "application/pdf")
        put(android.provider.MediaStore.Files.FileColumns.RELATIVE_PATH, android.os.Environment.DIRECTORY_DOCUMENTS + "/Leitor PDF")
    }
    val destino = ctx.contentResolver.insert(android.provider.MediaStore.Files.getContentUri("external"), valores)
    if (destino != null && copiarArquivo(ctx, origem, destino)) destino else {
        destino?.let { ctx.contentResolver.delete(it, null, null) }
        null
    }
} catch (e: Exception) {
    android.util.Log.e("LeitorPdf", "copiar para pasta do app", e)
    null
}

/** Renomeia pelo documento (SAF) ou, se for arquivo do próprio app em Documentos, pelo MediaStore. */
fun renomearArquivo(ctx: Context, uri: Uri, novoNome: String): Uri? =
    if (uri.authority == android.provider.MediaStore.AUTHORITY) {
        val v = android.content.ContentValues().apply {
            put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, novoNome)
        }
        if (ctx.contentResolver.update(uri, v, null, null) > 0) uri else null
    } else {
        android.provider.DocumentsContract.renameDocument(ctx.contentResolver, uri, novoNome)
    }


/** Resultado de pôr ou tirar a senha: o endereço final do arquivo, ou nulo se falhou. */
fun definirSenhaPdf(ctx: Context, origem: Uri, nome: String, senhaAtual: String?, novaSenha: String?): Uri? {
    val temp = java.io.File(ctx.cacheDir, "senha.pdf")
    return try {
        com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(ctx)
        val entrada = java.io.File(ctx.cacheDir, "senha-entrada.pdf")
        ctx.contentResolver.openInputStream(origem)?.use { i -> entrada.outputStream().use { o -> i.copyTo(o) } }
            ?: return null
        com.tom_roush.pdfbox.pdmodel.PDDocument.load(entrada, senhaAtual ?: "").use { doc ->
            if (novaSenha != null) {
                val politica = com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy(
                    novaSenha, novaSenha, com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission(),
                )
                politica.encryptionKeyLength = 128
                politica.isPreferAES = true
                doc.protect(politica)
            } else {
                doc.isAllSecurityToBeRemoved = true
            }
            doc.save(temp)
        }
        entrada.delete()
        val gravou = try {
            ctx.contentResolver.openOutputStream(origem, "wt")?.use { o -> temp.inputStream().use { it.copyTo(o) } } != null
        } catch (_: Exception) {
            false
        }
        // Sem permissão de escrita no original: guarda uma cópia em Documentos/Leitor PDF.
        if (gravou) origem else copiarParaPastaDoApp(ctx, Uri.fromFile(temp), nome)
    } catch (e: Exception) {
        android.util.Log.e("LeitorPdf", "senha", e)
        null
    } finally {
        // a cópia para a pasta do app já terminou aqui
        temp.delete()
    }
}
