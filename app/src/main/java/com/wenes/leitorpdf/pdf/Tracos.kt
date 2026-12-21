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

/** Figura composta: o resultado de unir, subtrair ou cruzar formas. Tem um ou mais contornos fechados, preenchidos par ou ímpar. */
const val POLIGONO = 10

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
    /** Quadrado e círculo: quanto estão girados, em graus (os pontos já guardam a forma girada). */
    val giro: Float = 0f,
    /** Quadrado e círculo: opacidade (de 0 a 1) com que o de dentro é pintado, da mesma cor; 0 é sem preenchimento. */
    val preenche: Float = 0f,
    /** Só na figura composta: os contornos além do primeiro (furos e peças separadas), cada um fechado (o primeiro ponto repete no fim). */
    val outros: List<List<PointF>> = emptyList(),
    /** Desenhos do mesmo grupo têm o mesmo número (maior que 0): escolher um escolhe todos. 0 é sem grupo. */
    val grupo: Int = 0,
    /** Só vale com preenchimento: pinta o de dentro e não desenha a borda. */
    val semBorda: Boolean = false,
) {
    fun movido(dx: Float, dy: Float) =
        TracoPdf(
            pagina, pontos.map { PointF(it.x + dx, it.y + dy) }, espessura, cor, marcador, forma, seta, rotulo, giro, preenche,
            outros.map { c -> c.map { PointF(it.x + dx, it.y + dy) } }, grupo, semBorda,
        )

    /** Figura composta (resultado do Pathfinder). */
    val composta get() = seta == POLIGONO

    /** Pode ter o de dentro pintado: quadrado, círculo e figura composta. */
    val preenchivel get() = fechada || composta

    /** Só o de dentro é desenhado (com preenchimento e sem borda). */
    val soPreenche get() = semBorda && preenche > 0f && (fechada || composta)

    /** Todos os contornos: o de [pontos] e, na figura composta, os [outros]. */
    fun contornos(): List<List<PointF>> = listOf(pontos) + outros

    /** A medida da cota na folha (o PDF usa 72 pontos por polegada). */
    val medida get() = String.format(
        Locale.forLanguageTag("pt-BR"), "%.1f cm",
        kotlin.math.hypot(pontos.last().x - pontos.first().x, pontos.last().y - pontos.first().y) * 2.54f / 72f,
    )

    /** O que aparece escrito na cota; nas outras formas, nada. */
    val escrito get() = if (seta != COTA) "" else rotulo.ifBlank { medida }

    /** Distância, em pontos, da linha até a base do texto da cota. */
    val folgaDoTexto get() = espessura * 2.25f + 3f

    fun comRotulo(texto: String) = TracoPdf(pagina, pontos, espessura, cor, marcador, forma, seta, texto, giro, preenche, outros, grupo, semBorda)

    /** O mesmo desenho com outra grossura e outra cor. */
    /** O mesmo desenho com o de dentro pintado ou não. */
    fun comPreenchimento(opacidade: Float) = TracoPdf(pagina, pontos, espessura, cor, marcador, forma, seta, rotulo, giro, opacidade, outros, grupo, semBorda)

    /** O mesmo desenho com a borda desenhada ou não (só vale com preenchimento). */
    fun comBorda(com: Boolean) = TracoPdf(pagina, pontos, espessura, cor, marcador, forma, seta, rotulo, giro, preenche, outros, grupo, !com)

    fun comEstilo(espessura: Float, cor: Int) = TracoPdf(pagina, pontos, espessura, cor, marcador, forma, seta, rotulo, giro, preenche, outros, grupo, semBorda)

    /** O mesmo desenho em outro grupo (0 tira do grupo). */
    fun comGrupo(g: Int) = TracoPdf(pagina, pontos, espessura, cor, marcador, forma, seta, rotulo, giro, preenche, outros, g, semBorda)

    val ehReta get() = forma && pontos.size == 2

    /** Figura preenchida (as setas); o resto é linha. */
    val cheia get() = seta in 1..5

    /** Seta (cheia de 1 a 4 ou tracejada) que curva pelos dois pontos do meio. */
    val curvavel get() = (seta in 1..4 || ehSetaTracejada(seta)) && pontos.size == 4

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

    /** Quadrado ou círculo (figura fechada de lados livres). */
    val fechada get() = forma && !ehReta && seta == 0 && pontos.size > 2

    /** Fechada e girada fora dos múltiplos de 90 graus: a caixa que a envolve não é mais a forma. */
    val inclinada get() = fechada && (giro % 90f).let { it > 0.01f && it < 89.99f }

    /** Onde se puxa para mudar o tamanho: as duas pontas da reta, ou o canto de baixo à direita das outras formas. Inclinada, nenhuma. */
    fun alcas(): List<PointF> = when {
        composta -> emptyList()
        ehReta || curvavel || seta == ARCO -> pontos
        fechada -> alcasDaMoldura()
        else -> listOf(PointF(pontos.maxOf { it.x }, pontos.maxOf { it.y }))
    }

    /**
     * As 8 alças da figura fechada, na moldura (inclinada, se girada). Ordem: 0 canto de baixo à direita,
     * 1 cima à esquerda, 2 cima à direita, 3 baixo à esquerda, 4 meio de cima, 5 meio de baixo, 6 meio da esquerda, 7 meio da direita.
     */
    private fun alcasDaMoldura(): List<PointF> {
        val m = moldura()
        return listOf(m[2], m[0], m[1], m[3], meio(m[0], m[1]), meio(m[2], m[3]), meio(m[3], m[0]), meio(m[1], m[2]))
    }

    /** Fechada e girada (qualquer ângulo): a moldura gira junto com a forma. */
    val girada get() = fechada && (giro % 360f).let { it > 0.01f && it < 359.99f }

    /** O meio da figura fechada, que não muda com o giro. */
    fun centroDaForma(): PointF {
        val a = pontos[0]
        val b = pontos[if (pontos.size <= 5) 2 else 36]
        return PointF((a.x + b.x) / 2f, (a.y + b.y) / 2f)
    }

    private fun giraPonto(p: PointF, c: PointF, graus: Float): PointF {
        val r = Math.toRadians(graus.toDouble())
        val co = kotlin.math.cos(r).toFloat()
        val si = kotlin.math.sin(r).toFloat()
        return PointF(c.x + (p.x - c.x) * co - (p.y - c.y) * si, c.y + (p.x - c.x) * si + (p.y - c.y) * co)
    }

    /** Os pontos da forma como estariam sem o giro. */
    private fun semGiro(): List<PointF> {
        val c = centroDaForma()
        return pontos.map { giraPonto(it, c, -giro) }
    }

    /** Cantos da moldura inclinada: em cima à esquerda, em cima à direita, embaixo à direita e embaixo à esquerda. */
    fun moldura(): List<PointF> {
        val c = centroDaForma()
        val l = semGiro()
        val x0 = l.minOf { it.x }
        val y0 = l.minOf { it.y }
        val x1 = l.maxOf { it.x }
        val y1 = l.maxOf { it.y }
        return listOf(PointF(x0, y0), PointF(x1, y0), PointF(x1, y1), PointF(x0, y1)).map { giraPonto(it, c, giro) }
    }

    /** Figura fechada com a alça [alca] levada até (x, y): estica no sentido da moldura, mesmo inclinada. */
    private fun esticadaGirada(alca: Int, x: Float, y: Float): TracoPdf {
        val c = centroDaForma()
        val l = semGiro()
        val x0 = l.minOf { it.x }
        val y0 = l.minOf { it.y }
        val x1 = l.maxOf { it.x }
        val y1 = l.maxOf { it.y }
        val larg = maxOf(x1 - x0, 0.1f)
        val alt = maxOf(y1 - y0, 0.1f)
        val q = giraPonto(PointF(x, y), c, -giro)
        val nx0 = if (alca == 1 || alca == 3 || alca == 6) minOf(q.x, x1 - 8f) else x0
        val nx1 = if (alca == 0 || alca == 2 || alca == 7) maxOf(q.x, x0 + 8f) else x1
        val ny0 = if (alca == 1 || alca == 2 || alca == 4) minOf(q.y, y1 - 8f) else y0
        val ny1 = if (alca == 0 || alca == 3 || alca == 5) maxOf(q.y, y0 + 8f) else y1
        val sx = (nx1 - nx0) / larg
        val sy = (ny1 - ny0) / alt
        val novos = l.map { giraPonto(PointF(nx0 + (it.x - x0) * sx, ny0 + (it.y - y0) * sy), c, giro) }
        return TracoPdf(pagina, novos, espessura, cor, marcador, forma, seta, rotulo, giro, preenche, emptyList(), grupo, semBorda)
    }


    /** O ponto do meio da caixa que envolve a forma. */
    fun centro(): PointF {
        val c = curva()
        return PointF((c.minOf { it.x } + c.maxOf { it.x }) / 2f, (c.minOf { it.y } + c.maxOf { it.y }) / 2f)
    }

    /** Em volta de que ponto a forma gira: a primeira ponta das retas e setas; o meio das outras. */
    fun pivo(): PointF = if (ehReta || curvavel) pontos.first() else centro()

    /** O ângulo de que se parte para girar: o giro da figura fechada, ou o rumo da primeira à última ponta. */
    val angulo: Float get() = if (fechada) giro else
        Math.toDegrees(kotlin.math.atan2((pontos.last().y - pontos.first().y).toDouble(), (pontos.last().x - pontos.first().x).toDouble())).toFloat()

    /** A mesma forma girada [graus] em volta de ([cx], [cy]); positivo é no sentido do relógio. */
    fun girado(graus: Float, cx: Float, cy: Float): TracoPdf {
        val r = Math.toRadians(graus.toDouble())
        val c = kotlin.math.cos(r).toFloat()
        val s = kotlin.math.sin(r).toFloat()
        fun gira(l: List<PointF>) = l.map { PointF(cx + (it.x - cx) * c - (it.y - cy) * s, cy + (it.x - cx) * s + (it.y - cy) * c) }
        val g = if (fechada) ((giro + graus) % 360f + 360f) % 360f else giro
        return TracoPdf(pagina, gira(pontos), espessura, cor, marcador, forma, seta, rotulo, g, preenche, outros.map(::gira), grupo, semBorda)
    }

    private fun meio(a: PointF, b: PointF) = PointF((a.x + b.x) / 2f, (a.y + b.y) / 2f)

    /** Pontos onde outra forma pode encaixar: pontas e meio da reta; cantos, meio dos lados e centro do quadrado; extremos e centro do círculo. */
    fun imas(): List<PointF> {
        if (!forma) return emptyList()
        if (ehReta) return pontos + meio(pontos[0], pontos[1])
        if (seta == ARCO || curvavel) return listOf(pontos.first(), pontos.last())
        // O quadrado tem poucos vértices (os quatro primeiros são os cantos); o círculo, 73 pontos (os extremos dos eixos).
        if (pontos.size <= 5 && !composta) {
            val c = pontos.take(4)
            return c + (0..3).map { meio(c[it], c[(it + 1) % 4]) } + meio(c[0], c[2])
        }
        if (pontos.size >= 55 && !composta) {
            return listOf(pontos[0], pontos[18], pontos[36], pontos[54], meio(pontos[0], pontos[36]))
        }
        val x0 = pontos.minOf { it.x }
        val y0 = pontos.minOf { it.y }
        val x1 = pontos.maxOf { it.x }
        val y1 = pontos.maxOf { it.y }
        val mx = (x0 + x1) / 2f
        val my = (y0 + y1) / 2f
        return listOf(mx to y0, x1 to my, mx to y1, x0 to my, mx to my).map { PointF(it.first, it.second) }
    }

    /** A elipse que o contorno desenha, se a forma é um círculo ou elipse reto (muitos pontos, fechada, não inclinada). */
    fun elipse(): Elipse? {
        if (!forma || ehReta || seta != 0 || pontos.size <= 5 || inclinada) return null
        val x0 = pontos.minOf { it.x }
        val y0 = pontos.minOf { it.y }
        val x1 = pontos.maxOf { it.x }
        val y1 = pontos.maxOf { it.y }
        return Elipse((x0 + x1) / 2f, (y0 + y1) / 2f, (x1 - x0) / 2f, (y1 - y0) / 2f)
    }

    /** Os segmentos retos que a forma tem: a reta, ou os quatro lados do quadrado (girado também). Arcos e círculos não entram. */
    fun segmentos(): List<Pair<PointF, PointF>> {
        if (!forma) return emptyList()
        if (ehReta || semCurva) return listOf(pontos.first() to pontos.last())
        if (seta != 0 || curvavel || pontos.size > 5) return emptyList()
        val c = pontos.take(4)
        return (0..3).map { c[it] to c[(it + 1) % 4] }
    }

    /** A forma com a alça levada até (x, y). [preso]: o ponto já encaixou em outra forma e não se ajusta mais. */
    fun esticado(alca: Int, x: Float, y: Float, preso: Boolean = false): TracoPdf {
        if (composta) return this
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
            if (fechada && (girada || alca > 0)) return esticadaGirada(alca, x, y)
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
                    espessura, cor, marcador, forma, seta, rotulo, giro, preenche, emptyList(), grupo, semBorda,
                )
            }
            val canto = cantoExato(x0, y0, maxOf(x, x0 + 8f), maxOf(y, y0 + 8f))
            val sx = (canto.x - x0) / larg
            val sy = (canto.y - y0) / alt
            pontos.map { PointF(x0 + (it.x - x0) * sx, y0 + (it.y - y0) * sy) }
        }
        return TracoPdf(pagina, novos, espessura, cor, marcador, forma, seta, rotulo, giro, preenche, emptyList(), grupo, semBorda)
    }

    /** Verdadeiro se o ponto está dentro do retângulo que envolve o traço. */
    fun envolve(x: Float, y: Float): Boolean {
        // Linha, seta, cota e arco: só vale em cima da própria linha, não na caixa vazia em volta (que pode ser enorme na diagonal).
        if (composta) return toca(x, y, 14f) || contornos().any { c -> pontoDentro(Pt(x, y), c.map { Pt(it.x, it.y) }) }
        if (!fechada) return toca(x, y, 14f)
        // Figura girada: só dentro da moldura inclinada.
        if (girada) {
            val m = moldura()
            var dentro = false
            var j = m.size - 1
            for (i in m.indices) {
                if ((m[i].y > y) != (m[j].y > y) && x < (m[j].x - m[i].x) * (y - m[i].y) / (m[j].y - m[i].y) + m[i].x) dentro = !dentro
                j = i
            }
            return dentro || toca(x, y, 8f)
        }
        val q = curva()
        return x >= q.minOf { it.x } - 8f && x <= q.maxOf { it.x } + 8f && y >= q.minOf { it.y } - 8f && y <= q.maxOf { it.y } + 8f
    }

    /** Verdadeiro se o ponto está em cima do traço (e não só dentro da área em volta dele). */
    fun toca(x: Float, y: Float, minimo: Float = 8f): Boolean {
        val folga = maxOf(espessura / 2f, minimo)
        return (if (composta) contornos() else listOf(curva())).any { linha -> linha.indices.any { i ->
            val a = linha[i]
            val b = linha.getOrElse(i + 1) { a }
            val dx = b.x - a.x
            val dy = b.y - a.y
            val tam = dx * dx + dy * dy
            val t = if (tam == 0f) 0f else (((x - a.x) * dx + (y - a.y) * dy) / tam).coerceIn(0f, 1f)
            val px = x - (a.x + t * dx)
            val py = y - (a.y + t * dy)
            px * px + py * py <= folga * folga
        } }
    }
}

/** A seta é uma figura cheia; os outros traços são linhas. */
internal fun linhaDoTraco(t: TracoPdf): List<PointF> =
    when {
        t.composta -> t.contornos().flatten()
        ehSetaTracejada(t.seta) -> partesDaTracejada(t.curva(), t.espessura, t.seta).first
        !t.cheia -> t.curva()
        t.curvavel -> contornoCurvo(t.curva(), t.espessura, t.seta)
        else -> contornoSeta(t.pontos[0].x, t.pontos[0].y, t.pontos[1].x, t.pontos[1].y, t.espessura, t.seta)
    }

/** Força do preenchimento de quadrado e círculo quando se liga, de 0 a 1. */
const val ALFA_PREENCHIMENTO = 0.35f

/** Transparência do marcador, na tela e no PDF. */
const val ALFA_MARCADOR = 0.45f
