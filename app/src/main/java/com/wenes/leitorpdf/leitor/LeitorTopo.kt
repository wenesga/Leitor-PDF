@file:SuppressLint("NewApi")
@file:OptIn(ExperimentalPdfApi::class, ExperimentalMaterial3Api::class)

package com.wenes.leitorpdf.leitor

import com.wenes.tema.relevoBotao
import android.annotation.SuppressLint
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.pdf.ExperimentalPdfApi
import kotlin.math.min
import kotlin.math.roundToInt

// A barra do topo. Ela tem três caras: editando (Salvar, Desfazer, Refazer), buscando e lendo.

@Composable
internal fun EstadoDoLeitor.BarraDoTopo(entrada: EntradaDoLeitor) {
    // Tela larga (tablet) tem espaço: a busca abre na barra sem esconder o resto.
    val larga = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 600
    // No modo noturno a barra fica sobre preto: letras e ícones claros.
    val normal = if (entrada.noturno) Color(0xFFE8E8EA) else MaterialTheme.colorScheme.onSurface
    val cinza = if (entrada.noturno) Color(0xFFB4B7BD) else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 4.dp).height(56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when {
            barra -> BotoesDaEdicao(normal, cinza)
            buscando && !larga -> CampoDeBusca(this@BarraDoTopo, normal, cinza)
            else -> BotoesDaLeitura(entrada, normal, cinza)
        }
    }
}

@Composable
private fun EstadoDoLeitor.BotoesDaEdicao(normal: Color, cinza: Color) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        // Sair numa ponta e Salvar na outra; zoom, desfazer e refazer no meio.
        // Sai da edição (se houver marcações não salvas, pergunta antes).
        IconButton(onClick = { tentarSairDaBarra() }) {
            Icon(Icons.Rounded.Close, contentDescription = "Fechar", tint = normal)
        }
        Box(Modifier.weight(1f))
        BotoesDeZoom(normal)
        IconButton(enabled = passos.isNotEmpty(), onClick = { andar(passos, refazer) }) {
            Icon(
                Icons.AutoMirrored.Rounded.Undo, contentDescription = "Desfazer",
                tint = if (passos.isNotEmpty()) normal else cinza.copy(alpha = 0.4f),
            )
        }
        IconButton(enabled = refazer.isNotEmpty(), onClick = { andar(refazer, passos) }) {
            Icon(
                Icons.AutoMirrored.Rounded.Redo, contentDescription = "Refazer",
                tint = if (refazer.isNotEmpty()) normal else cinza.copy(alpha = 0.4f),
            )
        }
        Box(Modifier.weight(1f))
        Text(
            "Salvar",
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
            modifier = Modifier
                .padding(end = 8.dp)
                // A mesma altura da caixa do zoom.
                .height(36.dp)
                .relevoBotao(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp))
                .clickable { salvar() }
                .padding(horizontal = 18.dp)
                .wrapContentHeight(),
        )
    }
}

@Composable
private fun EstadoDoLeitor.BotoesDaLeitura(entrada: EntradaDoLeitor, normal: Color, cinza: Color) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = {
            if (formMudou) confirmaForm = true else entrada.onVoltar()
        }) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar", tint = normal)
        }
        if (buscando) {
            // Tela larga (tablet): o campo abre no meio da barra, sem esconder os outros botões.
            CampoDeBusca(this@BotoesDaLeitura, normal, cinza)
        } else {
            Box(Modifier.weight(1f))
            IconButton(onClick = { buscando = true }, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Rounded.Search, contentDescription = "Buscar", tint = cinza)
            }
        }
        IconButton(onClick = { folhaVisual = true }, modifier = Modifier.size(40.dp)) {
            Icon(Icons.Rounded.Visibility, contentDescription = "Visualização", tint = cinza)
        }
        IconButton(onClick = { cheia = true; apresentando = true }, modifier = Modifier.size(40.dp)) {
            Icon(Icons.Rounded.Slideshow, contentDescription = "Apresentar", tint = cinza)
        }
        BotoesDeZoom(normal)
        IconButton(onClick = { cheia = true }, modifier = Modifier.size(40.dp)) {
            Icon(Icons.Rounded.Fullscreen, contentDescription = "Tela cheia", tint = cinza)
        }
        IconButton(onClick = { folhaMenu = true }, modifier = Modifier.size(40.dp)) {
            Icon(Icons.Rounded.MoreVert, contentDescription = "Menu", tint = cinza)
        }
    }
}

/** Menos, porcentagem e mais, num contorno só. */
@Composable
private fun EstadoDoLeitor.BotoesDeZoom(normal: Color) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.Transparent,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.padding(horizontal = 2.dp),
    ) {
        Row(Modifier.height(36.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(32.dp).clickable { mudarZoom(zoomRelativo - 0.25f) },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.ZoomOut, contentDescription = "Diminuir", tint = normal, modifier = Modifier.size(20.dp)) }
            Text(
                "${(zoomRelativo * 100).roundToInt()}%",
                color = normal,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.widthIn(min = 34.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            Box(
                Modifier.size(32.dp).clickable { mudarZoom(zoomRelativo + 0.25f) },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.ZoomIn, contentDescription = "Aumentar", tint = normal, modifier = Modifier.size(20.dp)) }
        }
    }
}
