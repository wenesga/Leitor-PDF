package com.wenes.leitorpdf.pdf

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot

// Contas de geometria dos encaixes: ângulos, tangente, perpendicular, cruzamento e círculo tangente.

class GeometriaTest {
    @Test
    fun angulosQueEncaixam() {
        assertEquals(Pt(100f, 0f), pontaNoAngulo(100f, 4f))
        assertEquals(Pt(0f, -80f), pontaNoAngulo(3f, -80f))
        pontaNoAngulo(100f, 98f)!!.let { assertEquals(it.x, it.y, 0.001f) }
        // 30 graus: o comprimento se mantém
        val t30 = pontaNoAngulo(100f, 58f)!!
        assertEquals(hypot(100f, 58f), t30.tam, 0.01f)
        assertEquals(0.57735f, t30.y / t30.x, 0.001f)
        val t60 = pontaNoAngulo(-50f, 90f)!!
        assertEquals(hypot(50f, 90f), t60.tam, 0.01f)
        assertEquals(1.73205f, t60.y / -t60.x, 0.001f)
        assertTrue(t60.x < 0f && t60.y > 0f)
        // 20 graus fica livre
        assertNull(pontaNoAngulo(100f, 36f))
        assertTrue(noAnguloExato(t30.x, t30.y))
    }

    @Test
    fun tangentesDeUmCirculo() {
        val c = Elipse(0f, 0f, 1f, 1f)
        val t = pontosDeTangencia(Pt(2f, 0f), c)
        assertEquals(2, t.size)
        t.forEach {
            assertEquals(0.5f, it.x, 0.001f)
            assertEquals(0.866f, abs(it.y), 0.001f)
        }
        assertTrue(pontosDeTangencia(Pt(0.2f, 0f), c).isEmpty())
        assertEquals(1, pontosDeTangencia(Pt(1f, 0f), c).size)
        val r = rumoDaTangente(Pt(1f, 0f), c)
        assertEquals(0f, r.x, 0.001f)
        assertEquals(1f, abs(r.y), 0.001f)
    }

    @Test
    fun tangentesDeUmaElipse() {
        val e = Elipse(10f, 5f, 4f, 2f)
        val p = Pt(30f, 8f)
        val t = pontosDeTangencia(p, e)
        assertEquals(2, t.size)
        t.forEach {
            // Na tangente, o rumo ponto a ponto é perpendicular à normal da elipse.
            val nx = (it.x - e.cx) / (e.rx * e.rx)
            val ny = (it.y - e.cy) / (e.ry * e.ry)
            assertEquals(0f, (p.x - it.x) * nx + (p.y - it.y) * ny, 0.01f)
        }
    }

    @Test
    fun perpendicularECruzamento() {
        val (pe, k) = peDaPerpendicular(Pt(1f, 1f), Pt(0f, 0f), Pt(2f, 0f))!!
        assertEquals(Pt(1f, 0f), pe)
        assertEquals(0.5f, k, 0.001f)
        assertEquals(Pt(1f, 1f), cruzamento(Pt(0f, 0f), Pt(2f, 2f), Pt(0f, 2f), Pt(2f, 0f)))
        assertNull(cruzamento(Pt(0f, 0f), Pt(1f, 0f), Pt(0f, 1f), Pt(1f, 1f)))
        assertNull(cruzamento(Pt(0f, 0f), Pt(1f, 0f), Pt(5f, -1f), Pt(5f, 1f)))
        val (perto, d) = maisPertoDe(Pt(5f, 3f), listOf(Pt(0f, 0f), Pt(10f, 0f), Pt(10f, 10f)))!!
        assertEquals(Pt(5f, 0f), perto)
        assertEquals(3f, d, 0.001f)
    }

    @Test
    fun circuloEncostaNumaReta() {
        val reta = Pt(0f, 10f) to Pt(100f, 10f)
        val lados = ladosTangentes(Pt(40f, 0f), 1f, 1f, listOf(reta), emptyList())
        assertTrue(lados.any { abs(it - 10f) < 0.01f })
    }

    @Test
    fun circuloEncostaNoutroCirculo() {
        val outro = Elipse(50f, 50f, 10f, 10f)
        val p0 = Pt(0f, 0f)
        val lados = ladosTangentes(p0, 1f, 1f, emptyList(), listOf(outro))
        assertTrue(lados.isNotEmpty())
        lados.forEach { u ->
            val c = Pt(u / 2f, u / 2f)
            val d = distancia(c, outro.centro)
            val r = u / 2f
            val externo = abs(d - (r + 10f))
            val interno = abs(d - abs(r - 10f))
            assertTrue("lado $u: externo $externo interno $interno", externo < 0.01f || interno < 0.01f)
        }
        assertNotNull(lados.minByOrNull { it })
    }

