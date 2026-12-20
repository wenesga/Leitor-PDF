@file:SuppressLint("NewApi")
@file:OptIn(ExperimentalPdfApi::class)

package com.wenes.leitorpdf.leitor

import com.wenes.leitorpdf.leitor.Marca
import com.wenes.leitorpdf.pdf.retaExata
import android.annotation.SuppressLint
import android.graphics.PointF
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.unit.dp
import androidx.pdf.ExperimentalPdfApi
import androidx.pdf.PdfPoint

// Os ímãs das formas: com que pontos das vizinhas a forma que está sendo feita ou puxada se alinha.

/**
 * As contas valem para um gesto, na [pagina] em que ele começou (null: começou fora de uma folha, e nada encaixa).
 * As distâncias são medidas na tela, em dp: o encaixe pega igual em qualquer zoom. Em todas, [fora] é a própria
 * forma que está sendo mexida, que não encaixa nela mesma. As guias tracejadas saem em [EstadoDoLeitor.guiaIgual].
 */
internal class Encaixes(
    internal val tela: EstadoDoLeitor,
    densidade: androidx.compose.ui.unit.Density,
    internal val pagina: Int?,
) : androidx.compose.ui.unit.Density by densidade {
    /**
     * Ímã: ponto de outra forma (pontas, meio, centro, cantos) ou cruzamento de duas formas, a até 7 dp do dedo, na
     * mesma página. Com [contorno], sem ponto por perto, vale também qualquer lugar da linha de outra forma.
     */
    fun ima(toque: Offset, fora: Marca?, contorno: Boolean = false): android.graphics.PointF? {
        imaDePonto(toque, fora)?.let { return it }
        cruzamentoPerto(toque, fora)?.let { return it }
        return if (contorno) contornoPerto(toque, fora) else null
    }

    private fun imaDePonto(toque: Offset, fora: Marca?): android.graphics.PointF? {
        if (pagina == null || tela.escondido) return null
        var melhor: android.graphics.PointF? = null
        var menor = 7.dp.toPx()
        tela.marcas.forEach { m ->
            val t = m.traco ?: return@forEach
            if (m === fora || m.pagina != pagina) return@forEach
            t.imas().forEach { q ->
                val o = tela.naTela(PdfPoint(m.pagina, q.x, q.y))
                if (o.isSpecified && (o - toque).getDistance() < menor) {
                    menor = (o - toque).getDistance()
                    melhor = q
                }
            }
        }
        return melhor
    }

    /**
     * Linha reta por perto, quase paralela e de comprimento parecido: a que está sendo
     * desenhada (de [de] até [ate]) fica paralela e do mesmo tamanho.
     */
    private fun igualar(de: android.graphics.PointF, ate: Offset, fora: Marca?): android.graphics.PointF? {
        tela.guiaIgual = null
        if (pagina == null || tela.escondido) return null
        fun naTela(q: android.graphics.PointF) = tela.naTela(PdfPoint(pagina, q.x, q.y))
        val origem = naTela(de)
        if (!origem.isSpecified) return null
        val novo = ate - origem
        val tam = novo.getDistance()
        if (tam < 24.dp.toPx()) return null
        var fim: Offset? = null
        var par: Pair<android.graphics.PointF, android.graphics.PointF>? = null
        var menor = 200.dp.toPx()
        tela.marcas.forEach { m ->
            val t = m.traco ?: return@forEach
            if (m === fora || m.pagina != pagina || !(t.ehReta || t.semCurva)) return@forEach
            val a = naTela(t.pontos.first())
            val b = naTela(t.pontos.last())
            if (!a.isSpecified || !b.isSpecified) return@forEach
            var rumo = b - a
            val outro = rumo.getDistance()
            if (outro < 1f || kotlin.math.abs(outro - tam) > 10.dp.toPx()) return@forEach
            rumo /= outro
            val junto = novo.x * rumo.x + novo.y * rumo.y
            // Até 6 graus de diferença, para qualquer dos dois lados.
            if (kotlin.math.abs(novo.x * rumo.y - novo.y * rumo.x) > tam * 0.105f) return@forEach
            val meio = origem + novo / 2f - (a + b) / 2f
            val afastado = kotlin.math.abs(meio.x * rumo.y - meio.y * rumo.x)
            val corrido = kotlin.math.abs(meio.x * rumo.x + meio.y * rumo.y)
            // Só a vizinha de lado: as duas precisam se sobrepor no sentido da linha.
            if (afastado < menor && afastado > 4.dp.toPx() && corrido < outro) {
                menor = afastado
                fim = origem + rumo * (if (junto < 0) -outro else outro)
                par = if (junto < 0) t.pontos.last() to t.pontos.first() else t.pontos.first() to t.pontos.last()
            }
        }
        val alvo = fim?.let { tela.naFolha(it) } ?: return null
        if (alvo.pageNum != pagina) return null
        val (p1, p2) = par!!
        tela.guiaIgual = listOf(
            PdfPoint(pagina, de.x, de.y), PdfPoint(pagina, p1.x, p1.y),
            PdfPoint(pagina, alvo.x, alvo.y), PdfPoint(pagina, p2.x, p2.y),
        )
        return android.graphics.PointF(alvo.x, alvo.y)
    }

    /**
     * Ponto de outra forma na mesma vertical (linha deitada) ou na mesma horizontal (linha em pé)
     * de uma das [pontas], a até 10 dp. Devolve a ponta, quanto ela anda e o ponto que alinhou.
     */
    fun alinhar(pontas: List<Offset>, deitada: Boolean, fora: Marca?): Triple<Offset, Offset, android.graphics.PointF>? {
        if (pagina == null || tela.escondido) return null
        var melhor: Triple<Offset, Offset, android.graphics.PointF>? = null
        var menor = 10.dp.toPx()
        tela.marcas.forEach { m ->
            val t = m.traco ?: return@forEach
            if (m === fora || !t.forma || m.pagina != pagina) return@forEach
            t.imas().forEach { q ->
                val o = tela.naTela(PdfPoint(m.pagina, q.x, q.y))
                if (!o.isSpecified) return@forEach
                pontas.forEach { ponta ->
                    val falta = if (deitada) o.x - ponta.x else o.y - ponta.y
                    val longe = kotlin.math.abs(if (deitada) o.y - ponta.y else o.x - ponta.x)
                    if (kotlin.math.abs(falta) < menor && longe < 300.dp.toPx()) {
                        menor = kotlin.math.abs(falta)
                        melhor = Triple(ponta, if (deitada) Offset(falta, 0f) else Offset(0f, falta), q)
                    }
                }
            }
        }
        return melhor
    }

    /**
     * A ponta que está sendo puxada, com a outra em [de]: primeiro alinha com as vizinhas;
     * sem alinhamento, iguala o comprimento. [reta] mantém a linha na horizontal ou vertical.
     */
    fun encaixarPonta(de: android.graphics.PointF, ate: Offset, fora: Marca?, reta: Boolean): android.graphics.PointF? {
        val r = encaixarPontaBase(de, ate, fora, reta)
        if (!reta || pagina == null) return r
        // Paralela a um lado de forma por perto: o comprimento gruda na linha do canto (extensão da cota).
        val fim = r?.let { tela.naTela(PdfPoint(pagina, it.x, it.y)) }?.takeIf { it.isSpecified } ?: ate
        return colarNoCanto(de, fim, fora) ?: r
    }

    private fun encaixarPontaBase(de: android.graphics.PointF, ate: Offset, fora: Marca?, reta: Boolean): android.graphics.PointF? {
        tela.guiaIgual = null
        if (pagina == null) return null
        val origem = tela.naTela(PdfPoint(pagina, de.x, de.y))
        if (!origem.isSpecified) return null
        if ((ate - origem).getDistance() < 24.dp.toPx()) return null
        // Tangente, perpendicular e contorno valem para a reta que o dedo puxa, antes de ela virar 30, 45 ou 60 graus.
        if (reta) {
            geometriaDaPonta(de, ate, fora)?.let { return it }
            paraleloAoLado(de, ate, fora)?.let { return it }
            contornoPerto(ate, fora)?.let { c ->
                tela.imaAtivo = PdfPoint(pagina, c.x, c.y)
                return c
            }
        }
        val ponta = if (!reta) ate else retaExata(origem.x, origem.y, ate.x, ate.y).let { Offset(it.x, it.y) }
        val deitada = kotlin.math.abs(ponta.x - origem.x) >= kotlin.math.abs(ponta.y - origem.y)
        // Linha num ângulo que encaixou (15, 30, 45, 60...): alinhar com o ponto de outra forma anda ao longo dela,
        // senão o ângulo exato se perderia.
        val rumo = ponta - origem
        val inclinada = reta && kotlin.math.abs(rumo.x) > 0.5f && kotlin.math.abs(rumo.y) > 0.5f &&
            com.wenes.leitorpdf.pdf.pontaNoAngulo(ate.x - origem.x, ate.y - origem.y) != null
        alinhar(listOf(ponta), deitada, fora)?.let { (p, falta0, q) ->
            val falta = if (!inclinada) falta0 else rumo * (if (deitada) falta0.x / rumo.x else falta0.y / rumo.y)
            val alvo = tela.naFolha(p + falta)
            if (alvo != null && alvo.pageNum == pagina) {
                tela.guiaIgual = listOf(PdfPoint(pagina, q.x, q.y), alvo)
                return android.graphics.PointF(alvo.x, alvo.y)
            }
        }
        return if (reta) igualar(de, ate, fora) else null
    }
}
