@file:SuppressLint("NewApi")
@file:OptIn(ExperimentalPdfApi::class)

package com.wenes.leitorpdf.leitor

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.Rect
import android.graphics.RectF
import android.util.Size
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.pdf.ExperimentalPdfApi
import androidx.pdf.PdfDocument
import androidx.pdf.models.FormWidgetInfo
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

// O desenho das folhas na tela própria. Cada página tem uma imagem leve, inteira, e por cima um recorte nítido
// só do que aparece. A imagem velha fica na tela, esticada, até a nova ficar pronta: por isso a letra não pisca.

/** Recorte nítido: a imagem, onde ela fica na página (em pontos) e o zoom em que foi feita. */
private class Recorte(val imagem: Bitmap, val area: RectF, val zoom: Float, val versao: Int)

private suspend fun desenhar(doc: PdfDocument, pagina: Int, inteira: Size, parte: Rect?): Bitmap? = try {
    doc.getPageBitmapSource(pagina).use { if (parte == null) it.getBitmap(inteira) else it.getBitmap(inteira, parte) }
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    android.util.Log.e("LeitorPdf", "folha $pagina", e)
    null
}

@Composable
internal fun EstadoDoLeitor.FolhaNaTela(entrada: EntradaDoLeitor, doc: PdfDocument) {
    val folha = folha
    val leves = remember(doc) { mutableStateMapOf<Int, Bitmap>() }
    val nitidas = remember(doc) { mutableStateMapOf<Int, Recorte>() }
    val versaoLeve = remember(doc) { HashMap<Int, Int>() }
    LaunchedEffect(doc) { camposCache.clear() }
    folha.folga = with(LocalDensity.current) { FOLGA_DA_FOLHA.toPx() }
    folha.livre = barra
    LaunchedEffect(barra) { if (!barra) folha.enquadrar() }

    LaunchedEffect(doc) {
        try {
            folha.medir(
                doc.getPageInfos(0 until doc.pageCount)
                    .map { androidx.compose.ui.geometry.Size(it.width.toFloat(), it.height.toFloat()) },
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.e("LeitorPdf", "medidas", e)
        }
    }
    LaunchedEffect(doc, folha.paginas, folha.tela) {
        folha.posicionar(entrada.paginaInicial)
        if (folha.pronta) {
            zoomBase = folha.ajuste()
            restaurou = true
        }
    }

    // Os campos de formulário das páginas que aparecem, para marcá-los na tela.
    LaunchedEffect(doc) {
        snapshotFlow { folha.visiveis() to folha.mudancas }.collectLatest { (vistas, _) ->
            for (i in vistas) {
                try {
                    camposDaPagina(doc, i)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    android.util.Log.e("LeitorPdf", "campos", e)
                }
            }
        }
    }

    // As imagens leves: das páginas na tela e de uma vizinha de cada lado.
    LaunchedEffect(doc) {
        snapshotFlow { Triple(folha.visiveis(), folha.tela.width, folha.mudancas) }.collectLatest { (vistas, larguraTela, _) ->
            if (vistas.isEmpty() || larguraTela == 0) return@collectLatest
            val perto = (vistas.first - 1).coerceAtLeast(0)..(vistas.last + 1).coerceAtMost(folha.paginas.lastIndex)
            leves.keys.filter { it !in perto }.forEach { leves.remove(it) }
            nitidas.keys.filter { it !in vistas }.forEach { nitidas.remove(it) }
            for (i in vistas + perto.filter { it !in vistas }) {
                if (i in leves && versaoLeve[i] == folha.versaoDe(i)) continue
                val versao = folha.versaoDe(i)
                val p = folha.paginas[i]
                val w = min(larguraTela, 1600)
                val tamanho = Size(w, (w * p.height / p.width).roundToInt().coerceAtLeast(1))
                desenhar(doc, i, tamanho, null)?.let {
                    leves[i] = it
                    versaoLeve[i] = versao
                }
            }
        }
    }

    // Os recortes nítidos: pedidos quando o gesto dá uma parada.
    LaunchedEffect(doc) {
        snapshotFlow { Triple(folha.zoom, folha.desloc, folha.tela) to (folha.mudancas to restaurou) }.collectLatest { (estadoDaTela, _) ->
            val (zoom, _, tela) = estadoDaTela
            if (!folha.pronta) return@collectLatest
            delay(80)
            for (i in folha.visiveis()) {
                val p = folha.paginas[i]
                val cheia = Size((p.width * zoom).roundToInt().coerceAtLeast(1), (p.height * zoom).roundToInt().coerceAtLeast(1))
                val leve = leves[i]
                val versao = folha.versaoDe(i)
                if (leve != null && leve.width >= cheia.width && versaoLeve[i] == versao) {
                    nitidas.remove(i)
                    continue
                }
                val canto = folha.cantoDe(i)
                // O que aparece da página, com uma sobra em volta para rolar um pouco sem ficar macio.
                fun parte(folga: Float) = Rect(
                    floor(-canto.x - tela.width * folga).toInt().coerceIn(0, cheia.width),
                    floor(-canto.y - tela.height * folga).toInt().coerceIn(0, cheia.height),
                    ceil(tela.width * (1 + folga) - canto.x).toInt().coerceIn(0, cheia.width),
                    ceil(tela.height * (1 + folga) - canto.y).toInt().coerceIn(0, cheia.height),
                )
                val visto = parte(0f)
                if (visto.isEmpty) continue
                val sx = cheia.width / p.width
                val sy = cheia.height / p.height
                val antigo = nitidas[i]
                if (antigo != null && antigo.zoom == zoom && antigo.versao == versao &&
                    antigo.area.contains(visto.left / sx + 0.01f, visto.top / sy + 0.01f, visto.right / sx - 0.01f, visto.bottom / sy - 0.01f)
                ) continue
                val r = parte(0.15f)
                desenhar(doc, i, cheia, r)?.let {
                    nitidas[i] = Recorte(it, RectF(r.left / sx, r.top / sy, r.right / sx, r.bottom / sy), zoom, versao)
                }
            }
            if (restaurou) soltarFolha(doc)
        }
    }

    val claro = !entrada.noturno && MaterialTheme.colorScheme.background.luminance() > 0.5f
    val fundo = if (claro) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.background
    val tintas = remember {
        val papel = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE }
        val imagem = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)
        papel to imagem
    }
    val primaria = MaterialTheme.colorScheme.primary
    val realce = remember(primaria) { android.graphics.Paint().apply { color = primaria.copy(alpha = 0.14f).toArgb() } }
    androidx.compose.foundation.Canvas(
        Modifier.fillMaxSize().clipToBounds().onSizeChanged { folha.medirTela(it) }.then(navegarNaFolha()),
    ) {
        val (papel, imagem) = tintas
        // No noturno o fundo já sai preto do filtro de cores: aqui vai o branco que será invertido.
        drawRect(if (entrada.noturno) androidx.compose.ui.graphics.Color.White else fundo)
        if (claro) papel.setShadowLayer(6.dp.toPx(), 0f, 1.5.dp.toPx(), 0x40000000) else papel.clearShadowLayer()
        drawIntoCanvas { canvas ->
            for (i in folha.visiveis()) {
                val p = folha.paginas[i]
                val c = folha.cantoDe(i)
                val z = folha.zoom
                val area = RectF(c.x, c.y, c.x + p.width * z, c.y + p.height * z)
                canvas.nativeCanvas.drawRect(area, papel)
                leves[i]?.let { canvas.nativeCanvas.drawBitmap(it, null, area, imagem) }
                nitidas[i]?.let {
                    val a = it.area
                    canvas.nativeCanvas.drawBitmap(
                        it.imagem, null,
                        RectF(c.x + a.left * z, c.y + a.top * z, c.x + a.right * z, c.y + a.bottom * z), imagem,
                    )
                }
                // Campos para preencher: uma cor suave por cima, como no formulário de papel.
                camposCache[i]?.forEach { campo ->
                    if (campo.isReadOnly || campo.widgetType == FormWidgetInfo.WIDGET_TYPE_PUSHBUTTON) return@forEach
                    val r = campo.widgetRect
                    canvas.nativeCanvas.drawRect(c.x + r.left * z, c.y + r.top * z, c.x + r.right * z, c.y + r.bottom * z, realce)
                }
            }
        }
    }
}