    @Test
    fun girarGrudaNosAngulosRedondos() {
        assertEquals(45f, anguloEncaixado(42f), 0.001f)
        assertEquals(90f, anguloEncaixado(94.5f), 0.001f)
        assertEquals(30f, anguloEncaixado(26f), 0.001f)
        assertEquals(-45f, anguloEncaixado(-47f), 0.001f)
        // 15 graus tem folga menor: 18 passa direto
        assertEquals(18f, anguloEncaixado(18f), 0.001f)
        assertEquals(15f, anguloEncaixado(16.5f), 0.001f)
        assertEquals(37f, anguloEncaixado(37f), 0.001f)
    }

    @Test
    fun retaEncaixaDe15Em15Graus() {
        // 17,6 graus vira 15
        val r = pontaNoAngulo(200f, 63f)!!
        assertEquals(Math.toDegrees(Math.atan2(r.y.toDouble(), r.x.toDouble())), 15.0, 0.01)
        // 22 graus não está perto de nenhum
        assertEquals(null, pontaNoAngulo(100f, 40.4f))
    }

    @Test
    fun aparar() {
        val a = Pt(0f, 0f)
        val b = Pt(100f, 0f)
        val cruza30 = listOf(Pt(30f, -10f), Pt(30f, 10f))
        val cruza70 = listOf(Pt(70f, -10f), Pt(70f, 10f))
        // Toque na ponta de trás: some até o primeiro cruzamento.
        apararReta(a, b, Pt(10f, 0f), listOf(cruza30, cruza70))!!.let {
            assertEquals(1, it.size)
            assertEquals(30f, it[0].de.x, 0.01f)
            assertEquals(100f, it[0].ate.x, 0.01f)
            assertTrue(it[0].temFim && !it[0].temInicio)
        }
        // Toque no meio: sobram dois trechos.
        apararReta(a, b, Pt(50f, 0f), listOf(cruza30, cruza70))!!.let {
            assertEquals(2, it.size)
            assertEquals(30f, it[0].ate.x, 0.01f)
            assertEquals(70f, it[1].de.x, 0.01f)
        }
        // Só um cruzamento, toque depois dele: sobra o começo.
        apararReta(a, b, Pt(90f, 0f), listOf(cruza30))!!.let {
            assertEquals(1, it.size)
            assertEquals(30f, it[0].ate.x, 0.01f)
            assertTrue(it[0].temInicio)
        }
        // Nada cruza: não apara. Cruzamento na ponta também não conta.
        assertNull(apararReta(a, b, Pt(50f, 0f), emptyList()))
        assertNull(apararReta(a, b, Pt(50f, 0f), listOf(listOf(Pt(100f, -5f), Pt(100f, 5f)))))
    }

    @Test
    fun apararTracoAMao() {
        val linha = listOf(Pt(0f, 0f), Pt(20f, 0f), Pt(40f, 0f), Pt(60f, 0f), Pt(80f, 0f))
        val c1 = listOf(Pt(30f, -5f), Pt(30f, 5f))
        val c2 = listOf(Pt(70f, -5f), Pt(70f, 5f))
        // Toque entre os dois cruzamentos: sobram o começo e o fim.
        apararLinha(linha, Pt(50f, 0f), listOf(c1, c2))!!.let {
            assertEquals(2, it.size)
            assertEquals(30f, it[0].last().x, 0.01f)
            assertEquals(3, it[0].size)
            assertEquals(70f, it[1].first().x, 0.01f)
            assertEquals(80f, it[1].last().x, 0.01f)
        }
        // Toque no começo: some até o primeiro cruzamento.
        apararLinha(linha, Pt(5f, 0f), listOf(c1))!!.let {
            assertEquals(1, it.size)
            assertEquals(30f, it[0].first().x, 0.01f)
            assertEquals(80f, it[0].last().x, 0.01f)
        }
        assertNull(apararLinha(linha, Pt(5f, 0f), emptyList()))
        // Ponta de outro traço que só encosta (para 2 pontos antes) vale como cruzamento, com folga.
        val encosta = listOf(Pt(30f, 2f), Pt(30f, 30f))
        assertNull(apararLinha(linha, Pt(5f, 0f), listOf(encosta)))
        apararLinha(linha, Pt(5f, 0f), listOf(encosta), folga = 5f)!!.let {
            assertEquals(30f, it[0].first().x, 0.01f)
        }
        apararReta(Pt(0f, 0f), Pt(100f, 0f), Pt(10f, 0f), listOf(encosta), folga = 5f)!!.let {
            assertEquals(30f, it[0].de.x, 0.01f)
        }
    }

    @Test
    fun selecaoPorRetangulo() {
        // Segmento que atravessa o retângulo sem ter ponta dentro.
        assertTrue(segmentoTocaRetangulo(Pt(-10f, 5f), Pt(30f, 5f), 0f, 0f, 10f, 10f))
        assertTrue(segmentoTocaRetangulo(Pt(5f, 5f), Pt(6f, 6f), 10f, 10f, 0f, 0f))
        assertTrue(!segmentoTocaRetangulo(Pt(-10f, 20f), Pt(30f, 20f), 0f, 0f, 10f, 10f))
        // Diagonal que passa ao lado do canto: caixa envolve, linha não.
        assertTrue(!segmentoTocaRetangulo(Pt(0f, 30f), Pt(30f, 0f), 0f, 0f, 10f, 10f))
        val quadrado = listOf(Pt(0f, 0f), Pt(10f, 0f), Pt(10f, 10f), Pt(0f, 10f))
        assertTrue(pontoDentro(Pt(5f, 5f), quadrado))
        assertTrue(!pontoDentro(Pt(15f, 5f), quadrado))
        assertTrue(pontoDentro(Pt(5f, 5f), quadrado + Pt(0f, 0f)))
    }

