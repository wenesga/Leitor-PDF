package com.wenes.leitorpdf.leitor

import com.wenes.tema.relevoCartao
import com.wenes.tema.CartaoPadrao
import com.wenes.leitorpdf.ajustes.Ajustes
import com.wenes.leitorpdf.componentes.LocalAcento
import com.wenes.leitorpdf.componentes.Segmentado
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.CropSquare
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FormatAlignCenter
import androidx.compose.material.icons.rounded.FormatAlignLeft
import androidx.compose.material.icons.rounded.FormatAlignRight
import androidx.compose.material.icons.rounded.FormatBold
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.RoundedCorner
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.material.icons.rounded.TextDecrease
import androidx.compose.material.icons.rounded.TextIncrease
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.max

// A barra de baixo do lápis: ferramentas, cores e os botões do texto escolhido.

/** Ajustes da caixa de texto ou comentário selecionada (faixa de formatação da barra de baixo). */
internal class AcoesFormato(
    val comentario: Boolean,
    val negrito: Boolean,
    val alinhar: Int,
    val estilo: Int,
    val menos: () -> Unit,
    val mais: () -> Unit,
    val onNegrito: () -> Unit,
    val onAlinhar: () -> Unit,
    val onEstilo: () -> Unit,
)

/**
 * A barra de baixo da edição: ferramentas, cores e a faixa Marcar texto | Desenhar.
 * Só mostra e avisa: quem guarda o estado e decide é a [EstadoDoLeitor.BarraDeEdicao].
 */
