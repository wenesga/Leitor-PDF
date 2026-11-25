package com.wenes.leitorpdf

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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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

@Composable
fun Ajustes(vm: MainViewModel, onVoltar: () -> Unit) {
    val ctx = LocalContext.current
    val cfg by vm.config.collectAsStateWithLifecycle()
    val pastas by vm.pastas.collectAsStateWithLifecycle()
    val c = cfg ?: return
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
            Text("Ajustes", style = MaterialTheme.typography.titleLarge, color = textoNormal)
        }

        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp)) {
            Text("Tema", style = MaterialTheme.typography.titleMedium, color = acento)

            val opcoesTema = listOf("Sistema", "Claro", "Escuro")
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                opcoesTema.forEachIndexed { i, nome ->
                    SegmentedButton(
                        selected = c.tema == i,
                        onClick = { vm.definirTema(i) },
                        shape = SegmentedButtonDefaults.itemShape(i, opcoesTema.size),
                        label = { Text(nome, maxLines = 1) },
                        icon = {},
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            activeContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ),
                    )
                }
            }

            if (escuro) {
                Text(
                    "Fundo escuro · ${fundos[c.fundo.coerceIn(fundos.indices)].rotulo}",
                    color = textoNormal,
                    modifier = Modifier.padding(top = 24.dp, bottom = 12.dp),
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    fundos.forEachIndexed { i, f ->
                        val sel = c.fundo == i
                        Box(
                            Modifier.size(40.dp)
                                .background(f.cor, CircleShape)
                                .border(
                                    BorderStroke(if (sel) 3.dp else 1.dp, if (sel) textoNormal else MaterialTheme.colorScheme.outline),
                                    CircleShape,
                                )
                                .clickable { vm.definirFundo(i) },
                        )
                    }
                }
            }

            Text(
                "Destaque · ${destaques[c.destaque.coerceIn(destaques.indices)].rotulo}",
                color = textoNormal,
                modifier = Modifier.padding(top = 24.dp, bottom = 12.dp),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                destaques.forEachIndexed { i, d ->
                    val sel = c.destaque == i
                    Box(
                        Modifier.size(40.dp)
                            .background(corDaBolinha(d, ctx, escuro), CircleShape)
                            .then(if (sel) Modifier.border(BorderStroke(3.dp, textoNormal), CircleShape) else Modifier)
                            .clickable { vm.definirDestaque(i) },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (d.automatica) {
                            Icon(
                                Icons.Rounded.AutoAwesome, contentDescription = null,
                                tint = if (escuro) Color.White else Color(0xFF1A1A1A),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }

            Text("Pastas", style = MaterialTheme.typography.titleMedium, color = acento, modifier = Modifier.padding(top = 32.dp))
            if (pastas.isEmpty()) {
                Text(
                    "Nenhuma pasta escolhida",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            pastas.forEach { p ->
                val nome = remember(p) {
                    try {
                        DocumentFile.fromTreeUri(ctx, Uri.parse(p))?.name
                    } catch (_: Exception) {
                        null
                    } ?: p
                }
                Row(
                    Modifier.fillMaxWidth().padding(top = 12.dp)
                        .background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(16.dp))
                        .padding(start = 16.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        nome, color = textoNormal, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(horizontal = 16.dp),
                    )
                    IconButton(onClick = { vm.removerPasta(p) }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Remover", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
