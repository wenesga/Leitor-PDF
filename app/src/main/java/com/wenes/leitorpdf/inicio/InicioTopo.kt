package com.wenes.leitorpdf.inicio

import com.wenes.leitorpdf.Leitor
import com.wenes.leitorpdf.R
import com.wenes.leitorpdf.componentes.LocalAcento
import com.wenes.leitorpdf.dados.PdfItem
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.NoteAdd
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// A linha de cima da tela inicial, nas suas três formas: normal, buscando e com arquivos marcados.

/** [daAba] dá os arquivos da aba aberta, como aparecem na lista. */
@Composable
internal fun TopoDoInicio(tela: EstadoDoInicio, ordem: Int, daAba: () -> List<PdfItem>, onAjustes: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp).height(64.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when {
            tela.emSelecao -> TopoMarcando(tela, daAba)
            tela.buscando -> TopoBuscando(tela)
            else -> TopoNormal(tela, ordem, onAjustes)
        }
    }
}

@Composable
private fun RowScope.TopoMarcando(tela: EstadoDoInicio, daAba: () -> List<PdfItem>) {
    IconButton(onClick = { tela.selecionados = emptySet() }) {
        Icon(Icons.Rounded.Close, contentDescription = "Cancelar", tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Text(
        "${tela.selecionados.size}",
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.weight(1f),
    )
    IconButton(onClick = { tela.selecionados = daAba().map { it.uri }.toSet() }) {
        Icon(Icons.Rounded.SelectAll, contentDescription = "Selecionar tudo", tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    IconButton(onClick = { tela.baixarVarios(daAba().filter { it.uri in tela.selecionados }) }) {
        Icon(Icons.Rounded.Download, contentDescription = "Download", tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    IconButton(onClick = { tela.confirmarRemocao = true }) {
        Icon(Icons.Rounded.Delete, contentDescription = "Remover", tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun RowScope.TopoBuscando(tela: EstadoDoInicio) {
    TextField(
        value = tela.busca,
        onValueChange = { tela.busca = it },
        placeholder = { Text("Buscar") },
        singleLine = true,
        keyboardOptions = KeyboardOptions.Default,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
        modifier = Modifier.weight(1f),
    )
    IconButton(onClick = { tela.buscando = false; tela.busca = "" }) {
        Icon(Icons.Rounded.Close, contentDescription = "Fechar", tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun RowScope.TopoNormal(tela: EstadoDoInicio, ordem: Int, onAjustes: () -> Unit) {
    var menuOrdem by remember { mutableStateOf(false) }
    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
        IconeDoApp()
        Spacer(Modifier.width(10.dp))
        Text(
            "Leitor PDF",
            style = MaterialTheme.typography.titleLarge,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
    IconButton(onClick = { tela.nomeNovo = nomeComHora("Nota") }) {
        Icon(Icons.AutoMirrored.Rounded.NoteAdd, contentDescription = "Novo PDF", tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    IconButton(onClick = { tela.buscando = true }) {
        Icon(Icons.Rounded.Search, contentDescription = "Buscar", tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Box {
        IconButton(onClick = { menuOrdem = true }) {
            Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "Ordenar", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        DropdownMenu(expanded = menuOrdem, onDismissRequest = { menuOrdem = false }, shape = RoundedCornerShape(16.dp), containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
            listOf("Nome", "Data", "Tamanho").forEachIndexed { i, r ->
                DropdownMenuItem(
                    text = { Text(r, color = if (i == ordem) LocalAcento.current else MaterialTheme.colorScheme.onSurface) },
                    onClick = { tela.vm.definirOrdem(i); menuOrdem = false },
                )
            }
        }
    }
    IconButton(onClick = onAjustes) {
        Icon(Icons.Rounded.Settings, contentDescription = "Configurações", tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** O desenho do ícone do app, sem o fundo (a camada de frente tem margem, por isso a escala). */
@Composable
private fun IconeDoApp() {
    Image(
        painter = painterResource(R.drawable.ic_launcher_foreground),
        contentDescription = null,
        modifier = Modifier.size(36.dp).graphicsLayer(scaleX = 1.4f, scaleY = 1.4f),
    )
}