@Composable
internal fun BarraDeMarcacao(
    formato: AcoesFormato?,
    ferramenta: Ferramenta?,
    desenhando: Boolean,
    onModo: (Boolean) -> Unit,
    onFerramenta: (Ferramenta) -> Unit,
    caneta: Pincel,
    marcador: Pincel,
    onPincel: (Pincel) -> Unit,
    painelPincel: Boolean,
    escondido: Boolean,
    onEsconder: () -> Unit,
    onCor: (Color) -> Unit,
    pincelForma: Pincel,
    suavidade: Int,
    onSuavidade: (Int) -> Unit,
    somenteCaneta: Boolean,
    onSomenteCaneta: (Boolean) -> Unit,
    forma: Forma,
    onForma: (Forma) -> Unit,
    preencher: Boolean,
    onPreencher: (Boolean) -> Unit,
    forcaPreenche: Int,
    onForcaPreenche: (Int) -> Unit,
    comBorda: Boolean,
    onComBorda: (Boolean) -> Unit,
    corDe: (Ferramenta) -> Color,
    /** Com a ferramenta Selecionar: a cor dos escolhidos (nada escolhido, sem cor: as cores ficam apagadas). */
    corDoConjunto: Color?,
    onLimpar: () -> Unit,
    onRecolher: () -> Unit,
    onFecharPainel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cinza = MaterialTheme.colorScheme.onSurfaceVariant
    // No celular as cores ficam fechadas num quadradinho na linha dos ícones.
    var coresAbertas by remember { mutableStateOf(false) }
    var maisCores by remember { mutableStateOf(false) }
    var gotejando by remember { mutableStateOf(false) }
    var corGota by remember { mutableStateOf<Color?>(null) }
    LaunchedEffect(ferramenta) { coresAbertas = false }
    Column(modifier.fillMaxWidth()) {
        val pincel = when (ferramenta) {
            Ferramenta.Caneta -> caneta
            Ferramenta.Marcador -> marcador
            Ferramenta.Formas -> pincelForma
            else -> null
        }
        if (formato != null) {
            CartaoPadrao(
                Modifier.padding(horizontal = 16.dp).padding(bottom = 10.dp).widthIn(max = 488.dp).fillMaxWidth()
                    .align(Alignment.CenterHorizontally),
            ) { LinhaDeFormato(formato) }
        }
        // Grossura, suavidade e forma: só enquanto o painel da ferramenta está aberto.
        if (painelPincel && pincel != null) {
            PainelDoPincel(
                grossura = pincel.grossura, onGrossura = { onPincel(Pincel(pincel.cor, it)) },
                // Forma tem cantos: só o traço à mão (caneta e marcador) ganha suavidade.
                suavidade = if (ferramenta == Ferramenta.Formas) null else suavidade, onSuavidade = onSuavidade,
                somenteCaneta = somenteCaneta, onSomenteCaneta = onSomenteCaneta,
                forma = if (ferramenta == Ferramenta.Formas) forma else null, onForma = onForma,
                preencher = preencher, onPreencher = onPreencher,
                forcaPreenche = forcaPreenche, onForcaPreenche = onForcaPreenche,
                comBorda = comBorda, onComBorda = onComBorda,
            )
        }
        val cores = if (ferramenta == Ferramenta.Marcar || ferramenta == Ferramenta.Comentario) coresMarcar else coresDesenho
        val temCor = ferramenta != null && ferramenta != Ferramenta.Apagar && ferramenta != Ferramenta.Aparar &&
            (ferramenta != Ferramenta.Selecionar || corDoConjunto != null)
        val escolhida = pincel?.cor ?: if (ferramenta == Ferramenta.Selecionar) corDoConjunto else ferramenta?.let { corDe(it) }
        // Escolhida a cor, as cores e o ajuste do traço se recolhem sozinhos.
        fun escolher(c: Color) {
            if (pincel != null) onPincel(Pincel(c, pincel.grossura)) else onCor(c)
            coresAbertas = false
            onFecharPainel()
        }
        if (maisCores && temCor) PaletaDeCores(
            corGota ?: escolhida, soClaras = ferramenta == Ferramenta.Marcar || ferramenta == Ferramenta.Comentario,
            comAlfa = ferramenta == Ferramenta.Caneta || ferramenta == Ferramenta.Marcador || ferramenta == Ferramenta.Formas || ferramenta == Ferramenta.Selecionar || pincel != null,
            onCor = ::escolher, onContaGotas = { maisCores = false; gotejando = true },
            fechar = { maisCores = false; corGota = null },
        )
        // A cor pega com o conta-gotas volta para a janela, que reabre já com ela.
        if (gotejando) ContaGotas(
            onCor = { corGota = it; gotejando = false; maisCores = true },
            cancelar = { gotejando = false; maisCores = true },
        )
        // Em tela larga as cores vão na própria linha dos ícones; no celular, o quadradinho abre uma faixa solta.
        val largo = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 690
        androidx.compose.animation.AnimatedVisibility(coresAbertas && temCor && !largo) {
            FaixaDeCores(cores, escolhida ?: Color.Transparent, ::escolher) { coresAbertas = false; maisCores = true }
        }
        // Barra de ferramentas
        val formaDaBarra = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
        Surface(
            modifier = Modifier.fillMaxWidth().relevoCartao(formaDaBarra),
            shape = formaDaBarra,
            color = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            // No celular a folga lateral é menor: são até nove itens na linha.
            Column(Modifier.navigationBarsPadding().padding(horizontal = if (largo) 12.dp else 6.dp, vertical = 4.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = if (largo) Arrangement.Center else Arrangement.SpaceBetween,
                ) {
                    if (desenhando) {
                        BotaoDaBarra(
                            Ferramenta.Caneta.icone, "Caneta", ferramenta == Ferramenta.Caneta, risco = caneta.cor,
                        ) { onFerramenta(Ferramenta.Caneta) }
                        BotaoDaBarra(
                            Ferramenta.Marcador.icone, "Marcador", ferramenta == Ferramenta.Marcador, risco = marcador.cor,
                        ) { onFerramenta(Ferramenta.Marcador) }
                        BotaoDaBarra(
                            Ferramenta.Formas.icone, "Formas", ferramenta == Ferramenta.Formas, risco = pincelForma.cor,
                        ) { onFerramenta(Ferramenta.Formas) }
                        BotaoDaBarra(IconeBorracha, "Borracha", ferramenta == Ferramenta.Apagar) { onFerramenta(Ferramenta.Apagar) }
                        BotaoDaBarra(Ferramenta.Aparar.icone, "Aparar", ferramenta == Ferramenta.Aparar) { onFerramenta(Ferramenta.Aparar) }
                        BotaoDaBarra(Ferramenta.Selecionar.icone, "Selecionar", ferramenta == Ferramenta.Selecionar) { onFerramenta(Ferramenta.Selecionar) }
                        BotaoDaBarra(
                            if (escondido) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            if (escondido) "Mostrar desenhos" else "Esconder desenhos", escondido, acao = onEsconder,
                        )
                    } else {
                        ferramentasDeTexto.forEach { f ->
                            BotaoDaBarra(
                                f.icone, f.rotulo, ferramenta == f, risco = if (f == Ferramenta.Apagar) null else corDe(f),
                            ) { onFerramenta(f) }
                        }
                        BotaoDaBarra(Icons.Rounded.DeleteOutline, "Limpar", acao = onLimpar)
                    }
                    if (largo) {
                        androidx.compose.material3.VerticalDivider(
                            Modifier.padding(horizontal = 8.dp).height(28.dp), color = MaterialTheme.colorScheme.outlineVariant,
                        )
                        // Largura fixa: os ícones não andam de lugar quando muda o número de cores ou na borracha.
                        Row(Modifier.width((28 * (coresDesenho.size + 1)).dp), horizontalArrangement = Arrangement.Center) {
                            cores.forEach { c ->
                                QuadradoDeCor(c, temCor && c == escolhida, Modifier.size(28.dp).alpha(if (temCor) 1f else 0.3f), temCor) { escolher(c) }
                            }
                            if (temCor) BotaoMaisCores(Modifier.size(28.dp)) { onFecharPainel(); maisCores = true }
                            else Box(Modifier.size(28.dp))
                        }
                        androidx.compose.material3.VerticalDivider(
                            Modifier.padding(horizontal = 8.dp).height(28.dp), color = MaterialTheme.colorScheme.outlineVariant,
                        )
                    }
                    if (!largo) Box(
                        Modifier.size(40.dp).clip(RoundedCornerShape(12.dp))
                            .background(if (coresAbertas && temCor) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                            .clickable(enabled = temCor) {
                                coresAbertas = !coresAbertas
                                if (coresAbertas) onFecharPainel()
                            }
                            .semantics { contentDescription = "Cor" },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier.size(26.dp).alpha(if (temCor) 1f else 0.3f)
                                .background(escolhida ?: cores[0], RoundedCornerShape(5.dp))
                                .border(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(5.dp)),
                        )
                    }
                    BotaoDaBarra(Icons.Rounded.KeyboardArrowDown, "Recolher", acao = onRecolher)
                }
                Segmentado(
                    listOf("Marcar texto", "Desenhar"), if (desenhando) 1 else 0,
                    Modifier.padding(top = 4.dp).widthIn(max = 488.dp).align(Alignment.CenterHorizontally), compacto = true,
                ) { onModo(it == 1) }
            }
        }
    }
}

