package com.wenes.leitorpdf.leitor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.pointer.pointerInput
import com.wenes.leitorpdf.componentes.LocalAcento
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

// Mais cores (seletor livre de matiz, saturação e brilho, mais atalhos): o botão que fecha a linha de cores e a paleta (grade de cores) que ele abre numa folha de baixo.

private const val COLUNAS = 12

/** Os tons de cada coluna: do claro ao escuro. Cada par é (saturação, brilho). */
private val TONS = listOf(0.25f to 1f, 0.5f to 1f, 0.75f to 1f, 1f to 1f, 1f to 0.75f, 1f to 0.5f, 0.75f to 0.3f)

/** A grade: primeiro uma fileira de cinzas, depois 12 matizes em 7 tons. Com [soClaras], só os tons claros (para cima da letra). */
internal fun paletaDeCores(soClaras: Boolean): List<List<Color>> {
    val cinzas = List(COLUNAS) { Color.hsv(0f, 0f, 1f - it / (COLUNAS - 1f)) }
    val tons = if (soClaras) TONS.take(3) else TONS
    val linhas = tons.map { (s, v) -> List(COLUNAS) { Color.hsv(it * 360f / COLUNAS, s, v) } }
    return if (soClaras) linhas else listOf(cinzas) + linhas
}

/** O botão "mais cores": um círculo com todas as cores do arco-íris. */
@Composable
internal fun BotaoMaisCores(modifier: Modifier, acao: () -> Unit) {
    val borda = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
    Box(
        modifier.clickable(onClick = acao).padding(3.dp)
            .semantics { contentDescription = "Mais cores"; role = Role.Button },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxWidthAspecto()) {
            val cores = List(7) { Color.hsv(it * 60f, 1f, 1f) }
            drawCircle(Brush.sweepGradient(cores, Offset(size.width / 2f, size.height / 2f)), size.minDimension / 2f)
            drawCircle(Color.White, size.minDimension / 5f)
            drawCircle(borda, size.minDimension / 2f, style = androidx.compose.ui.graphics.drawscope.Stroke(1f))
        }
    }
}

private fun Modifier.fillMaxWidthAspecto() = this.fillMaxWidth().aspectRatio(1f)

/** Quadrado de saturação (para a direita) e brilho (para cima), na cor do matiz escolhido, e a barra do matiz. */
@Composable
private fun SeletorLivre(cor: Color, onCor: (Color) -> Unit) {
    val hsv = FloatArray(3).also { android.graphics.Color.colorToHSV(cor.toArgb(), it) }
    var h by remember { mutableFloatStateOf(hsv[0]) }
    var sat by remember { mutableFloatStateOf(hsv[1]) }
    var v by remember { mutableFloatStateOf(hsv[2]) }
    fun avisar() = onCor(Color.hsv(h, sat, v))
    val borda = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
    Column {
        Box(
            Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(12.dp)).border(0.5.dp, borda, RoundedCornerShape(12.dp))
                .arrastarPonto { p, t ->
                    sat = (p.x / t.width).coerceIn(0f, 1f); v = 1f - (p.y / t.height).coerceIn(0f, 1f); avisar()
                },
        ) {
            Canvas(Modifier.fillMaxSize()) {
                drawRect(Brush.horizontalGradient(listOf(Color.White, Color.hsv(h, 1f, 1f))))
                drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                bolinha(Offset(sat * size.width, (1f - v) * size.height), Color.hsv(h, sat, v))
            }
        }
        Box(
            Modifier.padding(top = 14.dp).fillMaxWidth().height(28.dp).clip(RoundedCornerShape(14.dp)).border(0.5.dp, borda, RoundedCornerShape(14.dp))
                .arrastarPonto { p, t -> h = (p.x / t.width).coerceIn(0f, 1f) * 359.9f; avisar() },
        ) {
            Canvas(Modifier.fillMaxSize()) {
                drawRect(Brush.horizontalGradient(List(7) { Color.hsv(it * 60f, 1f, 1f) }))
                bolinha(Offset(h / 359.9f * size.width, size.height / 2f), Color.hsv(h, 1f, 1f))
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.bolinha(centro: Offset, preenchimento: Color) {
    drawCircle(preenchimento, 11.dp.toPx(), centro)
    drawCircle(Color.White, 11.dp.toPx(), centro, style = androidx.compose.ui.graphics.drawscope.Stroke(3.dp.toPx()))
    drawCircle(Color.Black.copy(alpha = 0.35f), 12.5.dp.toPx(), centro, style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
}

/** Toque e arrasto num campo: entrega o ponto e o tamanho do campo. */
private fun Modifier.arrastarPonto(aoMudar: (Offset, androidx.compose.ui.unit.IntSize) -> Unit): Modifier =
    pointerInput(Unit) { detectTapGestures { aoMudar(it, size) } }
        .pointerInput(Unit) { detectDragGestures(onDragStart = { aoMudar(it, size) }) { c, _ -> aoMudar(c.position, size) } }

/** Janela pequena no meio da tela: seletor livre em cima, a grade de atalhos embaixo. */
@Composable
internal fun PaletaDeCores(escolhida: Color?, soClaras: Boolean, onCor: (Color) -> Unit, fechar: () -> Unit) {
    androidx.compose.ui.window.Dialog(onDismissRequest = fechar) {
        var atual by remember { mutableStateOf(escolhida ?: Color.Red) }
        // Sobe quando um atalho é tocado: o seletor refaz o círculo e a barra a partir da cor nova.
        var versao by remember { mutableIntStateOf(0) }
        fun sair(depois: () -> Unit) { fechar(); depois() }
        androidx.compose.material3.Surface(
            Modifier.widthIn(max = 340.dp).fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp)) {
            Text(
                "Mais cores", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(bottom = 12.dp),
            )
            androidx.compose.runtime.key(versao) { SeletorLivre(atual) { atual = it } }
            Row(Modifier.padding(top = 14.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(44.dp).background(atual, RoundedCornerShape(12.dp))
                        .border(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(12.dp)),
                )
                Box(
                    Modifier.padding(start = 12.dp).weight(1f).height(44.dp).clip(RoundedCornerShape(12.dp))
                        .background(LocalAcento.current).clickable { sair { onCor(atual) } },
                    contentAlignment = Alignment.Center,
                ) { Text("Selecionar", style = MaterialTheme.typography.titleMedium, color = Color.White) }
            }
            Text(
                "Atalhos", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 20.dp, bottom = 8.dp),
            )
            paletaDeCores(soClaras).forEach { linha ->
                // Distribuídos por igual na largura da janela (uns 25 dp), alinhados com o seletor.
                Row(Modifier.fillMaxWidth()) {
                    linha.forEach { c ->
                        val marcada = c.toArgb() == atual.toArgb()
                        Box(
                            Modifier.weight(1f).aspectRatio(1f).padding(0.75.dp)
                                .background(c, RoundedCornerShape(1.dp))
                                .border(
                                    if (marcada) 1.5.dp else 0.25.dp,
                                    if (marcada) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                                    RoundedCornerShape(1.dp),
                                )
                                .clip(RoundedCornerShape(1.dp))
                                .clickable { atual = c; versao++ },
                        )
                    }
                }
            }
        }
        }
    }
}
