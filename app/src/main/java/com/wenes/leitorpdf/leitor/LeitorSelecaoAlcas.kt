@file:SuppressLint("NewApi")
@file:OptIn(ExperimentalPdfApi::class)

package com.wenes.leitorpdf.leitor

import android.annotation.SuppressLint
import android.graphics.PointF
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.pdf.ExperimentalPdfApi
import androidx.pdf.PdfPoint
import com.wenes.leitorpdf.pdf.TracoPdf
import com.wenes.leitorpdf.pdf.anguloEncaixado
import com.wenes.leitorpdf.pdf.escalado
import kotlin.math.atan2
import kotlin.math.hypot

// Redimensionar e girar o conjunto escolhido (ferramenta Selecionar): a alça de tamanho no canto de baixo à direita da caixa
// e a bolinha de girar acima dela. O gesto (selecaoComecar e selecaoAndar, em LeitorSelecao.kt) e o desenho (LeitorSelecaoDesenho.kt)
// perguntam aqui, para os dois concordarem.

/** O que o arrasto dos escolhidos está fazendo. */
internal enum class AcaoDoConjunto { Mover, Esticar, Girar }

/** Folga da caixa em volta dos desenhos, em dp (a mesma do desenho da caixa tracejada). */
internal const val FOLGA_DA_CAIXA = 8f

/** Quanto a bolinha de girar fica acima da caixa, em dp. */
private const val DISTANCIA_DA_BOLINHA = 34f

/** Os pontos que definem o contorno de [t] (a figura composta tem vários contornos). */
private fun pontosDe(t: TracoPdf): List<PointF> = if (t.composta) t.contornos().flatten() else t.curva()

/** A caixa dos [escolhidos], em pontos da página: esquerda, cima, direita, baixo. Só vale se todos estão na mesma página. */
internal fun caixaDoConjunto(escolhidos: List<Marca>): FloatArray? {
    val tracos = escolhidos.mapNotNull { it.traco }
    if (tracos.isEmpty() || tracos.any { it.pagina != tracos[0].pagina }) return null
    val p = tracos.flatMap { pontosDe(it) }
    if (p.isEmpty()) return null
    return floatArrayOf(p.minOf { it.x }, p.minOf { it.y }, p.maxOf { it.x }, p.maxOf { it.y })
}

/** Onde estão, na tela, a alça de tamanho e a bolinha de girar do conjunto. */
internal class AlcasDoConjunto(val tamanho: Offset, val giro: Offset)

internal fun EstadoDoLeitor.alcasDoConjunto(umDp: Float): AlcasDoConjunto? {
    if (ferramenta != Ferramenta.Selecionar || escondido) return null
    val escolhidos = selVarias.filter { it in marcas }
    val caixa = caixaDoConjunto(escolhidos) ?: return null
    val pagina = escolhidos[0].pagina
    val cimaEsq = naTela(PdfPoint(pagina, caixa[0], caixa[1]))
    val baixoDir = naTela(PdfPoint(pagina, caixa[2], caixa[3]))
    if (!cimaEsq.isSpecified || !baixoDir.isSpecified) return null
    val folga = FOLGA_DA_CAIXA * umDp
    val meio = (cimaEsq.x + baixoDir.x) / 2f
    val tamanho = Offset(baixoDir.x + folga, baixoDir.y + folga)
    val acima = Offset(meio, cimaEsq.y - folga - DISTANCIA_DA_BOLINHA * umDp)
    // Colada no alto da tela, a bolinha vai para baixo da caixa.
    val giro = if (acima.y >= 24f * umDp) acima else Offset(meio, baixoDir.y + folga + DISTANCIA_DA_BOLINHA * umDp)
    return AlcasDoConjunto(tamanho, giro)
}

/** Em que alça o dedo desceu em [posicao] (pixels da tela)? Null se em nenhuma. */
internal fun EstadoDoLeitor.alcaEm(posicao: Offset, umDp: Float): AcaoDoConjunto? {
    val a = alcasDoConjunto(umDp) ?: return null
    val raio = 26f * umDp
    return when {
        (posicao - a.giro).getDistance() <= raio -> AcaoDoConjunto.Girar
        (posicao - a.tamanho).getDistance() <= raio -> AcaoDoConjunto.Esticar
        else -> null
    }
}

/** Parte do arrasto com uma alça: leva os [originais] para onde o dedo, de [inicio] a [fim], os põe. */
internal fun transformarConjunto(
    acao: AcaoDoConjunto, originais: List<Marca>, inicio: PdfPoint, fim: PdfPoint,
): List<TracoPdf>? {
    val caixa = caixaDoConjunto(originais) ?: return null
    return when (acao) {
        AcaoDoConjunto.Esticar -> {
            // O canto de cima à esquerda fica parado; a distância dele ao dedo manda no tamanho.
            val d0 = hypot(inicio.x - caixa[0], inicio.y - caixa[1])
            if (d0 < 1f) return null
            val k = (hypot(fim.x - caixa[0], fim.y - caixa[1]) / d0).coerceIn(0.1f, 20f)
            originais.map { it.traco!!.escalado(k, caixa[0], caixa[1]) }
        }
        AcaoDoConjunto.Girar -> {
            val cx = (caixa[0] + caixa[2]) / 2f
            val cy = (caixa[1] + caixa[3]) / 2f
            val a0 = Math.toDegrees(atan2((inicio.y - cy).toDouble(), (inicio.x - cx).toDouble())).toFloat()
            val a1 = Math.toDegrees(atan2((fim.y - cy).toDouble(), (fim.x - cx).toDouble())).toFloat()
            val graus = anguloEncaixado(((a1 - a0) % 360f + 540f) % 360f - 180f)
            originais.map { it.traco!!.girado(graus, cx, cy) }
        }
        AcaoDoConjunto.Mover -> originais.map { it.traco!!.movido(fim.x - inicio.x, fim.y - inicio.y) }
    }
}
