@file:SuppressLint("NewApi")
@file:OptIn(ExperimentalPdfApi::class)

package com.wenes.leitorpdf.leitor

import kotlin.math.min
import com.wenes.leitorpdf.leitor.Ferramenta
import com.wenes.leitorpdf.leitor.Marca
import com.wenes.leitorpdf.leitor.UltimoTraco
import com.wenes.leitorpdf.leitor.pontosDaForma
import com.wenes.leitorpdf.pdf.ARCO
import com.wenes.leitorpdf.pdf.anguloEncaixado
import com.wenes.leitorpdf.pdf.comGiro
import com.wenes.leitorpdf.pdf.COTA
import com.wenes.leitorpdf.pdf.LETRA_DA_COTA
import com.wenes.leitorpdf.pdf.TracoPdf
import android.annotation.SuppressLint
import android.graphics.PointF
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.pdf.ExperimentalPdfApi
import androidx.pdf.PdfPoint

// O dedo e a caneta na página com uma ferramenta ligada: marcar texto, desenhar, mover e apagar.
//
// O caminho de um toque: [gestoDeMarcacao] decide quem cuida dele. Em cima de um texto ou comentário, é [moverCaixa].
// No resto, [GestoNaPagina] guarda o que está sendo feito e [seguirDedo] entrega a ele cada movimento, até soltar.

/** Com uma ferramenta ligada, um dedo só marca ou desenha; dois dão zoom e rolam. Sem ferramenta, o toque é do visor. */
internal fun EstadoDoLeitor.gestoDeMarcacao(): Modifier = Modifier.pointerInput(ferramenta, cor) {
    val f = ferramenta ?: return@pointerInput
    awaitEachGesture {
        // Só vale a partir do toque: enquanto espera, a lista muda por fora (carregar, desfazer, refazer).
        var antes: List<Marca>? = null
        var gesto: GestoNaPagina? = null
        try {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            antes = marcas.toList()
            // Modo caneta: o dedo não desenha; passa direto e o visor rola e dá zoom.
            val desenhaAqui = f == Ferramenta.Caneta || f == Ferramenta.Marcador || f == Ferramenta.Formas
            if (desenhaAqui && entrada.somenteCaneta && down.type != PointerType.Stylus) return@awaitEachGesture
            down.consume()
            val inicio = naFolha(down.position)
            val deCaixa = f == Ferramenta.Texto || f == Ferramenta.Comentario
            if (deCaixa && inicio != null && moverCaixa(this@gestoDeMarcacao, down, inicio)) return@awaitEachGesture
            gesto = GestoNaPagina(this@gestoDeMarcacao, f, down, inicio, this@pointerInput, viewConfiguration.touchSlop)
            seguirDedo(this@gestoDeMarcacao, gesto, down)
            gesto.soltar()
        } finally {
            // O gesto inteiro é um passo só no histórico. O traço que continua o anterior não vira um passo novo.
            antes?.let { a ->
                if (marcas.toList() != a && !(gesto?.continuou == true && marcas.size == a.size)) guardar(a)
            }
        }
    }
}

/**
 * Texto e comentário já colocados: arrastar move, a alça do canto muda o tamanho, a do lado muda a largura, a pinça
 * aumenta e diminui, e tocar na caixa já selecionada edita o texto. Devolve falso se não havia caixa embaixo do dedo.
 */
