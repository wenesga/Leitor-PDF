package com.wenes.leitorpdf.pdf

import com.wenes.leitorpdf.leitor.Forma
import com.wenes.leitorpdf.leitor.Marca
import android.graphics.PointF
import android.graphics.RectF
import java.util.Locale

// O que se risca na página: linha reta do texto, desenho à mão, formas e marca-texto, em pontos do PDF.

/** Uma marcação como ela vai para o arquivo. Só um dos campos vem preenchido. */
class ItemMarca(
    val caixa: Caixa? = null,
    val linhas: List<LinhaPdf> = emptyList(),
    val traco: TracoPdf? = null,
    val destaque: MarcaTexto? = null,
)

/** Marca-texto: blocos em pontos da página, contados do canto de cima à esquerda. */
class MarcaTexto(val pagina: Int, val formas: List<RectF>, val cor: Int)

/** Linha reta no PDF (riscado ou sublinhado), em pontos da página contados do canto de cima à esquerda. */
class LinhaPdf(
    val pagina: Int, val x1: Float, val x2: Float, val y: Float, val espessura: Float, val cor: Int,
    /** Diferente de [y] só no texto que aparece deitado (página girada). */
    val y2: Float = y,
)

// Valores de [TracoPdf.seta]; os de 1 a 4, das setas cheias, estão explicados lá.

/** Cota: a seta com risco nas pontas e a medida escrita. */
const val COTA = 5

/** Arco. */
const val ARCO = 6

/** Linha tracejada. */
const val TRACEJADA = 7
const val SETA_TRACEJADA = 8
const val SETA_TRACEJADA_DUPLA = 9

fun ehSetaTracejada(seta: Int) = seta == SETA_TRACEJADA || seta == SETA_TRACEJADA_DUPLA

/** Traço e vão da linha tracejada, em múltiplos da grossura (as pontas redondas somam uma). */
const val TRACO_CHEIO = 2f
const val TRACO_VAO = 3f

/** Tamanho da letra do texto da cota, em pontos da página. */
const val LETRA_DA_COTA = 12f

