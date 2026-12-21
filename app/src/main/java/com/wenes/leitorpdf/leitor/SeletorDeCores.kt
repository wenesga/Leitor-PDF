package com.wenes.leitorpdf.leitor

import androidx.compose.foundation.Canvas
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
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
import androidx.compose.foundation.layout.width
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
    val folga = 9 * androidx.compose.ui.platform.LocalDensity.current.density
    Column {
        Box(
            Modifier.fillMaxWidth().aspectRatio(2.4f).clip(RoundedCornerShape(8.dp)).border(0.5.dp, borda, RoundedCornerShape(8.dp))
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
            Modifier.padding(top = 10.dp).fillMaxWidth().height(16.dp).clip(RoundedCornerShape(8.dp)).border(0.5.dp, borda, RoundedCornerShape(8.dp))
                .arrastarPonto { p, t -> h = ((p.x - folga) / (t.width - 2 * folga)).coerceIn(0f, 1f) * 359.9f; avisar() },
        ) {
            Canvas(Modifier.fillMaxSize()) {
                drawRect(Brush.horizontalGradient(List(7) { Color.hsv(it * 60f, 1f, 1f) }))
                bolinha(Offset(folga + h / 359.9f * (size.width - 2 * folga), size.height / 2f), Color.hsv(h, 1f, 1f))
            }
        }
    }
}

