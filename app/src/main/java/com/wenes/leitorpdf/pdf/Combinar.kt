package com.wenes.leitorpdf.pdf

import org.locationtech.jts.geom.Coordinate
import org.locationtech.jts.geom.Geometry
import org.locationtech.jts.geom.GeometryFactory
import org.locationtech.jts.geom.Polygon

// O Pathfinder: unir, subtrair e cruzar figuras fechadas. A conta geométrica é da biblioteca JTS, que lida com lados que
// coincidem e pontas que se tocam (os encaixes fazem isso o tempo todo). Aqui só se converte de e para os contornos do app.

enum class OperacaoDeFormas { Unir, Subtrair, Intersecao }

/** Área mínima, em pontos da página ao quadrado, de uma peça que ainda vale guardar. */
private const val AREA_MINIMA = 1f

private val fabrica = GeometryFactory()

/** Uma figura (um ou mais contornos, pintados par ou ímpar) como área da JTS. */
private fun areaDe(contornos: List<List<Pt>>): Geometry? {
    var total: Geometry? = null
    contornos.forEach { c ->
        val pts = if (c.size > 1 && c.first() == c.last()) c else c + c.first()
        if (pts.size < 4) return@forEach
        var p: Geometry = fabrica.createPolygon(pts.map { Coordinate(it.x.toDouble(), it.y.toDouble()) }.toTypedArray())
        if (!p.isValid) p = p.buffer(0.0)
        total = total?.symDifference(p) ?: p
    }
    return total
}

/** Os contornos fechados (o primeiro ponto repete no fim) de uma área da JTS, do maior para o menor. */
private fun contornosDe(g: Geometry): List<List<Pt>> {
    val saida = ArrayList<Pair<Double, List<Pt>>>()
    for (i in 0 until g.numGeometries) {
        val parte = g.getGeometryN(i) as? Polygon ?: continue
        if (parte.area < AREA_MINIMA) continue
        fun anel(c: org.locationtech.jts.geom.LineString) = c.coordinates.map { Pt(it.x.toFloat(), it.y.toFloat()) }
        saida.add(parte.area to anel(parte.exteriorRing))
        for (k in 0 until parte.numInteriorRing) saida.add(Double.MIN_VALUE to anel(parte.getInteriorRingN(k)))
    }
    return saida.sortedByDescending { it.first }.map { it.second }
}

/**
 * Combina as [figuras], da de baixo para a de cima. Unir junta todas; Subtrair tira da primeira (a de baixo) as outras;
 * Intersecao fica só com o que todas têm em comum. Devolve os contornos do resultado, o maior primeiro, ou null se nada sobrou.
 */
fun combinarFiguras(operacao: OperacaoDeFormas, figuras: List<List<List<Pt>>>): List<List<Pt>>? {
    val areas = figuras.map { areaDe(it) ?: return null }
    if (areas.size < 2) return null
    val resultado = when (operacao) {
        OperacaoDeFormas.Unir -> areas.reduce { a, b -> a.union(b) }
        OperacaoDeFormas.Subtrair -> areas.drop(1).fold(areas[0]) { a, b -> a.difference(b) }
        OperacaoDeFormas.Intersecao -> areas.reduce { a, b -> a.intersection(b) }
    }
    return contornosDe(resultado).takeIf { it.isNotEmpty() }
}
