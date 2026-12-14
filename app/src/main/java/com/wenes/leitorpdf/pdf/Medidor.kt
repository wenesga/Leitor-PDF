package com.wenes.leitorpdf.pdf

import android.content.Context
import android.graphics.PointF
import android.graphics.RectF
import android.net.Uri
import android.util.Log
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import java.io.File

// Mede o texto da página, para o riscado e o sublinhado caírem no lugar certo.

/** Uma letra do texto da página: onde começa e termina, a linha de base e o tamanho da fonte. */
class Glifo(val x: Float, val x2: Float, val base: Float, val tam: Float, val giro: Int = 0)

/**
 * Mede o texto do PDF com a PdfBox: dá a linha de base e o tamanho da fonte de cada letra.
 * É assim que o riscado cai no meio das letras e o sublinhado logo abaixo, qualquer que seja a palavra.
 */
class Medidor(private val ctx: Context, private val uri: Uri, private val senha: String?) {
    private var doc: PDDocument? = null
    private var arquivo: File? = null
    private val paginas = HashMap<Int, List<Glifo>>()

    @Synchronized
    fun glifos(pagina: Int): List<Glifo> = paginas.getOrPut(pagina) {
        try {
            val d = doc ?: abrir().also { doc = it }
            val lista = ArrayList<Glifo>()
            val rotacao = d.getPage(pagina).rotation
            val leitor = object : PDFTextStripper() {
                override fun writeString(text: String?, textPositions: MutableList<TextPosition>?) {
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
            Log.e("LeitorPdf", "medir texto", e)
            emptyList()
        }
    }

    private fun abrir(): PDDocument {
        PDFBoxResourceLoader.init(ctx)
        val f = File(ctx.cacheDir, "medir-${System.nanoTime()}.pdf")
        ctx.contentResolver.openInputStream(uri)!!.use { i -> f.outputStream().use { o -> i.copyTo(o) } }
        arquivo = f
        return PDDocument.load(f, senha ?: "")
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
    fun medir(pagina: Int, naTela: RectF): FaixaMedida? {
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
        val r = RectF(minOf(p1.x, p2.x), minOf(p1.y, p2.y), maxOf(p1.x, p2.x), maxOf(p1.y, p2.y))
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
        90 -> PointF(larg - y, x)
        180 -> PointF(larg - x, alt - y)
        270 -> PointF(y, alt - x)
        else -> PointF(x, y)
    }
}

/** Medidas com o texto em pé; [naTela] leva um ponto delas para a página como aparece. */
class FaixaMedida(
    val x1: Float, val x2: Float, val base: Float, val tam: Float,
    val naTela: (Float, Float) -> PointF,
)