/** Barra fina da transparência: do transparente (esquerda) à cor cheia (direita), com a porcentagem ao lado. */
@Composable
private fun BarraDeTransparencia(cor: Color, alfa: Float, aoMudar: (Float) -> Unit) {
    val borda = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
    val folga = 9 * androidx.compose.ui.platform.LocalDensity.current.density
    Row(Modifier.padding(top = 10.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.weight(1f).height(16.dp).clip(RoundedCornerShape(8.dp)).border(0.5.dp, borda, RoundedCornerShape(8.dp))
                .arrastarPonto { p, t -> aoMudar(((p.x - folga) / (t.width - 2 * folga)).coerceIn(0f, 1f)) },
        ) {
            Canvas(Modifier.fillMaxSize()) {
                // Xadrez cinza e branco por baixo, para ver a transparência.
                val q = 4.dp.toPx()
                var y = 0f; var l = 0
                while (y < size.height) {
                    var x = 0f; var c = l
                    while (x < size.width) {
                        drawRect(if (c % 2 == 0) Color.White else Color(0xFFCCCCCC), Offset(x, y), androidx.compose.ui.geometry.Size(q, q))
                        x += q; c++
                    }
                    y += q; l++
                }
                drawRect(Brush.horizontalGradient(listOf(cor.copy(alpha = 0f), cor.copy(alpha = 1f))))
                bolinha(Offset(folga + alfa * (size.width - 2 * folga), size.height / 2f), cor.copy(alpha = alfa))
            }
        }
        Text(
            "${(alfa * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            softWrap = false, maxLines = 1, modifier = Modifier.padding(start = 8.dp).width(42.dp),
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.bolinha(centro: Offset, preenchimento: Color) {
    drawCircle(preenchimento, 7.dp.toPx(), centro)
    drawCircle(Color.White, 7.dp.toPx(), centro, style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
    drawCircle(Color.Black.copy(alpha = 0.3f), 8.dp.toPx(), centro, style = androidx.compose.ui.graphics.drawscope.Stroke(0.5.dp.toPx()))
}

/** Toque e arrasto num campo: entrega o ponto e o tamanho do campo. */
private fun Modifier.arrastarPonto(aoMudar: (Offset, androidx.compose.ui.unit.IntSize) -> Unit): Modifier =
    pointerInput(Unit) { detectTapGestures { aoMudar(it, size) } }
        .pointerInput(Unit) { detectDragGestures(onDragStart = { aoMudar(it, size) }) { c, _ -> aoMudar(c.position, size) } }

/** Onde a janela está e de que tamanho: guardado enquanto o app roda, para reabrir do mesmo jeito. */
private object EstadoDaPaleta {
    var dx by mutableFloatStateOf(0f)
    var dy by mutableFloatStateOf(0f)
    var largura by mutableFloatStateOf(300f)
}

/** Janela pequena e móvel: seletor livre em cima, a grade de atalhos embaixo. */
@Composable
internal fun PaletaDeCores(escolhida: Color?, soClaras: Boolean, comAlfa: Boolean, onCor: (Color) -> Unit, onContaGotas: () -> Unit, fechar: () -> Unit) {
    val config = androidx.compose.ui.platform.LocalConfiguration.current
    val largo = config.screenWidthDp >= 600
    val densidade = androidx.compose.ui.platform.LocalDensity.current.density
    val estado = EstadoDaPaleta
    androidx.compose.ui.window.Dialog(
        onDismissRequest = fechar,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    ) {
        // Sem escurecer o fundo: dá para ver o desenho enquanto escolhe a cor.
        val janela = (androidx.compose.ui.platform.LocalView.current.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window
        androidx.compose.runtime.SideEffect { janela?.setDimAmount(0f) }
        var atual by remember { mutableStateOf((escolhida ?: Color.Red).copy(alpha = 1f)) }
        // Transparência da cor (só nas ferramentas que desenham traço): 1 é opaca.
        var alfa by remember { mutableFloatStateOf(if (comAlfa) escolhida?.alpha ?: 1f else 1f) }
        // Sobe quando um atalho é tocado: o seletor refaz o círculo e a barra a partir da cor nova.
        var versao by remember { mutableIntStateOf(0) }
        val contexto = androidx.compose.ui.platform.LocalContext.current
        val recentes = remember { CoresRecentes.ler(contexto) }
        fun sair(depois: () -> Unit) { fechar(); depois() }
        // Embaixo, logo acima da barra de ferramentas. Tablet: no lado direito; celular: no meio. Tocar fora fecha.
        Box(
            Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 150.dp).clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null, onClick = fechar,
            ),
            contentAlignment = if (largo) Alignment.BottomEnd else Alignment.BottomCenter,
        ) {
        androidx.compose.material3.Surface(
            Modifier.offset { androidx.compose.ui.unit.IntOffset(estado.dx.toInt(), estado.dy.toInt()) }
                .width(estado.largura.coerceAtMost(config.screenWidthDp - 32f).dp)
                .onGloballyPositioned { c ->
                    // Nunca sai da tela, nem quando o conteúdo cresce: o título fica sempre à vista.
                    val r = c.boundsInWindow(); val m = 8 * densidade
                    val topo = 40 * densidade
                    val altura = config.screenHeightDp * densidade; val larg = config.screenWidthDp * densidade
                    if (r.top < topo) estado.dy += topo - r.top else if (r.bottom > altura - m) estado.dy -= r.bottom - (altura - m)
                    if (r.left < m) estado.dx += m - r.left else if (r.right > larg - m) estado.dx -= r.right - (larg - m)
                }.clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null, onClick = {},
            ),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
        Box {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(14.dp)) {
            // O título é a alça: arrastar por ele leva a janela para onde o dedo for.
            Row(
                Modifier.fillMaxWidth().padding(bottom = 8.dp).pointerInput(Unit) {
                    detectDragGestures { c, d ->
                        c.consume()
                        val limiteX = config.screenWidthDp * densidade; val limiteY = config.screenHeightDp * densidade
                        estado.dx = (estado.dx + d.x).coerceIn(-limiteX, limiteX)
                        estado.dy = (estado.dy + d.y).coerceIn(-limiteY, limiteY)
                    }
                },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Mais cores", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)).clickable(onClick = onContaGotas)
                        .semantics { contentDescription = "Conta-gotas"; role = Role.Button },
                    contentAlignment = Alignment.Center,
                ) {
                    androidx.compose.material3.Icon(
                        androidx.compose.material.icons.Icons.Rounded.Colorize, contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp),
                    )
                }
            }
            androidx.compose.runtime.key(versao) { SeletorLivre(atual) { atual = it } }
            if (comAlfa) BarraDeTransparencia(atual, alfa) { alfa = it }
            Row(Modifier.padding(top = 10.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(30.dp).background(Color(0xFFE6E6E6), RoundedCornerShape(8.dp)).background(atual.copy(alpha = alfa), RoundedCornerShape(8.dp))
                        .border(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(8.dp)),
                )
                Text("#", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 8.dp, end = 3.dp))
                com.wenes.leitorpdf.componentes.CampoNativo(
                    valor = atual.paraHex(), modifier = Modifier.width(84.dp), dica = "Código", foco = false, selecionar = false, compacto = true,
                ) { texto ->
                    val limpo = texto.uppercase().filter { it in "0123456789ABCDEF" }.take(6)
                    deHex(limpo)?.let { if (it.toArgb() != atual.toArgb()) { atual = it; versao++ } }
                }
                androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                Box(
                    Modifier.padding(start = 8.dp).width(56.dp).height(32.dp).clip(RoundedCornerShape(8.dp))
                        .background(LocalAcento.current)
                        .clickable { CoresRecentes.guardar(contexto, atual); sair { onCor(atual.copy(alpha = alfa)) } },
                    contentAlignment = Alignment.Center,
                ) { Text("OK", style = MaterialTheme.typography.labelLarge, color = Color.White) }
            }
            if (recentes.isNotEmpty()) {
                Text(
                    "Usados recentemente", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 12.dp, bottom = 6.dp),
                )
                Row {
                    recentes.forEach { c ->
                        Box(
                            Modifier.padding(end = 4.dp).size(18.dp).clip(RoundedCornerShape(1.dp)).background(c)
                                .border(0.25.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f), RoundedCornerShape(1.dp))
                                .clickable { atual = c; versao++ },
                        )
                    }
                }
            }
            Text(
                "Atalhos", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 12.dp, bottom = 6.dp),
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
        // Alça de tamanho no canto de baixo à direita: arrastar muda a largura; o lado esquerdo fica parado.
        Canvas(
            Modifier.align(Alignment.BottomEnd).size(22.dp).pointerInput(Unit) {
                detectDragGestures { c, d ->
                    c.consume()
                    val antes = estado.largura
                    estado.largura = (antes + d.x / densidade).coerceIn(260f, 360f)
                    val dw = (estado.largura - antes) * densidade
                    estado.dx += if (largo) dw else dw / 2f
                }
            },
        ) {
            val cor = Color.Gray.copy(alpha = 0.7f)
            for (k in 1..2) {
                val o = k * 5.dp.toPx()
                drawLine(cor, Offset(size.width - 3.dp.toPx(), size.height - 3.dp.toPx() - o), Offset(size.width - 3.dp.toPx() - o, size.height - 3.dp.toPx()), 1.2.dp.toPx())
            }
        }
        }
        }
        }
    }
}
