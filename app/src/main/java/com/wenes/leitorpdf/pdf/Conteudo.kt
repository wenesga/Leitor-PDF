package com.wenes.leitorpdf.pdf

import com.wenes.leitorpdf.dados.md5De
import com.wenes.leitorpdf.guardar
import android.content.Context
import android.graphics.RectF
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.interactive.action.PDActionGoTo
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationWidget
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.destination.PDNamedDestination
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageDestination
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineNode
import java.io.File
import org.json.JSONArray

// O que se lê do PDF depois de aberto: o sumário (guardado em cache) e as marcações atrás de campos de formulário.

/** Uma linha do sumário (índice) do PDF: título, página (começa em 0) e nível de recuo. */
data class EntradaSumario(val titulo: String, val pagina: Int, val nivel: Int)

/** Campo de formulário com fundo próprio, em pontos da página como ela aparece na tela. */
class CampoCheio(val pagina: Int, val area: RectF)

/** O que se lê do arquivo depois de aberto: capítulos, marcações já salvas e os campos que as cobrem. */
class Conteudo(
    val sumario: List<EntradaSumario> = emptyList(),
    val marcas: List<ItemMarca> = emptyList(),
    val campos: List<CampoCheio> = emptyList(),
)

/** Campos de formulário com cor de fundo na página [n]: o visor os desenha por cima das marcações salvas. */
private fun camposCheios(pagina: PDPage, n: Int): List<CampoCheio> {
    val area = pagina.cropBox
    return pagina.annotations.mapNotNull { a ->
        val fundo = (a as? PDAnnotationWidget)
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
        CampoCheio(n, RectF(minOf(x1, x2), minOf(y1, y2), maxOf(x1, x2), maxOf(y1, y2)))
    }
}

/** Sumários já lidos, pelo conteúdo do arquivo (MD5): montar de novo exige abrir o PDF inteiro. */
private fun arquivoDoSumario(ctx: Context, md5: String) = File(ctx.cacheDir, "sumarios/$md5.json")

private fun sumarioGuardado(ctx: Context, md5: String): List<EntradaSumario>? = try {
    val arquivo = arquivoDoSumario(ctx, md5)
    if (!arquivo.exists()) null else {
        val a = JSONArray(arquivo.readText())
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
        val a = JSONArray()
        sumario.forEach { a.put(JSONArray().put(it.titulo).put(it.pagina).put(it.nivel)) }
        arquivo.writeText(a.toString())
        val todos = pasta.listFiles().orEmpty()
        if (todos.size > 200) todos.sortedBy { it.lastModified() }.take(todos.size - 200).forEach { it.delete() }
    } catch (e: Exception) {
        Log.e("LeitorPdf", "guardar sumário", e)
    }
}

/** Marcar o PDF não muda os capítulos: o sumário do arquivo novo já fica guardado. */
fun guardarSumarioDe(ctx: Context, arquivo: File, sumario: List<EntradaSumario>) =
    guardarSumario(ctx, arquivo.inputStream().use { md5De(it) }, sumario)

/**
 * Lê de uma vez só o sumário (capítulos) e as marcações salvas que ficam atrás de campos de formulário.
 * [aoSumario] recebe antes o sumário que já estava guardado.
 */
fun lerConteudo(ctx: Context, uri: Uri, senha: String?, aoSumario: (List<EntradaSumario>) -> Unit): Conteudo {
    val inicio = SystemClock.elapsedRealtime()
    fun tempo(etapa: String) = Log.i("LeitorPdf", "sumário: $etapa ${SystemClock.elapsedRealtime() - inicio} ms")
    val temp = File(ctx.cacheDir, "sumario-${System.nanoTime()}.pdf")
    return try {
        PDFBoxResourceLoader.init(ctx)
        val md5 = ctx.contentResolver.openInputStream(uri)?.use { i -> temp.outputStream().use { o -> md5De(i, o) } } ?: return Conteudo()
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
            fun pagina(item: PDOutlineItem): Int {
                return try {
                    var destino = item.destination
                    if (destino == null) {
                        val acao = item.action
                        if (acao is PDActionGoTo) destino = acao.destination
                    }
                    if (destino is PDNamedDestination) {
                        destino = doc.documentCatalog.findNamedDestinationPage(destino)
                    }
                    (destino as? PDPageDestination)
                        ?.retrievePageNumber() ?: -1
                } catch (_: Exception) {
                    -1
                }
            }
            fun percorrer(pai: PDOutlineNode, nivel: Int) {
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
        Log.e("LeitorPdf", "sumário", e)
        Conteudo()
    } finally {
        temp.delete()
    }
}
