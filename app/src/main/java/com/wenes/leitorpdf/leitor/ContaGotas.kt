package com.wenes.leitorpdf.leitor

import android.app.Activity
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import kotlinx.coroutines.delay
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

// Conta-gotas: tira uma foto da janela do app (PixelCopy) e deixa o dedo pegar a cor de qualquer ponto dela.

private tailrec fun android.content.Context.daAtividade(): Activity? =
    this as? Activity ?: (this as? ContextWrapper)?.baseContext?.daAtividade()

private suspend fun fotoDaJanela(atividade: Activity): Bitmap? {
    val v = atividade.window.decorView
    if (v.width <= 0 || v.height <= 0) return null
    val foto = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
    return suspendCancellableCoroutine { k ->
        PixelCopy.request(atividade.window, foto, { r -> k.resume(if (r == PixelCopy.SUCCESS) foto else null) }, Handler(Looper.getMainLooper()))
    }
}

/** Tela cheia transparente: o dedo mostra a cor do ponto numa lupa; ao soltar, entrega a cor. */
@Composable
internal fun ContaGotas(onCor: (Color) -> Unit, cancelar: () -> Unit) {
    val atividade = LocalView.current.context.daAtividade()
    var foto by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(Unit) {
        delay(250) // a janela anterior termina de sair antes da foto
        foto = atividade?.let { fotoDaJanela(it) }
        if (foto == null) cancelar()
    }
    val f = foto ?: return
    val imagem = remember(f) { f.asImageBitmap() }
    var dedo by remember { mutableStateOf<Offset?>(null) }
    fun corEm(p: Offset): Color {
        val x = p.x.toInt().coerceIn(0, f.width - 1); val y = p.y.toInt().coerceIn(0, f.height - 1)
        return Color(f.getPixel(x, y) or 0xFF000000.toInt())
    }
    Dialog(
        onDismissRequest = cancelar,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val janela = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect { janela?.setDimAmount(0f) }
        Box(
            Modifier.fillMaxSize()
                .pointerInput(Unit) { detectTapGestures { onCor(corEm(it)) } }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { dedo = it },
                        onDragEnd = { dedo?.let { p -> onCor(corEm(p)) } },
                        onDragCancel = { dedo = null },
                    ) { c, _ -> dedo = c.position }
                },
        ) {
            Text(
                "Toque ou arraste para pegar uma cor", style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 72.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(8.dp)).padding(horizontal = 12.dp, vertical = 6.dp),
            )
            dedo?.let { p ->
                Canvas(Modifier.fillMaxSize()) {
                    val raio = 36.dp.toPx()
                    val centro = Offset(p.x, (p.y - 64.dp.toPx()).coerceAtLeast(raio))
                    val x = p.x.toInt().coerceIn(5, f.width - 6); val y = p.y.toInt().coerceIn(5, f.height - 6)
                    clipPath(Path().apply { addOval(androidx.compose.ui.geometry.Rect(centro, raio)) }) {
                        drawImage(
                            imagem, IntOffset(x - 5, y - 5), IntSize(11, 11),
                            IntOffset((centro.x - raio).toInt(), (centro.y - raio).toInt()), IntSize((raio * 2).toInt(), (raio * 2).toInt()),
                            filterQuality = FilterQuality.None,
                        )
                    }
                    drawCircle(Color.White, raio, centro, style = Stroke(3.dp.toPx()))
                    drawCircle(Color.Black.copy(alpha = 0.35f), raio + 1.5.dp.toPx(), centro, style = Stroke(1.dp.toPx()))
                    // Mira no pixel do meio (a lupa tem 11 pixels de lado).
                    val lado = raio * 2 / 11f
                    drawRect(Color.Black, Offset(centro.x - lado / 2, centro.y - lado / 2), androidx.compose.ui.geometry.Size(lado, lado), style = Stroke(1.5.dp.toPx()))
                }
            }
        }
    }
}
