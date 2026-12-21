@file:SuppressLint("NewApi")
@file:OptIn(ExperimentalPdfApi::class)

package com.wenes.leitorpdf.leitor

import android.annotation.SuppressLint
import android.graphics.PointF
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.pdf.ExperimentalPdfApi
import androidx.pdf.PdfPoint
import com.wenes.leitorpdf.pdf.Caixa
import com.wenes.leitorpdf.pdf.TracoPdf
import com.wenes.leitorpdf.pdf.anguloEncaixado
import com.wenes.leitorpdf.pdf.escalado
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

// Redimensionar e girar o conjunto escolhido (ferramenta Selecionar). O quadro em volta dos desenhos gira junto com eles
// (como a moldura de uma forma girada), com a alça de tamanho no canto de baixo à direita e a bolinha de girar acima do lado de cima.
// O gesto (LeitorSelecao.kt) e o desenho (LeitorSelecaoDesenho.kt) perguntam aqui, para os dois concordarem.

/** O que o arrasto dos escolhidos está fazendo. */
internal enum class AcaoDoConjunto { Mover, Esticar, Girar, Apagar }

/** Folga do quadro em volta dos desenhos, em dp. */
internal const val FOLGA_DA_CAIXA = 8f

/** Quanto a bolinha de girar fica afastada do quadro, em dp. */
private const val DISTANCIA_DA_BOLINHA = 34f

/** Os pontos que definem o contorno de [t] (a figura composta tem vários contornos). */
private fun pontosDe(t: TracoPdf): List<PointF> = if (t.composta) t.contornos().flatten() else t.curva()

/** Os pontos que definem a marcação: o contorno do desenho ou os quatro cantos da caixa de texto ou comentário. */
private fun pontosDaMarca(m: Marca): List<PointF> = m.traco?.let { pontosDe(it) }
    ?: m.formas.flatMap { r -> listOf(PointF(r.left, r.top), PointF(r.right, r.top), PointF(r.right, r.bottom), PointF(r.left, r.bottom)) }

/**
 * O menor retângulo inclinado [graus] que cerca os [escolhidos], em pontos da página: cima à esquerda, cima à direita,
 * baixo à direita, baixo à esquerda (no sentido do quadro). Só vale se todos estão na mesma página.
 */
internal fun molduraDoConjunto(escolhidos: List<Marca>, graus: Float): List<PointF>? {
    val itens = escolhidos.filter { it.traco != null || it.caixa != null }
    if (itens.isEmpty() || itens.any { it.pagina != itens[0].pagina }) return null
    val p = itens.flatMap { pontosDaMarca(it) }
    if (p.isEmpty()) return null
    val r = Math.toRadians(graus.toDouble())
    val c = cos(r).toFloat()
    val s = sin(r).toFloat()
    // Nos eixos do quadro: u anda ao longo do lado de cima, v para baixo.
    val u = p.map { it.x * c + it.y * s }
    val v = p.map { -it.x * s + it.y * c }
    val u0 = u.min(); val u1 = u.max(); val v0 = v.min(); val v1 = v.max()
    fun ponto(a: Float, b: Float) = PointF(a * c - b * s, a * s + b * c)
    return listOf(ponto(u0, v0), ponto(u1, v0), ponto(u1, v1), ponto(u0, v1))
}

/** Os cantos do quadro na tela, afastados [folga] pixels para fora. */
internal fun EstadoDoLeitor.quadroDoConjunto(folga: Float): List<Offset>? {
    if (ferramenta != Ferramenta.Selecionar || escondido) return null
    val escolhidos = selVarias.filter { it in marcas }
    val m = molduraDoConjunto(escolhidos, giroSel) ?: return null
    val pagina = escolhidos[0].pagina
    val c = m.map { naTela(PdfPoint(pagina, it.x, it.y)) }
    if (c.any { !it.isSpecified }) return null
    val u = c[1] - c[0]
    val v = c[3] - c[0]
    if (u.getDistance() < 1f || v.getDistance() < 1f) return null
    val eu = u / u.getDistance() * folga
    val ev = v / v.getDistance() * folga
    return listOf(c[0] - eu - ev, c[1] + eu - ev, c[2] + eu + ev, c[3] - eu + ev)
}

/** Onde estão, na tela, a alça de tamanho e a bolinha de girar do conjunto. */
internal class AlcasDoConjunto(val tamanho: Offset, val giro: Offset, val lixeira: Offset)

