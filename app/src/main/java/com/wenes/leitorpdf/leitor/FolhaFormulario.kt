@file:SuppressLint("NewApi")
@file:OptIn(ExperimentalPdfApi::class)

package com.wenes.leitorpdf.leitor

import android.annotation.SuppressLint
import android.graphics.RectF
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.pdf.EditablePdfDocument
import androidx.pdf.ExperimentalPdfApi
import androidx.pdf.PdfDocument
import androidx.pdf.PdfPoint
import androidx.pdf.models.FormEditInfo
import androidx.pdf.models.FormWidgetInfo
import com.wenes.leitorpdf.componentes.CaixaDialogo
import com.wenes.leitorpdf.componentes.CampoNativo
import kotlinx.coroutines.launch

// Formulário (AcroForm) na tela própria: o toque num campo, a caixa de texto ou de escolha, e a gravação da
// mudança no documento. O desenho dos campos vem da própria imagem da página; depois de cada mudança ela é refeita.

/** O campo que está sendo preenchido, na caixa aberta. */
internal class CampoAberto(val pagina: Int, val info: FormWidgetInfo)

internal suspend fun EstadoDoLeitor.camposDaPagina(d: PdfDocument, n: Int): List<FormWidgetInfo> =
    camposCache[n] ?: d.getFormWidgetInfos(n).also { camposCache[n] = it }

/** Aplica a mudança no documento e manda refazer a imagem da página. */
private suspend fun EstadoDoLeitor.aplicar(d: PdfDocument, pagina: Int, edicao: FormEditInfo) {
    try {
        (d as? EditablePdfDocument)?.applyEdit(edicao)
        formMudou = true
        camposCache.remove(pagina)
        folha.refazer(pagina)
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        android.util.Log.e("LeitorPdf", "formulário", e)
    }
}

/** Toque num campo: marca ou abre a caixa. Devolve falso se ali não há campo para preencher. */
internal suspend fun EstadoDoLeitor.tocarCampo(d: PdfDocument, p: PdfPoint): Boolean {
    val campo = camposDaPagina(d, p.pageNum).firstOrNull { RectF(it.widgetRect).contains(p.x, p.y) } ?: return false
    if (campo.isReadOnly) return false
    when (campo.widgetType) {
        FormWidgetInfo.WIDGET_TYPE_CHECKBOX, FormWidgetInfo.WIDGET_TYPE_RADIOBUTTON, FormWidgetInfo.WIDGET_TYPE_PUSHBUTTON ->
            aplicar(d, p.pageNum, FormEditInfo.createClick(p.pageNum, p))
        FormWidgetInfo.WIDGET_TYPE_TEXTFIELD, FormWidgetInfo.WIDGET_TYPE_COMBOBOX, FormWidgetInfo.WIDGET_TYPE_LISTBOX ->
            campoAberto = CampoAberto(p.pageNum, campo)
        else -> return false
    }
    return true
}

/** A caixa de opções de uma lista ou de um menu. O texto é digitado direto na folha: [CampoNaFolha]. */
@Composable
internal fun EstadoDoLeitor.CaixaDoCampo() {
    val c = campoAberto ?: return
    val d = doc ?: return
    val info = c.info
    val titulo = info.accessibilityLabel?.takeIf { it.isNotBlank() }?.replaceFirstChar { it.uppercase() } ?: "Preencher"
    fun gravar(edicao: FormEditInfo) {
        escopo.launch { aplicar(d, c.pagina, edicao) }
    }
    if (info.widgetType == FormWidgetInfo.WIDGET_TYPE_TEXTFIELD) return
    run {
        val itens = info.listItems
        CaixaDialogo(titulo, onFechar = { campoAberto = null }) {
            Column(Modifier.fillMaxWidth()) {
                itens.forEachIndexed { i, item ->
                    Text(
                        item.label,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (item.isSelected) FontWeight.Bold else FontWeight.Normal,
                        color = if (item.isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.fillMaxWidth().clickable {
                            val marcados = itens.indices.filter { itens[it].isSelected }
                            val novos = if (info.isMultiSelect) (if (i in marcados) marcados - i else marcados + i) else listOf(i)
                            campoAberto = null
                            gravar(FormEditInfo.createSetIndices(c.pagina, info.widgetIndex, novos.toIntArray()))
                        }.padding(vertical = 12.dp, horizontal = 8.dp),
                    )
                }
            }
        }
    }
}

/** Campo de texto digitado direto na folha, no lugar do campo do PDF. Tocar fora, "ok" do teclado ou voltar confirma. */
@Composable
internal fun EstadoDoLeitor.CampoNaFolha() {
    val c = campoAberto ?: return
    val info = c.info
    if (info.widgetType != FormWidgetInfo.WIDGET_TYPE_TEXTFIELD) return
    val d = doc ?: return
    val r = info.widgetRect
    val z = folha.zoom
    val canto = folha.naTela(PdfPoint(c.pagina, r.left.toFloat(), r.top.toFloat()))
    if (!canto.isSpecified) return
    val dens = LocalDensity.current
    val primaria = MaterialTheme.colorScheme.primary
    val varios = info.isMultiLineText
    val original = info.textValue.orEmpty()
    var texto by remember(c) { mutableStateOf(original) }
    var feito by remember(c) { mutableStateOf(false) }
    var focou by remember(c) { mutableStateOf(false) }
    var baixoNaJanela by remember(c) { mutableStateOf(0f) }
    val foco = remember(c) { FocusRequester() }
    fun fechar() {
        if (feito) return
        feito = true
        if (texto != original) escopo.launch { aplicar(d, c.pagina, FormEditInfo.createSetText(c.pagina, info.widgetIndex, texto)) }
        campoAberto = null
    }
    BackHandler { fechar() }
    // Tocar fora do campo confirma.
    Box(Modifier.fillMaxSize().pointerInput(c) { detectTapGestures { fechar() } })
    val letra = (info.fontSize.takeIf { it > 0f } ?: (r.height() * 0.65f)) * z
    Box(
        Modifier.offset { IntOffset(canto.x.roundToInt(), canto.y.roundToInt()) }
            .size(with(dens) { (r.width() * z).toDp() }, with(dens) { (r.height() * z).toDp() })
            .background(Color.White)
            .border(1.5.dp, primaria)
            .onGloballyPositioned { baixoNaJanela = it.boundsInWindow().bottom },
        contentAlignment = if (varios) Alignment.TopStart else Alignment.CenterStart,
    ) {
        BasicTextField(
            value = texto,
            onValueChange = { texto = if (info.maxLength > 0) it.take(info.maxLength) else it },
            singleLine = !varios,
            textStyle = TextStyle(fontSize = with(dens) { letra.toSp() }, color = Color.Black),
            cursorBrush = SolidColor(primaria),
            keyboardOptions = KeyboardOptions(imeAction = if (varios) ImeAction.Default else ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { fechar() }),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp).focusRequester(foco)
                .onFocusChanged { if (it.isFocused) focou = true else if (focou) fechar() },
        )
    }
    LaunchedEffect(c) { foco.requestFocus() }
    // Com o teclado aberto, a folha sobe o que for preciso para o campo não ficar escondido.
    val teclado = WindowInsets.ime.getBottom(dens)
    val janela = LocalView.current.rootView.height
    LaunchedEffect(teclado, baixoNaJanela) {
        if (teclado <= 0 || baixoNaJanela <= 0f) return@LaunchedEffect
        val limite = janela - teclado - with(dens) { 24.dp.toPx() }
        if (baixoNaJanela > limite) folha.por(folha.zoom, folha.desloc - Offset(0f, baixoNaJanela - limite))
    }
}
