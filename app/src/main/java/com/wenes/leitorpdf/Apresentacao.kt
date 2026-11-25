package com.wenes.leitorpdf

import android.app.Activity
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.pdf.ExperimentalPdfApi
import androidx.pdf.PdfDocument
import kotlinx.coroutines.delay
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Modo slide: uma página por tela, inteira, sobre fundo preto. Desliza para o lado para trocar de página.
 * O toque mostra o número da página e o X. Voltar sai.
 */
@OptIn(ExperimentalPdfApi::class)
@Composable
fun Apresentacao(doc: PdfDocument, paginaInicial: Int, onSair: (Int) -> Unit) {
    val total = doc.pageCount
    val pager = rememberPagerState(initialPage = paginaInicial.coerceIn(0, (total - 1).coerceAtLeast(0))) { total }
    var mostrar by remember { mutableStateOf(false) }
    val view = LocalView.current
    val atividade = LocalContext.current.let { c0 ->
        var c = c0
        while (c is ContextWrapper && c !is Activity) c = c.baseContext
        c as? Activity
    }

    // Slide horizontal: o app pede paisagem sozinho, mesmo com a rotação bloqueada no sistema, e devolve ao sair.
    val horizontal by produceState<Boolean?>(null, paginaInicial) {
        value = try {
            val info = doc.getPageInfo(paginaInicial.coerceIn(0, (total - 1).coerceAtLeast(0)))
            info.width > info.height
        } catch (_: Exception) {
            false
        }
    }
    DisposableEffect(horizontal) {
        if (horizontal == true) atividade?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        onDispose {
            if (horizontal == true) atividade?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    // A tela não apaga durante a apresentação.
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    BackHandler { onSair(pager.currentPage) }
    // O número e o X só aparecem ao tocar na tela, e somem sozinhos. Ao deslizar não aparece nada.
    var mostrarX by remember { mutableStateOf(false) }
    LaunchedEffect(pager.currentPage, mostrar) {
        if (mostrar) {
            delay(2000)
            mostrar = false
            mostrarX = false
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        HorizontalPager(state = pager, modifier = Modifier.fillMaxSize(), beyondViewportPageCount = 1) { i ->
            PaginaSlide(doc, i) { mostrar = true; mostrarX = true }
        }
        if (mostrar) {
            Text(
                "${pager.currentPage + 1} / $total",
                color = Color.White,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 20.dp)
                    .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(50))
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
        if (mostrar && mostrarX) {
            IconButton(
                onClick = { onSair(pager.currentPage) },
                modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(8.dp)
                    .background(Color.Black.copy(alpha = 0.6f), CircleShape),
            ) { Icon(Icons.Rounded.Close, contentDescription = "Sair", tint = Color.White) }
        }
    }
}

/** Uma página do slide, desenhada no tamanho exato em que cabe inteira na tela. */
@OptIn(ExperimentalPdfApi::class)
@Composable
private fun PaginaSlide(doc: PdfDocument, indice: Int, onToque: () -> Unit) {
    BoxWithConstraints(
        Modifier.fillMaxSize().pointerInput(Unit) {
            detectTapGestures { onToque() }
        },
        contentAlignment = Alignment.Center,
    ) {
        val larguraPx = constraints.maxWidth
        val alturaPx = constraints.maxHeight
        val imagem by produceState<Bitmap?>(null, indice, larguraPx, alturaPx) {
            value = try {
                val info = doc.getPageInfo(indice)
                val escala = min(larguraPx / info.width.toFloat(), alturaPx / info.height.toFloat())
                val w = (info.width * escala).roundToInt().coerceAtLeast(1)
                val h = (info.height * escala).roundToInt().coerceAtLeast(1)
                doc.getPageBitmapSource(indice).use { it.getBitmap(android.util.Size(w, h)) }
            } catch (e: Exception) {
                android.util.Log.e("LeitorPdf", "slide", e)
                null
            }
        }
        imagem?.let {
            Image(
                bitmap = it.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
