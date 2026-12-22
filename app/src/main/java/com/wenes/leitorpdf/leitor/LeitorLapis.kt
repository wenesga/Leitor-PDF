@file:SuppressLint("NewApi")
@file:OptIn(ExperimentalPdfApi::class, ExperimentalMaterial3Api::class)

package com.wenes.leitorpdf.leitor

import com.wenes.tema.relevoBotao
import com.wenes.leitorpdf.leitor.AcoesFormato
import com.wenes.leitorpdf.leitor.BarraDeMarcacao
import com.wenes.leitorpdf.leitor.Ferramenta
import com.wenes.leitorpdf.pdf.Medidor
import android.annotation.SuppressLint
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.pdf.ExperimentalPdfApi
import kotlin.math.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// O que flutua embaixo da página: o contador, o botão do lápis e a barra de edição.

/** "3 / 12", fixo embaixo no centro. */
@Composable
internal fun EstadoDoLeitor.ContadorDePaginas(modifier: Modifier) {
    Row(
        modifier.navigationBarsPadding().padding(bottom = 20.dp)
            .relevoBotao(RoundedCornerShape(12.dp))
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.primary)
            // Tocar no contador abre o sumário (só se o PDF tiver; durante a leitura, abre e espera). "Ir para a página" fica no menu.
            .clickable(enabled = conteudo == null || sumario.isNotEmpty()) { painelSumario = true }
            .height(40.dp).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.MenuBook, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
        Text(
            "${paginaAtual + 1} / ${(doc ?: docCongelado)?.pageCount ?: 0}",
            color = Color.White,
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}

/** O lápis, no canto de baixo: liga a edição. */
@Composable
internal fun EstadoDoLeitor.BotaoDoLapis(modifier: Modifier) {
    Box(
        modifier.navigationBarsPadding().padding(20.dp).size(40.dp)
            .relevoBotao(CircleShape)
            .background(
                MaterialTheme.colorScheme.primary,
                CircleShape,
            )
            .clip(CircleShape)
            .clickable(onClick = { ligarLapis() }),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Rounded.Edit, contentDescription = "Lápis", tint = Color.White, modifier = Modifier.size(20.dp))
    }
}

/** Liga a edição na última faixa usada, e traz de volta as marcações do app que já estavam no arquivo. */
private fun EstadoDoLeitor.ligarLapis() {
    // Documento ainda abrindo (foto na tela): as marcações salvas não voltariam editáveis.
    if (doc == null) return
    if (editorOk) {
        selTexto = null
        barra = true
        reabrirMarcas()
        recolhida = false
        ferramenta = if (desenhando) Ferramenta.Caneta else Ferramenta.Marcar
        painelPincel = true
    } else {
        aviso("Indisponível neste aparelho")
    }
}

/** A [BarraDeMarcacao] ligada ao estado do leitor. */
@Composable
internal fun EstadoDoLeitor.BarraDeEdicao(entrada: EntradaDoLeitor, modifier: Modifier) {
    val selC = selCaixa?.caixa
    val formato = if (selC != null && (ferramenta == Ferramenta.Texto || ferramenta == Ferramenta.Comentario)) {
        AcoesFormato(
            comentario = selC.comentario, negrito = selC.negrito, alinhar = selC.alinhar, estilo = selC.estilo,
            menos = { alterarCaixa { it.copia(tam = (it.tam - 0.1f).coerceAtLeast(0.5f)) } },
            mais = { alterarCaixa { it.copia(tam = (it.tam + 0.1f).coerceAtMost(3f)) } },
            onNegrito = { alterarCaixa { it.copia(negrito = !it.negrito) } },
            onAlinhar = { alterarCaixa { it.copia(alinhar = (it.alinhar + 1) % 3) } },
            onEstilo = { alterarCaixa { it.copia(estilo = (it.estilo + 1) % 5) } },
        )
    } else null
    BarraDeMarcacao(
        formato = formato,
        ferramenta = ferramenta,
        desenhando = desenhando,
        onModo = { d ->
            if (d != desenhando) {
                desenhando = d
                selCaixa = null
                pintarMarcas()
                ferramenta = if (d) Ferramenta.Caneta else Ferramenta.Marcar
                painelPincel = true
            }
        },
        onFerramenta = { f ->
            val pincel = f != Ferramenta.Apagar && f != Ferramenta.Aparar && f != Ferramenta.Selecionar
            // Tocar de novo só recolhe ou reabre o painel. A ferramenta só desliga ao recolher a barra.
            if (ferramenta != f) {
                ferramenta = f
                if (f != Ferramenta.Selecionar) selVarias = emptyList()
                painelPincel = pincel
            } else if (pincel) {
                painelPincel = !painelPincel
            }
        },
        caneta = caneta,
        marcador = marcador,
        onPincel = { mudarPincel(it) },
        pincelForma = pincelForma,
        suavidade = entrada.suavidade,
        onSuavidade = entrada.onSuavidade,
        somenteCaneta = entrada.somenteCaneta,
        onSomenteCaneta = entrada.onSomenteCaneta,
        forma = forma,
        onForma = { forma = it; painelPincel = false },
        preencher = preencher,
        onPreencher = { mudarPreencher(it) },
        forcaPreenche = Math.round(forcaPreenche * 100f),
        onForcaPreenche = { mudarForcaPreenche(it / 100f) },
        comBorda = comBorda,
        onComBorda = { mudarBorda(it) },
        corDe = { corDe(it) },
        corDoConjunto = if (ferramenta == Ferramenta.Selecionar) corDoConjunto() else null,
        painelPincel = painelPincel,
        onFecharPainel = { painelPincel = false },
        escondido = escondido,
        onEsconder = { escondido = !escondido },
        onCor = { mudarCor(it) },
        onLimpar = { if (mudouMarcas()) confirmaLimpar = true },
        onRecolher = {
            recolhida = true
            ferramenta = null
            pintarMarcas()
        },
        modifier = modifier,
    )
}

/** PDF recém-criado em branco: já abre com a caneta na mão. */
@Composable
internal fun EstadoDoLeitor.AbrirDesenhando(entrada: EntradaDoLeitor) {
    LaunchedEffect(entrada.desenharJa, doc, editorOk) {
        if (!entrada.desenharJa || doc == null || !editorOk) return@LaunchedEffect
        barra = true
        recolhida = false
        desenhando = true
        ferramenta = Ferramenta.Caneta
        entrada.onDesenhou()
    }
}

/** Mede o texto da página antes do primeiro traço: na hora de marcar, isso demorava. */
@Composable
internal fun EstadoDoLeitor.MedirTextoAntes(medidor: Medidor) {
    LaunchedEffect(barra, paginaAtual, medidor) {
        if (!barra) return@LaunchedEffect
        val primeira = paginaAtual
        val total = doc?.pageCount ?: return@LaunchedEffect
        withContext(Dispatchers.IO) {
            for (p in primeira..min(primeira + 1, total - 1)) medidor.glifos(p)
        }
    }
}
