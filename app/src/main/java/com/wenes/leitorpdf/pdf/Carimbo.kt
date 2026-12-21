package com.wenes.leitorpdf.pdf

import com.wenes.leitorpdf.leitor.Marca
import android.graphics.PointF
import com.tom_roush.pdfbox.cos.COSDictionary
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.PDResources
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.blend.BlendMode
import com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationRubberStamp
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAppearanceDictionary
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAppearanceStream
import com.tom_roush.pdfbox.util.Matrix

// O desenho de uma marcação dentro do PDF, em vetor: um carimbo (anotação Stamp) que qualquer leitor mostra.
//
// [carimbar] monta o carimbo; cada tipo de marcação tem a sua função de desenho.

/** Põe a marcação na página e devolve a página mudada (null quando não há o que pôr). */
internal fun carimbar(doc: PDDocument, item: ItemMarca): COSDictionary? {
    val n = item.caixa?.pagina ?: item.linhas.firstOrNull()?.pagina ?: item.traco?.pagina ?: item.destaque?.pagina ?: return null
    val pagina = doc.getPage(n)
    val folha = Folha(pagina)
    val retangulo = areaDoCarimbo(folha, item) ?: return null

    val aparencia = PDAppearanceStream(doc)
    aparencia.resources = PDResources()
    aparencia.bBox = retangulo
    PDPageContentStream(doc, aparencia).use { cs ->
        item.caixa?.let { desenharCaixa(cs, folha, it) }
        item.traco?.let { if (it.composta) desenharComposta(cs, folha, it) else desenharTraco(cs, folha, it) }
        desenharLinhas(cs, folha, item.linhas)
        item.destaque?.let { desenharDestaque(cs, folha, it) }
    }

    val carimbo = PDAnnotationRubberStamp()
    carimbo.rectangle = retangulo
    carimbo.appearance = PDAppearanceDictionary().apply { setNormalAppearance(aparencia) }
    carimbo.isPrinted = true
    carimbo.page = pagina
    carimbo.cosObject.setString(CHAVE, jsonDoItem(item).toString())
    pagina.annotations = pagina.annotations.apply { add(carimbo) }
    return pagina.cosObject
}

/** Leva um ponto da página como ela aparece na tela (do canto de cima à esquerda) para os eixos do PDF (de baixo). */
private class Folha(pagina: PDPage) {
    val area: PDRectangle = pagina.cropBox
    val giro = ((pagina.rotation % 360) + 360) % 360

    /** Sem contar o giro da página. */
    fun px(x: Float) = area.lowerLeftX + x
    fun py(y: Float) = area.upperRightY - y

    /** Contando o giro. */
    fun ponto(x: Float, y: Float): Pair<Float, Float> = when (giro) {
        90 -> area.lowerLeftX + y to area.lowerLeftY + x
        180 -> area.upperRightX - x to area.lowerLeftY + y
        270 -> area.upperRightX - y to area.upperRightY - x
        else -> px(x) to py(y)
    }
    fun ponto(p: PointF) = ponto(p.x, p.y)
}

