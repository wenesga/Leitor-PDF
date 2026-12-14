package com.wenes.leitorpdf.inicio

import com.wenes.leitorpdf.componentes.AvisoNuvem
import com.wenes.leitorpdf.componentes.CaixaDialogo
import com.wenes.leitorpdf.componentes.CaixaPropriedades
import com.wenes.leitorpdf.componentes.CampoNativo
import com.wenes.leitorpdf.dados.PdfItem
import com.wenes.leitorpdf.dados.ehNuvem
import com.wenes.leitorpdf.renomear
import android.net.Uri
import androidx.compose.foundation.layout.size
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
    CaixaDialogo(
        "Novo PDF", onFechar = { tela.nomeNovo = null }, textoAcao = "Adicionar",
        onAcao = { tela.criarNovo(texto.trim().replace(Regex("[\\\\/:*?\"<>|]"), "-").ifBlank { sugestao }) },
    ) {
        CampoNativo(texto) { texto = it }
    }
}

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