/** Desenho à mão livre: pontos e espessura em pontos da página, contados do canto de cima à esquerda. */
class TracoPdf(
    val pagina: Int,
    val pontos: List<PointF>,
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
        TracoPdf(pagina, pontos.map { PointF(it.x + dx, it.y + dy) }, espessura, cor, marcador, forma, seta, rotulo)

    /** A medida da cota na folha (o PDF usa 72 pontos por polegada). */
    val medida get() = String.format(
        Locale.forLanguageTag("pt-BR"), "%.1f cm",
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
    fun curva(): List<PointF> = when {
        seta == ARCO -> pontosDoArco(pontos[0], pontos[1], pontos[2])
        curvavel -> pontosDaCurva(pontos[0], pontos[1], pontos[2], pontos[3])
        else -> pontos
    }

    /** Onde se puxa para mudar o tamanho: as duas pontas da reta, ou o canto de baixo à direita das outras formas. */
    fun alcas(): List<PointF> =
        if (ehReta || curvavel || seta == ARCO) pontos else listOf(PointF(pontos.maxOf { it.x }, pontos.maxOf { it.y }))

    /** Pontos onde outra forma pode encaixar: pontas e meio da reta; cantos, meio dos lados e centro do quadrado; extremos e centro do círculo. */
    fun imas(): List<PointF> {
        if (!forma) return emptyList()
        if (ehReta) return pontos + PointF((pontos[0].x + pontos[1].x) / 2f, (pontos[0].y + pontos[1].y) / 2f)
        if (seta == ARCO || curvavel) return listOf(pontos.first(), pontos.last())
        val x0 = pontos.minOf { it.x }
        val y0 = pontos.minOf { it.y }
        val x1 = pontos.maxOf { it.x }
        val y1 = pontos.maxOf { it.y }
        // O quadrado tem poucos vértices; o círculo (e o balão) tem muitos.
        return if (pontos.size <= 5) {
            val mx = (x0 + x1) / 2f
            val my = (y0 + y1) / 2f
            listOf(x0 to y0, x1 to y0, x1 to y1, x0 to y1, mx to y0, x1 to my, mx to y1, x0 to my, mx to my)
                .map { PointF(it.first, it.second) }
        } else {
            val mx = (x0 + x1) / 2f
            val my = (y0 + y1) / 2f
            listOf(mx to y0, x1 to my, mx to y1, x0 to my, mx to my).map { PointF(it.first, it.second) }
        }
    }

    /** A elipse que o contorno desenha, se a forma é um círculo ou elipse (muitos pontos, fechada). */
    fun elipse(): Elipse? {
        if (!forma || ehReta || seta != 0 || pontos.size <= 5) return null
        val x0 = pontos.minOf { it.x }
        val y0 = pontos.minOf { it.y }
        val x1 = pontos.maxOf { it.x }
        val y1 = pontos.maxOf { it.y }
        return Elipse((x0 + x1) / 2f, (y0 + y1) / 2f, (x1 - x0) / 2f, (y1 - y0) / 2f)
    }

    /** Os segmentos retos que a forma tem: a reta, ou os quatro lados do quadrado. Arcos e círculos não entram. */
    fun segmentos(): List<Pair<PointF, PointF>> {
        if (!forma) return emptyList()
        if (ehReta || semCurva) return listOf(pontos.first() to pontos.last())
        if (seta != 0 || curvavel || pontos.size > 5) return emptyList()
        val x0 = pontos.minOf { it.x }
        val y0 = pontos.minOf { it.y }
        val x1 = pontos.maxOf { it.x }
        val y1 = pontos.maxOf { it.y }
        val c = listOf(PointF(x0, y0), PointF(x1, y0), PointF(x1, y1), PointF(x0, y1))
        return (0..3).map { c[it] to c[(it + 1) % 4] }
    }

    /** A forma com a alça levada até (x, y). [preso]: o ponto já encaixou em outra forma e não se ajusta mais. */
    fun esticado(alca: Int, x: Float, y: Float, preso: Boolean = false): TracoPdf {
        val novos = if (curvavel) {
            if (alca == 1 || alca == 2) {
                // Perto do lugar de reta, volta a ficar reto.
                val reto = tercos(pontos[0], pontos[3])[alca]
                val novo = if (kotlin.math.hypot(x - reto.x, y - reto.y) < 4f) reto else PointF(x, y)
                pontos.mapIndexed { i, q -> if (i == alca) novo else q }
            } else {
                val outra = pontos[3 - alca]
                val novo = if (semCurva && !preso) retaExata(outra.x, outra.y, x, y) else PointF(x, y)
                // Puxando uma ponta, os pontos do meio acompanham em parte: a curva mantém o jeito.
                val dx = novo.x - pontos[alca].x
                val dy = novo.y - pontos[alca].y
                pontos.mapIndexed { i, q ->
                    val parte = (if (alca == 0) 3 - i else i) / 3f
                    PointF(q.x + dx * parte, q.y + dy * parte)
                }
            }
        } else if (seta == ARCO) {
            val novo = PointF(x, y)
            // Puxando uma ponta, o meio anda metade: o arco mantém o jeito.
            val dx = (x - pontos[alca].x) / 2f
            val dy = (y - pontos[alca].y) / 2f
            pontos.mapIndexed { i, q ->
                if (i == alca) novo else if (i == 1) PointF(q.x + dx, q.y + dy) else q
            }
        } else if (ehReta) {
            val fixo = pontos[1 - alca]
            val solto = if (preso) PointF(x, y) else retaExata(fixo.x, fixo.y, x, y)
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
                    pagina, pontos.map { PointF(x0 + (it.x - x0) * e, y0 + (it.y - y0) * e) },
                    espessura, cor, marcador, forma, seta, rotulo,
                )
            }
            val canto = cantoExato(x0, y0, maxOf(x, x0 + 8f), maxOf(y, y0 + 8f))
            val sx = (canto.x - x0) / larg
            val sy = (canto.y - y0) / alt
            pontos.map { PointF(x0 + (it.x - x0) * sx, y0 + (it.y - y0) * sy) }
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

/** A seta é uma figura cheia; os outros traços são linhas. */
internal fun linhaDoTraco(t: TracoPdf): List<PointF> =
    when {
        ehSetaTracejada(t.seta) -> partesDaTracejada(t.curva(), t.espessura, t.seta).first
        !t.cheia -> t.curva()
        t.curvavel -> contornoSetaCurva(t.curva(), t.espessura, t.seta == 4)
        else -> contornoSeta(t.pontos[0].x, t.pontos[0].y, t.pontos[1].x, t.pontos[1].y, t.espessura, t.seta)
    }

/** Transparência do marcador, na tela e no PDF. */
const val ALFA_MARCADOR = 0.45f
