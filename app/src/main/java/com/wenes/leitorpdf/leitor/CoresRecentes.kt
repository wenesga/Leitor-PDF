package com.wenes.leitorpdf.leitor

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

// Cores recentes: as últimas escolhidas na janela "Mais cores", guardadas no aparelho (a mais nova primeiro).

private const val MAXIMO = 12

internal object CoresRecentes {
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("cores_recentes", Context.MODE_PRIVATE)

    fun ler(ctx: Context): List<Color> =
        prefs(ctx).getString("lista", "").orEmpty().split(',').mapNotNull { it.toIntOrNull()?.let { c -> Color(c) } }

    /** Põe a cor na frente, sem repetir, e guarda no máximo [MAXIMO]. */
    fun guardar(ctx: Context, cor: Color) {
        val novas = (listOf(cor.toArgb() or 0xFF000000.toInt()) + ler(ctx).map { it.toArgb() }).distinct().take(MAXIMO)
        prefs(ctx).edit().putString("lista", novas.joinToString(",")).apply()
    }
}

/** Código da cor em seis dígitos hexadecimais, sem o "#". */
internal fun Color.paraHex(): String = "%06X".format(toArgb() and 0xFFFFFF)

/** A cor de um código de seis dígitos hexadecimais, ou nada se não for válido. */
internal fun deHex(texto: String): Color? =
    if (texto.length == 6) texto.toIntOrNull(16)?.let { Color(0xFF000000.toInt() or it) } else null
