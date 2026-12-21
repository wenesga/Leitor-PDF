package com.wenes.leitorpdf.pdf

import android.graphics.PointF
import android.graphics.RectF
import org.json.JSONArray
import org.json.JSONObject

// Os dados de cada marcação em JSON, guardados junto com o carimbo para ela poder ser editada depois.
// As letras das chaves não podem mudar: estão em arquivos que as pessoas já salvaram.

private fun numeros(v: List<Float>) = JSONArray().also { a -> v.forEach { a.put(it.toDouble()) } }

private fun JSONArray.numeros() = List(length()) { getDouble(it).toFloat() }

internal fun jsonDoItem(item: ItemMarca): JSONObject {
    val o = JSONObject()
    item.caixa?.let { c ->
        o.put("t", "c").put("x", c.x.toDouble()).put("y", c.y.toDouble()).put("s", c.texto).put("co", c.comentario)
            .put("cor", c.cor).put("e", c.escala.toDouble()).put("l", c.larg.toDouble()).put("tam", c.tam.toDouble())
            .put("est", c.estilo).put("neg", c.negrito).put("al", c.alinhar).put("g", c.giro.toDouble()).put("gr", c.grupo)
    }
    if (item.linhas.isNotEmpty()) {
        o.put("t", "l").put("v", numeros(item.linhas.flatMap { listOf(it.x1, it.x2, it.y, it.espessura) })).put("cor", item.linhas[0].cor)
            .put("y2", numeros(item.linhas.map { it.y2 }))
    }
    item.traco?.let { t ->
        o.put("t", "t").put("v", numeros(t.pontos.flatMap { listOf(it.x, it.y) })).put("esp", t.espessura.toDouble())
            .put("cor", t.cor).put("m", t.marcador).put("f", t.forma).put("seta", t.seta).put("txt", t.rotulo).put("g", t.giro.toDouble()).put("pr", t.preenche.toDouble()).put("gr", t.grupo).put("sb", t.semBorda)
        // Só na figura composta (Pathfinder): os contornos além do primeiro.
        if (t.outros.isNotEmpty()) o.put("o", JSONArray().also { a -> t.outros.forEach { c -> a.put(numeros(c.flatMap { listOf(it.x, it.y) })) } })
    }
    item.destaque?.let { d ->
        o.put("t", "d").put("v", numeros(d.formas.flatMap { listOf(it.left, it.top, it.right, it.bottom) })).put("cor", d.cor)
    }
    return o
}

/** [pagina] é a página onde a anotação está agora (outro app pode ter mudado a ordem). */
internal fun itemDoJson(pagina: Int, o: JSONObject): ItemMarca = when (o.getString("t")) {
    "c" -> ItemMarca(
        caixa = Caixa(
            pagina, o.getDouble("x").toFloat(), o.getDouble("y").toFloat(), o.getString("s"), o.getBoolean("co"), o.getInt("cor"),
            o.getDouble("e").toFloat(), o.getDouble("l").toFloat(), o.getDouble("tam").toFloat(), o.getInt("est"),
            o.getBoolean("neg"), o.getInt("al"), o.optDouble("g", 0.0).toFloat(), o.optInt("gr", 0),
        ),
    )
    "l" -> {
        val y2 = o.optJSONArray("y2")?.numeros()
        ItemMarca(
            linhas = o.getJSONArray("v").numeros().chunked(4).mapIndexed { i, v ->
                LinhaPdf(pagina, v[0], v[1], v[2], v[3], o.getInt("cor"), y2?.getOrNull(i) ?: v[2])
            },
        )
    }
    "t" -> ItemMarca(
        traco = TracoPdf(
            pagina, o.getJSONArray("v").numeros().chunked(2).map { PointF(it[0], it[1]) },
            o.getDouble("esp").toFloat(), o.getInt("cor"), o.getBoolean("m"), o.getBoolean("f"), o.getInt("seta"), o.optString("txt"),
            o.optDouble("g", 0.0).toFloat(), o.optDouble("pr", 0.0).toFloat(),
            o.optJSONArray("o")?.let { a -> List(a.length()) { i -> a.getJSONArray(i).numeros().chunked(2).map { PointF(it[0], it[1]) } } } ?: emptyList(),
            o.optInt("gr", 0), o.optBoolean("sb", false),
        ),
    )
    else -> ItemMarca(destaque = MarcaTexto(pagina, o.getJSONArray("v").numeros().chunked(4).map { RectF(it[0], it[1], it[2], it[3]) }, o.getInt("cor")))
}
