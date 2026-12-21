package com.wenes.leitorpdf.leitor

import com.wenes.tema.CartaoPadrao
import com.wenes.leitorpdf.ajustes.Ajustes
import com.wenes.leitorpdf.pdf.contornoSeta
import com.wenes.leitorpdf.pdf.ehSetaTracejada
import com.wenes.leitorpdf.pdf.partesDaTracejada
import com.wenes.leitorpdf.pdf.pontosDoArco
import android.graphics.PointF
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.LineWeight
import androidx.compose.material.icons.rounded.PanToolAlt
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.scale
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.roundToInt

// O painel que abre acima da barra do lápis.

/** Ajustes do traço: grossura, suavidade, só caneta e, nas formas, a escolha da forma. */
@Composable
internal fun PainelDoPincel(
    grossura: Int,
    onGrossura: (Int) -> Unit,
    suavidade: Int?,
    onSuavidade: (Int) -> Unit,
    somenteCaneta: Boolean,
    onSomenteCaneta: (Boolean) -> Unit,
    forma: Forma?,
    onForma: (Forma) -> Unit,
    preencher: Boolean = false,
    onPreencher: (Boolean) -> Unit = {},
    forcaPreenche: Int = 35,
    onForcaPreenche: (Int) -> Unit = {},
    comBorda: Boolean = true,
    onComBorda: (Boolean) -> Unit = {},
) {
    val esquema = MaterialTheme.colorScheme
    // Em tela larga (tablet) o painel é estreito e baixo.
    val largo = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 690
    val alturaDoTrilho = if (largo) 22.dp else 28.dp
    CartaoPadrao(
        // Em tela larga (tablet) o painel não estica: fica com largura de celular, centralizado.
        modifier = Modifier.fillMaxWidth().wrapContentWidth(Alignment.CenterHorizontally).widthIn(max = if (largo) 332.dp else 520.dp)
            .padding(horizontal = 16.dp).padding(bottom = 10.dp).fillMaxWidth(),
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = if (largo) 4.dp else 6.dp)) {
            if (forma != null) {
                Forma.entries.chunked(6).forEach { fileira ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        fileira.forEach { fo ->
                            val ativa = fo == forma
                            val tinta = if (ativa) esquema.onPrimaryContainer else esquema.onSurfaceVariant
                            Column(
                                Modifier.weight(1f).clip(RoundedCornerShape(8.dp))
                                    .background(if (ativa) esquema.primaryContainer else Color.Transparent)
                                    .clickable { onForma(fo) }.padding(vertical = if (largo) 7.dp else 8.dp)
                                    // Sem nome na tela: o desenho já diz qual é; o leitor de tela ouve o nome.
                                    .semantics { contentDescription = fo.rotulo },
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                DesenhoDaForma(fo, tinta)
                            }
                        }
                        repeat(6 - fileira.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.LineWeight, contentDescription = null, tint = esquema.onSurfaceVariant, modifier = Modifier.size(18.dp))
                Trilho(grossura, 1..40, alturaDoTrilho, Modifier.weight(1f), onGrossura)
                Text(
                    grossura.toString(),
                    style = MaterialTheme.typography.labelLarge, color = esquema.onSurface,
                    textAlign = androidx.compose.ui.text.style.TextAlign.End, modifier = Modifier.width(24.dp),
                )
                // Nas formas não há suavidade: o botão acompanha a grossura.
                if (suavidade == null) BotaoSoCaneta(somenteCaneta, onSomenteCaneta) else Spacer(Modifier.width(52.dp))
            }
            if (forma != null) Row(
                Modifier.fillMaxWidth().clickable { onPreencher(!preencher) }.padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Preencher", style = MaterialTheme.typography.labelLarge, color = esquema.onSurface, modifier = Modifier.weight(1f))
                androidx.compose.material3.Switch(
                    checked = preencher, onCheckedChange = onPreencher,
                    modifier = Modifier.scale(0.8f),
                )
            }
            if (forma != null && preencher) Row(
                Modifier.fillMaxWidth().clickable { onComBorda(!comBorda) }.padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Borda", style = MaterialTheme.typography.labelLarge, color = esquema.onSurface, modifier = Modifier.weight(1f))
                androidx.compose.material3.Switch(checked = comBorda, onCheckedChange = onComBorda, modifier = Modifier.scale(0.8f))
            }
            if (forma != null && preencher) Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Força", style = MaterialTheme.typography.labelLarge, color = esquema.onSurfaceVariant, modifier = Modifier.width(52.dp))
                Trilho(forcaPreenche, 5..100, alturaDoTrilho, Modifier.weight(1f), onForcaPreenche)
                Text(
                    "$forcaPreenche%",
                    style = MaterialTheme.typography.labelLarge, color = esquema.onSurface,
                    textAlign = androidx.compose.ui.text.style.TextAlign.End, modifier = Modifier.width(44.dp),
                )
            }
            if (suavidade != null) Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Gesture, contentDescription = "Suavidade", tint = esquema.onSurfaceVariant, modifier = Modifier.size(18.dp))
                Trilho(suavidade, 0..10, alturaDoTrilho, Modifier.weight(1f), onSuavidade)
                Text(
                    suavidade.toString(),
                    style = MaterialTheme.typography.labelLarge, color = esquema.onSurface,
                    textAlign = androidx.compose.ui.text.style.TextAlign.End, modifier = Modifier.width(24.dp),
                )
                BotaoSoCaneta(somenteCaneta, onSomenteCaneta)
            }
        }
    }
}

