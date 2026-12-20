package com.wenes.leitorpdf.leitor

import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.core.view.descendants
import androidx.pdf.ExperimentalPdfApi
import androidx.pdf.view.PdfView
import kotlinx.coroutines.launch

// O zoom: até onde vai e como muda.

/** Maior zoom, em vezes o ajuste inicial da página (30 = 3000%). */
internal const val ZOOM_MAXIMO = 30f

/**
 * O componente de PDF para em 25 vezes o tamanho da folha em pontos, sem opção para mais, e volta a esse valor
 * quando a tela se redesenha. Por isso o limite é posto de novo a cada toque, antes de o visor receber o evento.
 * Se o campo mudar de nome numa versão nova, fica o limite do componente.
 */
internal fun EstadoDoLeitor.liberarZoom(raiz: View): Modifier = Modifier.pointerInput(raiz) {
    var visor: PdfView? = null
    val campo = runCatching { PdfView::class.java.getDeclaredField("maxZoom").apply { isAccessible = true } }.getOrNull()
        ?: return@pointerInput
    awaitPointerEventScope {
        while (true) {
            awaitPointerEvent(PointerEventPass.Initial)
            if (zoomBase <= 0f || usaFolha) continue
            val v = visor?.takeIf { it.isAttachedToWindow }
                ?: (raiz.rootView as? ViewGroup)?.descendants?.filterIsInstance<PdfView>()?.firstOrNull()
                ?: continue
            visor = v
            runCatching { campo.setFloat(v, maxOf(v.maxZoom, zoomBase * ZOOM_MAXIMO)) }
        }
    }
}

/** Muda o zoom mantendo o ponto [foco] (na tela) parado, e move a página por [mover] (pinça com dois dedos). */
@OptIn(ExperimentalPdfApi::class)
internal fun EstadoDoLeitor.zoomEm(novo: Float, foco: Offset, mover: Offset = Offset.Zero) {
    if (usaFolha) {
        folha.parar()
        folha.zoomEm(novo, foco, mover, zoomBase)
        return
    }
    escopo.launch {
        estado.zoomScroll {
            val ponto = estado.visibleOffsetToPdfPoint(foco)
            zoomTo(novo)
            val depois = ponto?.let { estado.pdfPointToVisibleOffset(it) }
            val ajuste = if (depois != null && depois.isSpecified) depois - foco else Offset.Zero
            scrollBy(ajuste - mover)
        }
    }
}

/** Muda o zoom para [fator] vezes o ajuste inicial da página, a partir do meio da tela. */
internal fun EstadoDoLeitor.mudarZoom(fator: Float) {
    val base = if (zoomBase > 0f) zoomBase else 1f
    val centro = Offset(tamanhoPdf.width / 2f, tamanhoPdf.height / 2f)
    zoomEm(base * fator.coerceIn(0.25f, ZOOM_MAXIMO), centro)
}
