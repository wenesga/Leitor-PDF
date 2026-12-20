package com.wenes.leitorpdf.inicio

import com.wenes.tema.FormaDoCartao
import com.wenes.tema.relevoBotao
import com.wenes.tema.relevoCartao
import com.wenes.leitorpdf.R
import com.wenes.leitorpdf.componentes.LocalAcento
import com.wenes.leitorpdf.componentes.LocalEscuro
import com.wenes.leitorpdf.componentes.LocalSuave
import com.wenes.leitorpdf.componentes.VermelhoPasta
import com.wenes.leitorpdf.componentes.tonal
import com.wenes.leitorpdf.dados.Config
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import kotlinx.coroutines.launch

// Abrir, Pasta e Escanear: os três botões (ou cartões, conforme Configurações) e o que cada um chama do Android.

/** A linha das três ações. */
@Composable
internal fun AcoesDoInicio(tela: EstadoDoInicio, cfg: Config?) {
    val vm = tela.vm
    val abrirArquivo = rememberLauncherForActivityResult(AbrirVariosComEscrita()) { uris ->
        when {
            uris.isEmpty() -> {}
            uris.size == 1 -> vm.abrirEscolhido(uris[0])
            else -> {
                vm.adicionarVarios(uris)
                vm.aba.value = 0
            }
        }
    }
    val abrirPasta = rememberLauncherForActivityResult(PastaComEscrita()) { uri ->
        uri?.let {
            vm.adicionarPasta(it)
            vm.aba.value = 2
        }
    }
    val iniciarScan = rememberEscaner(tela)

    val corAbrir = if (LocalSuave.current) LocalAcento.current else MaterialTheme.colorScheme.primary
    val corPasta = if (cfg?.destaque in listOf(com.wenes.tema.CorDestaque.VINHO, com.wenes.tema.CorDestaque.MARROM)) Color(0xFF0E9F6E) else VermelhoPasta
    if ((cfg?.acoes ?: 0) >= 1) {
        val escuro = LocalEscuro.current
        val estilo = cfg?.acoes ?: 1
        val colorido = estilo == 2
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CartaoAcao("Abrir", R.drawable.acao_abrir, corAbrir, estilo, Modifier.weight(1f)) {
                abrirArquivo.launch(arrayOf("application/pdf"))
            }
            CartaoAcao("Pasta", R.drawable.acao_pasta, corPasta, estilo, Modifier.weight(1f)) {
                abrirPasta.launch(null)
            }
            CartaoAcao("Escanear", R.drawable.acao_escanear, if (escuro && (!colorido || LocalSuave.current)) Color(0xFFB4B7BD) else Color(0xFF44484F), estilo, Modifier.weight(1f)) {
                iniciarScan()
            }
        }
    } else {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BotaoGrande("Abrir", R.drawable.acao_abrir, corAbrir, Modifier.weight(1f)) {
                abrirArquivo.launch(arrayOf("application/pdf"))
            }
            BotaoGrande("Pasta", R.drawable.acao_pasta, corPasta, Modifier.weight(1f)) {
                abrirPasta.launch(null)
            }
            BotaoGrande("Escanear", R.drawable.acao_escanear, if (LocalEscuro.current && LocalSuave.current) Color(0xFFB4B7BD) else Color(0xFF44484F), Modifier.weight(1f)) {
                iniciarScan()
            }
        }
    }
}

/** Escanear: o ML Kit abre a câmera, corta e devolve um PDF. Devolve a função que começa. */
@Composable
private fun rememberEscaner(tela: EstadoDoInicio): () -> Unit {
    val ctx = tela.ctx
    val escanear = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) {
            GmsDocumentScanningResult.fromActivityResultIntent(r.data)?.pdf?.uri?.let { tela.guardarScan(it) }
        }
    }
    fun iniciar() {
        var a: Context = ctx
        while (a is ContextWrapper && a !is Activity) a = a.baseContext
        val atividade = a as? Activity ?: return
        val opcoes = GmsDocumentScannerOptions.Builder()
            .setGalleryImportAllowed(true)
            .setPageLimit(30)
            .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_PDF)
            .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
            .build()
        GmsDocumentScanning.getClient(opcoes)
            .getStartScanIntent(atividade)
            .addOnSuccessListener { escanear.launch(IntentSenderRequest.Builder(it).build()) }
            .addOnFailureListener {
                tela.aviso("Escanear indisponível neste aparelho")
            }
    }
    return ::iniciar
}

