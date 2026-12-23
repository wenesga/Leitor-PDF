package com.wenes.leitorpdf.componentes

import com.wenes.tema.relevoBotao
import com.wenes.leitorpdf.dados.PdfItem
import com.wenes.leitorpdf.dados.descreverLocal
import com.wenes.leitorpdf.dados.tamanhoLegivel
import com.wenes.leitorpdf.pdf.Caixa
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// O que abre por cima da tela: caixa de diálogo, painel lateral, espera e propriedades do arquivo.

/** Painel que desliza da esquerda sobre um véu escuro. Fecha tocando fora ou arrastando para a esquerda. */
@Composable
fun PainelLateral(fechar: () -> Unit, conteudo: @Composable androidx.compose.foundation.layout.ColumnScope.(sair: (() -> Unit) -> Unit) -> Unit) {
    var visivel by remember { mutableStateOf(false) }
    val escopo = rememberCoroutineScope()
    LaunchedEffect(Unit) { visivel = true }
    fun sair(depois: (() -> Unit)? = null) {
        visivel = false
        escopo.launch {
            delay(260)
            depois?.invoke()
            fechar()
        }
    }
    // Arrasto para fechar: o painel acompanha o dedo (x vai de 0 até -largura).
    var x by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    var largura by remember { androidx.compose.runtime.mutableFloatStateOf(1f) }
    fun soltar(velocidade: Float) {
        val fecha = x < -largura * 0.3f || velocidade < -1500f
        escopo.launch {
            androidx.compose.animation.core.animate(
                x, if (fecha) -largura else 0f, animationSpec = tween(250, easing = FastOutSlowInEasing),
            ) { v, _ -> x = v }
            if (fecha) fechar()
        }
    }
    Dialog(
        onDismissRequest = { sair() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(Modifier.fillMaxSize()) {
            AnimatedVisibility(visivel, enter = fadeIn(tween(320)), exit = fadeOut(tween(260))) {
                Box(
                    Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f * (1f + x / largura).coerceIn(0f, 1f)))
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { sair() },
                )
            }
            AnimatedVisibility(
                visible = visivel,
                modifier = Modifier.align(Alignment.CenterStart),
                enter = androidx.compose.animation.slideInHorizontally(tween(320, easing = FastOutSlowInEasing)) { -it },
                exit = androidx.compose.animation.slideOutHorizontally(tween(260, easing = FastOutSlowInEasing)) { -it },
            ) {
                Surface(
                    modifier = Modifier.fillMaxHeight().fillMaxWidth(0.84f)
                        .onSizeChanged { largura = it.width.toFloat().coerceAtLeast(1f) }
                        .offset { IntOffset(x.toInt(), 0) }
                        .draggable(
                            state = rememberDraggableState { d -> x = (x + d).coerceIn(-largura, 0f) },
                            orientation = Orientation.Horizontal,
                            onDragStopped = { v -> soltar(v) },
                        ),
                    shape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 8.dp,
                ) {
                    Column(Modifier.statusBarsPadding().navigationBarsPadding().padding(top = 16.dp, bottom = 12.dp)) {
                        conteudo { depois -> sair(depois) }
                    }
                }
            }
        }
    }
}

/** Aviso de espera que trava a tela enquanto algo demorado termina. */
@Composable
fun CaixaEspera(texto: String) {
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
    ) {
        Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, shadowElevation = 6.dp) {
            Row(Modifier.padding(24.dp), verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.material3.CircularProgressIndicator(Modifier.width(28.dp).height(28.dp))
                Text(texto, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 16.dp))
            }
        }
    }
}