/** Botão da barra: o escolhido ganha fundo; caneta e marcador mostram a cor num risco embaixo. */
@Composable
private fun BotaoDaBarra(
    icone: ImageVector,
    descricao: String,
    ativo: Boolean = false,
    risco: Color? = null,
    ligado: Boolean = true,
    acao: () -> Unit,
) {
    val esquema = MaterialTheme.colorScheme
    val tinta = if (ativo) esquema.onPrimaryContainer else esquema.onSurfaceVariant
    Column(
        Modifier.size(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (ativo) esquema.primaryContainer else Color.Transparent)
            .clickable(enabled = ligado, onClick = acao),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(icone, contentDescription = descricao, tint = if (ligado) tinta else tinta.copy(alpha = 0.35f), modifier = Modifier.size(22.dp))
        if (risco != null) {
            Box(
                Modifier.padding(top = 2.dp).size(width = 20.dp, height = 4.dp)
                    .background(risco, RoundedCornerShape(3.dp))
                    .border(0.5.dp, esquema.outline.copy(alpha = 0.4f), RoundedCornerShape(3.dp)),
            )
        }
    }
}

/** Cor para escolher, em quadradinho de cantos suaves; a escolhida ganha um contorno por fora. */
@Composable
private fun QuadradoDeCor(c: Color, marcado: Boolean, modifier: Modifier, ligado: Boolean = true, acao: () -> Unit) {
    val esquema = MaterialTheme.colorScheme
    Box(
        modifier
            .border(2.dp, if (marcado) esquema.onSurface else Color.Transparent, RoundedCornerShape(8.dp))
            .padding(3.dp)
            .background(c, RoundedCornerShape(5.dp))
            .border(0.5.dp, esquema.outline.copy(alpha = 0.5f), RoundedCornerShape(5.dp))
            .clip(RoundedCornerShape(5.dp))
            .clickable(enabled = ligado, onClick = acao),
    )
}

