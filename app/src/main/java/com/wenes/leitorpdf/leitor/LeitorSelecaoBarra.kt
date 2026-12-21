@file:SuppressLint("NewApi")
@file:OptIn(ExperimentalPdfApi::class)

package com.wenes.leitorpdf.leitor

import android.annotation.SuppressLint
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.pdf.ExperimentalPdfApi
import com.wenes.leitorpdf.pdf.OperacaoDeFormas
import com.wenes.tema.relevoBotao

// A faixa de ferramentas da seleção, fixa no alto da página enquanto há desenhos escolhidos (ferramenta Selecionar).
// À esquerda o X e a contagem; ao lado, as ferramentas do conjunto numa fileira que rola para o lado. Ferramenta nova
// do conjunto é só mais um item de [ferramentasDoConjunto]: a faixa não muda de forma.

/** Uma ferramenta da faixa: [ativa] false deixa o botão apagado e sem efeito (o lugar dele continua ocupado). */
internal class FerramentaDoConjunto(val descricao: String, val ativa: Boolean, val icone: @Composable () -> Unit, val acao: () -> Unit)

/** As ferramentas do conjunto, na ordem em que aparecem. */
@Composable
private fun EstadoDoLeitor.ferramentasDoConjunto(): List<FerramentaDoConjunto> {
    val figuras = figurasEscolhidas().size >= 2
    return listOf(
        FerramentaDoConjunto("Unir", figuras, { IconeDeOperacao(OperacaoDeFormas.Unir) }) { combinarEscolhidas(OperacaoDeFormas.Unir) },
        FerramentaDoConjunto("Subtrair", figuras, { IconeDeOperacao(OperacaoDeFormas.Subtrair) }) { combinarEscolhidas(OperacaoDeFormas.Subtrair) },
        FerramentaDoConjunto("Interseção", figuras, { IconeDeOperacao(OperacaoDeFormas.Intersecao) }) { combinarEscolhidas(OperacaoDeFormas.Intersecao) },
    )
}

@Composable
internal fun EstadoDoLeitor.BarraDoConjunto(modifier: Modifier) {
    val n = selVarias.count { it in marcas }
    if (ferramenta != Ferramenta.Selecionar || n == 0) return
    val forma = RoundedCornerShape(12.dp)
    val ferramentas = ferramentasDoConjunto()
    Row(
        modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 8.dp).relevoBotao(forma).clip(forma)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BotaoDoConjunto(Icons.Rounded.Close, "Limpar seleção") { selVarias = emptyList() }
        Text(
            if (n == 1) "1 selecionado" else "$n selecionados",
            color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(start = 2.dp, end = 12.dp),
            maxLines = 1,
        )
        Box(Modifier.width(1.dp).height(24.dp).background(MaterialTheme.colorScheme.outlineVariant))
        Row(
            Modifier.weight(1f).horizontalScroll(rememberScrollState()).padding(start = 12.dp, end = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            ferramentas.forEach { f -> BotaoDaFaixa(f) }
        }
    }
}

@Composable
private fun BotaoDoConjunto(icone: androidx.compose.ui.graphics.vector.ImageVector, descricao: String, acao: () -> Unit) {
    Box(Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).clickable(onClick = acao), contentAlignment = Alignment.Center) {
        Icon(icone, contentDescription = descricao, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(22.dp))
    }
}
