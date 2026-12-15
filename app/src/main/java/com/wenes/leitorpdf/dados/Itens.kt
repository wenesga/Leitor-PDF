package com.wenes.leitorpdf.dados

import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

// O que o app guarda sobre cada PDF e as escolhas de Configurações, e como isso vira texto para ser salvo.

data class PdfItem(
    val uri: String,
    val nome: String,
    val tamanho: Long,
    val data: Long,
    val favorito: Boolean = false,
    val abertoEm: Long = 0,
    val pagina: Int = 0,
    val marcadores: List<Int> = emptyList(),
)

data class Config(
    val tema: com.wenes.tema.ModoTema = com.wenes.tema.ModoTema.CLARO,
    val fundo: com.wenes.tema.FundoEscuro = com.wenes.tema.FundoEscuro.MARINHO,
    val destaque: com.wenes.tema.CorDestaque = com.wenes.tema.CorDestaque.TURQUESA,
    val ordem: Int = 0,     // 0 nome, 1 data, 2 tamanho
    val noturno: Boolean = false,
    val leitura: Boolean = false,
    val acoes: Int = 0,     // 0 botões, 1 cartões neutros, 2 cartões coloridos (Abrir, Pasta, Escanear)
    val cheia: Boolean = true, // estilo da cor: Clássico (cheia) ou Material You
    val suavidade: Int = 8, // 0 a 10: quanto o traço à mão é alisado (0 liga os pontos como vieram)
    val somenteCaneta: Boolean = false, // desenhar só com a caneta; o dedo rola e dá zoom
)

fun List<PdfItem>.paraJson(): String = JSONArray().also { arr ->
    forEach {
        arr.put(
            JSONObject()
                .put("u", it.uri).put("n", it.nome).put("t", it.tamanho).put("d", it.data)
                .put("f", it.favorito).put("a", it.abertoEm).put("p", it.pagina)
                .put("m", JSONArray(it.marcadores)),
        )
    }
}.toString()

fun String?.paraItens(): List<PdfItem> {
    if (isNullOrBlank()) return emptyList()
    return try {
        val arr = JSONArray(this)
        List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            PdfItem(
                uri = o.getString("u"), nome = o.getString("n"), tamanho = o.optLong("t"),
                data = o.optLong("d"), favorito = o.optBoolean("f"), abertoEm = o.optLong("a"),
                pagina = o.optInt("p"),
                marcadores = o.optJSONArray("m")?.let { a -> List(a.length()) { i -> a.getInt(i) } } ?: emptyList(),
            )
        }
    } catch (_: Exception) {
        emptyList()
    }
}

fun List<String>.paraJsonTexto(): String = JSONArray(this).toString()

fun String?.paraTextos(): List<String> {
    if (isNullOrBlank()) return emptyList()
    return try {
        val arr = JSONArray(this)
        List(arr.length()) { arr.getString(it) }
    } catch (_: Exception) {
        emptyList()
    }
}

/** Tamanho do arquivo como aparece para a pessoa: "8,0 MB", "143 KB". */
fun tamanhoLegivel(b: Long): String = when {
    b >= 1_048_576 -> String.format(Locale("pt", "BR"), "%.1f MB", b / 1_048_576.0)
    else -> "${maxOf(1, b / 1024)} KB"
}
