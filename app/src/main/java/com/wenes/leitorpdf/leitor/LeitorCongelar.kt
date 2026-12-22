package com.wenes.leitorpdf.leitor

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// Entrar, sair e salvar a edição abrem o documento de novo. Enquanto isso fica na tela uma foto da folha como
// estava, até a do documento novo estar desenhada: sem ela a tela pisca.

/** Tira a foto. Chamar antes de mudar as marcações ou o documento. */
internal fun EstadoDoLeitor.congelarFolha() {
    val camada = camada ?: return
    if (congelada != null || doc == null) return
    docCongelado = doc
    // Sem despacho: a foto sai do último desenho antes da linha seguinte de quem chamou.
    escopo.launch(start = CoroutineStart.UNDISPATCHED) {
        try {
            congelada = camada.toImageBitmap()
        } catch (e: Exception) {
            android.util.Log.e("LeitorPdf", "foto da folha", e)
        }
    }
}

/** A folha na tela terminou de ser desenhada: se já é a do documento novo, tira a foto da frente. */
internal fun EstadoDoLeitor.soltarFolha(desenhado: Any) {
    if (congelada == null || desenhado === docCongelado) return
    congelada = null
    docCongelado = null
}

/** O corpo do leitor, guardado numa camada para a foto e com a foto por cima enquanto houver. */
@Composable
internal fun EstadoDoLeitor.corpoCongelavel(): Modifier {
    val camada = rememberGraphicsLayer()
    this.camada = camada
    // Se o documento novo não chegar a desenhar, a foto não fica presa.
    LaunchedEffect(congelada) {
        if (congelada != null) {
            delay(4000)
            congelada = null
            docCongelado = null
        }
    }
    return Modifier.drawWithContent {
        camada.record { this@drawWithContent.drawContent() }
        drawLayer(camada)
        // Erro e pedido de senha aparecem sem a foto na frente.
        if (erro == null && !pedirSenha) congelada?.let { drawImage(it) }
    }
}
