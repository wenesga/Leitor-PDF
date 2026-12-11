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
    val cheia: Boolean = true, // cor de destaque cheia ou suave (tonal do Material 3)
    val suavidade: Int = 8, // 0 a 10: quanto o traço à mão é alisado (0 liga os pontos como vieram)
    val somenteCaneta: Boolean = false, // desenhar só com a caneta; o dedo rola e dá zoom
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

/** Os dois endereços têm os mesmos bytes? Falso se algum não puder ser lido. */
fun mesmoConteudo(ctx: Context, a: Uri, b: Uri): Boolean = try {
    fun resumo(u: Uri): ByteArray? = ctx.contentResolver.openInputStream(u)?.use { i ->
        val md = java.security.MessageDigest.getInstance("MD5")
        val buf = ByteArray(65536)
        while (true) {
            val n = i.read(buf)
            if (n < 0) break
            md.update(buf, 0, n)
        }
        md.digest()
    }
    val ra = resumo(a)
    ra != null && ra.contentEquals(resumo(b))
} catch (_: Exception) {
    false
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

/** O próprio arquivo já está em Download ou na pasta do Leitor (aí não há o que copiar). */
fun jaNaPastaDestino(ctx: Context, uri: Uri): Boolean {
    var local = descreverLocal(uri)
    if (uri.authority == android.provider.MediaStore.AUTHORITY) {
        local = try {
            ctx.contentResolver.query(uri, arrayOf(android.provider.MediaStore.MediaColumns.RELATIVE_PATH), null, null, null)
                ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }?.trimEnd('/') ?: local
        } catch (e: Exception) {
            local
        }
    }
    return local == "Download" || local.startsWith("Download/") || local.endsWith("/Leitor PDF")
}

/** Diz se já há em Download um arquivo com o mesmo nome e o mesmo conteúdo. */
fun jaEstaEmDownload(ctx: Context, uri: Uri, nome: String): Boolean = try {
    val colecao = android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI
    ctx.contentResolver.query(
        colecao,
        arrayOf(android.provider.MediaStore.Downloads._ID),
        "${android.provider.MediaStore.Downloads.DISPLAY_NAME} = ?",
        arrayOf(nome),
        null,
    )?.use { c ->
        var achou = false
        while (!achou && c.moveToNext()) {
            achou = mesmoConteudo(ctx, uri, android.content.ContentUris.withAppendedId(colecao, c.getLong(0)))
        }
        achou
    } ?: false
} catch (e: Exception) {
    android.util.Log.e("LeitorPdf", "procurar em Download", e)
    false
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
    /** Largura da caixa em pontos (antes da escala). 0 = automática: quebra em 220 e ajusta ao texto. */
    val larg: Float = 0f,
    /** Tamanho do texto, à parte do tamanho da caixa. */
    val tam: Float = 1f,
    /** Só no comentário: 0 balão, 1 arredondado, 2 reto, 3 nota, 4 só contorno. */
    val estilo: Int = 0,
    val negrito: Boolean = false,
    /** 0 esquerda, 1 centro, 2 direita. */
    val alinhar: Int = 0,
) {
    fun copia(
        x: Float = this.x, y: Float = this.y, texto: String = this.texto, cor: Int = this.cor, escala: Float = this.escala,
        larg: Float = this.larg, tam: Float = this.tam, estilo: Int = this.estilo,
        negrito: Boolean = this.negrito, alinhar: Int = this.alinhar,
    ) = Caixa(pagina, x, y, texto, comentario, cor, escala, larg, tam, estilo, negrito, alinhar)

    /** O texto é medido uma vez por caixa (e não a cada quadro desenhado): sem tremer ao mexer nas alças. */
    val layoutPronto: Pair<android.text.StaticLayout, android.text.TextPaint> by lazy(LazyThreadSafetyMode.NONE) { layoutDaCaixa(this) }
}

private fun margemDe(c: Caixa) = if (c.comentario) 6f else 0f
private fun temRabo(c: Caixa) = c.comentario && c.estilo == 0
private fun raboDe(c: Caixa) = if (temRabo(c)) RABINHO else 0f

