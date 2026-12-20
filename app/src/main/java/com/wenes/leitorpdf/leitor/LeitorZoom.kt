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

/** Muda o zoom mantendo o ponto [foco] (na tela) parado, e move a página por [mover] (pinça com dois dedos). */
@OptIn(ExperimentalPdfApi::class)
internal fun EstadoDoLeitor.zoomEm(novo: Float, foco: Offset, mover: Offset = Offset.Zero) {
    folha.parar()
    folha.zoomEm(novo, foco, mover, zoomBase)
}

/** Muda o zoom para [fator] vezes o ajuste inicial da página, a partir do meio da tela. */
internal fun EstadoDoLeitor.mudarZoom(fator: Float) {
    val base = if (zoomBase > 0f) zoomBase else 1f
    val centro = Offset(tamanhoPdf.width / 2f, tamanhoPdf.height / 2f)
    zoomEm(base * fator.coerceIn(0.25f, ZOOM_MAXIMO), centro)
}
