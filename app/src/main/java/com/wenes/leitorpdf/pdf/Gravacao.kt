package com.wenes.leitorpdf.pdf

import com.wenes.leitorpdf.dados.regravar
import com.wenes.leitorpdf.guardar
import android.content.Context
import android.util.Log
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.cos.COSArray
import com.tom_roush.pdfbox.cos.COSDictionary
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotation
import java.io.EOFException
import java.io.File
import java.io.InputStream
import java.io.RandomAccessFile
import org.json.JSONObject

// Pôr as marcações no PDF e tirá-las de volta para editar.
//
// Sem senha, as marcações só são acrescentadas no fim do arquivo, e editar de novo corta esse fim: é rápido e não mexe
// no que já estava lá. Quando o arquivo não permite, ou tem senha, ele é lido e gravado inteiro.

/** Nome da anotação em que cada marcação guarda os seus dados, para poder ser editada depois. */
internal const val CHAVE = "LeitorPdf"

/** Tamanho que o arquivo tinha antes de as marcações serem acrescentadas no fim: cortar ali devolve o original. */
private const val CHAVE_ANTES = "LeitorPdfAntes"

/**
 * Grava cada marcação como um carimbo (anotação Stamp) com o desenho em vetor: nítido em qualquer zoom,
 * visível no visor e, por guardar os dados, editável de novo. [entrada] não tem as marcações de [itens].
 */
fun gravarMarcas(ctx: Context, entrada: File, itens: List<ItemMarca>, saida: File, senha: String? = null) {
    PDFBoxResourceLoader.init(ctx)
    if (senha == null) {
        try {
            if (acrescentarMarcas(entrada, itens, saida)) return
        } catch (e: Exception) {
            Log.w("LeitorPdf", "acrescentar marcas: grava tudo", e)
        }
    }
    PDDocument.load(entrada, senha ?: "").use { doc ->
        itens.forEach { carimbar(doc, it) }
        // Arquivo aberto com senha continua protegido pela mesma.
        if (senha != null) protegerCom(doc, senha)
        saida.outputStream().buffered(1 shl 16).use { doc.save(it) }
    }
}

/**
 * Só acrescenta no fim do arquivo as páginas marcadas e os carimbos: regravar tudo é lento em arquivo grande, e assim
 * a parte assinada digitalmente continua intacta. Falso quando o arquivo não permite (aí grava tudo de novo).
 */
private fun acrescentarMarcas(entrada: File, itens: List<ItemMarca>, saida: File): Boolean {
    val annots = COSName.ANNOTS
    fun marcasEm(doc: PDDocument) =
        (0 until doc.numberOfPages).sumOf { n -> doc.getPage(n).annotations.count { it.cosObject.getString(CHAVE) != null } }
    val total: Int
    PdfLeve.abrir(entrada, null).use { leve ->
        val doc = leve.doc
        if (!indiceConfiavel(entrada, doc)) return false
        val paginas = itens.mapNotNull { carimbar(doc, it) }.toSet()
        paginas.forEach { p ->
            // Lista de anotações nova: a antiga pode ser um objeto à parte, que não seria regravado.
            val antiga = p.getDictionaryObject(annots) as COSArray
            val nova = COSArray()
            for (i in 0 until antiga.size()) {
                nova.add(antiga.get(i))
                val a = antiga.getObject(i) as? COSDictionary ?: continue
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
private fun indiceConfiavel(arquivo: File, doc: PDDocument): Boolean = try {
    RandomAccessFile(arquivo, "r").use { f ->
        val inicio = f.indiceAntesDe(f.length())
        inicio != null && inicio > 0 && inicio == doc.document.startXref && f.trecho(0, 5) == "%PDF-" &&
            Regex("^\\s*(xref|\\d+\\s+\\d+\\s+obj)").containsMatchIn(f.trecho(inicio, inicio + 40))
    }
} catch (_: Exception) {
    false
}

private val INICIO_DO_INDICE = Regex("startxref\\s+(\\d+)")

/** Os bytes de [de] até [ate] (ou até o fim do arquivo), como texto. */
private fun RandomAccessFile.trecho(de: Long, ate: Long): String {
    val b = ByteArray((minOf(ate, length()) - de).toInt())
    seek(de)
    readFully(b)
    return String(b, Charsets.ISO_8859_1)
}

/** Posição do índice de objetos, escrita no fim de um PDF que termina em [fim]. */
private fun RandomAccessFile.indiceAntesDe(fim: Long): Long? =
    INICIO_DO_INDICE.findAll(trecho(maxOf(0L, fim - 1024), fim)).lastOrNull()?.groupValues?.get(1)?.toLong()

/** A marcação guardada na anotação, ou null se ela não é do app. */
private fun marcaDe(a: PDAnnotation, n: Int): ItemMarca? =
    a.cosObject.getString(CHAVE)?.let { runCatching { itemDoJson(n, JSONObject(it)) }.getOrNull() }

internal fun marcasDaPagina(pagina: PDPage, n: Int): List<ItemMarca> =
    pagina.annotations.mapNotNull { marcaDe(it, n) }

/**
 * Tira do PDF as marcações feitas pelo app, para voltarem a ser editáveis: o resto vai para [saida].
 * Null quando não há nenhuma (e [saida] não é criada).
 */
fun separarMarcas(ctx: Context, entrada: File, senha: String?, saida: File): List<ItemMarca>? {
    // Procura rápida pelo nome antes de abrir com a PdfBox, que é lenta em arquivo grande.
    if (!entrada.inputStream().use { temMarcas(it) }) return null
    PDFBoxResourceLoader.init(ctx)
    if (senha == null) {
        try {
            cortarMarcas(entrada, saida)?.let { return it }
        } catch (e: Exception) {
            Log.w("LeitorPdf", "cortar marcas: lê tudo", e)
        }
    }
    PDDocument.load(entrada, senha ?: "").use { doc ->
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
        // Arquivo aberto com senha continua protegido pela mesma.
        if (senha != null) protegerCom(doc, senha)
        doc.save(saida)
        return itens
    }
}

/**
 * Quando o fim do arquivo é só o que [acrescentarMarcas] pôs, basta cortar: volta o arquivo de antes, sem ler tudo.
 * Null se não der para ter certeza (marcação de versão antiga, outro programa mexeu depois).
 */
private fun cortarMarcas(entrada: File, saida: File): List<ItemMarca>? {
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
    RandomAccessFile(entrada, "r").use { f ->
        // O pedaço do fim tem que ser uma gravação só, feita em cima do arquivo que termina no corte.
        val fim = f.trecho(corte, f.length())
        val anterior = f.indiceAntesDe(corte) ?: return null
        val citado = Regex("/Prev\\s+(\\d+)").findAll(fim).map { it.groupValues[1].toLong() }.toSet()
        if (INICIO_DO_INDICE.findAll(fim).count() != 1 || citado != setOf(anterior)) return null
    }
    entrada.inputStream().use { i ->
        saida.outputStream().use { o ->
            val bloco = ByteArray(1 shl 16)
            var falta = corte
            while (falta > 0) {
                val n = i.read(bloco, 0, minOf(falta, bloco.size.toLong()).toInt())
                if (n < 0) throw EOFException()
                o.write(bloco, 0, n)
                falta -= n
            }
        }
    }
    return itens
}

/** O arquivo tem alguma marcação feita pelo app. */
fun temMarcas(entrada: InputStream): Boolean {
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