/** Raio dos cantos de cada estilo; [corpo] e [w] na mesma unidade de [unidade]. */
private fun raioDe(c: Caixa, corpo: Float, w: Float, unidade: Float): Float = when (c.estilo) {
    2, 3 -> 0f
    else -> 4f * unidade
}

// O texto é medido e desenhado 10 vezes maior e reduzido depois: as letras ficam nítidas em qualquer zoom.
private const val K = 10f

private fun layoutDaCaixa(c: Caixa): Pair<android.text.StaticLayout, android.text.TextPaint> {
    val pincel = android.text.TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 12f * K * c.escala * c.tam
        color = if (c.comentario) 0xFF1A1A1A.toInt() else c.cor
        if (c.negrito) typeface = android.graphics.Typeface.DEFAULT_BOLD
    }
    val alinhamento = when (c.alinhar) {
        1 -> android.text.Layout.Alignment.ALIGN_CENTER
        2 -> android.text.Layout.Alignment.ALIGN_OPPOSITE
        else -> android.text.Layout.Alignment.ALIGN_NORMAL
    }
    fun montar(largura: Int) = android.text.StaticLayout.Builder.obtain(c.texto, 0, c.texto.length, pincel, largura)
        .setAlignment(alinhamento).build()
    if (c.larg > 0f) {
        // Largura escolhida: o texto quebra dentro dela (menos a margem do balão).
        return montar(((c.larg - 2f * margemDe(c)) * K * c.escala).toInt().coerceAtLeast(K.toInt())) to pincel
    }
    // Largura automática: quebra em 220 e depois ajusta à linha mais larga, para o alinhamento valer.
    val primeiro = montar((220f * K * c.escala).toInt())
    return montar(kotlin.math.ceil(larguraDoTexto(primeiro)).toInt().coerceAtLeast(1)) to pincel
}

private fun larguraDoTexto(l: android.text.StaticLayout): Float {
    var largura = 0f
    for (i in 0 until l.lineCount) largura = maxOf(largura, l.getLineWidth(i))
    return largura
}

/** Largura e altura da caixa, em pontos do PDF (o balão inclui o rabinho). */
fun medirCaixa(c: Caixa): Pair<Float, Float> {
    val (layout, _) = c.layoutPronto
    val margem = margemDe(c) * K * c.escala
    val rabo = raboDe(c) * K * c.escala
    val w = if (c.larg > 0f) c.larg * K * c.escala else kotlin.math.ceil(larguraDoTexto(layout) + 2 * margem)
    return (w / K).coerceAtLeast(1f) to ((layout.height + 2 * margem + rabo) / K)
}

/** Desenha a caixa na tela com o canto de cima à esquerda em ([esq], [topo]); [pxPorPonto] é o zoom atual. */
fun desenharCaixa(tela: android.graphics.Canvas, c: Caixa, esq: Float, topo: Float, pxPorPonto: Float) {
    val (layout, _) = c.layoutPronto
    val e = c.escala
    val margem = margemDe(c) * K * e
    val rabo = raboDe(c) * K * e
    val w = if (c.larg > 0f) c.larg * K * e else kotlin.math.ceil(larguraDoTexto(layout) + 2 * margem)
    val corpo = layout.height + 2 * margem
    tela.save()
    tela.translate(esq, topo)
    tela.scale(pxPorPonto / K, pxPorPonto / K)
    if (c.comentario) {
        val enchimento = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = (c.cor and 0x00FFFFFF) or (0xA6 shl 24)
        }
        val raio = raioDe(c, corpo, w, K * e)
        when (c.estilo) {
            3 -> {
                // Nota: canto de cima à direita dobrado.
                val d = 10f * K * e
                val nota = android.graphics.Path().apply {
                    moveTo(0f, 0f); lineTo(w - d, 0f); lineTo(w, d); lineTo(w, corpo); lineTo(0f, corpo); close()
                }
                tela.drawPath(nota, enchimento)
                val dobra = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    val r = (((c.cor shr 16) and 0xFF) * 0.75f).toInt()
                    val g = (((c.cor shr 8) and 0xFF) * 0.75f).toInt()
                    val b = ((c.cor and 0xFF) * 0.75f).toInt()
                    color = (0xD0 shl 24) or (r shl 16) or (g shl 8) or b
                }
                val canto = android.graphics.Path().apply { moveTo(w - d, 0f); lineTo(w - d, d); lineTo(w, d); close() }
                tela.drawPath(canto, dobra)
            }
            4 -> {
                val linha = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    style = android.graphics.Paint.Style.STROKE
                    strokeWidth = 1.5f * K * e
                    color = c.cor or (0xFF shl 24)
                }
                tela.drawRoundRect(0f, 0f, w, corpo, raio, raio, linha)
            }
            else -> tela.drawRoundRect(0f, 0f, w, corpo, raio, raio, enchimento)
        }
        if (temRabo(c)) {
            val rabinho = android.graphics.Path().apply {
                moveTo(8f * K * e, corpo)
                lineTo(5f * K * e, corpo + rabo)
                lineTo(16f * K * e, corpo)
                close()
            }
            tela.drawPath(rabinho, enchimento)
        }
    }
    tela.translate(margem, margem)
    layout.draw(tela)
    tela.restore()
}