private const val FLAGS_ACESSO = Intent.FLAG_GRANT_READ_URI_PERMISSION or
    Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION

/** Escolher vários arquivos pedindo também escrita. */
class AbrirVariosComEscrita : ActivityResultContracts.OpenMultipleDocuments() {
    override fun createIntent(context: Context, input: Array<String>): Intent =
        super.createIntent(context, input).addFlags(FLAGS_ACESSO)
}

/** Escolher pasta pedindo também escrita. */
class PastaComEscrita : ActivityResultContracts.OpenDocumentTree() {
    override fun createIntent(context: Context, input: Uri?): Intent =
        super.createIntent(context, input).addFlags(FLAGS_ACESSO)
}

/**
 * Cartão quadrado de ação. Neutro: fundo do cartão e ícone colorido. Colorido: fundo chapado na cor da ação e ícone branco.
 * Suave: tom claro da cor no fundo (escuro no tema escuro) e ícone num tom forte, como o tonal do Material 3.
 */
@Composable
private fun CartaoAcao(
    texto: String,
    desenho: Int,
    cor: Color,
    estilo: Int,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val claro = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val forma = FormaDoCartao
    val colorido = estilo == 2
    val leve = if (colorido && LocalSuave.current) tonal(cor, !claro) else null
    val fundo = leve?.first ?: if (colorido) cor else MaterialTheme.colorScheme.surfaceContainerHigh
    val tinta = leve?.second ?: if (colorido) Color.White else cor
    // Tablet: quadrado ficaria gigante. Vira um cartão baixo, com o ícone ao lado do nome.
    val largo = LocalConfiguration.current.screenWidthDp >= 600
    val base = (if (largo) modifier.height(96.dp) else modifier.aspectRatio(1f))
        // Neutro é cartão; colorido é botão grande.
        .then(if (colorido) Modifier.relevoBotao(forma) else Modifier.relevoCartao(forma))
        .clip(forma)
        .background(fundo)
        .clickable(onClick = onClick)
    val icone: @Composable () -> Unit = {
        Image(
            painterResource(desenho), contentDescription = null,
            modifier = Modifier.size(if (largo) 56.dp else 44.dp),
            colorFilter = ColorFilter.tint(tinta),
        )
    }
    val nome: @Composable () -> Unit = {
        Text(
            texto, color = if (estilo == 1) MaterialTheme.colorScheme.onSurface else tinta,
            fontSize = if (largo) 18.sp else 12.sp, fontWeight = if (colorido) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = if (largo) Modifier.padding(start = 12.dp) else Modifier.padding(top = 4.dp, start = 4.dp, end = 4.dp),
        )
    }
    if (largo) {
        Row(base, horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) { icone(); nome() }
    } else {
        Column(base, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) { icone(); nome() }
    }
}

/** Botão baixo, com o ícone ao lado do nome. */
@Composable
private fun BotaoGrande(
    texto: String,
    desenho: Int,
    cor: Color,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val leve = if (LocalSuave.current) tonal(cor, MaterialTheme.colorScheme.background.luminance() <= 0.5f) else null
    val tinta = leve?.second ?: Color.White
    val cores = leve?.let { listOf(it.first, it.first) } ?: listOf(cor, lerp(cor, Color.White, 0.16f))
    Surface(
        onClick = onClick,
        color = Color.Transparent,
        contentColor = tinta,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier.height(48.dp).relevoBotao(RoundedCornerShape(8.dp)),
    ) {
        // Três botões na linha: ícone ao lado do nome, com fonte um pouco menor para o nome caber inteiro.
        Row(
            Modifier.fillMaxSize()
                .background(Brush.horizontalGradient(cores))
                .padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(desenho), contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(3.dp))
            Text(texto, color = tinta, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
        }
    }
}
