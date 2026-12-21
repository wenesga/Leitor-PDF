package com.wenes.leitorpdf.leitor

import androidx.compose.foundation.Canvas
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
import com.wenes.leitorpdf.componentes.FolhaDeBaixo

// Mais cores: o botão que fecha a linha de cores e a paleta (grade de cores) que ele abre numa folha de baixo.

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

/** A folha de baixo com a paleta: tocar numa cor escolhe e fecha. */
@Composable
internal fun PaletaDeCores(escolhida: Color?, soClaras: Boolean, onCor: (Color) -> Unit, fechar: () -> Unit) {
    FolhaDeBaixo(fechar = fechar) { sair ->
        Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 28.dp)) {
            Text(
                "Mais cores", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(bottom = 12.dp),
            )
            paletaDeCores(soClaras).forEach { linha ->
                Row(Modifier.fillMaxWidth()) {
                    linha.forEach { c ->
                        val marcada = escolhida != null && c.toArgb() == escolhida.toArgb()
                        Box(
                            Modifier.weight(1f).aspectRatio(1f).padding(2.dp)
                                .background(c, RoundedCornerShape(6.dp))
                                .border(
                                    if (marcada) 2.dp else 0.5.dp,
                                    if (marcada) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                    RoundedCornerShape(6.dp),
                                )
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { sair { onCor(c) } },
                        )
                    }
                }
            }
        }
    }
}
