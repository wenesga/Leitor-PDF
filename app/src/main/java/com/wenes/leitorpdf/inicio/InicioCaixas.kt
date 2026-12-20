package com.wenes.leitorpdf.inicio

import com.wenes.leitorpdf.componentes.AvisoNuvem
import com.wenes.leitorpdf.componentes.CaixaDialogo
import com.wenes.leitorpdf.componentes.CaixaPropriedades
import com.wenes.leitorpdf.componentes.CampoNativo
import com.wenes.leitorpdf.dados.PdfItem
import com.wenes.leitorpdf.dados.ehNuvem
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

// As caixas de diálogo da tela inicial: Novo PDF, Renomear, Propriedades e Remover.

/** A caixa que estiver aberta. */
@Composable
internal fun CaixasDoInicio(tela: EstadoDoInicio) {
    tela.nomeNovo?.let { CaixaNovoPdf(tela, it) }
    tela.propriedades?.let { alvo -> CaixaPropriedades(alvo) { tela.propriedades = null } }
    tela.remover?.let { alvo ->
        CaixaDialogo(
            titulo = "Remover?",
            onFechar = { tela.remover = null },
            textoAcao = "Remover",
            onAcao = { tela.vm.remover(alvo) },
        )
    }
    if (tela.confirmarRemocao) {
        val quantos = tela.selecionados.size
        CaixaDialogo(
            titulo = if (quantos == 1) "Remover?" else "Remover $quantos?",
            onFechar = { tela.confirmarRemocao = false },
            textoAcao = "Remover",
            destrutivo = true,
            onAcao = {
                tela.vm.removerVarios(tela.selecionados)
                tela.selecionados = emptySet()
            },
        )
    }
    tela.renomear?.let { CaixaRenomear(tela, it) }
}

@Composable
private fun CaixaNovoPdf(tela: EstadoDoInicio, sugestao: String) {
    var texto by remember { mutableStateOf(sugestao) }
    var folhas by remember { mutableIntStateOf(1) }
    CaixaDialogo(
        "Novo PDF", onFechar = { tela.nomeNovo = null }, textoAcao = "Adicionar",
        onAcao = { tela.criarNovo(texto.trim().replace(Regex("[\\\\/:*?\"<>|]"), "-").ifBlank { sugestao }, folhas) },
    ) {
        CampoNativo(texto) { texto = it }
        EscolhaDeFolhas(folhas) { folhas = it }
    }
}

/** Quantas folhas o PDF novo tem: menos, o número e mais, no mesmo contorno da caixa do zoom. */
@Composable
private fun EscolhaDeFolhas(folhas: Int, mudar: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Folhas", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color.Transparent,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(enabled = folhas > 1, onClick = { mudar(folhas - 1) }) {
                    Icon(Icons.Rounded.Remove, contentDescription = "Diminuir")
                }
                Text(
                    "$folhas",
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(min = 32.dp),
                )
                IconButton(enabled = folhas < MAXIMO_DE_FOLHAS, onClick = { mudar(folhas + 1) }) {
                    Icon(Icons.Rounded.Add, contentDescription = "Aumentar")
                }
            }
        }
    }
}

private const val MAXIMO_DE_FOLHAS = 50

@Composable
private fun CaixaRenomear(tela: EstadoDoInicio, alvo: PdfItem) {
    var nome by remember(alvo) { mutableStateOf(alvo.nome.removeSuffix(".pdf").removeSuffix(".PDF")) }
    CaixaDialogo(
        titulo = "Renomear",
        onFechar = { tela.renomear = null },
        textoAcao = "OK",
        onAcao = {
            val limpo = nome.trim().replace("/", "")
            if (limpo.isNotEmpty()) tela.renomear(alvo, "$limpo.pdf")
        },
    ) {
        if (ehNuvem(Uri.parse(alvo.uri))) AvisoNuvem()
        CampoNativo(nome) { nome = it }
    }
}
