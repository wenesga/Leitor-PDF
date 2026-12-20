@file:SuppressLint("NewApi")
@file:OptIn(ExperimentalPdfApi::class)

package com.wenes.leitorpdf.leitor

import android.annotation.SuppressLint
import android.graphics.RectF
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

/** A caixa do campo aberto: texto digitado, ou a lista de opções. */
@Composable
internal fun EstadoDoLeitor.CaixaDoCampo() {
    val c = campoAberto ?: return
    val d = doc ?: return
    val info = c.info
    val titulo = info.accessibilityLabel?.takeIf { it.isNotBlank() }?.replaceFirstChar { it.uppercase() } ?: "Preencher"
    fun gravar(edicao: FormEditInfo) {
        escopo.launch { aplicar(d, c.pagina, edicao) }
    }
    if (info.widgetType == FormWidgetInfo.WIDGET_TYPE_TEXTFIELD) {
        var texto by remember(c) { mutableStateOf(info.textValue.orEmpty()) }
        CaixaDialogo(
            titulo, onFechar = { campoAberto = null }, textoAcao = "OK",
            onAcao = { gravar(FormEditInfo.createSetText(c.pagina, info.widgetIndex, texto)) },
        ) {
            CampoNativo(texto, linhas = if (info.isMultiLineText) 4 else 1, selecionar = false) {
                texto = if (info.maxLength > 0) it.take(info.maxLength) else it
            }
        }
    } else {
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
