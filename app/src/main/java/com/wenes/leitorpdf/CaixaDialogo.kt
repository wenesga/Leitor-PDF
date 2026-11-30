package com.wenes.leitorpdf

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
import androidx.compose.foundation.layout.fillMaxSize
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

/** Caixa de diálogo própria: cartão colado embaixo que sobe sobre um véu escuro. */
@Composable
fun CaixaDialogo(
    titulo: String,
    onFechar: () -> Unit,
    textoAcao: String? = null,
    destrutivo: Boolean = false,
    podeConfirmar: Boolean = true,
    onAcao: (() -> Unit)? = null,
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
                            BotaoPilula(if (onAcao == null) "OK" else "Cancelar", if (onAcao == null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface, Modifier.weight(1f), cheio = onAcao == null) { fechar() }
                            if (onAcao != null && textoAcao != null) {
                                BotaoPilula(textoAcao, if (destrutivo) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary, Modifier.weight(1f), cheio = true) { if (podeConfirmar) fechar(onAcao) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BotaoPilula(texto: String, cor: Color, modifier: Modifier, cheio: Boolean = false, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(26.dp),
        color = if (cheio) cor else MaterialTheme.colorScheme.surfaceContainerHighest,
        modifier = modifier.height(52.dp),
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
    CaixaDialogo("Propriedades", onFechar) {
        LinhaInfo("Nome", item.nome)
        LinhaInfo("Local", descreverLocal(android.net.Uri.parse(item.uri)))
        if (item.tamanho > 0) LinhaInfo("Tamanho", tamanhoLegivel(item.tamanho))
        LinhaInfo("Formato", "pdf")
        if (item.data > 0) LinhaInfo("Modificação", formato.format(Date(item.data)))
    }
}
