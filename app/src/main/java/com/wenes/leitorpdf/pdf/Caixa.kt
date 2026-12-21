package com.wenes.leitorpdf.pdf

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint

// Texto e comentário colocados na página: tamanho e desenho na tela. No arquivo, quem desenha é o Carimbo.kt.

/** Altura do rabinho do balão de comentário, em pontos do PDF. */
internal const val RABINHO = 8f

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
    /** Giro em graus (sentido horário na tela), em volta do centro da caixa sem giro. */
    val giro: Float = 0f,
    /** Mesmo número (maior que 0) = mesmo grupo; 0 é sem grupo. */
    val grupo: Int = 0,
) {
    fun copia(
        x: Float = this.x, y: Float = this.y, texto: String = this.texto, cor: Int = this.cor, escala: Float = this.escala,
        larg: Float = this.larg, tam: Float = this.tam, estilo: Int = this.estilo,
        negrito: Boolean = this.negrito, alinhar: Int = this.alinhar, giro: Float = this.giro, grupo: Int = this.grupo,
    ) = Caixa(pagina, x, y, texto, comentario, cor, escala, larg, tam, estilo, negrito, alinhar, giro, grupo)

    /** O texto é medido uma vez por caixa (e não a cada quadro desenhado): sem tremer ao mexer nas alças. */
    val layoutPronto: Pair<StaticLayout, TextPaint> by lazy(LazyThreadSafetyMode.NONE) { layoutDaCaixa(this) }
}

internal fun margemDe(c: Caixa) = if (c.comentario) 6f else 0f

internal fun temRabo(c: Caixa) = c.comentario && c.estilo == 0

private fun raboDe(c: Caixa) = if (temRabo(c)) RABINHO else 0f

/** Raio dos cantos de cada estilo; [corpo] e [w] na mesma unidade de [unidade]. */
internal fun raioDe(c: Caixa, corpo: Float, w: Float, unidade: Float): Float = when (c.estilo) {
    2, 3 -> 0f
    else -> 4f * unidade
}

// O texto é medido e desenhado 10 vezes maior e reduzido depois: as letras ficam nítidas em qualquer zoom.
internal const val K = 10f

private fun layoutDaCaixa(c: Caixa): Pair<StaticLayout, TextPaint> {
    val pincel = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 12f * K * c.escala * c.tam
        color = if (c.comentario) 0xFF1A1A1A.toInt() else (c.cor or (0xFF shl 24))
        if (c.negrito) typeface = Typeface.DEFAULT_BOLD
    }
    val alinhamento = when (c.alinhar) {
        1 -> Layout.Alignment.ALIGN_CENTER
        2 -> Layout.Alignment.ALIGN_OPPOSITE
        else -> Layout.Alignment.ALIGN_NORMAL
    }
    fun montar(largura: Int) = StaticLayout.Builder.obtain(c.texto, 0, c.texto.length, pincel, largura)
        .setAlignment(alinhamento).build()
    if (c.larg > 0f) {
        // Largura escolhida: o texto quebra dentro dela (menos a margem do balão).
        return montar(((c.larg - 2f * margemDe(c)) * K * c.escala).toInt().coerceAtLeast(K.toInt())) to pincel
    }
    // Largura automática: quebra em 220 e depois ajusta à linha mais larga, para o alinhamento valer.
    val primeiro = montar((220f * K * c.escala).toInt())
    return montar(kotlin.math.ceil(larguraDoTexto(primeiro)).toInt().coerceAtLeast(1)) to pincel
}

