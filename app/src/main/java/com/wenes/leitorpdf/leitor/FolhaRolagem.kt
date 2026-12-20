package com.wenes.leitorpdf.leitor

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

// A bolinha de rolagem da tela própria: aparece ao rolar e pode ser arrastada.

private val TOQUE = 44.dp

@Composable
internal fun EstadoDoLeitor.BolinhaDaFolha() {
    val rolado = folha.rolado() ?: return
    var arrastando by remember { mutableStateOf(false) }
    var visivel by remember { mutableStateOf(true) }
    LaunchedEffect(rolado, arrastando) {
        visivel = true
        if (!arrastando) {
            delay(2000)
            visivel = false
        }
    }
    val lado = with(LocalDensity.current) { TOQUE.toPx() }
    val cor = MaterialTheme.colorScheme.primary
    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visivel,
            Modifier.align(Alignment.TopEnd).offset { IntOffset(0, (rolado * (folha.tela.height - lado)).roundToInt()) },
            enter = fadeIn(),
            exit = fadeOut(),
        ) { Alca(cor) { arrastando = it } }
    }
}

@Composable
private fun EstadoDoLeitor.Alca(cor: Color, arrastando: (Boolean) -> Unit) {
    val lado = with(LocalDensity.current) { TOQUE.toPx() }
    Box(
        Modifier.size(TOQUE).pointerInput(lado) {
            var y = 0f
            detectVerticalDragGestures(
                onDragStart = {
                    arrastando(true)
                    y = (folha.rolado() ?: 0f) * (folha.tela.height - lado)
                },
                onDragEnd = { arrastando(false) },
                onDragCancel = { arrastando(false) },
            ) { mudanca, d ->
                mudanca.consume()
                y += d
                folha.rolarPara(y / (folha.tela.height - lado))
            }
        },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(cor.copy(alpha = 0.9f), radius = 18.dp.toPx())
            for (sentido in listOf(-1, 1)) {
                val alto = center.y + sentido * 3.5.dp.toPx()
                drawLine(
                    Color.White, Offset(center.x - 7.dp.toPx(), alto), Offset(center.x + 7.dp.toPx(), alto),
                    strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round,
                )
            }
        }
    }
}