/** Área que o carimbo ocupa na página, nos eixos do PDF. Null quando a marcação está vazia. */
private fun areaDoCarimbo(folha: Folha, item: ItemMarca): PDRectangle? {
    with(folha) {
        var esq = Float.MAX_VALUE
        var baixo = Float.MAX_VALUE
        var dir = -Float.MAX_VALUE
        var cima = -Float.MAX_VALUE
        fun caber(p: Pair<Float, Float>, folga: Float) {
            esq = minOf(esq, p.first - folga); dir = maxOf(dir, p.first + folga)
            baixo = minOf(baixo, p.second - folga); cima = maxOf(cima, p.second + folga)
        }
        item.caixa?.let { c ->
            cantosDaCaixa(c).forEach { caber(ponto(it), 4f) }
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
        return PDRectangle(esq, baixo, dir - esq, cima - baixo)
    }
}

/** A transparência guardada no byte alto da cor, de 0 a 1. */
private fun alfaDaCor(cor: Int) = (cor ushr 24) / 255f

private fun PDPageContentStream.corDoFundo(cor: Int) = setNonStrokingColor((cor shr 16) and 0xFF, (cor shr 8) and 0xFF, cor and 0xFF)
private fun PDPageContentStream.corDaLinha(cor: Int) = setStrokingColor((cor shr 16) and 0xFF, (cor shr 8) and 0xFF, cor and 0xFF)

/** Texto ou comentário. */
private fun desenharCaixa(cs: PDPageContentStream, folha: Folha, c: Caixa) {
    val area = folha.area
    cs.saveGraphicsState()
    // A caixa é desenhada em pé; na página girada, o desenho inteiro gira para ficar em pé na tela.
    when (folha.giro) {
        90 -> cs.transform(Matrix(0f, 1f, -1f, 0f, area.lowerLeftX + area.upperRightY, area.lowerLeftY - area.lowerLeftX))
        180 -> cs.transform(Matrix(-1f, 0f, 0f, -1f, area.upperRightX + area.lowerLeftX, area.lowerLeftY + area.upperRightY))
        270 -> cs.transform(Matrix(0f, -1f, 1f, 0f, area.upperRightX - area.upperRightY, area.upperRightY + area.lowerLeftX))
    }
    if (c.giro != 0f) {
        // Gira em volta do centro da caixa (o PDF conta o ângulo ao contrário do da tela).
        val (w, h) = medirCaixa(c)
        val mx = folha.px(c.x + w / 2f)
        val my = folha.py(c.y + h / 2f)
        cs.transform(Matrix.getTranslateInstance(mx, my))
        cs.transform(Matrix.getRotateInstance(-Math.toRadians(c.giro.toDouble()), 0f, 0f))
        cs.transform(Matrix.getTranslateInstance(-mx, -my))
    }
    if (c.comentario) desenharBalao(cs, folha, c)
    desenharTexto(cs, folha, c)
    cs.restoreGraphicsState()
}

/** O fundo do comentário, em cada um dos estilos. */
private fun desenharBalao(cs: PDPageContentStream, folha: Folha, c: Caixa) = with(folha) {
    val e = c.escala
    val margem = margemDe(c) * e
    val layout = c.layoutPronto.first
    val w = medirCaixa(c).first
    val corpo = layout.height / K + 2 * margem
    val gs = PDExtendedGraphicsState()
    gs.nonStrokingAlphaConstant = 0.65f
    cs.saveGraphicsState()
    cs.setGraphicsStateParameters(gs)
    cs.corDoFundo(c.cor)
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
            cs.corDaLinha(c.cor)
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

/** As letras da caixa, linha por linha, como o Android as dividiu na tela. */
private fun desenharTexto(cs: PDPageContentStream, folha: Folha, c: Caixa) = with(folha) {
    val e = c.escala
    val margem = margemDe(c) * e
    val layout = c.layoutPronto.first
    val fonte = if (c.negrito) PDType1Font.HELVETICA_BOLD else PDType1Font.HELVETICA
    val corTexto = if (c.comentario) 0x1A1A1A else c.cor
    cs.corDoFundo(corTexto)
    for (i in 0 until layout.lineCount) {
        val linha = c.texto.substring(layout.getLineStart(i), layout.getLineEnd(i)).trimEnd('\n', '\r')
        if (linha.isBlank()) continue
        val seguro = soComLetrasDa(fonte, linha)
        cs.beginText()
        cs.setFont(fonte, 12f * e * c.tam)
        cs.newLineAtOffset(px(c.x + margem + layout.getLineLeft(i) / K), py(c.y + margem + layout.getLineBaseline(i) / K))
        cs.showText(seguro)
        cs.endText()
    }
}

/** A fonte padrão do PDF só tem letras do alfabeto latino: o resto vira "?". */
private fun soComLetrasDa(fonte: PDType1Font, texto: String) = buildString {
    texto.forEach { ch -> try { fonte.encode(ch.toString()); append(ch) } catch (_: Exception) { append('?') } }
}

/** Figura composta (Pathfinder): todos os contornos num caminho só, o de dentro pintado par ou ímpar e o contorno por cima. */
private fun desenharComposta(cs: PDPageContentStream, folha: Folha, t: TracoPdf) = with(folha) {
    fun caminho() {
        t.contornos().forEach { c ->
            val p = c.map { ponto(it) }
            cs.moveTo(p[0].first, p[0].second)
            p.drop(1).forEach { (x, y) -> cs.lineTo(x, y) }
            cs.closePath()
        }
    }
    cs.saveGraphicsState()
    if (t.preenche > 0f) {
        cs.saveGraphicsState()
        val gs = PDExtendedGraphicsState()
        gs.nonStrokingAlphaConstant = t.preenche * alfaDaCor(t.cor)
        cs.setGraphicsStateParameters(gs)
        cs.corDoFundo(t.cor)
        caminho()
        cs.fillEvenOdd()
        cs.restoreGraphicsState()
    }
    if (!t.soPreenche) {
        val gl = PDExtendedGraphicsState()
        gl.strokingAlphaConstant = alfaDaCor(t.cor)
        cs.setGraphicsStateParameters(gl)
        cs.corDaLinha(t.cor)
        cs.setLineWidth(t.espessura)
        cs.setLineCapStyle(1)
        cs.setLineJoinStyle(1)
        caminho()
        cs.stroke()
    }
    cs.restoreGraphicsState()
}

/** Desenho à mão, marcador ou forma. */
private fun desenharTraco(cs: PDPageContentStream, folha: Folha, t: TracoPdf) = with(folha) {
    cs.saveGraphicsState()
    run {
        val gs = PDExtendedGraphicsState()
        val a = alfaDaCor(t.cor)
        gs.strokingAlphaConstant = (if (t.marcador) ALFA_MARCADOR else 1f) * a
        gs.nonStrokingAlphaConstant = a
        if (t.marcador) gs.blendMode = BlendMode.MULTIPLY
        cs.setGraphicsStateParameters(gs)
    }
    cs.corDaLinha(t.cor)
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
        if (t.preenche > 0f && t.fechada) {
            // O de dentro, com transparência; depois o contorno por cima, inteiro.
            cs.saveGraphicsState()
            val gs = PDExtendedGraphicsState()
            gs.nonStrokingAlphaConstant = t.preenche * alfaDaCor(t.cor)
            cs.setGraphicsStateParameters(gs)
            cs.corDoFundo(t.cor)
            cs.fill()
            cs.restoreGraphicsState()
            // O caminho foi gasto pelo fill: refaz para o contorno.
            if (!t.soPreenche) {
                val (rx, ry) = ponto(linha.first())
                cs.moveTo(rx, ry)
                alvos.forEach { (x, y) -> cs.lineTo(x, y) }
            }
        }
        if (!(t.soPreenche && t.fechada)) cs.stroke()
        // As cabeças da seta tracejada são cheias.
        if (ehSetaTracejada(t.seta)) {
            cs.corDoFundo(t.cor)
            partesDaTracejada(t.curva(), t.espessura, t.seta).second.forEach { cabeca ->
                val ponta = cabeca.map { ponto(it) }
                cs.moveTo(ponta[0].first, ponta[0].second)
                ponta.drop(1).forEach { (x, y) -> cs.lineTo(x, y) }
                cs.closePath()
                cs.fill()
            }
        }
    } else {
        cs.corDoFundo(t.cor)
        cs.closePath()
        cs.fill()
    }
    if (t.escrito.isNotEmpty()) escreverCota(cs, folha, t)
    cs.restoreGraphicsState()
}

/** O número ou texto da cota, acompanhando a linha. */
private fun escreverCota(cs: PDPageContentStream, folha: Folha, t: TracoPdf) = with(folha) {
    val letra = PDType1Font.HELVETICA
    val seguro = soComLetrasDa(letra, t.escrito)
    // O texto nunca fica de cabeça para baixo (na página como aparece, mesmo girada).
    val (pa, pb) = t.pontos.first() to t.pontos.last()
    val inverte = pb.x < pa.x || (pb.x == pa.x && pb.y > pa.y)
    val (ax, ay) = ponto(if (inverte) pb else pa)
    val (bx, by) = ponto(if (inverte) pa else pb)
    val angulo = kotlin.math.atan2(by - ay, bx - ax).toDouble()
    val cos = kotlin.math.cos(angulo).toFloat()
    val sen = kotlin.math.sin(angulo).toFloat()
    val meia = letra.getStringWidth(seguro) / 2000f * LETRA_DA_COTA
    cs.corDoFundo(t.cor)
    cs.beginText()
    cs.setFont(letra, LETRA_DA_COTA)
    cs.setTextMatrix(
        Matrix.getRotateInstance(
            angulo, (ax + bx) / 2f - sen * t.folgaDoTexto - cos * meia, (ay + by) / 2f + cos * t.folgaDoTexto - sen * meia,
        ),
    )
    cs.showText(seguro)
    cs.endText()
}

/** Riscado e sublinhado: linha vetorial na altura medida pela linha de base do texto. */
private fun desenharLinhas(cs: PDPageContentStream, folha: Folha, linhas: List<LinhaPdf>) {
    linhas.forEach { r ->
        cs.corDaLinha(r.cor)
        cs.setLineWidth(r.espessura)
        val (x0, y0) = folha.ponto(r.x1, r.y)
        val (x1, y1) = folha.ponto(r.x2, r.y2)
        cs.moveTo(x0, y0)
        cs.lineTo(x1, y1)
        cs.stroke()
    }
}

/** Marca-texto: blocos transparentes por cima das palavras. */
private fun desenharDestaque(cs: PDPageContentStream, folha: Folha, d: MarcaTexto) {
    val gs = PDExtendedGraphicsState()
    gs.nonStrokingAlphaConstant = (d.cor ushr 24) / 255f
    gs.blendMode = BlendMode.MULTIPLY
    cs.setGraphicsStateParameters(gs)
    cs.corDoFundo(d.cor)
    d.formas.forEach { r ->
        val (ax, ay) = folha.ponto(r.left, r.top)
        val (bx, by) = folha.ponto(r.right, r.bottom)
        cs.addRect(minOf(ax, bx), minOf(ay, by), kotlin.math.abs(bx - ax), kotlin.math.abs(by - ay))
    }
    cs.fill()
}