private fun larguraDoTexto(l: StaticLayout): Float {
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
fun desenharCaixa(tela: Canvas, c: Caixa, esq: Float, topo: Float, pxPorPonto: Float) {
    val (layout, _) = c.layoutPronto
    val e = c.escala
    val margem = margemDe(c) * K * e
    val rabo = raboDe(c) * K * e
    val w = if (c.larg > 0f) c.larg * K * e else kotlin.math.ceil(larguraDoTexto(layout) + 2 * margem)
    val corpo = layout.height + 2 * margem
    tela.save()
    if (c.giro != 0f) tela.rotate(c.giro, esq + w / K * pxPorPonto / 2f, topo + (corpo + rabo) / K * pxPorPonto / 2f)
    tela.translate(esq, topo)
    tela.scale(pxPorPonto / K, pxPorPonto / K)
    if (c.comentario) {
        val enchimento = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = (c.cor and 0x00FFFFFF) or (0xA6 shl 24)
        }
        val raio = raioDe(c, corpo, w, K * e)
        when (c.estilo) {
            3 -> {
                // Nota: canto de cima à direita dobrado.
                val d = 10f * K * e
                val nota = Path().apply {
                    moveTo(0f, 0f); lineTo(w - d, 0f); lineTo(w, d); lineTo(w, corpo); lineTo(0f, corpo); close()
                }
                tela.drawPath(nota, enchimento)
                val dobra = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    val r = (((c.cor shr 16) and 0xFF) * 0.75f).toInt()
                    val g = (((c.cor shr 8) and 0xFF) * 0.75f).toInt()
                    val b = ((c.cor and 0xFF) * 0.75f).toInt()
                    color = (0xD0 shl 24) or (r shl 16) or (g shl 8) or b
                }
                val canto = Path().apply { moveTo(w - d, 0f); lineTo(w - d, d); lineTo(w, d); close() }
                tela.drawPath(canto, dobra)
            }
            4 -> {
                val linha = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 1.5f * K * e
                    color = c.cor or (0xFF shl 24)
                }
                tela.drawRoundRect(0f, 0f, w, corpo, raio, raio, linha)
            }
            else -> tela.drawRoundRect(0f, 0f, w, corpo, raio, raio, enchimento)
        }
        if (temRabo(c)) {
            val rabinho = Path().apply {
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

/** Os quatro cantos da caixa (cima esquerda, cima direita, baixo direita, baixo esquerda), já com o giro, em pontos da página. */
fun cantosDaCaixa(c: Caixa): List<android.graphics.PointF> {
    val (w, h) = medirCaixa(c)
    val mx = c.x + w / 2f
    val my = c.y + h / 2f
    val r = Math.toRadians(c.giro.toDouble())
    val co = kotlin.math.cos(r).toFloat()
    val si = kotlin.math.sin(r).toFloat()
    return listOf(-1f to -1f, 1f to -1f, 1f to 1f, -1f to 1f).map { (a, b) ->
        val dx = a * w / 2f
        val dy = b * h / 2f
        android.graphics.PointF(mx + dx * co - dy * si, my + dx * si + dy * co)
    }
}

/** O ponto ([x], [y]) está dentro da caixa (com [folga] em volta), levando o giro em conta? */
fun Caixa.contem(x: Float, y: Float, folga: Float = 0f): Boolean {
    val (w, h) = medirCaixa(this)
    val mx = this.x + w / 2f
    val my = this.y + h / 2f
    val r = Math.toRadians(-giro.toDouble())
    val dx = x - mx
    val dy = y - my
    val lx = dx * kotlin.math.cos(r).toFloat() - dy * kotlin.math.sin(r).toFloat()
    val ly = dx * kotlin.math.sin(r).toFloat() + dy * kotlin.math.cos(r).toFloat()
    return kotlin.math.abs(lx) <= w / 2f + folga && kotlin.math.abs(ly) <= h / 2f + folga
}

/** O ponto ([x], [y]) da caixa sem giro, levado para onde ele fica com o giro (em volta do centro). */
fun Caixa.comGiro(x: Float, y: Float): android.graphics.PointF {
    if (giro == 0f) return android.graphics.PointF(x, y)
    val (w, h) = medirCaixa(this)
    val mx = this.x + w / 2f
    val my = this.y + h / 2f
    val r = Math.toRadians(giro.toDouble())
    val co = kotlin.math.cos(r).toFloat()
    val si = kotlin.math.sin(r).toFloat()
    val dx = x - mx
    val dy = y - my
    return android.graphics.PointF(mx + dx * co - dy * si, my + dx * si + dy * co)
}