private suspend fun AwaitPointerEventScope.moverCaixa(tela: EstadoDoLeitor, down: PointerInputChange, inicio: PdfPoint): Boolean {
    val sel = tela.selCaixa
    var alvo: Marca? = null
    var redim = false
    var lado = false
    if (sel != null && sel.pagina == inicio.pageNum) {
        val r = sel.formas.first()
        val cc = sel.caixa
        val pc = cc?.comGiro(r.right, r.bottom) ?: android.graphics.PointF(r.right, r.bottom)
        val pm = cc?.comGiro(r.right, (r.top + r.bottom) / 2f) ?: android.graphics.PointF(r.right, (r.top + r.bottom) / 2f)
        val canto = tela.naTela(PdfPoint(sel.pagina, pc.x, pc.y))
        val meioLado = tela.naTela(PdfPoint(sel.pagina, pm.x, pm.y))
        if (canto.isSpecified && (canto - down.position).getDistance() < 28.dp.toPx()) {
            alvo = sel
            redim = true
        } else if (meioLado.isSpecified && (meioLado - down.position).getDistance() < 28.dp.toPx()) {
            alvo = sel
            lado = true
        }
    }
    if (alvo == null) alvo = tela.caixaEm(inicio)
    if (alvo != null) {
        val orig = alvo.caixa!!
        val larg0 = alvo.formas.first().width()
        var atualM: Marca = alvo
        var mexeu = false
        var pinca = false
        var distA = 0f
        tela.selCaixa = alvo
        while (true) {
            val ev = awaitPointerEvent(PointerEventPass.Initial)
            val dedos = ev.changes.filter { it.pressed }
            if (dedos.size >= 2) {
                // Pinça com a caixa selecionada: muda o tamanho dela.
                val dist = (dedos[0].position - dedos[1].position).getDistance()
                val cx = atualM.caixa
                if (pinca && distA > 0f && cx != null) {
                    tela.trocarCaixa(atualM, cx.copia(escala = (cx.escala * dist / distA).coerceIn(0.4f, 6f)))?.let { atualM = it }
                }
                pinca = true
                mexeu = true
                distA = dist
                ev.changes.forEach { it.consume() }
                continue
            }
            if (pinca) {
                // Sobrou um dedo depois da pinça: ignora até soltar.
                ev.changes.forEach { it.consume() }
                if (dedos.isEmpty()) break else continue
            }
            val c = ev.changes.firstOrNull { it.id == down.id } ?: break
            c.consume()
            if (!mexeu && (c.position - down.position).getDistance() > viewConfiguration.touchSlop) mexeu = true
            if (mexeu) {
                val pos = tela.naFolha(c.position)
                if (pos != null && pos.pageNum == orig.pagina) {
                    val nova = if (redim) {
                        val e = (orig.escala * (pos.x - orig.x) / larg0).coerceIn(0.4f, 6f)
                        orig.copia(escala = e)
                    } else if (lado) {
                        // Só a largura: o texto quebra de novo dentro da nova largura.
                        orig.copia(larg = ((pos.x - orig.x) / orig.escala).coerceIn(40f, 600f))
                    } else {
                        orig.copia(x = orig.x + (pos.x - inicio.x), y = orig.y + (pos.y - inicio.y))
                    }
                    tela.trocarCaixa(atualM, nova)?.let { atualM = it }
                }
            }
            if (!c.pressed) break
        }
        if (!mexeu && !redim && !lado && sel === alvo) tela.editandoCaixa = atualM
        return true
    }
    return false
}

/** Entrega ao [gesto] cada movimento do dedo, até soltar. Com dois dedos, vira zoom e rolagem (ou tamanho da caixa). */
private suspend fun AwaitPointerEventScope.seguirDedo(tela: EstadoDoLeitor, gesto: GestoNaPagina, down: PointerInputChange) {
    var distAnterior = 0f
    var centroAnterior = Offset.Zero
    // Com a caneta, a palma da mão apoiada não vale como segundo dedo (nem pinça, nem rolagem).
    val comCaneta = gesto.desenho && down.type == PointerType.Stylus
    while (true) {
        val ev = awaitPointerEvent(PointerEventPass.Initial)
        if (comCaneta) ev.changes.forEach { if (it.id != down.id) it.consume() }
        val ativos = ev.changes.filter { it.pressed && (!comCaneta || it.id == down.id) }
        if (ativos.size >= 2) {
            val dist = (ativos[0].position - ativos[1].position).getDistance()
            val centro = (ativos[0].position + ativos[1].position) / 2f
            if (gesto.modo != Modo.Pinca) {
                gesto.modo = Modo.Pinca
                tela.pintarMarcas() // cancela a marcação que estava em andamento
            } else if (distAnterior > 0f) {
                gesto.pincar(dist / distAnterior, centro, centro - centroAnterior)
            }
            distAnterior = dist
            centroAnterior = centro
            ev.changes.forEach { it.consume() }
            continue
        }
        if (gesto.modo == Modo.Pinca) {
            // sobrou um dedo depois da pinça: ignora até soltar
            ev.changes.forEach { it.consume() }
            if (ativos.isEmpty()) break else continue
        }
        val c = ev.changes.firstOrNull { it.id == down.id } ?: break
        c.consume()
        gesto.andar(c)
        if (!c.pressed) break
    }
}