/** Quem desenha: um botão só, que troca de desenho. Caneta com risco: só a caneta. Mão com risco: o dedo também. */
@Composable
private fun BotaoSoCaneta(ligado: Boolean, mudar: (Boolean) -> Unit) {
    val esquema = MaterialTheme.colorScheme
    Row(
        Modifier.padding(start = 8.dp).size(width = 44.dp, height = 28.dp).clip(RoundedCornerShape(8.dp))
            .background(esquema.surfaceContainerHighest)
            .clickable { mudar(!ligado) }
            .semantics { contentDescription = if (ligado) "Só caneta" else "Caneta e dedo" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        val tinta = esquema.onSurface
        if (ligado) {
            Icon(Icons.Rounded.Gesture, contentDescription = null, tint = tinta, modifier = Modifier.size(16.dp))
            Icon(Icons.Rounded.Edit, contentDescription = null, tint = tinta, modifier = Modifier.size(17.dp))
        } else {
            Box(Modifier.size(22.dp)) {
                // O risco em arco por cima do dedo.
                androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                    drawArc(
                        tinta, startAngle = 150f, sweepAngle = 140f, useCenter = false,
                        topLeft = Offset(size.width * 0.04f, size.height * 0.04f),
                        size = androidx.compose.ui.geometry.Size(size.width * 0.72f, size.height * 0.72f),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round),
                    )
                }
                Icon(Icons.Rounded.PanToolAlt, contentDescription = null, tint = tinta, modifier = Modifier.align(Alignment.BottomEnd).size(19.dp))
            }
        }
    }
}

/** Controle deslizante fino: o valor anda de um em um dentro da [faixa]. */
@Composable
private fun Trilho(valor: Int, faixa: IntRange, altura: androidx.compose.ui.unit.Dp, modifier: Modifier, onMudar: (Int) -> Unit) {
    // O gesto vive mais que uma composição: usa sempre os valores de agora.
    val agora by androidx.compose.runtime.rememberUpdatedState(valor)
    val mudar by androidx.compose.runtime.rememberUpdatedState(onMudar)
    val passos = (faixa.last - faixa.first).toFloat()
    val trilho = MaterialTheme.colorScheme.surfaceContainerHighest
    val cheio = MaterialTheme.colorScheme.primary
    androidx.compose.foundation.Canvas(
        modifier.height(altura).padding(horizontal = 12.dp).pointerInput(Unit) {
            fun ir(x: Float) {
                val n = faixa.first + (passos * (x / size.width).coerceIn(0f, 1f)).roundToInt()
                if (n != agora) mudar(n)
            }
            awaitEachGesture {
                val d = awaitFirstDown()
                ir(d.position.x)
                while (true) {
                    val c = awaitPointerEvent().changes.firstOrNull { it.id == d.id } ?: break
                    c.consume()
                    ir(c.position.x)
                    if (!c.pressed) break
                }
            }
        },
    ) {
        val y = size.height / 2f
        val x = size.width * (valor - faixa.first) / passos
        val ponta = androidx.compose.ui.graphics.StrokeCap.Round
        drawLine(trilho, Offset(0f, y), Offset(size.width, y), 3.dp.toPx(), ponta)
        drawLine(cheio, Offset(0f, y), Offset(x, y), 3.dp.toPx(), ponta)
        drawCircle(cheio, 6.dp.toPx(), Offset(x, y))
    }
}