    private fun quadrado(x: Float, y: Float, lado: Float) =
        listOf(Pt(x, y), Pt(x + lado, y), Pt(x + lado, y + lado), Pt(x, y + lado), Pt(x, y))

    private fun area(c: List<Pt>): Float {
        var soma = 0f
        for (i in 0 until c.size - 1) soma += c[i].x * c[i + 1].y - c[i + 1].x * c[i].y
        return abs(soma) / 2f
    }

    @Test
    fun pathfinder() {
        val a = listOf(quadrado(0f, 0f, 10f))
        val b = listOf(quadrado(5f, 5f, 10f))
        // Unir dois quadrados que se sobrepõem: 100 + 100 - 25.
        combinarFiguras(OperacaoDeFormas.Unir, listOf(a, b))!!.let {
            assertEquals(1, it.size)
            assertEquals(175f, area(it[0]), 0.01f)
        }
        // Subtrair: o de baixo menos o de cima.
        combinarFiguras(OperacaoDeFormas.Subtrair, listOf(a, b))!!.let { assertEquals(75f, area(it[0]), 0.01f) }
        // Interseção: só o canto em comum.
        combinarFiguras(OperacaoDeFormas.Intersecao, listOf(a, b))!!.let { assertEquals(25f, area(it[0]), 0.01f) }
        // Um dentro do outro, subtraído, vira um furo: dois contornos.
        val miolo = listOf(quadrado(3f, 3f, 4f))
        combinarFiguras(OperacaoDeFormas.Subtrair, listOf(a, miolo))!!.let {
            assertEquals(2, it.size)
            assertEquals(100f, area(it[0]), 0.01f)
            assertEquals(16f, area(it[1]), 0.01f)
        }
        // Lados que coincidem (o encaixe faz isso): dois quadrados lado a lado viram um retângulo.
        val c = listOf(quadrado(10f, 0f, 10f))
        combinarFiguras(OperacaoDeFormas.Unir, listOf(a, c))!!.let {
            assertEquals(1, it.size)
            assertEquals(200f, area(it[0]), 0.01f)
        }
        // Interseção de figuras que não se tocam: nada sobra.
        assertNull(combinarFiguras(OperacaoDeFormas.Intersecao, listOf(a, listOf(quadrado(50f, 50f, 5f)))))
        // Uma figura composta (com furo) entra de novo na conta, e o furo vale.
        val comFuro = listOf(quadrado(0f, 0f, 10f), quadrado(3f, 3f, 4f))
        combinarFiguras(OperacaoDeFormas.Intersecao, listOf(comFuro, listOf(quadrado(0f, 0f, 10f))))!!.let {
            assertEquals(2, it.size)
        }
    }

    @Test
    fun apararFigura() {
        // Quadrado de 0 a 10, com uma reta vertical em x = 5 que o atravessa de ponta a ponta.
        val anel = listOf(Pt(0f, 0f), Pt(10f, 0f), Pt(10f, 10f), Pt(0f, 10f), Pt(0f, 0f))
        val reta = listOf(Pt(5f, -5f), Pt(5f, 15f))
        // Tocando o lado de cima à direita da reta: some a metade da direita; sobra um "C" de 0 a 5.
        val sobra = apararFigura(anel, Pt(8f, 0f), listOf(reta))!!
        assertTrue(sobra.all { it.x <= 5.01f })
        assertEquals(Pt(5f, 0f).x, sobra.first().x, 0.01f)
        assertEquals(Pt(5f, 10f).x, sobra.last().x, 0.01f)
        // O que sobra é meio lado de cima, o lado esquerdo e meio lado de baixo: 5 + 10 + 5 = 20.
        val comprimento = sobra.zipWithNext().sumOf { (a, b) -> hypot(b.x - a.x, b.y - a.y).toDouble() }
        assertEquals(20.0, comprimento, 0.1)
        // Tocando a emenda do anel (o canto de cima à esquerda): sobra a metade da direita.
        val direita = apararFigura(anel, Pt(1f, 0f), listOf(reta))!!
        assertTrue(direita.all { it.x >= 4.99f })
        // Sem cruzamento, nada a aparar; com um cruzamento só também não.
        assertNull(apararFigura(anel, Pt(8f, 0f), emptyList()))
        assertNull(apararFigura(anel, Pt(8f, 0f), listOf(listOf(Pt(5f, -5f), Pt(5f, 5f)))))
    }
}