/** Em que ponto o gesto está. Esperando: o dedo ainda não saiu do lugar (se soltar agora, foi um toque). */
private enum class Modo { Esperando, Marcando, Pinca }

/**
 * Um gesto, do toque ao soltar, com a ferramenta [f].
 * [inicio] é o ponto do toque na página (null fora das folhas), e nada passa da página em que começou.
 */
private class GestoNaPagina(
    private val tela: EstadoDoLeitor,
    private val f: Ferramenta,
    private val down: PointerInputChange,
    private val inicio: PdfPoint?,
    densidade: Density,
    /** Até aqui o dedo tremeu, não andou. */
    private val folgaDoToque: Float,
) : Density by densidade {
    private val ehForma = f == Ferramenta.Formas
    /** Caneta, marcador e formas; as outras marcam texto, colocam caixa ou apagam. */
    val desenho = ehForma || f == Ferramenta.Caneta || f == Ferramenta.Marcador
    private val ehSelecao = f == Ferramenta.Selecionar
    private val porToque = f == Ferramenta.Texto || f == Ferramenta.Comentario || f == Ferramenta.Apagar || f == Ferramenta.Aparar
    private val pincel = when (f) {
        Ferramenta.Marcador -> tela.marcador
        Ferramenta.Formas -> tela.pincelForma
        else -> tela.caneta
    }
    private val encaixes = Encaixes(tela, densidade, inicio?.pageNum)

    init {
        if (ehSelecao) tela.selecaoComecar(inicio, down.position, density)
    }

    var modo = Modo.Esperando
    /** O traço continuou o anterior (a caneta falhou por um instante). */
    var continuou = false
        private set
    private var fim = inicio
    /** Até onde a borracha já passou. */
    private var anterior = down.position

    // ---- Traço em andamento

    private val pontos = ArrayList<android.graphics.PointF>()
    // Traço à mão: média móvel exponencial dos pontos da tela, para alisar o tremor da caneta.
    // Suavidade 0 não filtra; 10 alisa bastante (e o traço chega um pouco atrasado ao dedo).
    // Dois estágios em cascata: o segundo alisa o que sobrou do primeiro.
    private val alfa = 1f - 0.094f * tela.entrada.suavidade.coerceIn(0, 10)
    private var suave = Offset.Zero
    private var suave2 = Offset.Zero
    private var ultimoCru: Offset? = null
    /** Ponto de outra forma embaixo do toque: a forma nova começa nele. */
    private val partida = if (ehForma) encaixes.ima(down.position, null) else null

    // ---- Forma que já existe e está sendo mexida

    /** A forma escolhida, se o dedo desceu na bolinha de girar dela. */
    private val giroDe: Marca? = tela.selForma
        ?.takeIf { ehForma && !tela.escondido && it in tela.marcas }
        ?.takeIf { m ->
            tela.bolinhaDoGiro(m.traco!!, 1.dp.toPx())?.let { (it - down.position).getDistance() < 22.dp.toPx() } == true
        }

    /** A forma escolhida, se o dedo desceu na lixeira dela. */
    private val lixeiraDe: Marca? = tela.selForma
        ?.takeIf { ehForma && !tela.escondido && it in tela.marcas && giroDe == null }
        ?.takeIf { m ->
            tela.lixeiraDaForma(m.traco!!, 1.dp.toPx())?.let { (it - down.position).getDistance() < 20.dp.toPx() } == true
        }

    /** Alça puxada da forma escolhida, ou -1. */
    private val alca: Int
    /** Tocar na forma escolhida (ou no contorno de outra) arrasta em vez de desenhar; numa alça, muda o tamanho. */
    private val movendo: Marca?
    /** Como ela está agora: [movendo] continua sendo a do começo do gesto, e cada movimento parte dela. */
    private var movida: Marca?

    init {
        // Marcando, o painel de cores sai da frente.
        if (f == Ferramenta.Marcar || f == Ferramenta.Sublinhar || f == Ferramenta.Riscar) tela.painelPincel = false
        val escolhida = tela.selForma?.takeIf { ehForma && !tela.escondido && it in tela.marcas }
        alca = if (giroDe != null || lixeiraDe != null) -1 else escolhida?.traco?.let { t ->
            t.alcas().map { tela.naTela(PdfPoint(t.pagina, it.x, it.y)) }
                .indexOfFirst { it.isSpecified && (it - down.position).getDistance() < 24.dp.toPx() }
        } ?: -1
        tela.esticando = false
        movendo = if (giroDe != null) {
            giroDe
        } else if (lixeiraDe != null) {
            lixeiraDe
        } else if (alca >= 0) {
            escolhida
        } else if (ehForma && inicio != null && !tela.escondido &&
            // Começar no ponto de uma forma que não está escolhida desenha outra, ligada a ela.
            (partida == null || tela.selForma?.traco?.envolve(inicio.x, inicio.y) == true)
        ) {
            tela.selForma?.takeIf { it in tela.marcas && it.pagina == inicio.pageNum && it.traco?.envolve(inicio.x, inicio.y) == true }
                ?: tela.marcas.lastOrNull {
                    it.pagina == inicio.pageNum && it.traco?.forma == true && it.traco.toca(inicio.x, inicio.y)
                }
        } else {
            null
        }
        movida = movendo
        if (ehForma) tela.selForma = movendo
        if (desenho && movendo == null && inicio != null) {
            tela.painelPincel = false
            tela.escondido = false
            // Contato que voltou logo (menos de 150 ms) e perto de onde o traço parou: é o mesmo traço.
            val ret = tela.ultimoTraco
            if (!ehForma && ret != null && ret.ferramenta == f && tela.marcas.lastOrNull() === ret.marca &&
                ret.marca.pagina == inicio.pageNum && down.uptimeMillis - ret.quando < 150 &&
                (down.position - ret.fim).getDistance() < 40.dp.toPx()
            ) {
                tela.marcas.removeAt(tela.marcas.lastIndex)
                continuou = true
                pontos.addAll(ret.marca.traco!!.pontos)
                suave = ret.fim
                suave2 = ret.fim
            }
            tela.ultimoTraco = null
            juntar(down.position)
            if (pontos.isNotEmpty()) tela.tracoAtual = tracoDe()
        }
    }

    /** Junta ao traço o ponto da tela, já alisado. Nas formas, refaz o contorno do começo até ele. */
    private fun juntar(posicao: Offset) {
        val alvo = if (ehForma) posicao else {
            if (pontos.isEmpty()) {
                suave = posicao
                suave2 = posicao
            } else {
                suave += (posicao - suave) * alfa
                suave2 += (suave - suave2) * alfa
            }
            suave2
        }
        val p = tela.naFolha(alvo) ?: return
        if (inicio == null || p.pageNum != inicio.pageNum) return
        if (ehForma) {
            pontos.clear()
            // Só um toque não vira forma.
            if ((posicao - down.position).getDistance() > folgaDoToque) {
                val x0 = partida?.x ?: inicio.x
                val y0 = partida?.y ?: inicio.y
                val chegada = encaixes.ima(posicao, null, contorno = tela.forma.deLinha)?.takeIf { it.x != x0 || it.y != y0 }
                tela.imaAtivo = (chegada ?: partida)?.let { PdfPoint(inicio.pageNum, it.x, it.y) }
                tela.guiaIgual = null
                val igual = if (chegada == null && tela.forma.deLinha) encaixes.encaixarPonta(android.graphics.PointF(x0, y0), posicao, null, true) else null
                // Círculo que encosta numa reta, num lado de quadrado ou noutro círculo.
                val tangente = if (chegada == null && tela.forma == Forma.Circulo) encaixes.circuloTangente(android.graphics.PointF(x0, y0), posicao, null) else null
                pontos.addAll(
                    // Encaixada num ponto, a reta vai exatamente até ele.
                    if ((chegada ?: igual) != null && tela.forma.deLinha) tela.forma.linha(android.graphics.PointF(x0, y0), (chegada ?: igual)!!)
                    else pontosDaForma(tela.forma, x0, y0, (chegada ?: tangente)?.x ?: p.x, (chegada ?: tangente)?.y ?: p.y),
                )
            }
            return
        }
        val u = pontos.lastOrNull()
        // Pontos quase em cima um do outro não mudam o desenho.
        if (u == null || kotlin.math.hypot(p.x - u.x, p.y - u.y) > min(0.6f, 1.1f / tela.zoomAtual)) pontos.add(android.graphics.PointF(p.x, p.y))
    }

    private fun tracoDe() = TracoPdf(
        inicio!!.pageNum, pontos.toList(), pincel.grossura / 2f, pincel.cor.toArgb(), f == Ferramenta.Marcador, ehForma,
        if (!ehForma) 0 else tela.forma.seta,
        preenche = if (ehForma && tela.preencher) tela.forcaPreenche else 0f,
        semBorda = ehForma && tela.preencher && !tela.comBorda,
    )

    /** Dois dedos: zoom e rolagem da página. */
    fun pincar(fator: Float, centro: Offset, mover: Offset) {
        val sp = tela.selCaixa
        val cp = sp?.caixa
        if (sp != null && cp != null && (f == Ferramenta.Texto || f == Ferramenta.Comentario)) {
            // Com uma caixa selecionada, a pinça muda o tamanho dela (e não o zoom da página).
            tela.trocarCaixa(sp, cp.copia(escala = (cp.escala * fator).coerceIn(0.4f, 6f)))
        } else {
            val base = if (tela.zoomBase > 0f) tela.zoomBase else tela.zoomAtual
            val novo = (tela.zoomAtual * fator).coerceIn(base * 0.25f, base * ZOOM_MAXIMO)
            tela.zoomEm(novo, centro, mover)
        }
    }

    /** O dedo andou (ou soltou). */
    fun andar(c: PointerInputChange) {
        if (modo == Modo.Esperando && (c.position - down.position).getDistance() > folgaDoToque) modo = Modo.Marcando
        tela.naFolha(c.position)?.let { fim = it }
        if (ehSelecao) {
            if (modo == Modo.Marcando && inicio != null) tela.selecaoAndar(inicio, fim ?: inicio)
            return
        }
        if (movendo != null) {
            if (modo == Modo.Marcando) {
                if (giroDe != null) girar(c.position) else if (lixeiraDe == null) mexerNaForma(c.position)
            }
        } else if (desenho) {
            if (inicio != null) {
                @OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
                c.historical.forEach { juntar(it.position) }
                juntar(c.position)
                ultimoCru = c.position
                if (pontos.isNotEmpty()) tela.tracoAtual = tracoDe()
            }
        } else if (modo == Modo.Marcando && !porToque && inicio != null) {
            tela.previa(f, inicio, fim ?: inicio)
        }
        if (modo == Modo.Marcando && f == Ferramenta.Apagar) passarBorracha(c.position)
    }

    /** Dedo rápido pula pedaços: passa a borracha em todo o caminho. */
    private fun passarBorracha(posicao: Offset) {
        inicio?.let { tela.apagarEm(it) }
        val passos = ((posicao - anterior).getDistance() / 6.dp.toPx()).toInt().coerceIn(1, 40)
        for (i in 1..passos) {
            tela.naFolha(anterior + (posicao - anterior) * (i / passos.toFloat()))
                ?.let { tela.apagarEm(it) }
        }
        anterior = posicao
    }

    /**
     * Gira a forma em volta do meio dela, seguindo o dedo. O ângulo gruda de 15 em 15 graus (e de forma firme nos
     * principais: 30, 45, 60, 90). Sempre parte da forma como estava no começo do gesto.
     */
    private fun girar(posicao: Offset) {
        val original = movendo?.traco ?: return
        val i = tela.marcas.indexOf(movida ?: return)
        if (i < 0) return
        val c = original.pivo()
        val meio = tela.naTela(PdfPoint(original.pagina, c.x, c.y))
        if (!meio.isSpecified) return
        fun rumo(o: Offset) = Math.toDegrees(kotlin.math.atan2((o.y - meio.y).toDouble(), (o.x - meio.x).toDouble())).toFloat()
        var delta = rumo(posicao) - rumo(down.position)
        if (delta > 180f) delta -= 360f
        if (delta < -180f) delta += 360f
        val partida = original.angulo
        // Traço à mão não tem ângulo próprio: o encaixe de 15 em 15 graus vale para o quanto girou.
        val alvo = if (original.forma) anguloEncaixado(partida + delta) else partida + anguloEncaixado(delta)
        val nova = Marca(original.pagina, emptyList(), 0, traco = original.girado(alvo - partida, c.x, c.y))
        tela.marcas[i] = nova
        movida = nova
        tela.selForma = nova
        tela.anguloGiro = ((alvo % 360f) + 360f) % 360f
    }

    /** Arrasta a forma inteira, ou puxa uma alça dela, com os mesmos encaixes de quando é desenhada. */
    private fun mexerNaForma(posicao: Offset) {
        val movendo = movendo ?: return
        val p = tela.naFolha(posicao) ?: return
        val de = movida ?: return
        if (inicio == null || p.pageNum != inicio.pageNum) return
        val i = tela.marcas.indexOf(de)
        if (i < 0) return
        // Os pontos do meio da seta curvável não encaixam em outras formas.
        val doMeio = movendo.traco?.curvavel == true && alca in 1..2
        val pontaOuArco = movendo.traco?.let { it.ehReta || it.curvavel || it.seta == ARCO } == true
        val preso = if (alca >= 0 && !doMeio && movendo.traco?.forma == true) encaixes.ima(posicao, de, contorno = pontaOuArco) else null
        tela.imaAtivo = preso?.let { PdfPoint(inicio.pageNum, it.x, it.y) }
        tela.guiaIgual = null
        // Puxando uma ponta de linha, valem os mesmos encaixes.
        val linha = movendo.traco?.takeIf { it.ehReta || it.curvavel || it.seta == ARCO }
        val outra = linha?.let {
            if (alca == 0) it.pontos.last() else it.pontos.first()
        }
        val pontaDaLinha = linha != null && !doMeio && alca >= 0 &&
            (alca == 0 || alca == linha.pontos.lastIndex)
        val igual = if (preso == null && pontaDaLinha) {
            encaixes.encaixarPonta(outra!!, posicao, de, linha!!.ehReta || linha.semCurva)
        } else null
        // Puxando o canto de um círculo, ele pode encostar noutra forma.
        val circulo = movendo.traco?.takeIf { alca >= 0 && it.elipse() != null && !it.girada && alca == 0 }
        val tangente = if (preso == null && circulo != null) {
            encaixes.circuloTangente(
                android.graphics.PointF(circulo.pontos.minOf { it.x }, circulo.pontos.minOf { it.y }), posicao, de,
            )
        } else null
        val presa = preso ?: igual ?: tangente
        var dx = p.x - inicio.x
        var dy = p.y - inicio.y
        val inteira = movendo.traco?.takeIf { alca < 0 && (it.ehReta || it.curvavel || it.seta == ARCO) }
        if (inteira != null) {
            val movidas = listOf(inteira.pontos.first(), inteira.pontos.last()).map {
                tela.naTela(PdfPoint(inicio.pageNum, it.x + dx, it.y + dy))
            }
            if (movidas.all { it.isSpecified }) {
                val deitada = kotlin.math.abs(movidas[1].x - movidas[0].x) >= kotlin.math.abs(movidas[1].y - movidas[0].y)
                encaixes.alinhar(movidas, deitada, de)?.let { (ponta, falta, q) ->
                    val antes = tela.naFolha(ponta)
                    val depois = tela.naFolha(ponta + falta)
                    if (antes != null && depois != null) {
                        dx += depois.x - antes.x
                        dy += depois.y - antes.y
                        tela.guiaIgual = listOf(PdfPoint(inicio.pageNum, q.x, q.y), depois)
                    }
                }
            }
        }
        // Mexendo a forma inteira (quadrado, círculo): centro e lados alinham com os de outras, e o vão fica igual.
        val fechada = movendo.traco?.takeIf { alca < 0 && it.forma && inteira == null }
        if (fechada != null) {
            encaixes.alinharCaixa(fechada.movido(dx, dy), de)?.let { (ajuste, guias) ->
                dx += ajuste.x / tela.zoomAtual
                dy += ajuste.y / tela.zoomAtual
                tela.guiaIgual = encaixes.guiasNaFolha(guias)
            }
        }
        val nova = Marca(
            inicio.pageNum, emptyList(), 0,
            traco = if (alca >= 0) movendo.traco!!.esticado(alca, presa?.x ?: p.x, presa?.y ?: p.y, presa != null)
            else movendo.traco!!.movido(dx, dy),
        )
        tela.marcas[i] = nova
        movida = nova
        tela.selForma = nova
        tela.esticando = alca >= 0
    }

    /** Soltou: o que estava em andamento vira marcação; um toque sem arrastar escolhe, edita ou coloca. */
    fun soltar() {
        if (ehSelecao) {
            tela.selecaoSoltar(inicio, modo == Modo.Esperando, fim)
            return
        }
        tela.anguloGiro = null
        tela.esticando = false
        tela.imaAtivo = null
        tela.guiaIgual = null
        // Um toque na lixeira da forma escolhida apaga ela.
        if (modo == Modo.Esperando && lixeiraDe != null) {
            tela.apagarForma(lixeiraDe)
            return
        }
        // Um toque no número da cota abre a edição do texto.
        if (modo == Modo.Esperando && ehForma && inicio != null && !tela.escondido) {
            val tocada = cotaEm(down.position, inicio.pageNum)
            if (tocada != null) {
                tela.editarCota = tocada
                return
            }
            // Um toque em cima de qualquer desenho, traço à mão inclusive, escolhe ele.
            // Arrastar num traço que não está escolhido continua desenhando uma forma nova.
            if (alca < 0 && movendo?.traco?.toca(inicio.x, inicio.y) != true) {
                val outro = tela.marcas.lastOrNull { it.pagina == inicio.pageNum && it.traco?.toca(inicio.x, inicio.y) == true }
                if (outro != null) {
                    tela.tracoAtual = null
                    tela.selForma = outro
                    return
                }
            }
        }
        if (modo == Modo.Pinca || inicio == null || movendo != null) return
        if (desenho) {
            // O filtro fica atrás do dedo: ao soltar, o traço anda até onde o dedo parou.
            if (!ehForma && pontos.isNotEmpty()) ultimoCru?.let { u -> repeat(80) { juntar(u) } }
            if (pontos.isNotEmpty()) {
                val feita = Marca(inicio.pageNum, emptyList(), 0, traco = tracoDe())
                tela.marcas.add(feita)
                // A reta não fica escolhida: assim a próxima pode começar na ponta dela. As fechadas continuam.
                if (ehForma) tela.selForma = feita.takeIf { it.traco?.ehReta != true }
                else ultimoCru?.let { tela.ultimoTraco = UltimoTraco(feita, it, android.os.SystemClock.uptimeMillis(), f) }
            }
            tela.tracoAtual = null
        } else if (!porToque) {
            if (modo == Modo.Marcando) tela.aplicar(f, inicio, fim ?: inicio)
        } else if (modo == Modo.Esperando) {
            if (f == Ferramenta.Apagar) tela.apagarEm(inicio)
            else if (f == Ferramenta.Aparar) tela.apararEm(inicio)
            else if (tela.selCaixa != null) tela.selCaixa = null
            else tela.pontoTexto = inicio
        }
    }

    /** A cota cujo número está embaixo do [toque]. */
    private fun cotaEm(toque: Offset, pagina: Int): Marca? {
        return tela.marcas.lastOrNull { m ->
            val t = m.traco?.takeIf { it.seta == COTA && m.pagina == pagina } ?: return@lastOrNull false
            val a = tela.naTela(PdfPoint(m.pagina, t.pontos.first().x, t.pontos.first().y))
            val b = tela.naTela(PdfPoint(m.pagina, t.pontos.last().x, t.pontos.last().y))
            if (!a.isSpecified || !b.isSpecified) return@lastOrNull false
            val comprimento = kotlin.math.hypot(t.pontos.last().x - t.pontos.first().x, t.pontos.last().y - t.pontos.first().y)
            if (comprimento < 1f) return@lastOrNull false
            val escala = (b - a).getDistance() / comprimento
            // O lado de cima da linha, como o texto é desenhado.
            val rumo = (if (b.x < a.x || (b.x == a.x && b.y > a.y)) a - b else b - a) / (b - a).getDistance()
            val centro = (a + b) / 2f + Offset(rumo.y, -rumo.x) * ((t.folgaDoTexto + LETRA_DA_COTA / 3f) * escala)
            (toque - centro).getDistance() < 22.dp.toPx()
        }
    }
}