/** Caixa de diálogo própria: cartão colado embaixo que sobe sobre um véu escuro. */
@Composable
fun CaixaDialogo(
    titulo: String,
    onFechar: () -> Unit,
    textoAcao: String? = null,
    destrutivo: Boolean = false,
    podeConfirmar: Boolean = true,
    onAcao: (() -> Unit)? = null,
    // Botão da esquerda com outro nome e outra ação (ex.: "Descartar"); sem isso é "Cancelar".
    textoRecusa: String? = null,
    onRecusa: (() -> Unit)? = null,
    // Falso: o botão de ação só chama [onAcao] e a caixa fica aberta até [encerrar].
    acaoFecha: Boolean = true,
    encerrar: Boolean = false,
    conteudo: @Composable () -> Unit = {},
) {
    var visivel by remember { mutableStateOf(false) }
    val escopo = rememberCoroutineScope()
    LaunchedEffect(Unit) { visivel = true }
    fun fechar(depois: (() -> Unit)? = null) {
        visivel = false
        escopo.launch {
            delay(220)
            depois?.invoke()
            onFechar()
        }
    }
    LaunchedEffect(encerrar) { if (encerrar) fechar() }
    Dialog(
        onDismissRequest = { fechar() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(Modifier.fillMaxSize()) {
            AnimatedVisibility(visivel, enter = fadeIn(tween(320)), exit = fadeOut(tween(220))) {
                Box(
                    Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f))
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { fechar() },
                )
            }
            AnimatedVisibility(
                visible = visivel,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = slideInVertically(tween(320, easing = FastOutSlowInEasing)) { it },
                exit = slideOutVertically(tween(220, easing = FastOutSlowInEasing)) { it },
            ) {
                Surface(
                    modifier = Modifier.navigationBarsPadding().imePadding().padding(12.dp).fillMaxWidth()
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shadowElevation = 6.dp,
                ) {
                    Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(titulo, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                        Spacer(Modifier.height(16.dp))
                        conteudo()
                        Spacer(Modifier.height(20.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            BotaoDaCaixa(
                                if (onAcao == null) "OK" else textoRecusa ?: "Cancelar",
                                if (onAcao == null) MaterialTheme.colorScheme.primary
                                else if (onRecusa != null) MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.onSurface,
                                Modifier.weight(1f), cheio = onAcao == null,
                            ) { fechar(onRecusa) }
                            if (onAcao != null && textoAcao != null) {
                                BotaoDaCaixa(textoAcao, MaterialTheme.colorScheme.primary, Modifier.weight(1f), cheio = true) { if (podeConfirmar) { if (acaoFecha) fechar(onAcao) else onAcao() } }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BotaoDaCaixa(texto: String, cor: Color, modifier: Modifier, cheio: Boolean = false, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (cheio) cor else MaterialTheme.colorScheme.surfaceContainerHighest,
        modifier = modifier.height(52.dp).relevoBotao(RoundedCornerShape(12.dp)),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(texto, color = if (cheio) Color.White else cor, fontWeight = FontWeight.Medium, maxLines = 1)
        }
    }
}

/** Rótulo à esquerda e valor à direita, em duas colunas alinhadas. */
@Composable
fun LinhaInfo(rotulo: String, valor: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(rotulo, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(92.dp))
        Text(valor, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
    }
}

/** Informações do arquivo. */
@Composable
fun CaixaPropriedades(item: PdfItem, onFechar: () -> Unit) {
    val formato = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("pt", "BR"))
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val local = androidx.compose.runtime.remember(item.uri) { descreverLocal(ctx, android.net.Uri.parse(item.uri)) }
    CaixaDialogo("Propriedades", onFechar) {
        LinhaInfo("Nome", item.nome)
        LinhaInfo("Local", local)
        if (item.tamanho > 0) LinhaInfo("Tamanho", tamanhoLegivel(item.tamanho))
        LinhaInfo("Formato", "pdf")
        if (item.data > 0) LinhaInfo("Modificação", formato.format(Date(item.data)))
    }
}

/** Linha da caixa Renomear para arquivo que está na nuvem. */
@Composable
fun AvisoNuvem() = Text(
    "Arquivo da nuvem: será criada uma cópia",
    textAlign = TextAlign.Center,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
)