/**
 * Grava as caixas no PDF como texto de verdade (a PdfBox escreve na página, em vetor): nítido em qualquer zoom.
 * [entrada] é o PDF já salvo pelo editor (com marca-texto, sublinhado e riscado); o resultado vai para [saida].
 */
fun gravarCaixas(
    ctx: Context, entrada: java.io.File, caixas: List<Caixa>, saida: java.io.OutputStream, senha: String? = null,
    linhas: List<LinhaPdf> = emptyList(),
    tracos: List<TracoPdf> = emptyList(),
) {
    com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(ctx)
    com.tom_roush.pdfbox.pdmodel.PDDocument.load(entrada, senha ?: "").use { doc ->
        val fonte = com.tom_roush.pdfbox.pdmodel.font.PDType1Font.HELVETICA
        (caixas.map { it.pagina } + linhas.map { it.pagina } + tracos.map { it.pagina }).toSortedSet().forEach { n ->
            val lista = caixas.filter { it.pagina == n }
            val retas = linhas.filter { it.pagina == n }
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
                    val (layout, _) = c.layoutPronto
                    val margem = margemDe(c) * e
                    val fonteDaCaixa = if (c.negrito) com.tom_roush.pdfbox.pdmodel.font.PDType1Font.HELVETICA_BOLD else fonte
                    if (c.comentario) {
                        val w = medirCaixa(c).first
                        val corpo = layout.height / K + 2 * margem
                        val gs = com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState()
                        gs.nonStrokingAlphaConstant = 0.65f
                        cs.saveGraphicsState()
                        cs.setGraphicsStateParameters(gs)
                        cs.setNonStrokingColor((c.cor shr 16) and 0xFF, (c.cor shr 8) and 0xFF, c.cor and 0xFF)
                        val r = raioDe(c, corpo, w, e)
                        val x0 = px(c.x)
                        val x1 = px(c.x + w)
                        val yTopo = py(c.y)
                        val yBase = py(c.y + corpo)
                        if (c.estilo == 3) {
                            val d = 10f * e
                            cs.moveTo(x0, yBase)
                            cs.lineTo(x1, yBase)
                            cs.lineTo(x1, yTopo - d)
                            cs.lineTo(x1 - d, yTopo)
                            cs.lineTo(x0, yTopo)
                            cs.closePath()
                            cs.fill()
                            cs.setNonStrokingColor(
                                (((c.cor shr 16) and 0xFF) * 0.75f).toInt(),
                                (((c.cor shr 8) and 0xFF) * 0.75f).toInt(),
                                ((c.cor and 0xFF) * 0.75f).toInt(),
                            )
                            cs.moveTo(x1 - d, yTopo)
                            cs.lineTo(x1 - d, yTopo - d)
                            cs.lineTo(x1, yTopo - d)
                            cs.closePath()
                            cs.fill()
                        } else {
                            cs.moveTo(x0 + r, yBase)
                            cs.lineTo(x1 - r, yBase)
                            cs.curveTo(x1, yBase, x1, yBase, x1, yBase + r)
                            cs.lineTo(x1, yTopo - r)
                            cs.curveTo(x1, yTopo, x1, yTopo, x1 - r, yTopo)
                            cs.lineTo(x0 + r, yTopo)
                            cs.curveTo(x0, yTopo, x0, yTopo, x0, yTopo - r)
                            cs.lineTo(x0, yBase + r)
                            cs.curveTo(x0, yBase, x0, yBase, x0 + r, yBase)
                            if (c.estilo == 4) {
                                cs.setStrokingColor((c.cor shr 16) and 0xFF, (c.cor shr 8) and 0xFF, c.cor and 0xFF)
                                cs.setLineWidth(1.5f * e)
                                cs.closePath()
                                cs.stroke()
                            } else {
                                cs.fill()
                            }
                        }
                        if (temRabo(c)) {
                            cs.moveTo(px(c.x + 8f * e), yBase + 0.5f)
                            cs.lineTo(px(c.x + 5f * e), py(c.y + corpo + RABINHO * e))
                            cs.lineTo(px(c.x + 16f * e), yBase + 0.5f)
                            cs.closePath()
                            cs.fill()
                        }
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
                                try { fonteDaCaixa.encode(ch.toString()); append(ch) } catch (_: Exception) { append('?') }
                            }
                        }
                        cs.beginText()
                        cs.setFont(fonteDaCaixa, 12f * e * c.tam)
                        cs.newLineAtOffset(px(c.x + margem + layout.getLineLeft(i) / K), py(c.y + margem + layout.getLineBaseline(i) / K))
                        cs.showText(seguro)
                        cs.endText()
                    }
                }
                // Desenhos à mão, em vetor. Página girada: os pontos da tela voltam para os eixos do PDF.
                val giro = ((pagina.rotation % 360) + 360) % 360
                tracos.filter { it.pagina == n }.forEach { t ->
                    fun ponto(p: android.graphics.PointF): Pair<Float, Float> = when (giro) {
                        90 -> area.lowerLeftX + p.y to area.lowerLeftY + p.x
                        180 -> area.upperRightX - p.x to area.lowerLeftY + p.y
                        270 -> area.upperRightX - p.y to area.upperRightY - p.x
                        else -> px(p.x) to py(p.y)
                    }
                    cs.saveGraphicsState()
                    if (t.marcador) {
                        val gs = com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState()
                        gs.strokingAlphaConstant = ALFA_MARCADOR
                        gs.blendMode = com.tom_roush.pdfbox.pdmodel.graphics.blend.BlendMode.MULTIPLY
                        cs.setGraphicsStateParameters(gs)
                    }
                    cs.setStrokingColor((t.cor shr 16) and 0xFF, (t.cor shr 8) and 0xFF, t.cor and 0xFF)
                    cs.setLineWidth(t.espessura)
                    cs.setLineCapStyle(1)
                    cs.setLineJoinStyle(1)
                    // A seta é uma figura cheia; os outros traços são linhas.
                    val linha = if (t.seta == 0) t.pontos else t.pontos.let { (a, b) ->
                        contornoSeta(a.x, a.y, b.x, b.y, t.espessura, t.seta == 2)
                    }
                    val (x0, y0) = ponto(linha.first())
                    cs.moveTo(x0, y0)
                    if (linha.size == 1) cs.lineTo(x0 + 0.1f, y0)
                    val alvos = linha.drop(1).map { ponto(it) }
                    if (!t.forma && t.seta == 0 && alvos.size >= 2) {
                        // Traço à mão: curva pelos pontos médios, igual à da tela (quadrática vira cúbica).
                        var cx = x0
                        var cy = y0
                        for (i in 0 until alvos.size - 1) {
                            val (qx, qy) = alvos[i]
                            val mx = (qx + alvos[i + 1].first) / 2f
                            val my = (qy + alvos[i + 1].second) / 2f
                            cs.curveTo(
                                cx + 2f / 3f * (qx - cx), cy + 2f / 3f * (qy - cy),
                                mx + 2f / 3f * (qx - mx), my + 2f / 3f * (qy - my), mx, my,
                            )
                            cx = mx
                            cy = my
                        }
                        alvos.last().let { (x, y) -> cs.lineTo(x, y) }
                    } else {
                        alvos.forEach { (x, y) -> cs.lineTo(x, y) }
                    }
                    if (t.seta == 0) {
                        cs.stroke()
                    } else {
                        cs.setNonStrokingColor((t.cor shr 16) and 0xFF, (t.cor shr 8) and 0xFF, t.cor and 0xFF)
                        cs.closePath()
                        cs.fill()
                    }
                    cs.restoreGraphicsState()
                }
                // Riscado e sublinhado: linha vetorial na altura medida pela linha de base do texto.
                retas.forEach { r ->
                    cs.setStrokingColor((r.cor shr 16) and 0xFF, (r.cor shr 8) and 0xFF, r.cor and 0xFF)
                    cs.setLineWidth(r.espessura)
                    cs.moveTo(px(r.x1), py(r.y))
                    cs.lineTo(px(r.x2), py(r.y))
                    cs.stroke()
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

/** Uma linha do sumário (índice) do PDF: título, página (começa em 0) e nível de recuo. */
data class EntradaSumario(val titulo: String, val pagina: Int, val nivel: Int)

/** Lê o sumário do PDF (capítulos). Lista vazia se o arquivo não tiver. */
fun lerSumario(ctx: Context, uri: Uri, senha: String?): List<EntradaSumario> {
    val temp = java.io.File(ctx.cacheDir, "sumario-${System.nanoTime()}.pdf")
    return try {
        com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(ctx)
        ctx.contentResolver.openInputStream(uri)?.use { i -> temp.outputStream().use { o -> i.copyTo(o) } }
            ?: return emptyList()
        com.tom_roush.pdfbox.pdmodel.PDDocument.load(temp, senha ?: "").use { doc ->
            val raiz = doc.documentCatalog.documentOutline ?: return emptyList()
            val saida = mutableListOf<EntradaSumario>()
            fun pagina(item: com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem): Int {
                return try {
                    var destino = item.destination
                    if (destino == null) {
                        val acao = item.action
                        if (acao is com.tom_roush.pdfbox.pdmodel.interactive.action.PDActionGoTo) destino = acao.destination
                    }
                    if (destino is com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.destination.PDNamedDestination) {
                        destino = doc.documentCatalog.findNamedDestinationPage(destino)
                    }
                    (destino as? com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageDestination)
                        ?.retrievePageNumber() ?: -1
                } catch (_: Exception) {
                    -1
                }
            }
            fun percorrer(pai: com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineNode, nivel: Int) {
                var item = pai.firstChild
                while (item != null && saida.size < 2000) {
                    val p = pagina(item)
                    val titulo = item.title?.trim().orEmpty()
                    if (p >= 0 && titulo.isNotEmpty()) saida += EntradaSumario(titulo, p, nivel)
                    if (nivel < 5) percorrer(item, nivel + 1)
                    item = item.nextSibling
                }
            }
            percorrer(raiz, 0)
            saida
        }
    } catch (e: Exception) {
        android.util.Log.e("LeitorPdf", "sumário", e)
        emptyList()
    } finally {
        temp.delete()
    }
}

/** Cria um PDF vazio em Documentos/Leitor PDF e devolve o endereço para gravar (nome repetido ganha " (1)"). */
fun criarEmDocumentos(ctx: Context, nome: String): Uri? = try {
    val valores = android.content.ContentValues().apply {
        put(android.provider.MediaStore.Files.FileColumns.DISPLAY_NAME, nome)
        put(android.provider.MediaStore.Files.FileColumns.MIME_TYPE, "application/pdf")
        put(android.provider.MediaStore.Files.FileColumns.RELATIVE_PATH, android.os.Environment.DIRECTORY_DOCUMENTS + "/Leitor PDF")
    }
    ctx.contentResolver.insert(android.provider.MediaStore.Files.getContentUri("external"), valores)
} catch (e: Exception) {
    android.util.Log.e("LeitorPdf", "criar em documentos", e)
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

/** Linha reta no PDF (riscado ou sublinhado), em pontos da página contados do canto de cima à esquerda. */
class LinhaPdf(val pagina: Int, val x1: Float, val x2: Float, val y: Float, val espessura: Float, val cor: Int)

/** Desenho à mão livre: pontos e espessura em pontos da página, contados do canto de cima à esquerda. */
class TracoPdf(
    val pagina: Int,
    val pontos: List<android.graphics.PointF>,
    val espessura: Float,
    val cor: Int,
    /** Marcador: transparente, deixa ler o que está embaixo. */
    val marcador: Boolean,
    /** Forma (reta, retângulo etc.): pode ser arrastada depois de feita. */
    val forma: Boolean = false,
    /** 0 sem seta, 1 seta para um lado, 2 para os dois. Os pontos são as duas pontas, como na reta. */
    val seta: Int = 0,
) {
    fun movido(dx: Float, dy: Float) =
        TracoPdf(pagina, pontos.map { android.graphics.PointF(it.x + dx, it.y + dy) }, espessura, cor, marcador, forma, seta)

    /** O mesmo desenho com outra grossura e outra cor. */
    fun comEstilo(espessura: Float, cor: Int) = TracoPdf(pagina, pontos, espessura, cor, marcador, forma, seta)

    val ehReta get() = forma && pontos.size == 2

    /** Onde se puxa para mudar o tamanho: as duas pontas da reta, ou o canto de baixo à direita das outras formas. */
    fun alcas(): List<android.graphics.PointF> =
        if (ehReta) pontos else listOf(android.graphics.PointF(pontos.maxOf { it.x }, pontos.maxOf { it.y }))

    /** A forma com a alça levada até (x, y). */
    fun esticado(alca: Int, x: Float, y: Float): TracoPdf {
        val novos = if (ehReta) {
            val fixo = pontos[1 - alca]
            val solto = retaExata(fixo.x, fixo.y, x, y)
            if (alca == 0) listOf(solto, fixo) else listOf(fixo, solto)
        } else {
            val x0 = pontos.minOf { it.x }
            val y0 = pontos.minOf { it.y }
            val larg = maxOf(pontos.maxOf { it.x } - x0, 0.1f)
            val alt = maxOf(pontos.maxOf { it.y } - y0, 0.1f)
            val canto = cantoExato(x0, y0, maxOf(x, x0 + 8f), maxOf(y, y0 + 8f))
            val sx = (canto.x - x0) / larg
            val sy = (canto.y - y0) / alt
            pontos.map { android.graphics.PointF(x0 + (it.x - x0) * sx, y0 + (it.y - y0) * sy) }
        }
        return TracoPdf(pagina, novos, espessura, cor, marcador, forma, seta)
    }

    /** Verdadeiro se o ponto está dentro do retângulo que envolve o traço. */
    fun envolve(x: Float, y: Float): Boolean =
        x >= pontos.minOf { it.x } - 8f && x <= pontos.maxOf { it.x } + 8f &&
            y >= pontos.minOf { it.y } - 8f && y <= pontos.maxOf { it.y } + 8f

    /** Verdadeiro se o ponto está em cima do traço (e não só dentro da área em volta dele). */
    fun toca(x: Float, y: Float): Boolean {
        val folga = maxOf(espessura / 2f, 8f)
        return pontos.indices.any { i ->
            val a = pontos[i]
            val b = pontos.getOrElse(i + 1) { a }
            val dx = b.x - a.x
            val dy = b.y - a.y
            val tam = dx * dx + dy * dy
            val t = if (tam == 0f) 0f else (((x - a.x) * dx + (y - a.y) * dy) / tam).coerceIn(0f, 1f)
            val px = x - (a.x + t * dx)
            val py = y - (a.y + t * dy)
            px * px + py * py <= folga * folga
        }
    }
}

/** Ponta da reta: livre, mas encaixa na horizontal, na vertical ou nos 45 graus quando falta pouco (até 6 graus). */
fun retaExata(x1: Float, y1: Float, x2: Float, y2: Float): android.graphics.PointF {
    val dx = x2 - x1
    val dy = y2 - y1
    val ax = kotlin.math.abs(dx)
    val ay = kotlin.math.abs(dy)
    return when {
        ay <= ax * 0.105f -> android.graphics.PointF(x2, y1)
        ax <= ay * 0.105f -> android.graphics.PointF(x1, y2)
        // tangente de 39 e de 51 graus
        ay >= ax * 0.81f && ay <= ax * 1.235f -> {
            val lado = (ax + ay) / 2f
            android.graphics.PointF(x1 + kotlin.math.sign(dx) * lado, y1 + kotlin.math.sign(dy) * lado)
        }
        else -> android.graphics.PointF(x2, y2)
    }
}

/** Canto da forma: livre, mas encaixa em lados iguais (quadrado e círculo) quando a diagonal está perto dos 45 graus. */
fun cantoExato(x1: Float, y1: Float, x2: Float, y2: Float): android.graphics.PointF {
    val dx = x2 - x1
    val dy = y2 - y1
    val ax = kotlin.math.abs(dx)
    val ay = kotlin.math.abs(dy)
    if (ay < ax * 0.81f || ay > ax * 1.235f) return android.graphics.PointF(x2, y2)
    val lado = (ax + ay) / 2f
    return android.graphics.PointF(x1 + kotlin.math.sign(dx) * lado, y1 + kotlin.math.sign(dy) * lado)
}

/**
 * Contorno cheio da seta entre (x1, y1) e (x2, y2), para a grossura w: começa fina e engrossa até a cabeça.
 * Com [dupla], é fina no meio e tem cabeça nas duas pontas.
 */
fun contornoSeta(x1: Float, y1: Float, x2: Float, y2: Float, w: Float, dupla: Boolean): List<android.graphics.PointF> {
    val tam = maxOf(kotlin.math.hypot(x2 - x1, y2 - y1), 0.1f)
    val ux = (x2 - x1) / tam
    val uy = (y2 - y1) / tam
    val cabeca = minOf(w * 6f, tam * if (dupla) 0.3f else 0.45f)
    val aba = cabeca * 0.6f
    val haste = cabeca * 0.24f
    val fina = minOf(w * if (dupla) 0.5f else 0.25f, haste)
    // d: distância ao longo da seta; l: afastamento para o lado.
    fun p(d: Float, l: Float) = android.graphics.PointF(x1 + ux * d - uy * l, y1 + uy * d + ux * l)
    val b = tam - cabeca
    val ponta = listOf(p(b, haste), p(b, aba), p(tam, 0f), p(b, -aba), p(b, -haste))
    return if (!dupla) {
        listOf(p(0f, fina)) + ponta + p(0f, -fina)
    } else {
        listOf(p(0f, 0f), p(cabeca, aba), p(cabeca, haste), p(tam / 2f, fina)) + ponta +
            listOf(p(tam / 2f, -fina), p(cabeca, -haste), p(cabeca, -aba))
    }
}

/** Contorno de um balão de fala dentro da área entre os dois cantos, com o rabo embaixo à esquerda. */
fun contornoBalao(x1: Float, y1: Float, x2: Float, y2: Float): List<android.graphics.PointF> {
    val e = minOf(x1, x2)
    val d = maxOf(x1, x2)
    val c = minOf(y1, y2)
    val rabo = maxOf(y1, y2)
    val larg = d - e
    val base = c + (rabo - c) * 0.76f
    val r = minOf(larg, base - c) * 0.25f
    fun canto(cx: Float, cy: Float, inicio: Int) = (0..8).map {
        val a = Math.toRadians(inicio + it * 90.0 / 8)
        android.graphics.PointF(cx + r * kotlin.math.cos(a).toFloat(), cy + r * kotlin.math.sin(a).toFloat())
    }
    val contorno = canto(e + r, c + r, 180) + canto(d - r, c + r, 270) + canto(d - r, base - r, 0) +
        android.graphics.PointF(e + larg * 0.45f, base) + android.graphics.PointF(e + larg * 0.16f, rabo) +
        android.graphics.PointF(e + larg * 0.25f, base) + canto(e + r, base - r, 90)
    return contorno + contorno.first()
}

/** Transparência do marcador, na tela e no PDF. */
const val ALFA_MARCADOR = 0.45f

/** Uma letra do texto da página: onde começa e termina, a linha de base e o tamanho da fonte. */
class Glifo(val x: Float, val x2: Float, val base: Float, val tam: Float)

/**
 * Mede o texto do PDF com a PdfBox: dá a linha de base e o tamanho da fonte de cada letra.
 * É assim que o riscado cai no meio das letras e o sublinhado logo abaixo, qualquer que seja a palavra.
 */
class Medidor(private val ctx: Context, private val uri: Uri, private val senha: String?) {
    private var doc: com.tom_roush.pdfbox.pdmodel.PDDocument? = null
    private var arquivo: java.io.File? = null
    private val paginas = HashMap<Int, List<Glifo>>()

    @Synchronized
    fun glifos(pagina: Int): List<Glifo> = paginas.getOrPut(pagina) {
        try {
            val d = doc ?: abrir().also { doc = it }
            val lista = ArrayList<Glifo>()
            val leitor = object : com.tom_roush.pdfbox.text.PDFTextStripper() {
                override fun writeString(text: String?, textPositions: MutableList<com.tom_roush.pdfbox.text.TextPosition>?) {
                    textPositions?.forEach {
                        lista += Glifo(it.xDirAdj, it.xDirAdj + it.widthDirAdj, it.yDirAdj, it.fontSizeInPt)
                    }
                }
            }
            leitor.startPage = pagina + 1
            leitor.endPage = pagina + 1
            leitor.getText(d)
            lista
        } catch (e: Exception) {
            android.util.Log.e("LeitorPdf", "medir texto", e)
            emptyList()
        }
    }

    private fun abrir(): com.tom_roush.pdfbox.pdmodel.PDDocument {
        com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(ctx)
        val f = java.io.File(ctx.cacheDir, "medir-${System.nanoTime()}.pdf")
        ctx.contentResolver.openInputStream(uri)!!.use { i -> f.outputStream().use { o -> i.copyTo(o) } }
        arquivo = f
        return com.tom_roush.pdfbox.pdmodel.PDDocument.load(f, senha ?: "")
    }

    @Synchronized
    fun fechar() {
        try { doc?.close() } catch (_: Exception) {}
        arquivo?.delete()
        doc = null
        arquivo = null
    }

    /**
     * Acha as letras dentro de [r] (a seleção de uma linha, em pontos do topo) e devolve a linha de base,
     * o tamanho da fonte e onde o trecho começa e termina. Null se não achar nada (página escaneada).
     */
    fun medir(pagina: Int, r: android.graphics.RectF): FaixaMedida? {
        val topo = minOf(r.top, r.bottom)
        val baixo = maxOf(r.top, r.bottom)
        val dentro = glifos(pagina).filter { g ->
            val meio = (g.x + g.x2) / 2f
            meio >= r.left && meio <= r.right && g.base >= topo && g.base <= baixo + 0.5f * g.tam
        }
        if (dentro.isEmpty()) return null
        // Vários tamanhos na mesma seleção: vale a linha de base com mais letras.
        val grupo = dentro.groupBy { Math.round(it.base * 2f) }.maxByOrNull { it.value.size }!!.value
        val tam = grupo.map { it.tam }.sorted()[grupo.size / 2]
        val base = grupo.map { it.base }.sorted()[grupo.size / 2]
        return FaixaMedida(grupo.minOf { it.x }, grupo.maxOf { it.x2 }, base, tam)
    }
}

class FaixaMedida(val x1: Float, val x2: Float, val base: Float, val tam: Float)

/**
 * Escreve [pronto] por cima de [origem]. Falso quando o app não pode escrever nele (WhatsApp, Drive etc.),
 * sem mexer em nada. Se a escrita parar no meio, devolve o conteúdo de antes (guardado em [antes]).
 */
fun regravar(ctx: Context, origem: Uri, pronto: java.io.File, antes: java.io.File): Boolean {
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
