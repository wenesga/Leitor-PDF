package com.wenes.leitorpdf.leitor

import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.core.view.descendants
import androidx.pdf.ExperimentalPdfApi
import androidx.pdf.view.PdfView
import kotlin.math.abs
import kotlinx.coroutines.launch

// O zoom: até onde vai, como muda, e a folga que deixa empurrar a folha para além da borda ao desenhar.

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
            if (zoomBase <= 0f) continue
            val v = visor?.takeIf { it.isAttachedToWindow }
                ?: (raiz.rootView as? ViewGroup)?.descendants?.filterIsInstance<PdfView>()?.firstOrNull()
                ?: continue
            visor = v
            runCatching { campo.setFloat(v, maxOf(v.maxZoom, zoomBase * ZOOM_MAXIMO)) }
        }
    }
}

/**
 * Muda o zoom mantendo o ponto [foco] (na tela) parado, e move a página por [mover] (pinça com dois dedos).
 * O que a rolagem não consegue andar, porque a folha chegou à borda, vira folga: a folha sai do lugar junto
 * com as marcações, e a margem pode vir para o meio da tela.
 */
@OptIn(ExperimentalPdfApi::class)
internal fun EstadoDoLeitor.zoomEm(novo: Float, foco: Offset, mover: Offset = Offset.Zero) {
    escopo.launch {
        estado.zoomScroll {
            val ponto = estado.visibleOffsetToPdfPoint(foco)
            zoomTo(novo)
            val depois = ponto?.let { estado.pdfPointToVisibleOffset(it) }
            if (depois != null && depois.isSpecified) scrollBy(depois - foco)
            if (zoomBase <= 0f || novo <= zoomBase * 1.01f) {
                folga = Offset.Zero
                scrollBy(-mover)
                return@zoomScroll
            }
            // Voltando da folga: primeiro ela é desfeita, e só o resto rola a página.
            val (fx, restoX) = desfazer(folga.x, mover.x)
            val (fy, restoY) = desfazer(folga.y, mover.y)
            val resto = Offset(restoX, restoY)
            val ref = meioDaTela()
            val antes = ref?.let { estado.pdfPointToVisibleOffset(it) }
            scrollBy(-resto)
            val apos = ref?.let { estado.pdfPointToVisibleOffset(it) }
            var sobra = Offset.Zero
            if (antes != null && apos != null && antes.isSpecified && apos.isSpecified) sobra = resto - (apos - antes)
            val limiteX = tamanhoPdf.width / 2f
            val limiteY = tamanhoPdf.height / 2f
            folga = Offset(
                (fx + naoAndou(sobra.x, resto.x)).coerceIn(-limiteX, limiteX),
                (fy + naoAndou(sobra.y, resto.y)).coerceIn(-limiteY, limiteY),
            )
        }
    }
}

/**
 * Dedos que movem a folha sem desenhar: no modo Só caneta com zoom (um dedo arrasta, dois dão zoom) e, com a folha
 * empurrada, o toque que começa no vão ao lado dela. Fica na caixa parada, por fora da folha, para o vão também valer.
 */
@OptIn(ExperimentalPdfApi::class)
internal fun EstadoDoLeitor.dedosNaFolha(): Modifier = Modifier.pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val f = ferramenta
        if (!barra || f == null || down.type == PointerType.Stylus) return@awaitEachGesture
        val soCaneta = entrada.somenteCaneta &&
            (f == Ferramenta.Caneta || f == Ferramenta.Marcador || f == Ferramenta.Formas)
        val naFolha = down.position - folga
        val noVao = naFolha.x !in 0f..size.width.toFloat() || naFolha.y !in 0f..size.height.toFloat()
        val ampliado = folga != Offset.Zero || zoomRelativo > 1.01f
        if (!(noVao || (soCaneta && ampliado))) return@awaitEachGesture
        down.consume()
        var dedos = setOf(down.id)
        var centroAntes = down.position
        var distAntes = 0f
        while (true) {
            val ev = awaitPointerEvent(PointerEventPass.Initial)
            // A caneta chegou: estes dedos eram a palma.
            if (ev.changes.any { it.pressed && it.type == PointerType.Stylus }) return@awaitEachGesture
            val ativos = ev.changes.filter { it.pressed }
            ev.changes.forEach { it.consume() }
            if (ativos.isEmpty()) return@awaitEachGesture
            val centro = ativos.fold(Offset.Zero) { soma, c -> soma + c.position } / ativos.size.toFloat()
            val dist = if (ativos.size >= 2) (ativos[0].position - ativos[1].position).getDistance() else 0f
            val agora = ativos.map { it.id }.toSet()
            // Ao pôr ou tirar um dedo, o centro pula: esse evento só atualiza a referência.
            if (agora == dedos) {
                val fator = if (distAntes > 0f && dist > 0f) dist / distAntes else 1f
                val mover = centro - centroAntes
                if (mover != Offset.Zero || fator != 1f) {
                    val base = if (zoomBase > 0f) zoomBase else estado.zoom
                    val novo = (estado.zoom * fator).coerceIn(base * 0.25f, base * ZOOM_MAXIMO)
                    zoomEm(novo, centro - folga, mover)
                }
            }
            dedos = agora
            centroAntes = centro
            distAntes = dist
        }
    }
}

/** A folga depois de um movimento contrário a ela, e o que sobra do movimento. */
private fun desfazer(folga: Float, mover: Float): Pair<Float, Float> = when {
    folga * mover >= 0f -> folga to mover
    abs(mover) <= abs(folga) -> folga + mover to 0f
    else -> 0f to mover + folga
}

/**
 * A rolagem anda em pixels inteiros: diferença de até 2 px é arredondamento, não é borda. Mas, se nada andou de um
 * pedido de 1 px ou mais, é borda: sem isso o arrasto devagar não empurrava a folha.
 */
private fun naoAndou(sobra: Float, pedido: Float): Float {
    val parou = abs(pedido) >= 1f && abs(sobra - pedido) < 0.5f
    return if (sobra * pedido > 0f && (abs(sobra) > 2f || parou)) sobra else 0f
}

/** Muda o zoom para [fator] vezes o ajuste inicial da página, a partir do meio da tela. */
internal fun EstadoDoLeitor.mudarZoom(fator: Float) {
    val base = if (zoomBase > 0f) zoomBase else 1f
    val centro = Offset(tamanhoPdf.width / 2f, tamanhoPdf.height / 2f)
    zoomEm(base * fator.coerceIn(0.25f, ZOOM_MAXIMO), centro)
}