internal fun EstadoDoLeitor.alcasDoConjunto(umDp: Float): AlcasDoConjunto? {
    val q = quadroDoConjunto(FOLGA_DA_CAIXA * umDp) ?: return null
    val cima = (q[0] + q[1]) / 2f
    val baixo = (q[2] + q[3]) / 2f
    val d = cima - baixo
    if (d.getDistance() < 1f) return null
    val rumo = d / d.getDistance()
    val acima = cima + rumo * (DISTANCIA_DA_BOLINHA * umDp)
    // Colado no alto da tela, o botão vai para baixo do quadro.
    val giro = if (acima.y >= 24f * umDp) acima else baixo - rumo * (DISTANCIA_DA_BOLINHA * umDp)
    // A lixeira fica ao lado do botão de girar, no rumo do lado de cima do quadro (para a esquerda; para a direita se faltar espaço).
    val lado = (q[1] - q[0]).let { it / it.getDistance() }
    val esquerda = giro - lado * (40f * umDp)
    val lixeira = if (esquerda.x >= 24f * umDp) esquerda else giro + lado * (40f * umDp)
    return AlcasDoConjunto(q[2], giro, lixeira)
}

/** Em que alça o dedo desceu em [posicao] (pixels da tela)? Null se em nenhuma. */
internal fun EstadoDoLeitor.alcaEm(posicao: Offset, umDp: Float): AcaoDoConjunto? {
    val a = alcasDoConjunto(umDp) ?: return null
    val raio = 26f * umDp
    return when {
        (posicao - a.giro).getDistance() <= raio -> AcaoDoConjunto.Girar
        (posicao - a.lixeira).getDistance() <= raio -> AcaoDoConjunto.Apagar
        (posicao - a.tamanho).getDistance() <= raio -> AcaoDoConjunto.Esticar
        else -> null
    }
}

/** O que sai de um arrasto do conjunto: as marcações como ficam e o ângulo novo do quadro. */
internal class ConjuntoMexido(val marcas: List<Marca>, val graus: Float)

/**
 * Leva uma marcação pela [conta] dos desenhos. Texto e comentário acompanham: mudam de lugar e, ao esticar, de tamanho.
 * Ao girar, a caixa vai para onde o giro leva o centro dela, mas fica em pé (a caixa não gira).
 */
private fun mexida(m: Marca, desenho: (TracoPdf) -> TracoPdf, caixa: (Caixa, Float, Float) -> Caixa): Marca {
    m.traco?.let { return Marca(m.pagina, emptyList(), 0, traco = desenho(it)) }
    val c = m.caixa ?: return m
    val r = m.formas.firstOrNull() ?: return m
    return caixaDaMarca(caixa(c, r.width(), r.height()))
}

/** Leva os [originais] (com o quadro inclinado [graus0]) para onde o dedo, de [inicio] a [fim], os põe. */
internal fun transformarConjunto(
    acao: AcaoDoConjunto, originais: List<Marca>, graus0: Float, inicio: PdfPoint, fim: PdfPoint,
): ConjuntoMexido? {
    val m = molduraDoConjunto(originais, graus0) ?: return null
    return when (acao) {
        AcaoDoConjunto.Esticar -> {
            // O canto de cima à esquerda do quadro fica parado; a distância dele ao dedo manda no tamanho.
            val d0 = hypot(inicio.x - m[0].x, inicio.y - m[0].y)
            if (d0 < 1f) return null
            val k = (hypot(fim.x - m[0].x, fim.y - m[0].y) / d0).coerceIn(0.1f, 20f)
            ConjuntoMexido(originais.map { o ->
                mexida(o, { it.escalado(k, m[0].x, m[0].y) }) { c, _, _ ->
                    c.copia(x = m[0].x + (c.x - m[0].x) * k, y = m[0].y + (c.y - m[0].y) * k, escala = c.escala * k)
                }
            }, graus0)
        }
        AcaoDoConjunto.Girar -> {
            val cx = (m[0].x + m[2].x) / 2f
            val cy = (m[0].y + m[2].y) / 2f
            val a0 = Math.toDegrees(atan2((inicio.y - cy).toDouble(), (inicio.x - cx).toDouble())).toFloat()
            val a1 = Math.toDegrees(atan2((fim.y - cy).toDouble(), (fim.x - cx).toDouble())).toFloat()
            val delta = ((a1 - a0) % 360f + 540f) % 360f - 180f
            // O encaixe de 15 em 15 graus vale para o ângulo do quadro, não só para o giro deste arrasto.
            val total = (anguloEncaixado(graus0 + delta) % 360f + 360f) % 360f
            val r = Math.toRadians((total - graus0).toDouble())
            val co = cos(r).toFloat()
            val si = sin(r).toFloat()
            ConjuntoMexido(originais.map { o ->
                mexida(o, { it.girado(total - graus0, cx, cy) }) { c, w, h ->
                    val mx = c.x + w / 2f - cx
                    val my = c.y + h / 2f - cy
                    c.copia(x = cx + mx * co - my * si - w / 2f, y = cy + mx * si + my * co - h / 2f)
                }
            }, total)
        }
        AcaoDoConjunto.Apagar -> ConjuntoMexido(originais, graus0)
        AcaoDoConjunto.Mover -> {
            val dx = fim.x - inicio.x
            val dy = fim.y - inicio.y
            ConjuntoMexido(originais.map { o -> mexida(o, { it.movido(dx, dy) }) { c, _, _ -> c.copia(x = c.x + dx, y = c.y + dy) } }, graus0)
        }
    }
}
