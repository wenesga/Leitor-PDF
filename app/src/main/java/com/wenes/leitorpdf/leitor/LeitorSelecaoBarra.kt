@file:SuppressLint("NewApi")
@file:OptIn(ExperimentalPdfApi::class)

package com.wenes.leitorpdf.leitor

import android.annotation.SuppressLint
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.pdf.ExperimentalPdfApi
import com.wenes.tema.relevoBotao

// A barra que aparece no alto da página quando há desenhos escolhidos juntos (ferramenta Selecionar).

@Composable
internal fun EstadoDoLeitor.BarraDoConjunto(modifier: Modifier) {
    val n = selVarias.count { it in marcas }
    if (ferramenta != Ferramenta.Selecionar || n == 0) return
    val forma = RoundedCornerShape(12.dp)
    Row(
        modifier.padding(top = 8.dp).relevoBotao(forma).clip(forma)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh).height(44.dp).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            if (n == 1) "1 escolhido" else "$n escolhidos",
            color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(end = 8.dp),
        )
        BotaoDoConjunto(Icons.Rounded.DeleteOutline, "Apagar") { apagarVarias() }
        BotaoDoConjunto(Icons.Rounded.Close, "Limpar escolha") { selVarias = emptyList() }
    }
}

@Composable
private fun BotaoDoConjunto(icone: androidx.compose.ui.graphics.vector.ImageVector, descricao: String, acao: () -> Unit) {
    Box(Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).clickable(onClick = acao), contentAlignment = Alignment.Center) {
        Icon(icone, contentDescription = descricao, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(22.dp))
    }
}