/** As cores numa linha só, soltas acima da barra. */
@Composable
private fun FaixaDeCores(cores: List<Color>, escolhida: Color, onCor: (Color) -> Unit, onMais: () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp).padding(bottom = 8.dp), contentAlignment = Alignment.Center) {
        Surface(
            // Quadradinhos de 34 dp no máximo.
            modifier = Modifier.widthIn(max = (34 * (cores.size + 1) + 8).dp).fillMaxWidth().relevoCartao(RoundedCornerShape(12.dp)),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Row(Modifier.padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                cores.forEach { c -> QuadradoDeCor(c, c == escolhida, Modifier.weight(1f).aspectRatio(1f)) { onCor(c) } }
                BotaoMaisCores(Modifier.weight(1f).aspectRatio(1f), onMais)
            }
        }
    }
}

/** Formatação da caixa selecionada (texto ou comentário), num cartão acima da barra. */
@Composable
private fun LinhaDeFormato(formato: AcoesFormato) {
    Row(
        Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        val cinza = MaterialTheme.colorScheme.onSurfaceVariant
        @Composable
        fun Botao(icone: ImageVector, descricao: String, ativo: Boolean, acao: () -> Unit) {
            Box(
                Modifier.size(40.dp)
                    .background(
                        if (ativo) MaterialTheme.colorScheme.surfaceContainerHighest else Color.Transparent,
                        RoundedCornerShape(10.dp),
                    )
                    .clickable(onClick = acao),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icone, contentDescription = descricao, tint = if (ativo) LocalAcento.current else cinza, modifier = Modifier.size(22.dp))
            }
        }
        Botao(Icons.Rounded.TextDecrease, "Texto menor", false, formato.menos)
        Botao(Icons.Rounded.TextIncrease, "Texto maior", false, formato.mais)
        Botao(Icons.Rounded.FormatBold, "Negrito", formato.negrito, formato.onNegrito)
        Botao(
            when (formato.alinhar) {
                1 -> Icons.Rounded.FormatAlignCenter
                2 -> Icons.Rounded.FormatAlignRight
                else -> Icons.Rounded.FormatAlignLeft
            },
            "Alinhar", false, formato.onAlinhar,
        )
        if (formato.comentario) Botao(
            when (formato.estilo) {
                0 -> Icons.Rounded.ChatBubble
                1 -> Icons.Rounded.RoundedCorner
                2 -> Icons.Rounded.CropSquare
                3 -> Icons.Rounded.StickyNote2
                else -> Icons.Rounded.CheckBoxOutlineBlank
            },
            "Estilo", false, formato.onEstilo,
        )
    }
}
