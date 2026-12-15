package com.wenes.leitorpdf.ajustes

import com.wenes.leitorpdf.MainViewModel
import com.wenes.leitorpdf.componentes.CaixaDialogo
import com.wenes.leitorpdf.componentes.LocalAcento
import com.wenes.leitorpdf.componentes.LocalEscuro
import com.wenes.leitorpdf.componentes.Segmentado
import com.wenes.tema.CorDestaque
import com.wenes.tema.EstilosDeCor
import com.wenes.tema.FundoEscuro
import com.wenes.tema.ModoTema
import com.wenes.tema.amostraDe
import com.wenes.tema.amostraDoFundo
import com.wenes.leitorpdf.dados.caminhoPasta
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember

// A tela de Configurações.

@Composable
fun Ajustes(vm: MainViewModel, onVoltar: () -> Unit) {
    val ctx = LocalContext.current
    val cfg by vm.config.collectAsStateWithLifecycle()
    val pastas by vm.pastas.collectAsStateWithLifecycle()
    val c = cfg ?: return
    var pastaParaRemover by remember { mutableStateOf<String?>(null) }
    val escuro = LocalEscuro.current
    val acento = LocalAcento.current
    val textoNormal = MaterialTheme.colorScheme.onSurface

    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp).padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onVoltar) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar", tint = textoNormal)
            }
            Text("Configurações", style = MaterialTheme.typography.titleLarge, color = textoNormal)
        }

        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp)) {
            val opcoesTema = ModoTema.entries.map { it.rotulo }
            Secao("Tema", primeira = true) {
                Segmentado(opcoesTema, c.tema.ordinal) { vm.definirTema(ModoTema.entries[it]) }
            }

            if (escuro) {
                Secao("Escuro · ${c.fundo.rotulo}") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        FundoEscuro.entries.forEach { f ->
                            val sel = c.fundo == f
                            Box(
                                Modifier.size(40.dp)
                                    .background(amostraDoFundo(f), CircleShape)
                                    .border(
                                        BorderStroke(if (sel) 3.dp else 1.dp, if (sel) textoNormal else MaterialTheme.colorScheme.outline),
                                        CircleShape,
                                    )
                                    .clickable { vm.definirFundo(f) },
                            )
                        }
                    }
                }
            }

            Secao("Destaque · ${c.destaque.rotulo}") {
                val cores = CorDestaque.disponiveis()
                androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
                val lado = minOf(40.dp, (maxWidth - 6.dp * (cores.size - 1)) / cores.size)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    cores.forEach { d ->
                        val sel = c.destaque == d
                        Box(
                            Modifier.size(lado)
                                .background(amostraDe(d, escuro, ctx, c.cheia), CircleShape)
                                .then(if (sel) Modifier.border(BorderStroke(3.dp, textoNormal), CircleShape) else Modifier)
                                .clickable { vm.definirDestaque(d) },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (d == CorDestaque.AUTOMATICA) {
                                Icon(
                                    Icons.Rounded.AutoAwesome, contentDescription = null,
                                    tint = if (escuro) Color.White else Color(0xFF1A1A1A),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
                }
                Spacer(Modifier.height(16.dp))
                Segmentado(EstilosDeCor.map { it.second }, if (c.cheia) 0 else 1) { vm.definirCheia(it == 0) }
            }

            Secao("Ações da tela inicial") {
                Segmentado(listOf("Botões", "Cartões", "Coloridos"), c.acoes) { vm.definirAcoes(it) }
            }

            Secao("Pastas", pad = false) {
                if (pastas.isEmpty()) {
                    Text(
                        "Nenhuma pasta escolhida",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                }
                pastas.forEachIndexed { n, p ->
                    val nome = remember(p) {
                        try {
                            DocumentFile.fromTreeUri(ctx, Uri.parse(p))?.name
                        } catch (_: Exception) {
                            null
                        } ?: p
                    }
                    if (n > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        Modifier.fillMaxWidth().padding(start = 16.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        // Caminho embaixo do nome, só quando diz mais que o nome (pasta dentro de outra).
                        val caminho = remember(p) { caminhoPasta(Uri.parse(p)) }
                        Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
                            Text(nome, color = textoNormal, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (caminho != null && caminho != nome) {
                                Text(
                                    caminho,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        IconButton(onClick = { pastaParaRemover = p }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Remover", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            pastaParaRemover?.let { p ->
                CaixaDialogo(
                    titulo = "Remover?",
                    onFechar = { pastaParaRemover = null },
                    textoAcao = "Remover",
                    destrutivo = true,
                    onAcao = { vm.removerPasta(p) },
                ) {
                    Text(
                        "Remover esta pasta?",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

/** Título fora do cartão, acima; o conteúdo da seção fica num cartão só, com sombra. */
@Composable
private fun Secao(titulo: String, primeira: Boolean = false, pad: Boolean = true, conteudo: @Composable () -> Unit) {
    Text(
        titulo, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(top = if (primeira) 0.dp else 20.dp, bottom = 8.dp),
    )
    val forma = RoundedCornerShape(16.dp)
    Column(
        Modifier.fillMaxWidth().shadow(3.dp, forma).clip(forma)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .then(if (pad) Modifier.padding(16.dp) else Modifier),
    ) { conteudo() }
}
