package com.wenes.leitorpdf.componentes

import com.wenes.leitorpdf.dados.Config
import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext

// Cores do app: fundos escuros, destaques, cor cheia ou suave e o tema claro e escuro.

class Fundo(val rotulo: String, val cor: Color, val cartao: Color? = null)

val fundos = listOf(
    Fundo("Preto", Color(0xFF000000)),
    Fundo("Ardósia", Color(0xFF303642), Color(0xFF3D4552)),
    Fundo("Marinho", Color(0xFF171A26)),
    Fundo("Vinho", Color(0xFF1A1113)),
    Fundo("Grafite", Color(0xFF121416)),
    Fundo("Verde", Color(0xFF0B1512)),
    Fundo("Roxo", Color(0xFF14101D)),
)

/** [forte] vale para tudo que é preenchido (com texto branco). [claro] é o tom do texto e dos ícones no escuro. */
class Destaque(
    val rotulo: String,
    val forte: Color,
    val claro: Color,
    val fonteEscuro: Color = forte,
    val automatica: Boolean = false,
)

val destaques = listOf(
    Destaque("Automática", Color.Unspecified, Color.Unspecified, automatica = true),
    Destaque("Vermelho", Color(0xFFE53935), Color(0xFFFF7B72)),
    Destaque("Azul", Color(0xFF3D7FEF), Color(0xFF60A5FA), fonteEscuro = Color(0xFF2F6FEB)),
    Destaque("Verde", Color(0xFF0E9F6E), Color(0xFF4ADE80)),
    Destaque("Roxo", Color(0xFF8E6BD6), Color(0xFFB794F6)),
    Destaque("Turquesa", Color(0xFF1F8F85), Color(0xFF4DB6AC)),
    Destaque("Laranja", Color(0xFFD9803A), Color(0xFFF4A261)),
)

/** O botão Pasta é sempre vermelho; só o Abrir segue a cor de destaque escolhida. */
val VermelhoPasta = Color(0xFFE53935)

/** Cor de destaque para texto, títulos, números, links e ícones. */
val LocalAcento = staticCompositionLocalOf { Color(0xFFE53935) }
val LocalEscuro = staticCompositionLocalOf { false }

/** Cores da bolinha de escolha: mostra o tom do modo atual. */
fun corDaBolinha(d: Destaque, ctx: Context, escuro: Boolean): Color = when {
    d.automatica -> if (escuro) dynamicDarkColorScheme(ctx).primary else dynamicLightColorScheme(ctx).primary
    escuro -> d.claro
    else -> d.forte
}

/** Cor suave ligada nas Configurações. */
val LocalSuave = staticCompositionLocalOf { false }

/** Fundo e conteúdo no estilo tonal do Material 3, a partir da cor cheia. */
fun tonal(cor: Color, escuro: Boolean): Pair<Color, Color> =
    if (escuro) lerp(cor, Color.Black, 0.60f) to lerp(cor, Color.White, 0.75f)
    else lerp(cor, Color.White, 0.80f) to lerp(cor, Color.Black, 0.35f)

@Composable
fun TemaApp(cfg: Config, content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    val escuro = when (cfg.tema) {
        1 -> false
        2 -> true
        else -> isSystemInDarkTheme()
    }
    val d = destaques[cfg.destaque.coerceIn(destaques.indices)]
    val forte: Color
    val texto: Color
    if (d.automatica) {
        forte = dynamicLightColorScheme(ctx).primary
        texto = dynamicDarkColorScheme(ctx).primary
    } else {
        forte = if (escuro) d.fonteEscuro else d.forte
        texto = d.claro
    }
    val escolhido = fundos[cfg.fundo.coerceIn(fundos.indices)]
    val fundo = escolhido.cor
    // Suave: o botão fica num tom mais fechado (o texto branco continua legível) e o fundo leve vira tonal.
    var esquema = if (escuro) esquemaEscuro(fundo, forte, escolhido.cartao) else esquemaClaro(forte)
    if (!cfg.cheia) {
        val botao = lerp(forte, Color.Black, 0.22f)
        val (leve, noLeve) = tonal(forte, escuro)
        esquema = esquema.copy(
            primary = botao, secondary = botao, tertiary = botao, secondaryContainer = botao,
            primaryContainer = leve, onPrimaryContainer = noLeve,
        )
    }
    CompositionLocalProvider(
        LocalSuave provides !cfg.cheia,
        LocalAcento provides (if (escuro) texto else if (cfg.cheia) forte else esquema.primary),
        LocalEscuro provides escuro,
    ) {
        MaterialTheme(
            colorScheme = esquema,
            content = content,
        )
    }
}

private fun esquemaEscuro(bg: Color, forte: Color, cartao: Color? = null): ColorScheme {
    // Ardósia tem cartão com cor própria; os outros níveis seguem a mesma escala em direção a ela.
    fun c(f: Float) = if (cartao != null) lerp(bg, cartao, f / 0.11f) else lerp(bg, Color.White, f)
    val texto = Color(0xFFE8E8EA)
    return darkColorScheme(
        primary = forte, onPrimary = Color.White,
        primaryContainer = forte, onPrimaryContainer = Color.White,
        secondary = forte, onSecondary = Color.White,
        secondaryContainer = forte, onSecondaryContainer = Color.White,
        tertiary = forte, onTertiary = Color.White,
        background = bg, onBackground = texto,
        surface = bg, onSurface = texto,
        surfaceVariant = c(0.11f), onSurfaceVariant = Color(0xFFB4B7BD),
        surfaceContainerLowest = bg, surfaceContainerLow = c(0.04f), surfaceContainer = c(0.07f),
        surfaceContainerHigh = c(0.11f), surfaceContainerHighest = c(0.15f),
        outline = c(0.35f), outlineVariant = c(0.20f),
    )
}

private fun esquemaClaro(forte: Color): ColorScheme {
    val texto = Color(0xFF1B1C1F)
    return lightColorScheme(
        primary = forte, onPrimary = Color.White,
        primaryContainer = forte, onPrimaryContainer = Color.White,
        secondary = forte, onSecondary = Color.White,
        secondaryContainer = forte, onSecondaryContainer = Color.White,
        tertiary = forte, onTertiary = Color.White,
        background = Color(0xFFF8F9FA), onBackground = texto,
        surface = Color(0xFFF8F9FA), onSurface = texto,
        surfaceVariant = Color(0xFFE9EAEE), onSurfaceVariant = Color(0xFF5E6168),
        surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF3F4F6),
        surfaceContainer = Color(0xFFEEEFF2), surfaceContainerHigh = Color(0xFFE9EAEE),
        surfaceContainerHighest = Color(0xFFE2E3E8),
        outline = Color(0xFF8C9097), outlineVariant = Color(0xFFD5D7DC),
    )
}
