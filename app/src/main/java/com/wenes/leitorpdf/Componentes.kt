package com.wenes.leitorpdf

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

/** Seletor em faixa: fundo próprio, opção escolhida em `primary`. */
@Composable
fun Segmentado(opcoes: List<String>, escolhida: Int, modifier: Modifier = Modifier, aoEscolher: (Int) -> Unit) {
    Row(
        modifier.fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLowest, RoundedCornerShape(12.dp))
            .padding(6.dp),
    ) {
        opcoes.forEachIndexed { i, nome ->
            val ativa = i == escolhida
            val fundo by animateColorAsState(
                if (ativa) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent,
                tween(320, easing = FastOutSlowInEasing), label = "faixa",
            )
            Box(
                Modifier.weight(1f).background(fundo, RoundedCornerShape(8.dp))
                    .clickable { aoEscolher(i) }.padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    nome,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1, softWrap = false, textAlign = TextAlign.Center,
                    color = if (ativa) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * Campo nativo do Android com o visual do app: fundo arredondado, sem linha embaixo.
 * O texto acompanha o cursor nos dois sentidos. [selecionar] abre com tudo selecionado.
 */
@Composable
fun CampoNativo(
    valor: String,
    modifier: Modifier = Modifier,
    dica: String = "",
    senha: Boolean = false,
    numerico: Boolean = false,
    linhas: Int = 1,
    erro: Boolean = false,
    foco: Boolean = true,
    selecionar: Boolean = true,
    aoMudar: (String) -> Unit,
) {
    val esquema = MaterialTheme.colorScheme
    val corTexto = esquema.onSurface.toArgb()
    val corDica = esquema.onSurfaceVariant.copy(alpha = 0.7f).toArgb()
    val corFundo = esquema.surfaceContainerLowest.toArgb()
    val corErro = esquema.error.toArgb()
    val corBorda = esquema.outlineVariant.toArgb()
    val corDestaque = esquema.primary.toArgb()
    AndroidView(
        modifier = modifier.fillMaxWidth(),
        factory = { c ->
            val d = c.resources.displayMetrics.density
            android.widget.EditText(c).apply {
                setText(valor)
                hint = dica
                setTextColor(corTexto)
                setHintTextColor(corDica)
                textSize = 17f
                setPadding((16 * d).toInt(), (14 * d).toInt(), (16 * d).toInt(), (14 * d).toInt())
                highlightColor = (corDestaque and 0x00FFFFFF) or 0x55000000
                if (android.os.Build.VERSION.SDK_INT >= 29) {
                    textCursorDrawable = android.graphics.drawable.GradientDrawable().apply {
                        setColor(corDestaque); setSize((2 * d).toInt(), 0)
                    }
                }
                inputType = when {
                    senha -> android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
                    numerico -> android.text.InputType.TYPE_CLASS_NUMBER
                    linhas > 1 -> android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                        android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                    else -> android.text.InputType.TYPE_CLASS_TEXT
                }
                // O modo senha troca a fonte para monoespaçada: volta para a padrão.
                typeface = android.graphics.Typeface.DEFAULT
                if (linhas > 1) {
                    setMinLines(linhas)
                    gravity = android.view.Gravity.TOP or android.view.Gravity.START
                } else {
                    setSingleLine(true)
                    imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_DONE
                }
                // setSingleLine tira a máscara da senha: põe de volta.
                if (senha) transformationMethod = android.text.method.PasswordTransformationMethod.getInstance()
                setSelectAllOnFocus(selecionar)
                addTextChangedListener(object : android.text.TextWatcher {
                    override fun afterTextChanged(s: android.text.Editable?) { aoMudar(s?.toString() ?: "") }
                    override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                    override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                })
                if (foco) post { requestFocus(); if (selecionar) selectAll() }
            }
        },
        update = { v ->
            val d = v.resources.displayMetrics.density
            fun desenhar(focado: Boolean) {
                v.background = android.graphics.drawable.GradientDrawable().apply {
                    setColor(corFundo)
                    cornerRadius = 12 * d
                    when {
                        erro -> setStroke((2 * d).toInt(), corErro)
                        focado -> setStroke((2 * d).toInt(), corDestaque)
                        else -> setStroke((1 * d).toInt().coerceAtLeast(1), corBorda)
                    }
                }
            }
            desenhar(v.hasFocus())
            v.setOnFocusChangeListener { _, f -> desenhar(f) }
        },
    )
}

/**
 * Folha de baixo própria: sobe em 480 ms e desce em 300 ms. Desce arrastando pela alça ou pela lista
 * (a lista rola primeiro). Fecha se passou de 30% da altura ou a velocidade passa de 1500.
 */
@Composable
fun FolhaDeBaixo(fechar: () -> Unit, conteudo: @Composable (sair: (() -> Unit) -> Unit) -> Unit) {
    val escopo = rememberCoroutineScope()
    val alturaTela = with(LocalDensity.current) { LocalConfiguration.current.screenHeightDp.dp.toPx() }
    var y by remember { mutableFloatStateOf(alturaTela) }
    var altura by remember { mutableFloatStateOf(alturaTela) }

    fun levarPara(alvo: Float, ms: Int, depois: () -> Unit = {}) {
        escopo.launch {
            animate(y, alvo, animationSpec = tween(ms, easing = FastOutSlowInEasing)) { v, _ -> y = v }
            depois()
        }
    }
    fun fecharAnimado() = levarPara(altura, 300) { fechar() }
    // Descida animada e só depois a ação (tocar num item do menu).
    fun sair(depois: () -> Unit) = levarPara(altura, 300) { fechar(); depois() }
    fun soltar(velocidade: Float) {
        if (y > altura * 0.3f || velocidade > 1500f) fecharAnimado() else levarPara(0f, 250)
    }
    LaunchedEffect(Unit) { animate(alturaTela, 0f, animationSpec = tween(480, easing = FastOutSlowInEasing)) { v, _ -> y = v } }

    val conexao = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < 0f && y > 0f) {
                    val novo = (y + available.y).coerceAtLeast(0f)
                    val usado = novo - y
                    y = novo
                    return Offset(0f, usado)
                }
                return Offset.Zero
            }
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (available.y > 0f && source == NestedScrollSource.UserInput) {
                    y += available.y
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }
            override suspend fun onPreFling(available: Velocity): Velocity {
                if (y > 0f) { soltar(available.y); return available }
                return Velocity.Zero
            }
        }
    }
    val arrastarTopo = Modifier.draggable(
        state = rememberDraggableState { dy -> y = (y + dy).coerceAtLeast(0f) },
        orientation = Orientation.Vertical,
        onDragStopped = { v -> soltar(v) },
    )

    Dialog(
        onDismissRequest = { fecharAnimado() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier.fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.32f * (1f - (y / altura).coerceIn(0f, 1f))))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { fecharAnimado() },
            )
            Surface(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .heightIn(max = (LocalConfiguration.current.screenHeightDp * 0.9f).dp)
                    .onSizeChanged { altura = it.height.toFloat().coerceAtLeast(1f) }
                    .offset { IntOffset(0, y.roundToInt()) }
                    .nestedScroll(conexao),
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Column {
                    // Alça de arrastar: barra cinza centralizada, 22 dp de espaço acima e abaixo.
                    Box(Modifier.fillMaxWidth().then(arrastarTopo).padding(vertical = 22.dp), contentAlignment = Alignment.Center) {
                        Box(Modifier.width(32.dp).height(4.dp).background(MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(2.dp)))
                    }
                    Box(Modifier.weight(1f, fill = false)) { conteudo(::sair) }
                }
            }
        }
    }
}
