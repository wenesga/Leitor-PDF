// Botões da faixa de ferramentas do conjunto e os ícones do Pathfinder (Unir, Subtrair, Interseção), desenhados no código.

package com.wenes.leitorpdf.leitor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.wenes.leitorpdf.pdf.OperacaoDeFormas

/** O botão de uma ferramenta da faixa do conjunto: container cheio na cor de destaque, apagado quando não vale. */
@Composable
internal fun BotaoDaFaixa(f: FerramentaDoConjunto) {
    Box(
        Modifier.size(44.dp, 36.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.primary.copy(alpha = if (f.ativa) 1f else 0.35f))
            .semantics { contentDescription = f.descricao; role = Role.Button }
            .clickable(enabled = f.ativa, onClick = f.acao),
        contentAlignment = Alignment.Center,
    ) { f.icone() }
}

/** O desenho do ícone de [operacao]: dois quadrados sobrepostos. */
@Composable
internal fun IconeDeOperacao(operacao: OperacaoDeFormas) {
    Canvas(Modifier.size(24.dp)) {
        val u = size.width / 24f
        val a = Path().apply { addRect(Rect(Offset(3 * u, 3 * u), Size(12 * u, 12 * u))) }
        val b = Path().apply { addRect(Rect(Offset(9 * u, 9 * u), Size(12 * u, 12 * u))) }
        val traco = Stroke(width = 1.6f * u)
        when (operacao) {
            OperacaoDeFormas.Unir -> drawPath(Path.combine(PathOperation.Union, a, b), Color.White)
            OperacaoDeFormas.Subtrair -> {
                drawPath(Path.combine(PathOperation.Difference, a, b), Color.White)
                drawPath(b, Color.White, style = traco)
            }
            OperacaoDeFormas.Intersecao -> {
                drawPath(a, Color.White, style = traco)
                drawPath(b, Color.White, style = traco)
                drawPath(Path.combine(PathOperation.Intersect, a, b), Color.White)
            }
        }
    }
}

/** O ícone de agrupar (dois quadrados dentro de uma moldura contínua) e de desagrupar (a moldura tracejada e aberta). */
@Composable
internal fun IconeDeGrupo(agrupar: Boolean) {
    Canvas(Modifier.size(24.dp)) {
        val u = size.width / 24f
        val traco = Stroke(width = 1.6f * u)
        val moldura = if (agrupar) traco else Stroke(width = 1.6f * u, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(3f * u, 3f * u)))
        drawRect(Color.White, topLeft = Offset(2 * u, 2 * u), size = Size(20 * u, 20 * u), style = moldura)
        drawRect(Color.White, topLeft = Offset(6 * u, 6 * u), size = Size(5 * u, 5 * u))
        drawRect(Color.White, topLeft = Offset(13 * u, 13 * u), size = Size(5 * u, 5 * u))
    }
}
