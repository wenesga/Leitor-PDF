@file:SuppressLint("NewApi")
@file:OptIn(ExperimentalPdfApi::class, ExperimentalMaterial3Api::class)

package com.wenes.leitorpdf.leitor

import com.wenes.tema.relevoBotao
import com.wenes.leitorpdf.R
import com.wenes.leitorpdf.componentes.LocalAcento
import com.wenes.leitorpdf.componentes.LocalEscuro
import com.wenes.leitorpdf.leitor.SelecaoTexto
import android.annotation.SuppressLint
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.pdf.EditablePdfDocument
import androidx.pdf.ExperimentalPdfApi
import androidx.pdf.PdfDocument
import androidx.pdf.PdfPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// O visor de PDF e o que fica em volta dele: sombra das folhas, filtros de cor, zoom e toques sem ferramenta.

/** Modo noturno: inverte as cores da página. */
internal val CORES_INVERTIDAS = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            -1f, 0f, 0f, 0f, 255f,
            0f, -1f, 0f, 0f, 255f,
            0f, 0f, -1f, 0f, 255f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
)

/** Modo de leitura: o tom de papel cobre a tela toda (barra, fundo entre as páginas e a página). */
internal val TOM_DE_PAPEL = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            // O branco vira #F4ECD8 e o preto continua preto.
            0.957f, 0f, 0f, 0f, 0f,
            0f, 0.925f, 0f, 0f, 0f,
            0f, 0f, 0.847f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
)

/** Desenha o conteúdo com o [filtro] de cor por cima; sem filtro, desenha direto. */
internal fun Modifier.comFiltro(filtro: ColorFilter?) = drawWithContent {
    if (filtro == null) {
        drawContent()
    } else {
        drawIntoCanvas { canvas ->
            val tinta = Paint().apply { colorFilter = filtro }
            canvas.saveLayer(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height), tinta)
            drawContent()
            canvas.restore()
        }
    }
}

/** O ponto do PDF no meio da tela; no vão entre duas folhas, um pouco abaixo dele. */
internal fun EstadoDoLeitor.meioDaTela(): PdfPoint? = listOf(0.5f, 0.56f, 0.44f).firstNotNullOfOrNull {
    naFolha(Offset(tamanhoPdf.width / 2f, tamanhoPdf.height * it))
} // Com a folha empurrada para o lado, o meio da tela pode estar fora dela.
    ?: if (usaFolha && folha.pronta) PdfPoint(paginaAtual, 0f, 0f) else null

/**
 * O visor com tudo o que vai por cima da folha. Só existe com o documento aberto: quando ele sai (recarregar, trocar),
 * esta parte sai junto e começa do zero com o próximo. Não manter montada: os campos do formulário somem da primeira página.
 */
@Composable
internal fun EstadoDoLeitor.Visor(entrada: EntradaDoLeitor, modifier: Modifier) {
    // Toque simples fora das alças e do menu fecha a seleção (sem consumir o toque).
    val toqueFecha = Modifier.pointerInput(selTexto != null) {
        if (selTexto == null) return@pointerInput
        awaitEachGesture {
            val d = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val up = waitForUpOrCancellation(PointerEventPass.Initial)
            if (up != null && (up.position - d.position).getDistance() < viewConfiguration.touchSlop &&
                zonasSel.none { it.contains(d.position) }
            ) selTexto = null
        }
    }
    // Tela cheia sem ferramenta: toque simples (sem consumir) esconde ou mostra os elementos.
    val toqueOculta = Modifier.pointerInput(cheia, ferramenta, apresentando) {
        if (!cheia || ferramenta != null || apresentando) return@pointerInput
        awaitEachGesture {
            val d = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val up = waitForUpOrCancellation(PointerEventPass.Initial)
            if (up != null && (up.position - d.position).getDistance() < viewConfiguration.touchSlop &&
                selTexto == null
            ) ocultar = !ocultar
        }
    }
    Box(
        modifier.comFiltro(if (entrada.noturno) CORES_INVERTIDAS else null)
            .then(gestoDeMarcacao()).then(toqueFecha).then(toqueOculta).onSizeChanged { tamanhoPdf = it },
    ) {
        // A folha é desenhada pela tela própria, também com formulário.
        doc?.let { FolhaNaTela(entrada, it) }
        CampoNaFolha()
        selTexto?.let { st ->
            doc?.let { d ->
                SelecaoTexto(
                    sel = st,
                    leitor = this@Visor,
                    doc = d,
                    cor = LocalAcento.current,
                    onSel = { selTexto = it },
                    onZonas = { zonasSel = it },
                    onFechar = { selTexto = null },
                )
            }
        }
        MarcacoesNaPagina()
        if (usaFolha && !(cheia && ocultar)) BolinhaDaFolha()
    }
}

/** Aviso no lugar da página (abrindo, aparelho sem suporte). */
@Composable
internal fun Mensagem(texto: String, modifier: Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Text(texto, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(32.dp))
    }
}

internal const val ERRO_SENHA = "PDF protegido por senha."

/** O arquivo não abriu: o motivo, Tentar de novo e Remover. Com senha, só Tentar de novo. */
@Composable
internal fun EstadoDoLeitor.AvisoDeErro(entrada: EntradaDoLeitor, modifier: Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(erro!!, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 32.dp, vertical = 12.dp))
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    onClick = { if (erro == ERRO_SENHA) senha = null; erro = null; recarga++ },
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.height(48.dp).relevoBotao(RoundedCornerShape(8.dp)),
                ) {
                    Box(Modifier.padding(horizontal = 20.dp), contentAlignment = Alignment.Center) {
                        Text("Tentar de novo", color = Color.White, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                    }
                }
                if (erro != ERRO_SENHA) Surface(
                    onClick = entrada.onRemover,
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier.height(48.dp).relevoBotao(RoundedCornerShape(8.dp)),
                ) {
                    Box(Modifier.padding(horizontal = 20.dp), contentAlignment = Alignment.Center) {
                        Text("Remover", color = MaterialTheme.colorScheme.error, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                    }
                }
            }
        }
    }
}