/** O desenho da forma no botão: o mesmo contorno que ela tem na página, em miniatura. */
@Composable
private fun DesenhoDaForma(fo: Forma, tinta: Color) {
    androidx.compose.foundation.Canvas(Modifier.size(width = 20.dp, height = 16.dp)) {
        val traco = androidx.compose.ui.graphics.drawscope.Stroke(1.3.dp.toPx())
        val alto = size.height
        val canto = Offset((size.width - alto) / 2f, 0f)
        val area = androidx.compose.ui.geometry.Size(alto, alto)
        if (fo == Forma.Reta || fo == Forma.Tracejada) {
            drawLine(
                tinta, Offset(0f, alto / 2f), Offset(size.width, alto / 2f), 1.3.dp.toPx(),
                androidx.compose.ui.graphics.StrokeCap.Round,
                if (fo == Forma.Reta) null else androidx.compose.ui.graphics.PathEffect
                    .dashPathEffect(floatArrayOf(2.5.dp.toPx(), 3.dp.toPx())),
            )
        } else if (ehSetaTracejada(fo.seta)) {
            val (haste, ponta) = partesDaTracejada(
                listOf(
                    android.graphics.PointF(0f, alto / 2f),
                    android.graphics.PointF(size.width, alto / 2f),
                ),
                1.3.dp.toPx(), fo.seta,
            )
            drawLine(
                tinta, Offset(haste.first().x, haste.first().y), Offset(haste.last().x, haste.last().y),
                1.3.dp.toPx(), androidx.compose.ui.graphics.StrokeCap.Round,
                androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(2.5.dp.toPx(), 3.dp.toPx())),
            )
            ponta.forEach { cabeca ->
                drawPath(
                    androidx.compose.ui.graphics.Path().apply {
                        moveTo(cabeca[0].x, cabeca[0].y)
                        cabeca.drop(1).forEach { lineTo(it.x, it.y) }
                        close()
                    },
                    tinta,
                )
            }
        } else if (fo == Forma.Arco) {
            val pontos = pontosDoArco(
                android.graphics.PointF(size.width * 0.08f, alto * 0.8f),
                android.graphics.PointF(size.width * 0.5f, alto * 0.25f),
                android.graphics.PointF(size.width * 0.92f, alto * 0.8f),
            )
            drawPath(
                androidx.compose.ui.graphics.Path().apply {
                    moveTo(pontos[0].x, pontos[0].y)
                    pontos.drop(1).forEach { lineTo(it.x, it.y) }
                },
                tinta, style = traco,
            )
        } else if (fo.seta != 0) {
            val pontas = contornoSeta(0f, alto / 2f, size.width, alto / 2f, 1.3.dp.toPx(), fo.seta)
            drawPath(
                androidx.compose.ui.graphics.Path().apply {
                    moveTo(pontas[0].x, pontas[0].y)
                    pontas.drop(1).forEach { lineTo(it.x, it.y) }
                    close()
                },
                tinta,
            )
        } else if (fo == Forma.Quadrado) {
            drawRect(tinta, canto, area, style = traco)
        } else {
            drawOval(tinta, canto, area, style = traco)
        }
    }
}
