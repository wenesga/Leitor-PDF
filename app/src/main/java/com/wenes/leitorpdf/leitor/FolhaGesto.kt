package com.wenes.leitorpdf.leitor

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.AnimationVector2D
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.splineBasedDecay
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

// O toque na tela própria quando nenhuma ferramenta pegou o dedo: rolar, dois dedos e toque duplo.

/**
 * Um dedo rola (e continua um pouco ao soltar), dois dedos movem e ampliam juntos, dois toques alternam o zoom.
 * O toque que a marcação consumiu ([gestoDeMarcacao]) não chega a mover nada.
 */
internal fun EstadoDoLeitor.navegarNaFolha(): Modifier = Modifier.pointerInput(Unit) {
    val queda = splineBasedDecay<Offset>(this)
    var toqueEm = 0L
    var toqueOnde = Offset.Zero
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        folha.parar()
        if (down.isConsumed) return@awaitEachGesture
        val velocidade = VelocityTracker()
        velocidade.addPosition(down.uptimeMillis, down.position)
        var andou = false
        var pinca = false
        var fim = down.uptimeMillis
        // Segurar o dedo parado, sem ferramenta, seleciona a palavra.
        var segurou = false
        val prazo = android.os.SystemClock.uptimeMillis() + viewConfiguration.longPressTimeoutMillis
        while (true) {
            val ev = if (ferramenta == null && !andou && !segurou) {
                withTimeoutOrNull((prazo - android.os.SystemClock.uptimeMillis()).coerceAtLeast(1L)) { awaitPointerEvent() }
            } else {
                awaitPointerEvent()
            }
            if (ev == null) {
                segurou = true
                selecionarPalavra(down.position)
                continue
            }
            if (ev.changes.any { it.isConsumed }) return@awaitEachGesture
            val dedos = ev.changes.filter { it.pressed }
            if (dedos.isEmpty()) {
                fim = ev.changes.first().uptimeMillis
                break
            }
            if (segurou) {
                ev.changes.forEach { it.consume() }
                continue
            }
            if (dedos.size >= 2) {
                pinca = true
                andou = true
                folha.zoomEm(folha.zoom * ev.calculateZoom(), ev.calculateCentroid(), ev.calculatePan(), zoomBase)
            } else {
                val c = dedos.first()
                if (!andou && (c.position - down.position).getDistance() > viewConfiguration.touchSlop) andou = true
                if (andou) folha.arrastar(ev.calculatePan())
                if (!pinca) velocidade.addPosition(c.uptimeMillis, c.position)
            }
            if (andou) ev.changes.forEach { it.consume() }
        }
        if (segurou) return@awaitEachGesture
        if (andou) {
            if (!pinca) {
                val v = velocidade.calculateVelocity()
                folha.inercia = escopo.launch {
                    var antes = Offset.Zero
                    AnimationState(Offset.VectorConverter, Offset.Zero, AnimationVector2D(v.x, v.y)).animateDecay(queda) {
                        folha.arrastar(value - antes)
                        antes = value
                    }
                }
            }
        } else if (ferramenta == null && fim - down.uptimeMillis < viewConfiguration.longPressTimeoutMillis) {
            tocarNaFolha(down.position)
            if (down.uptimeMillis - toqueEm < viewConfiguration.doubleTapTimeoutMillis &&
                (down.position - toqueOnde).getDistance() < 48.dp.toPx()
            ) {
                toqueEm = 0L
                val ampliar = zoomRelativo < 1.5f
                val onde = down.position
                folha.inercia = escopo.launch {
                    if (ampliar) {
                        animate(folha.zoom, zoomBase * 2.5f) { z, _ -> folha.zoomEm(z, onde, Offset.Zero, zoomBase) }
                    } else {
                        // De volta ao ajuste, a folha se centra, com as duas bordas à vista.
                        val z0 = folha.zoom
                        val d0 = folha.desloc
                        val d1 = folha.ajustadaEm(zoomBase, onde)
                        animate(0f, 1f) { t, _ -> folha.por(z0 + (zoomBase - z0) * t, d0 + (d1 - d0) * t) }
                    }
                }
            } else {
                toqueEm = fim
                toqueOnde = down.position
            }
        }
    }
}
