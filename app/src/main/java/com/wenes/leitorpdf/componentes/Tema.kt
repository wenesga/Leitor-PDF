package com.wenes.leitorpdf.componentes

import com.wenes.leitorpdf.dados.Config
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.wenes.tema.TemaPadrao
import com.wenes.tema.escuro
import com.wenes.tema.textoDestaque

// Tema do app: cores, fundos e modo vêm do módulo compartilhado Tema-Padrao (com.wenes.tema).
// Aqui ficam só os atalhos que as telas já usam (acento, escuro, suave) e as cores dos cartões de ação.

/** O botão Pasta é sempre vermelho; só o Abrir segue a cor de destaque escolhida. */
val VermelhoPasta = Color(0xFFE53935)

/** Cor de destaque para texto, títulos, números, links e ícones (o `textoDestaque` do módulo). */
val LocalAcento = staticCompositionLocalOf { Color(0xFFE53935) }
val LocalEscuro = staticCompositionLocalOf { false }

/** Estilo Material You ligado nas Configurações. */
val LocalSuave = staticCompositionLocalOf { false }

/** Fundo e conteúdo leves a partir de uma cor própria (cartões de ação coloridos). */
fun tonal(cor: Color, escuro: Boolean): Pair<Color, Color> =
    if (escuro) lerp(cor, Color.Black, 0.60f) to lerp(cor, Color.White, 0.75f)
    else lerp(cor, Color.White, 0.80f) to lerp(cor, Color.Black, 0.35f)

@Composable
fun TemaApp(cfg: Config, content: @Composable () -> Unit) {
    TemaPadrao(modo = cfg.tema, cor = cfg.destaque, cheia = cfg.cheia, fundo = cfg.fundo) {
        CompositionLocalProvider(
            LocalSuave provides !cfg.cheia,
            LocalAcento provides textoDestaque(),
            LocalEscuro provides cfg.tema.escuro(),
            content = content,
        )
    }
}
