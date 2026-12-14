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
        // Logo depois de gravar, o índice do Android ainda informa zero ou o tamanho antigo: vale o do arquivo.
        if (uri.authority == android.provider.MediaStore.AUTHORITY) {
            ctx.contentResolver.openFileDescriptor(uri, "r")?.use { if (it.statSize > 0) tam = it.statSize }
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
            autoridade == android.provider.MediaStore.AUTHORITY -> pastaNoIndice(ctx, uri)?.let { return it }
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
private fun pastaNoIndice(ctx: Context, uri: Uri): String? = ctx.contentResolver.query(
    uri, arrayOf(android.provider.MediaStore.MediaColumns.RELATIVE_PATH), null, null, null,
)?.use { c -> if (c.moveToFirst()) c.getString(0)?.trimEnd('/')?.ifEmpty { null } else null }

/** O arquivo já está em Documentos/Leitor PDF: é cópia do app, e salvar pode gravar nele mesmo. */
fun naPastaDoApp(ctx: Context, uri: Uri): Boolean = try {
    when (uri.authority) {
        android.provider.MediaStore.AUTHORITY -> pastaNoIndice(ctx, uri) == "Documents/Leitor PDF"
        "com.android.externalstorage.documents" ->
            DocumentsContract.getDocumentId(uri).startsWith("primary:Documents/Leitor PDF/")
        else -> false
    }
} catch (_: Exception) {
    false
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
    val local = descreverLocal(ctx, uri)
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


/** Uma marcação como ela vai para o arquivo. Só um dos campos vem preenchido. */
class ItemMarca(
    val caixa: Caixa? = null,
    val linhas: List<LinhaPdf> = emptyList(),
    val traco: TracoPdf? = null,
    val destaque: MarcaTexto? = null,
)

/** Marca-texto: blocos em pontos da página, contados do canto de cima à esquerda. */
class MarcaTexto(val pagina: Int, val formas: List<android.graphics.RectF>, val cor: Int)

/** Nome da anotação em que cada marcação guarda os seus dados, para poder ser editada depois. */
private const val CHAVE = "LeitorPdf"

/** Tamanho que o arquivo tinha antes de as marcações serem acrescentadas no fim: cortar ali devolve o original. */
private const val CHAVE_ANTES = "LeitorPdfAntes"

/**
 * Grava cada marcação como um carimbo (anotação Stamp) com o desenho em vetor: nítido em qualquer zoom,
 * visível no visor e, por guardar os dados, editável de novo. [entrada] não tem as marcações de [itens].
 */
fun gravarMarcas(ctx: Context, entrada: java.io.File, itens: List<ItemMarca>, saida: java.io.File, senha: String? = null) {
    com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(ctx)
    if (senha == null) {
        try {
            if (acrescentarMarcas(entrada, itens, saida)) return
        } catch (e: Exception) {
            android.util.Log.w("LeitorPdf", "acrescentar marcas: grava tudo", e)
        }
    }
    com.tom_roush.pdfbox.pdmodel.PDDocument.load(entrada, senha ?: "").use { doc ->
        itens.forEach { carimbar(doc, it) }
        protegerDeNovo(doc, senha)
        saida.outputStream().buffered(1 shl 16).use { doc.save(it) }
    }
}

/**
 * Só acrescenta no fim do arquivo as páginas marcadas e os carimbos: regravar tudo é lento em arquivo grande, e assim
 * a parte assinada digitalmente continua intacta. Falso quando o arquivo não permite (aí grava tudo de novo).
 */
private fun acrescentarMarcas(entrada: java.io.File, itens: List<ItemMarca>, saida: java.io.File): Boolean {
    val annots = com.tom_roush.pdfbox.cos.COSName.ANNOTS
    fun marcasEm(doc: com.tom_roush.pdfbox.pdmodel.PDDocument) =
        (0 until doc.numberOfPages).sumOf { n -> doc.getPage(n).annotations.count { it.cosObject.getString(CHAVE) != null } }
    val total: Int
    PdfLeve.abrir(entrada, null).use { leve ->
        val doc = leve.doc
        if (!indiceConfiavel(entrada, doc)) return false
        val paginas = itens.mapNotNull { carimbar(doc, it) }.toSet()
        paginas.forEach { p ->
            // Lista de anotações nova: a antiga pode ser um objeto à parte, que não seria regravado.
            val antiga = p.getDictionaryObject(annots) as com.tom_roush.pdfbox.cos.COSArray
            val nova = com.tom_roush.pdfbox.cos.COSArray()
            for (i in 0 until antiga.size()) {
                nova.add(antiga.get(i))
                val a = antiga.getObject(i) as? com.tom_roush.pdfbox.cos.COSDictionary ?: continue
                if (a.getString(CHAVE) != null && !a.containsKey(CHAVE_ANTES)) a.setLong(CHAVE_ANTES, entrada.length())
            }
            p.setItem(annots, nova)
            leve.completar(p)
        }
        total = marcasEm(doc)
        saida.outputStream().buffered(1 shl 16).use { doc.saveIncremental(it, paginas) }
    }
    // Confere o arquivo pronto: todas as marcações têm que estar nele.
    return PdfLeve.abrir(saida, null).use { marcasEm(it.doc) == total }
}

/**
 * O índice de objetos está onde o fim do arquivo diz. Em PDF com defeito a PdfBox conserta o índice só na memória,
 * e acrescentar em cima do índice errado estragaria o arquivo: aí grava tudo de novo.
 */
private fun indiceConfiavel(arquivo: java.io.File, doc: com.tom_roush.pdfbox.pdmodel.PDDocument): Boolean = try {
    java.io.RandomAccessFile(arquivo, "r").use { f ->
        fun ler(pos: Long, n: Int): String {
            f.seek(pos)
            val b = ByteArray(minOf(n.toLong(), f.length() - pos).toInt())
            f.readFully(b)
            return String(b, Charsets.ISO_8859_1)
        }
        val fim = ler(maxOf(0L, f.length() - 1024), 1024)
        val inicio = Regex("startxref\\s+(\\d+)").findAll(fim).lastOrNull()?.groupValues?.get(1)?.toLong()
        inicio != null && inicio > 0 && inicio == doc.document.startXref && ler(0, 5) == "%PDF-" &&
            Regex("^\\s*(xref|\\d+\\s+\\d+\\s+obj)").containsMatchIn(ler(inicio, 40))
    }
} catch (_: Exception) {
    false
}

/** A marcação guardada na anotação, ou null se ela não é do app. */
private fun marcaDe(a: com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotation, n: Int): ItemMarca? =
    a.cosObject.getString(CHAVE)?.let { runCatching { itemDoJson(n, org.json.JSONObject(it)) }.getOrNull() }

private fun marcasDaPagina(pagina: com.tom_roush.pdfbox.pdmodel.PDPage, n: Int): List<ItemMarca> =
    pagina.annotations.mapNotNull { marcaDe(it, n) }

/**
 * Tira do PDF as marcações feitas pelo app, para voltarem a ser editáveis: o resto vai para [saida].
 * Null quando não há nenhuma (e [saida] não é criada).
 */
fun separarMarcas(ctx: Context, entrada: java.io.File, senha: String?, saida: java.io.File): List<ItemMarca>? {
    // Procura rápida pelo nome antes de abrir com a PdfBox, que é lenta em arquivo grande.
    if (!entrada.inputStream().use { temMarcas(it) }) return null
    com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(ctx)
    if (senha == null) {
        try {
            cortarMarcas(entrada, saida)?.let { return it }
        } catch (e: Exception) {
            android.util.Log.w("LeitorPdf", "cortar marcas: lê tudo", e)
        }
    }
    com.tom_roush.pdfbox.pdmodel.PDDocument.load(entrada, senha ?: "").use { doc ->
        val itens = ArrayList<ItemMarca>()
        for (n in 0 until doc.numberOfPages) {
            val pagina = doc.getPage(n)
            val todas = pagina.annotations
            val ficam = todas.filter { a ->
                val item = marcaDe(a, n)
                if (item != null) itens.add(item)
                item == null
            }
            if (ficam.size != todas.size) pagina.annotations = ficam
        }
        if (itens.isEmpty()) return null
        protegerDeNovo(doc, senha)
        doc.save(saida)
        return itens
    }
}

/**
 * Quando o fim do arquivo é só o que [acrescentarMarcas] pôs, basta cortar: volta o arquivo de antes, sem ler tudo.
 * Null se não der para ter certeza (marcação de versão antiga, outro programa mexeu depois).
 */
private fun cortarMarcas(entrada: java.io.File, saida: java.io.File): List<ItemMarca>? {
    val itens = ArrayList<ItemMarca>()
    val antes = HashSet<Long>()
    PdfLeve.abrir(entrada, null).use { leve ->
        for (n in 0 until leve.doc.numberOfPages) for (a in leve.doc.getPage(n).annotations) {
            itens += marcaDe(a, n) ?: continue
            antes += a.cosObject.getLong(CHAVE_ANTES, -1L)
        }
    }
    val corte = antes.singleOrNull() ?: return null
    if (corte <= 0 || corte >= entrada.length()) return null
    java.io.RandomAccessFile(entrada, "r").use { f ->
        fun ler(de: Long, ate: Long): String {
            val b = ByteArray((ate - de).toInt())
            f.seek(de)
            f.readFully(b)
            return String(b, Charsets.ISO_8859_1)
        }
        val inicio = Regex("startxref\\s+(\\d+)")
        // O pedaço do fim tem que ser uma gravação só, feita em cima do arquivo que termina no corte.
        val fim = ler(corte, entrada.length())
        val anterior = inicio.findAll(ler(maxOf(0L, corte - 1024), corte)).lastOrNull()?.groupValues?.get(1) ?: return null
        val citado = Regex("/Prev\\s+(\\d+)").findAll(fim).map { it.groupValues[1] }.toSet()
        if (inicio.findAll(fim).count() != 1 || citado != setOf(anterior)) return null
    }
    entrada.inputStream().use { i ->
        saida.outputStream().use { o ->
            val bloco = ByteArray(1 shl 16)
            var falta = corte
            while (falta > 0) {
                val n = i.read(bloco, 0, minOf(falta, bloco.size.toLong()).toInt())
                if (n < 0) throw java.io.EOFException()
                o.write(bloco, 0, n)
                falta -= n
            }
        }
    }
    return itens
}

/** O arquivo tem alguma marcação feita pelo app. */
fun temMarcas(entrada: java.io.InputStream): Boolean {
    val bloco = ByteArray(1 shl 16)
    var resto = ""
    while (true) {
        val n = entrada.read(bloco)
        if (n < 0) return false
        val junto = resto + String(bloco, 0, n, Charsets.ISO_8859_1)
        if (junto.contains("/$CHAVE")) return true
        resto = junto.takeLast(CHAVE.length)
    }
}

private fun protegerDeNovo(doc: com.tom_roush.pdfbox.pdmodel.PDDocument, senha: String?) {
    // PDF aberto com senha: regrava protegido com a mesma senha.
    if (senha == null) return
    val politica = com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy(
        senha, senha, com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission(),
    )
    politica.encryptionKeyLength = 128
    politica.isPreferAES = true
    doc.protect(politica)
}

/** A seta é uma figura cheia; os outros traços são linhas. */
private fun linhaDoTraco(t: TracoPdf): List<android.graphics.PointF> =
    when {
        ehSetaTracejada(t.seta) -> partesDaTracejada(t.curva(), t.espessura, t.seta).first
        !t.cheia -> t.curva()
        t.curvavel -> contornoSetaCurva(t.curva(), t.espessura, t.seta == 4)
        else -> contornoSeta(t.pontos[0].x, t.pontos[0].y, t.pontos[1].x, t.pontos[1].y, t.espessura, t.seta)
    }

/** Põe a marcação na página e devolve a página mudada (null quando não há o que pôr). */
private fun carimbar(doc: com.tom_roush.pdfbox.pdmodel.PDDocument, item: ItemMarca): com.tom_roush.pdfbox.cos.COSDictionary? {
    val n = item.caixa?.pagina ?: item.linhas.firstOrNull()?.pagina ?: item.traco?.pagina ?: item.destaque?.pagina ?: return null
    val pagina = doc.getPage(n)
    val area = pagina.cropBox
    // Os pontos da caixa contam do canto de cima à esquerda; o PDF conta de baixo.
    fun px(x: Float) = area.lowerLeftX + x
    fun py(y: Float) = area.upperRightY - y
    // Página girada: os pontos da tela voltam para os eixos do PDF.
    val giro = ((pagina.rotation % 360) + 360) % 360
    fun ponto(x: Float, y: Float): Pair<Float, Float> = when (giro) {
        90 -> area.lowerLeftX + y to area.lowerLeftY + x
        180 -> area.upperRightX - x to area.lowerLeftY + y
        270 -> area.upperRightX - y to area.upperRightY - x
        else -> px(x) to py(y)
    }
    fun ponto(p: android.graphics.PointF) = ponto(p.x, p.y)

    // Área que o carimbo ocupa na página.
    var esq = Float.MAX_VALUE
    var baixo = Float.MAX_VALUE
    var dir = -Float.MAX_VALUE
    var cima = -Float.MAX_VALUE
    fun caber(p: Pair<Float, Float>, folga: Float) {
        esq = minOf(esq, p.first - folga); dir = maxOf(dir, p.first + folga)
        baixo = minOf(baixo, p.second - folga); cima = maxOf(cima, p.second + folga)
    }
    item.caixa?.let { c ->
        val (w, h) = medirCaixa(c)
        caber(ponto(c.x, c.y), 4f)
        caber(ponto(c.x + w, c.y + h), 4f)
    }
    item.linhas.forEach { caber(ponto(it.x1, it.y), it.espessura); caber(ponto(it.x2, it.y2), it.espessura) }
    item.traco?.let { t ->
        linhaDoTraco(t).forEach { caber(ponto(it), t.espessura + 1f) }
        if (t.escrito.isNotEmpty()) {
            val (ax, ay) = ponto(t.pontos.first())
            val (bx, by) = ponto(t.pontos.last())
            val largura = t.escrito.length * LETRA_DA_COTA * 0.7f
            caber((ax + bx) / 2f to (ay + by) / 2f, largura / 2f + t.folgaDoTexto + LETRA_DA_COTA)
        }
        if (ehSetaTracejada(t.seta)) partesDaTracejada(t.curva(), t.espessura, t.seta).second.flatten().forEach { caber(ponto(it), 1f) }
    }
    item.destaque?.formas?.forEach { caber(ponto(it.left, it.top), 0f); caber(ponto(it.right, it.bottom), 0f) }
    if (esq > dir) return null
    val retangulo = com.tom_roush.pdfbox.pdmodel.common.PDRectangle(esq, baixo, dir - esq, cima - baixo)

    val aparencia = com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAppearanceStream(doc)
    aparencia.resources = com.tom_roush.pdfbox.pdmodel.PDResources()
    aparencia.bBox = retangulo
    com.tom_roush.pdfbox.pdmodel.PDPageContentStream(doc, aparencia).use { cs ->
        item.caixa?.let { c ->
            cs.saveGraphicsState()
            // A caixa é desenhada em pé; na página girada, o desenho inteiro gira para ficar em pé na tela.
            when (giro) {
                90 -> cs.transform(com.tom_roush.pdfbox.util.Matrix(0f, 1f, -1f, 0f, area.lowerLeftX + area.upperRightY, area.lowerLeftY - area.lowerLeftX))
                180 -> cs.transform(com.tom_roush.pdfbox.util.Matrix(-1f, 0f, 0f, -1f, area.upperRightX + area.lowerLeftX, area.lowerLeftY + area.upperRightY))
                270 -> cs.transform(com.tom_roush.pdfbox.util.Matrix(0f, -1f, 1f, 0f, area.upperRightX - area.upperRightY, area.upperRightY + area.lowerLeftX))
            }
            val fonte = com.tom_roush.pdfbox.pdmodel.font.PDType1Font.HELVETICA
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
            cs.restoreGraphicsState()
        }
        item.traco?.let { t ->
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
    if (t.seta == TRACEJADA || ehSetaTracejada(t.seta)) cs.setLineDashPattern(floatArrayOf(t.espessura * TRACO_CHEIO, t.espessura * TRACO_VAO), 0f)
    val linha = linhaDoTraco(t)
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
    if (!t.cheia) {
        cs.stroke()
        // As cabeças da seta tracejada são cheias.
        if (ehSetaTracejada(t.seta)) {
            cs.setNonStrokingColor((t.cor shr 16) and 0xFF, (t.cor shr 8) and 0xFF, t.cor and 0xFF)
            partesDaTracejada(t.curva(), t.espessura, t.seta).second.forEach { cabeca ->
                val ponta = cabeca.map { ponto(it) }
                cs.moveTo(ponta[0].first, ponta[0].second)
                ponta.drop(1).forEach { (x, y) -> cs.lineTo(x, y) }
                cs.closePath()
                cs.fill()
            }
        }
    } else {
        cs.setNonStrokingColor((t.cor shr 16) and 0xFF, (t.cor shr 8) and 0xFF, t.cor and 0xFF)
        cs.closePath()
        cs.fill()
    }
    if (t.escrito.isNotEmpty()) {
        val letra = com.tom_roush.pdfbox.pdmodel.font.PDType1Font.HELVETICA
        // A fonte padrão do PDF só tem letras do alfabeto latino: o resto vira "?".
        val seguro = buildString {
            t.escrito.forEach { ch -> try { letra.encode(ch.toString()); append(ch) } catch (_: Exception) { append('?') } }
        }
        // O texto nunca fica de cabeça para baixo (na página como aparece, mesmo girada).
        val (pa, pb) = t.pontos.first() to t.pontos.last()
        val inverte = pb.x < pa.x || (pb.x == pa.x && pb.y > pa.y)
        val (ax, ay) = ponto(if (inverte) pb else pa)
        val (bx, by) = ponto(if (inverte) pa else pb)
        val angulo = kotlin.math.atan2(by - ay, bx - ax).toDouble()
        val cos = kotlin.math.cos(angulo).toFloat()
        val sen = kotlin.math.sin(angulo).toFloat()
        val meia = letra.getStringWidth(seguro) / 2000f * LETRA_DA_COTA
        cs.setNonStrokingColor((t.cor shr 16) and 0xFF, (t.cor shr 8) and 0xFF, t.cor and 0xFF)
        cs.beginText()
        cs.setFont(letra, LETRA_DA_COTA)
        cs.setTextMatrix(
            com.tom_roush.pdfbox.util.Matrix.getRotateInstance(
                angulo, (ax + bx) / 2f - sen * t.folgaDoTexto - cos * meia, (ay + by) / 2f + cos * t.folgaDoTexto - sen * meia,
            ),
        )
        cs.showText(seguro)
        cs.endText()
    }
    cs.restoreGraphicsState()
        }
        // Riscado e sublinhado: linha vetorial na altura medida pela linha de base do texto.
        item.linhas.forEach { r ->
            cs.setStrokingColor((r.cor shr 16) and 0xFF, (r.cor shr 8) and 0xFF, r.cor and 0xFF)
            cs.setLineWidth(r.espessura)
            val (x0, y0) = ponto(r.x1, r.y)
            val (x1, y1) = ponto(r.x2, r.y2)
            cs.moveTo(x0, y0)
            cs.lineTo(x1, y1)
            cs.stroke()
        }
        item.destaque?.let { d ->
            val gs = com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState()
            gs.nonStrokingAlphaConstant = (d.cor ushr 24) / 255f
            gs.blendMode = com.tom_roush.pdfbox.pdmodel.graphics.blend.BlendMode.MULTIPLY
            cs.setGraphicsStateParameters(gs)
            cs.setNonStrokingColor((d.cor shr 16) and 0xFF, (d.cor shr 8) and 0xFF, d.cor and 0xFF)
            d.formas.forEach { r ->
                val (ax, ay) = ponto(r.left, r.top)
                val (bx, by) = ponto(r.right, r.bottom)
                cs.addRect(minOf(ax, bx), minOf(ay, by), kotlin.math.abs(bx - ax), kotlin.math.abs(by - ay))
            }
            cs.fill()
        }
    }

    val carimbo = com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationRubberStamp()
    carimbo.rectangle = retangulo
    carimbo.appearance = com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAppearanceDictionary().apply { setNormalAppearance(aparencia) }
    carimbo.isPrinted = true
    carimbo.page = pagina
    carimbo.cosObject.setString(CHAVE, jsonDoItem(item).toString())
    pagina.annotations = pagina.annotations.apply { add(carimbo) }
    return pagina.cosObject
}

private fun numeros(v: List<Float>) = org.json.JSONArray().also { a -> v.forEach { a.put(it.toDouble()) } }
private fun org.json.JSONArray.numeros() = List(length()) { getDouble(it).toFloat() }

private fun jsonDoItem(item: ItemMarca): org.json.JSONObject {
    val o = org.json.JSONObject()
    item.caixa?.let { c ->
        o.put("t", "c").put("x", c.x.toDouble()).put("y", c.y.toDouble()).put("s", c.texto).put("co", c.comentario)
            .put("cor", c.cor).put("e", c.escala.toDouble()).put("l", c.larg.toDouble()).put("tam", c.tam.toDouble())
            .put("est", c.estilo).put("neg", c.negrito).put("al", c.alinhar)
    }
    if (item.linhas.isNotEmpty()) {
        o.put("t", "l").put("v", numeros(item.linhas.flatMap { listOf(it.x1, it.x2, it.y, it.espessura) })).put("cor", item.linhas[0].cor)
            .put("y2", numeros(item.linhas.map { it.y2 }))
    }
    item.traco?.let { t ->
        o.put("t", "t").put("v", numeros(t.pontos.flatMap { listOf(it.x, it.y) })).put("esp", t.espessura.toDouble())
            .put("cor", t.cor).put("m", t.marcador).put("f", t.forma).put("seta", t.seta).put("txt", t.rotulo)
    }
    item.destaque?.let { d ->
        o.put("t", "d").put("v", numeros(d.formas.flatMap { listOf(it.left, it.top, it.right, it.bottom) })).put("cor", d.cor)
    }
    return o
}

/** [pagina] é a página onde a anotação está agora (outro app pode ter mudado a ordem). */
private fun itemDoJson(pagina: Int, o: org.json.JSONObject): ItemMarca = when (o.getString("t")) {
    "c" -> ItemMarca(
        caixa = Caixa(
            pagina, o.getDouble("x").toFloat(), o.getDouble("y").toFloat(), o.getString("s"), o.getBoolean("co"), o.getInt("cor"),
            o.getDouble("e").toFloat(), o.getDouble("l").toFloat(), o.getDouble("tam").toFloat(), o.getInt("est"),
            o.getBoolean("neg"), o.getInt("al"),
        ),
    )
    "l" -> {
        val y2 = o.optJSONArray("y2")?.numeros()
        ItemMarca(
            linhas = o.getJSONArray("v").numeros().chunked(4).mapIndexed { i, v ->
                LinhaPdf(pagina, v[0], v[1], v[2], v[3], o.getInt("cor"), y2?.getOrNull(i) ?: v[2])
            },
        )
    }
    "t" -> ItemMarca(
        traco = TracoPdf(
            pagina, o.getJSONArray("v").numeros().chunked(2).map { android.graphics.PointF(it[0], it[1]) },
            o.getDouble("esp").toFloat(), o.getInt("cor"), o.getBoolean("m"), o.getBoolean("f"), o.getInt("seta"), o.optString("txt"),
        ),
    )
    else -> ItemMarca(destaque = MarcaTexto(pagina, o.getJSONArray("v").numeros().chunked(4).map { android.graphics.RectF(it[0], it[1], it[2], it[3]) }, o.getInt("cor")))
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

/** Campo de formulário com fundo próprio, em pontos da página como ela aparece na tela. */
class CampoCheio(val pagina: Int, val area: android.graphics.RectF)

/** O que se lê do arquivo depois de aberto: capítulos, marcações já salvas e os campos que as cobrem. */
class Conteudo(
    val sumario: List<EntradaSumario> = emptyList(),
    val marcas: List<ItemMarca> = emptyList(),
    val campos: List<CampoCheio> = emptyList(),
)

/** Campos de formulário com cor de fundo na página [n]: o visor os desenha por cima das marcações salvas. */
private fun camposCheios(pagina: com.tom_roush.pdfbox.pdmodel.PDPage, n: Int): List<CampoCheio> {
    val area = pagina.cropBox
    return pagina.annotations.mapNotNull { a ->
        val fundo = (a as? com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationWidget)
            ?.appearanceCharacteristics?.background
        val r = a.rectangle
        if (fundo == null || fundo.components.isEmpty() || r == null || a.isHidden) return@mapNotNull null
        // O contrário de `ponto` em [carimbar]: dos eixos do PDF para a página como aparece na tela.
        fun naTela(x: Float, y: Float) = when (((pagina.rotation % 360) + 360) % 360) {
            90 -> y - area.lowerLeftY to x - area.lowerLeftX
            180 -> area.upperRightX - x to y - area.lowerLeftY
            270 -> area.upperRightY - y to area.upperRightX - x
            else -> x - area.lowerLeftX to area.upperRightY - y
        }
        val (x1, y1) = naTela(r.lowerLeftX, r.lowerLeftY)
        val (x2, y2) = naTela(r.upperRightX, r.upperRightY)
        CampoCheio(n, android.graphics.RectF(minOf(x1, x2), minOf(y1, y2), maxOf(x1, x2), maxOf(y1, y2)))
    }
}

/** Sumários já lidos, pelo conteúdo do arquivo (MD5): montar de novo exige abrir o PDF inteiro. */
private fun arquivoDoSumario(ctx: Context, md5: String) = java.io.File(ctx.cacheDir, "sumarios/$md5.json")

private fun sumarioGuardado(ctx: Context, md5: String): List<EntradaSumario>? = try {
    val arquivo = arquivoDoSumario(ctx, md5)
    if (!arquivo.exists()) null else {
        val a = org.json.JSONArray(arquivo.readText())
        arquivo.setLastModified(System.currentTimeMillis())
        List(a.length()) { i -> a.getJSONArray(i).let { EntradaSumario(it.getString(0), it.getInt(1), it.getInt(2)) } }
    }
} catch (_: Exception) {
    null
}

private fun guardarSumario(ctx: Context, md5: String, sumario: List<EntradaSumario>) {
    try {
        val arquivo = arquivoDoSumario(ctx, md5)
        val pasta = arquivo.parentFile!!.apply { mkdirs() }
        val a = org.json.JSONArray()
        sumario.forEach { a.put(org.json.JSONArray().put(it.titulo).put(it.pagina).put(it.nivel)) }
        arquivo.writeText(a.toString())
        val todos = pasta.listFiles().orEmpty()
        if (todos.size > 200) todos.sortedBy { it.lastModified() }.take(todos.size - 200).forEach { it.delete() }
    } catch (e: Exception) {
        android.util.Log.e("LeitorPdf", "guardar sumário", e)
    }
}

/** Marcar o PDF não muda os capítulos: o sumário do arquivo novo já fica guardado. */
fun guardarSumarioDe(ctx: Context, arquivo: java.io.File, sumario: List<EntradaSumario>) {
    val md = java.security.MessageDigest.getInstance("MD5")
    java.security.DigestInputStream(arquivo.inputStream(), md).use { i ->
        val bloco = ByteArray(1 shl 16)
        while (i.read(bloco) >= 0) Unit
    }
    guardarSumario(ctx, emTexto(md), sumario)
}

private fun emTexto(md: java.security.MessageDigest) = md.digest().joinToString("") { "%02x".format(it) }

/**
 * Lê de uma vez só o sumário (capítulos) e as marcações salvas que ficam atrás de campos de formulário.
 * [aoSumario] recebe antes o sumário que já estava guardado.
 */
fun lerConteudo(ctx: Context, uri: Uri, senha: String?, aoSumario: (List<EntradaSumario>) -> Unit): Conteudo {
    val inicio = android.os.SystemClock.elapsedRealtime()
    fun tempo(etapa: String) = android.util.Log.i("LeitorPdf", "sumário: $etapa ${android.os.SystemClock.elapsedRealtime() - inicio} ms")
    val temp = java.io.File(ctx.cacheDir, "sumario-${System.nanoTime()}.pdf")
    return try {
        com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(ctx)
        val md = java.security.MessageDigest.getInstance("MD5")
        ctx.contentResolver.openInputStream(uri)?.use { i ->
            java.security.DigestOutputStream(temp.outputStream(), md).use { o -> i.copyTo(o, 1 shl 16) }
        } ?: return Conteudo()
        val md5 = emTexto(md)
        val marcado = temp.inputStream().use { temMarcas(it) }
        // PDF com senha: os títulos não ficam guardados fora dele.
        val guardado = if (senha == null) sumarioGuardado(ctx, md5) else null
        if (guardado != null) {
            tempo("guardado")
            if (!marcado) return Conteudo(guardado)
            aoSumario(guardado)
        }
        PdfLeve.abrir(temp, senha).use { leve ->
            val doc = leve.doc
            val marcas = mutableListOf<ItemMarca>()
            val campos = mutableListOf<CampoCheio>()
            if (marcado) for (n in 0 until doc.numberOfPages) {
                val pagina = doc.getPage(n)
                val daPagina = marcasDaPagina(pagina, n)
                if (daPagina.isEmpty()) continue
                val cheios = camposCheios(pagina, n)
                if (cheios.isEmpty()) continue
                marcas += daPagina
                campos += cheios
            }
            if (guardado != null) return Conteudo(guardado, marcas, campos)
            tempo("aberto")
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
            doc.documentCatalog.documentOutline?.let { percorrer(it, 0) }
            tempo("lido")
            if (senha == null) guardarSumario(ctx, md5, saida)
            Conteudo(saida, marcas, campos)
        }
    } catch (e: Exception) {
        android.util.Log.e("LeitorPdf", "sumário", e)
        Conteudo()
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

/** PDF de uma folha A4 em branco, para escrever e desenhar, em Documentos/Leitor PDF. */
fun criarPdfEmBranco(ctx: Context, nome: String): Uri? {
    val novo = criarEmDocumentos(ctx, "$nome.pdf") ?: return null
    return try {
        com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(ctx)
        com.tom_roush.pdfbox.pdmodel.PDDocument().use { d ->
            d.addPage(com.tom_roush.pdfbox.pdmodel.PDPage(com.tom_roush.pdfbox.pdmodel.common.PDRectangle.A4))
            (ctx.contentResolver.openOutputStream(novo, "wt") ?: throw IllegalStateException("sem acesso ao destino")).use { d.save(it) }
        }
        novo
    } catch (e: Exception) {
        android.util.Log.e("LeitorPdf", "pdf em branco", e)
        ctx.contentResolver.delete(novo, null, null)
        null
    }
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
        // Fora da pasta do app o original não é alterado: a mudança vai para uma cópia, com o nome recebido.
        val gravou = naPastaDoApp(ctx, origem) && try {
            ctx.contentResolver.openOutputStream(origem, "wt")?.use { o -> temp.inputStream().use { it.copyTo(o) } } != null
        } catch (_: Exception) {
            false
        }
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
class LinhaPdf(
    val pagina: Int, val x1: Float, val x2: Float, val y: Float, val espessura: Float, val cor: Int,
    /** Diferente de [y] só no texto que aparece deitado (página girada). */
    val y2: Float = y,
)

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
    /**
     * 0 sem seta. Nas setas, os pontos são as duas pontas, como na reta: 1 e 2 engrossam até a cabeça (um lado, dois),
     * 3 e 4 são iguais do começo ao fim (um lado, dois), 5 é a de cota. 6 é o arco: três pontos (ponta, meio, ponta).
     * 7 é a linha tracejada, 8 e 9 são as setas tracejadas. 3, 4, 8 e 9 têm quatro pontos: as duas pontas e dois no meio da linha, que curvam a seta.
     */
    val seta: Int = 0,
    /** Texto escrito no lugar da medida da cota; vazio mostra a medida em centímetros. */
    val rotulo: String = "",
) {
    fun movido(dx: Float, dy: Float) =
        TracoPdf(pagina, pontos.map { android.graphics.PointF(it.x + dx, it.y + dy) }, espessura, cor, marcador, forma, seta, rotulo)

    /** A medida da cota na folha (o PDF usa 72 pontos por polegada). */
    val medida get() = String.format(
        java.util.Locale.forLanguageTag("pt-BR"), "%.1f cm",
        kotlin.math.hypot(pontos.last().x - pontos.first().x, pontos.last().y - pontos.first().y) * 2.54f / 72f,
    )

    /** O que aparece escrito na cota; nas outras formas, nada. */
    val escrito get() = if (seta != COTA) "" else rotulo.ifBlank { medida }

    /** Distância, em pontos, da linha até a base do texto da cota. */
    val folgaDoTexto get() = espessura * 2.25f + 3f

    fun comRotulo(texto: String) = TracoPdf(pagina, pontos, espessura, cor, marcador, forma, seta, texto)

    /** O mesmo desenho com outra grossura e outra cor. */
    fun comEstilo(espessura: Float, cor: Int) = TracoPdf(pagina, pontos, espessura, cor, marcador, forma, seta, rotulo)

    val ehReta get() = forma && pontos.size == 2

    /** Figura preenchida (as setas); o resto é linha. */
    val cheia get() = seta in 1..5

    /** Seta de haste igual, que curva pelos dois pontos do meio. */
    val curvavel get() = (seta == 3 || seta == 4 || ehSetaTracejada(seta)) && pontos.size == 4

    /** A seta curvável ainda reta: os pontos do meio nos terços. */
    val semCurva get() = curvavel && tercos(pontos[0], pontos[3]).let { r ->
        (1..2).all { kotlin.math.hypot(r[it].x - pontos[it].x, r[it].y - pontos[it].y) < 0.5f }
    }

    /** Os pontos por onde a linha passa: no arco e na seta curvável, a curva; nos outros, os próprios pontos. */
    fun curva(): List<android.graphics.PointF> = when {
        seta == ARCO -> pontosDoArco(pontos[0], pontos[1], pontos[2])
        curvavel -> pontosDaCurva(pontos[0], pontos[1], pontos[2], pontos[3])
        else -> pontos
    }

    /** Onde se puxa para mudar o tamanho: as duas pontas da reta, ou o canto de baixo à direita das outras formas. */
    fun alcas(): List<android.graphics.PointF> =
        if (ehReta || curvavel || seta == ARCO) pontos else listOf(android.graphics.PointF(pontos.maxOf { it.x }, pontos.maxOf { it.y }))

    /** Pontos onde outra forma pode encaixar: pontas da reta, cantos do quadrado, extremos do círculo. */
    fun imas(): List<android.graphics.PointF> {
        if (!forma) return emptyList()
        if (ehReta) return pontos
        if (seta == ARCO || curvavel) return listOf(pontos.first(), pontos.last())
        val x0 = pontos.minOf { it.x }
        val y0 = pontos.minOf { it.y }
        val x1 = pontos.maxOf { it.x }
        val y1 = pontos.maxOf { it.y }
        // O quadrado tem poucos vértices; o círculo (e o balão) tem muitos.
        return if (pontos.size <= 5) {
            listOf(x0 to y0, x1 to y0, x1 to y1, x0 to y1).map { android.graphics.PointF(it.first, it.second) }
        } else {
            val mx = (x0 + x1) / 2f
            val my = (y0 + y1) / 2f
            listOf(mx to y0, x1 to my, mx to y1, x0 to my).map { android.graphics.PointF(it.first, it.second) }
        }
    }

    /** A forma com a alça levada até (x, y). [preso]: o ponto já encaixou em outra forma e não se ajusta mais. */
    fun esticado(alca: Int, x: Float, y: Float, preso: Boolean = false): TracoPdf {
        val novos = if (curvavel) {
            if (alca == 1 || alca == 2) {
                // Perto do lugar de reta, volta a ficar reto.
                val reto = tercos(pontos[0], pontos[3])[alca]
                val novo = if (kotlin.math.hypot(x - reto.x, y - reto.y) < 4f) reto else android.graphics.PointF(x, y)
                pontos.mapIndexed { i, q -> if (i == alca) novo else q }
            } else {
                val outra = pontos[3 - alca]
                val novo = if (semCurva && !preso) retaExata(outra.x, outra.y, x, y) else android.graphics.PointF(x, y)
                // Puxando uma ponta, os pontos do meio acompanham em parte: a curva mantém o jeito.
                val dx = novo.x - pontos[alca].x
                val dy = novo.y - pontos[alca].y
                pontos.mapIndexed { i, q ->
                    val parte = (if (alca == 0) 3 - i else i) / 3f
                    android.graphics.PointF(q.x + dx * parte, q.y + dy * parte)
                }
            }
        } else if (seta == ARCO) {
            val novo = android.graphics.PointF(x, y)
            // Puxando uma ponta, o meio anda metade: o arco mantém o jeito.
            val dx = (x - pontos[alca].x) / 2f
            val dy = (y - pontos[alca].y) / 2f
            pontos.mapIndexed { i, q ->
                if (i == alca) novo else if (i == 1) android.graphics.PointF(q.x + dx, q.y + dy) else q
            }
        } else if (ehReta) {
            val fixo = pontos[1 - alca]
            val solto = if (preso) android.graphics.PointF(x, y) else retaExata(fixo.x, fixo.y, x, y)
            if (alca == 0) listOf(solto, fixo) else listOf(fixo, solto)
        } else {
            val x0 = pontos.minOf { it.x }
            val y0 = pontos.minOf { it.y }
            val larg = maxOf(pontos.maxOf { it.x } - x0, 0.1f)
            val alt = maxOf(pontos.maxOf { it.y } - y0, 0.1f)
            if (!forma) {
                // Traço à mão: cresce e diminui por igual, sem deformar a letra ou o desenho.
                val diagonal = larg * larg + alt * alt
                val e = maxOf(((x - x0) * larg + (y - y0) * alt) / diagonal, 8f / kotlin.math.sqrt(diagonal))
                return TracoPdf(
                    pagina, pontos.map { android.graphics.PointF(x0 + (it.x - x0) * e, y0 + (it.y - y0) * e) },
                    espessura, cor, marcador, forma, seta, rotulo,
                )
            }
            val canto = cantoExato(x0, y0, maxOf(x, x0 + 8f), maxOf(y, y0 + 8f))
            val sx = (canto.x - x0) / larg
            val sy = (canto.y - y0) / alt
            pontos.map { android.graphics.PointF(x0 + (it.x - x0) * sx, y0 + (it.y - y0) * sy) }
        }
        return TracoPdf(pagina, novos, espessura, cor, marcador, forma, seta, rotulo)
    }

    /** Verdadeiro se o ponto está dentro do retângulo que envolve o traço. */
    fun envolve(x: Float, y: Float): Boolean {
        val q = curva()
        return x >= q.minOf { it.x } - 8f && x <= q.maxOf { it.x } + 8f && y >= q.minOf { it.y } - 8f && y <= q.maxOf { it.y } + 8f
    }

    /** Verdadeiro se o ponto está em cima do traço (e não só dentro da área em volta dele). */
    fun toca(x: Float, y: Float): Boolean {
        val folga = maxOf(espessura / 2f, 8f)
        val linha = curva()
        return linha.indices.any { i ->
            val a = linha[i]
            val b = linha.getOrElse(i + 1) { a }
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

/** Valor de [TracoPdf.seta] para o arco. */
const val ARCO = 6

/** Valor de [TracoPdf.seta] para a linha tracejada. Traço e vão são múltiplos da grossura (as pontas redondas somam uma). */
const val COTA = 5
/** Tamanho da letra do texto da cota, em pontos da página. */
const val LETRA_DA_COTA = 12f
const val TRACEJADA = 7
const val SETA_TRACEJADA = 8
const val SETA_TRACEJADA_DUPLA = 9

fun ehSetaTracejada(seta: Int) = seta == SETA_TRACEJADA || seta == SETA_TRACEJADA_DUPLA
const val TRACO_CHEIO = 2f
const val TRACO_VAO = 3f

/** A curva que sai de [a], passa por [m] no meio e chega em [b]. */
fun pontosDoArco(a: android.graphics.PointF, m: android.graphics.PointF, b: android.graphics.PointF): List<android.graphics.PointF> {
    val cx = 2f * m.x - (a.x + b.x) / 2f
    val cy = 2f * m.y - (a.y + b.y) / 2f
    return (0..48).map {
        val t = it / 48f
        val u = 1f - t
        android.graphics.PointF(u * u * a.x + 2 * u * t * cx + t * t * b.x, u * u * a.y + 2 * u * t * cy + t * t * b.y)
    }
}

/** O meio de um arco recém-desenhado: a barriga fica para cima (na vertical, para a direita). */
fun meioDoArco(x1: Float, y1: Float, x2: Float, y2: Float): android.graphics.PointF {
    var nx = -(y2 - y1) * 0.22f
    var ny = (x2 - x1) * 0.22f
    if (ny > 0f || (ny == 0f && nx < 0f)) {
        nx = -nx
        ny = -ny
    }
    return android.graphics.PointF((x1 + x2) / 2f + nx, (y1 + y2) / 2f + ny)
}

/** As duas pontas e os dois pontos dos terços: a seta curvável ainda reta. */
fun tercos(a: android.graphics.PointF, b: android.graphics.PointF): List<android.graphics.PointF> =
    (0..3).map { android.graphics.PointF(a.x + (b.x - a.x) * it / 3f, a.y + (b.y - a.y) * it / 3f) }

/** A curva que sai de [a], passa por [m] e [n] (a um terço e a dois terços) e chega em [b]. */
fun pontosDaCurva(
    a: android.graphics.PointF, m: android.graphics.PointF, n: android.graphics.PointF, b: android.graphics.PointF,
): List<android.graphics.PointF> {
    val c1x = (-5f * a.x + 18f * m.x - 9f * n.x + 2f * b.x) / 6f
    val c1y = (-5f * a.y + 18f * m.y - 9f * n.y + 2f * b.y) / 6f
    val c2x = (2f * a.x - 9f * m.x + 18f * n.x - 5f * b.x) / 6f
    val c2y = (2f * a.y - 9f * m.y + 18f * n.y - 5f * b.y) / 6f
    return (0..48).map {
        val t = it / 48f
        val u = 1f - t
        android.graphics.PointF(
            u * u * u * a.x + 3 * u * u * t * c1x + 3 * u * t * t * c2x + t * t * t * b.x,
            u * u * u * a.y + 3 * u * u * t * c1y + 3 * u * t * t * c2y + t * t * t * b.y,
        )
    }
}

/** Contorno cheio da seta de haste igual ao longo de [linha]; a cabeça segue o rumo do fim da curva. */
fun contornoSetaCurva(linha: List<android.graphics.PointF>, w: Float, dupla: Boolean): List<android.graphics.PointF> {
    val andado = linha.zipWithNext { a, b -> kotlin.math.hypot(b.x - a.x, b.y - a.y) }.runningFold(0f, Float::plus)
    val tam = maxOf(andado.last(), 0.1f)
    val cabeca = minOf(w * 5f, tam * if (dupla) 0.3f else 0.45f)
    val aba = cabeca * 0.45f
    val haste = minOf(w / 2f, aba)
    fun em(d: Float): android.graphics.PointF {
        val i = andado.indexOfFirst { it >= d }.let { if (it < 0) linha.lastIndex else maxOf(it, 1) }
        val parte = ((d - andado[i - 1]) / maxOf(andado[i] - andado[i - 1], 0.0001f)).coerceIn(0f, 1f)
        val a = linha[i - 1]
        val b = linha[i]
        return android.graphics.PointF(a.x + (b.x - a.x) * parte, a.y + (b.y - a.y) * parte)
    }
    // Ponto afastado [l] de [p], de lado em relação ao rumo de [de] para [ate].
    fun lado(p: android.graphics.PointF, de: android.graphics.PointF, ate: android.graphics.PointF, l: Float): android.graphics.PointF {
        val n = maxOf(kotlin.math.hypot(ate.x - de.x, ate.y - de.y), 0.0001f)
        return android.graphics.PointF(p.x - (ate.y - de.y) / n * l, p.y + (ate.x - de.x) / n * l)
    }
    val d0 = if (dupla) cabeca else 0f
    val d1 = tam - cabeca
    val passos = listOf(d0) + andado.filter { it > d0 && it < d1 } + d1
    fun borda(l: Float) = passos.map { d -> lado(em(d), em(maxOf(d - 0.5f, 0f)), em(minOf(d + 0.5f, tam)), l) }
    val base = em(d1)
    val bico = linha.last()
    val fim = listOf(lado(base, base, bico, aba), bico, lado(base, base, bico, -aba))
    val comeco = if (!dupla) emptyList() else {
        val outra = em(d0)
        val ponta = linha.first()
        listOf(lado(outra, outra, ponta, aba), ponta, lado(outra, outra, ponta, -aba))
    }
    return borda(haste) + fim + borda(-haste).reversed() + comeco
}

/** A haste (para tracejar) e as cabeças (para preencher) da seta tracejada ao longo de [linha]. */
fun partesDaTracejada(
    linha: List<android.graphics.PointF>, w: Float, seta: Int,
): Pair<List<android.graphics.PointF>, List<List<android.graphics.PointF>>> {
    // Do contorno da seta de haste igual: a haste é o meio entre as duas bordas; cada cabeça são três pontos.
    val dupla = seta == SETA_TRACEJADA_DUPLA
    val c = contornoSetaCurva(linha, w, dupla)
    val n = (c.size - if (dupla) 6 else 3) / 2
    val volta = n * 2 + 2
    val haste = (0 until n).map { android.graphics.PointF((c[it].x + c[volta - it].x) / 2f, (c[it].y + c[volta - it].y) / 2f) }
    val fim = c.subList(n, n + 3)
    return haste to if (dupla) listOf(fim, c.takeLast(3)) else listOf(fim)
}

/** Contorno cheio da seta entre (x1, y1) e (x2, y2), para a grossura w. Os tipos são os de [TracoPdf.seta]. */
fun contornoSeta(x1: Float, y1: Float, x2: Float, y2: Float, w: Float, tipo: Int): List<android.graphics.PointF> {
    val tam = maxOf(kotlin.math.hypot(x2 - x1, y2 - y1), 0.1f)
    val ux = (x2 - x1) / tam
    val uy = (y2 - y1) / tam
    // d: distância ao longo da seta; l: afastamento para o lado.
    fun p(d: Float, l: Float) = android.graphics.PointF(x1 + ux * d - uy * l, y1 + uy * d + ux * l)

    if (tipo >= 3) {
        // Haste igual do começo ao fim e cabeça pequena.
        val cabeca = minOf(w * 5f, tam * if (tipo == 3) 0.45f else 0.3f)
        val aba = cabeca * 0.45f
        val haste = minOf(w / 2f, aba)
        val b = tam - cabeca
        if (tipo == 3) {
            return listOf(p(0f, haste), p(b, haste), p(b, aba), p(tam, 0f), p(b, -aba), p(b, -haste), p(0f, -haste))
        }
        // Na cota, as cabeças encostam num risco atravessado em cada ponta.
        val risco = if (tipo == 5) minOf(w, tam * 0.05f) else 0f
        val alto = maxOf(w * 4f, aba * 1.4f)
        val e = risco + cabeca
        val d = tam - risco - cabeca
        val cima = listOf(p(e, aba), p(e, haste), p(d, haste), p(d, aba), p(tam - risco, 0f))
        val baixo = listOf(p(d, -aba), p(d, -haste), p(e, -haste), p(e, -aba), p(risco, 0f))
        return if (tipo != 5) {
            listOf(p(0f, 0f)) + cima + baixo.dropLast(1)
        } else {
            listOf(p(0f, alto), p(risco, alto), p(risco, 0f)) + cima +
                listOf(p(tam - risco, alto), p(tam, alto), p(tam, -alto), p(tam - risco, -alto), p(tam - risco, 0f)) +
                baixo + listOf(p(risco, -alto), p(0f, -alto))
        }
    }

    // Começa fina e engrossa até a cabeça; na dupla, é fina no meio.
    val dupla = tipo == 2
    val cabeca = minOf(w * 6f, tam * if (dupla) 0.3f else 0.45f)
    val aba = cabeca * 0.6f
    val haste = cabeca * 0.24f
    val fina = minOf(w * if (dupla) 0.5f else 0.25f, haste)
    val b = tam - cabeca
    val ponta = listOf(p(b, haste), p(b, aba), p(tam, 0f), p(b, -aba), p(b, -haste))
    return if (!dupla) {
        listOf(p(0f, fina)) + ponta + p(0f, -fina)
    } else {
        listOf(p(0f, 0f), p(cabeca, aba), p(cabeca, haste), p(tam / 2f, fina)) + ponta +
            listOf(p(tam / 2f, -fina), p(cabeca, -haste), p(cabeca, -aba))
    }
}

/** Transparência do marcador, na tela e no PDF. */
const val ALFA_MARCADOR = 0.45f

/** Uma letra do texto da página: onde começa e termina, a linha de base e o tamanho da fonte. */
class Glifo(val x: Float, val x2: Float, val base: Float, val tam: Float, val giro: Int = 0)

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
            val rotacao = d.getPage(pagina).rotation
            val leitor = object : com.tom_roush.pdfbox.text.PDFTextStripper() {
                override fun writeString(text: String?, textPositions: MutableList<com.tom_roush.pdfbox.text.TextPosition>?) {
                    textPositions?.forEach {
                        lista += Glifo(it.xDirAdj, it.xDirAdj + it.widthDirAdj, it.yDirAdj, it.fontSizeInPt, Math.floorMod(rotacao - it.dir.toInt(), 360))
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
    fun medir(pagina: Int, naTela: android.graphics.RectF): FaixaMedida? {
        val todos = glifos(pagina)
        val (larg, alt) = tamanho(pagina)
        // O texto pode aparecer deitado: descobre o giro pelas letras que caem dentro da seleção.
        val giro = if (todos.all { it.giro == 0 }) 0 else todos.filter { g ->
            val p = paraTela((g.x + g.x2) / 2f, g.base - g.tam * 0.3f, g.giro, larg, alt)
            p.x in minOf(naTela.left, naTela.right)..maxOf(naTela.left, naTela.right) &&
                p.y in minOf(naTela.top, naTela.bottom)..maxOf(naTela.top, naTela.bottom)
        }.groupBy { it.giro }.maxByOrNull { it.value.size }?.key ?: return null
        // A seleção vista com o texto em pé: o giro contrário, com a tela já deitada.
        val volta = (360 - giro) % 360
        val (l, a) = if (giro % 180 == 0) larg to alt else alt to larg
        val p1 = paraTela(naTela.left, naTela.top, volta, l, a)
        val p2 = paraTela(naTela.right, naTela.bottom, volta, l, a)
        val r = android.graphics.RectF(minOf(p1.x, p2.x), minOf(p1.y, p2.y), maxOf(p1.x, p2.x), maxOf(p1.y, p2.y))
        val topo = r.top
        val baixo = r.bottom
        val dentro = todos.filter { g ->
            val meio = (g.x + g.x2) / 2f
            g.giro == giro && meio >= r.left && meio <= r.right && g.base >= topo && g.base <= baixo + 0.5f * g.tam
        }
        if (dentro.isEmpty()) return null
        // Vários tamanhos na mesma seleção: vale a linha de base com mais letras.
        val grupo = dentro.groupBy { Math.round(it.base * 2f) }.maxByOrNull { it.value.size }!!.value
        val tam = grupo.map { it.tam }.sorted()[grupo.size / 2]
        val base = grupo.map { it.base }.sorted()[grupo.size / 2]
        return FaixaMedida(grupo.minOf { it.x }, grupo.maxOf { it.x2 }, base, tam) { x, y -> paraTela(x, y, giro, larg, alt) }
    }

    /** Largura e altura da página como ela aparece na tela. */
    private fun tamanho(pagina: Int): Pair<Float, Float> {
        val p = doc?.getPage(pagina) ?: return 0f to 0f
        return if (p.rotation % 180 == 0) p.cropBox.width to p.cropBox.height else p.cropBox.height to p.cropBox.width
    }

    /** Ponto do texto em pé levado para a tela de [larg] por [alt], onde ele aparece girado em [giro] graus. */
    private fun paraTela(x: Float, y: Float, giro: Int, larg: Float, alt: Float) = when (giro) {
        90 -> android.graphics.PointF(larg - y, x)
        180 -> android.graphics.PointF(larg - x, alt - y)
        270 -> android.graphics.PointF(y, alt - x)
        else -> android.graphics.PointF(x, y)
    }
}

/** Medidas com o texto em pé; [naTela] leva um ponto delas para a página como aparece. */
class FaixaMedida(
    val x1: Float, val x2: Float, val base: Float, val tam: Float,
    val naTela: (Float, Float) -> android.graphics.PointF,
)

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
