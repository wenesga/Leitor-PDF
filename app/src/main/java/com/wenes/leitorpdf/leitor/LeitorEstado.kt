@file:SuppressLint("NewApi")
@file:OptIn(ExperimentalPdfApi::class)

package com.wenes.leitorpdf.leitor

import com.wenes.leitorpdf.leitor.Ferramenta
import com.wenes.leitorpdf.leitor.Forma
import com.wenes.leitorpdf.leitor.Marca
import com.wenes.leitorpdf.leitor.Pincel
import com.wenes.leitorpdf.leitor.SelTexto
import com.wenes.leitorpdf.leitor.UltimoTraco
import com.wenes.leitorpdf.leitor.coresDesenho
import com.wenes.leitorpdf.leitor.coresMarcar
import com.wenes.leitorpdf.leitor.edicaoSuportada
import com.wenes.leitorpdf.pdf.Conteudo
import com.wenes.leitorpdf.pdf.LinhaPdf
import com.wenes.leitorpdf.pdf.Medidor
import com.wenes.leitorpdf.pdf.TracoPdf
import android.annotation.SuppressLint
import android.net.Uri
import android.os.Build
import android.os.ext.SdkExtensions
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntSize
import androidx.pdf.EditablePdfDocument
import androidx.pdf.ExperimentalPdfApi
import androidx.pdf.PdfDocument
import androidx.pdf.PdfPoint

/**
 * Tudo o que a tela do leitor recebe de fora: o arquivo, as preferências e os avisos para quem a abriu.
 * É refeita a cada composição; por isso a lógica lê sempre por [EstadoDoLeitor.entrada], que tem os valores de agora.
 */
internal class EntradaDoLeitor(
    val uri: String,
    val nome: String,
    val tamanho: Long,
    val data: Long,
    val favorito: Boolean,
    val paginaInicial: Int,
    val onPagina: (Int) -> Unit,
    val onFavorito: () -> Unit,
    val onSalvou: (Uri) -> Unit,
    val onRenomeado: (Uri, String) -> Unit,
    val onArquivoMudou: () -> Unit,
    val onRemover: () -> Unit,
    val marcadores: List<Int>,
    val onMarcador: (Int) -> Unit,
    val noturno: Boolean,
    val leitura: Boolean,
    val destaque: com.wenes.tema.CorDestaque,
    val onNoturno: (Boolean) -> Unit,
    val onLeitura: (Boolean) -> Unit,
    val suavidade: Int,
    val onSuavidade: (Int) -> Unit,
    val somenteCaneta: Boolean,
    val onSomenteCaneta: (Boolean) -> Unit,
    val onVoltar: () -> Unit,
    /** Abrir já com o lápis, em Desenhar. */
    val desenharJa: Boolean,
    val onDesenhou: () -> Unit,
    /** Outro app mandou um arquivo: abre depois de salvar ou descartar o que mudou neste. */
    val outroEsperando: Boolean,
    val onAbrirOutro: () -> Unit,
    val onFicar: () -> Unit,
)

/**
 * O que pertence a um arquivo só. Nasce de novo quando o endereço muda (salvar como cópia, renomear),
 * na mesma composição: assim o carregamento nunca usa a senha ou a cópia de trabalho do arquivo anterior.
 */
internal class DoArquivo(senha: String?) {
    var senha by mutableStateOf(senha)
    /** Marcações que já estavam no arquivo quando a edição começou. */
    var iniciais by mutableStateOf(emptyList<Marca>())
    /** Cópia do arquivo sem essas marcações: é a que o visor mostra enquanto se edita. */
    var base by mutableStateOf<java.io.File?>(null)
}

/**
 * O estado da tela do leitor, num lugar só. As partes da tela e a lógica são funções dele, em arquivos por assunto:
 *
 * - LeitorArquivo.kt: abrir, salvar, copiar, renomear e senha.
 * - LeitorMarcar.kt: criar, trocar e apagar marcações, e o histórico (Desfazer e Refazer).
 * - LeitorGestos.kt e LeitorEncaixes.kt: o dedo e a caneta na página, e os ímãs das formas.
 * - LeitorDesenho.kt: o que é desenhado por cima da página.
 * - LeitorVisor.kt: o visor de PDF, os filtros de cor e o zoom.
 * - LeitorBusca.kt, LeitorTopo.kt, LeitorLapis.kt, LeitorFolhas.kt, LeitorCaixas.kt: as partes da tela.
 *
 * Gesto e corrotina vivem mais que uma composição: devem ler os valores daqui na hora de usar, nunca guardar cópias.
 */
internal class EstadoDoLeitor(
    val ctx: android.content.Context,
    val escopo: kotlinx.coroutines.CoroutineScope,
    var entrada: EntradaDoLeitor,
    apresentandoSalvo: androidx.compose.runtime.MutableState<Boolean>,
) {
    val uri get() = entrada.uri
    val nome get() = entrada.nome

    // ---- Arquivo aberto

    /** Este aparelho tem o componente de PDF, e a API que edita o documento. */
    val suportado = SdkExtensions.getExtensionVersion(Build.VERSION_CODES.S) >= 13
    val editorOk = edicaoSuportada()
    var doc by mutableStateOf<PdfDocument?>(null)
    var erro by mutableStateOf<String?>(null)
    var recarga by mutableIntStateOf(0)
    /** A camada do corpo do leitor, a foto dela e o documento que estava na tela (ver LeitorCongelar.kt). */
    var camada: androidx.compose.ui.graphics.layer.GraphicsLayer? = null
    var congelada by mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null)
    var docCongelado: PdfDocument? = null
    /** Já voltou para a página guardada (ou para o ponto em que estava) depois de abrir. */
    var restaurou by mutableStateOf(false)
    /** Se o documento aberto tem campo de formulário; nulo enquanto se procura. */
    /** Campo do formulário aberto na caixa de preenchimento. */
    var campoAberto by mutableStateOf<CampoAberto?>(null)
    /** Campos de formulário já lidos, por página. */
    val camposCache = androidx.compose.runtime.mutableStateMapOf<Int, List<androidx.pdf.models.FormWidgetInfo>>()
    /** Entrar e sair da edição recarrega o documento: o ponto do meio da tela, para voltar a ele. */
    var voltarPara by mutableStateOf<PdfPoint?>(null)
    /** A senha é de cada arquivo: ao passar para uma cópia, vai junto a que ela tem (ou nenhuma). */
    val senhasDasCopias = HashMap<String, String?>()
    var doArquivo = DoArquivo(null)
    var senha
        get() = doArquivo.senha
        set(v) { doArquivo.senha = v }
    var iniciais
        get() = doArquivo.iniciais
        set(v) { doArquivo.iniciais = v }
    var base
        get() = doArquivo.base
        set(v) { doArquivo.base = v }
    /** Sumário, campos e marcações lidos do arquivo. Null enquanto ele ainda está sendo lido. */
    var conteudo by mutableStateOf<Conteudo?>(null)
    val sumario get() = conteudo?.sumario.orEmpty()
    var modificado by mutableStateOf(entrada.data)

    // ---- Salvar

    val nomeAtual get() = nome.removeSuffix(".pdf").removeSuffix(".PDF").trim()
    /** O arquivo já está em Documentos/Leitor PDF. */
    var daPasta by mutableStateOf(false)
    /**
     * Fora da pasta do app o original não é tocado sem a pessoa pedir: a sugestão é uma cópia "(marcado)".
     * Na pasta do app, o próprio nome. Nome igual ao do arquivo aberto salva em cima dele; outro cria um novo.
     */
    val sugestao get() = if (daPasta) nomeAtual else "$nomeAtual (marcado)"
    /** Enquanto grava, uma caixa trava a tela: um segundo toque em Salvar começava outra gravação junto. */
    var salvando by mutableStateOf(false)
    /** Documento à espera do nome para ser salvo. */
    var pendente by mutableStateOf<EditablePdfDocument?>(null)
    /** Formulário preenchido e ainda não salvo; ao sair, pergunta se salva ou descarta. */
    var formMudou by mutableStateOf(false)

    // ---- Visor

    /** Tela cheia. Nela, um toque ([ocultar]) esconde ou mostra tudo o que cobre a folha. */
    var cheia by mutableStateOf(false)
    var ocultar by mutableStateOf(false)
    var apresentando by apresentandoSalvo
    /** O componente conta o zoom a partir de outra base: mostramos 100% no ajuste inicial da página. */
    var zoomBase by mutableStateOf(0f)
    val zoomRelativo get() = if (zoomBase > 0f) zoomAtual / zoomBase else 1f
    var tamanhoPdf by mutableStateOf(IntSize.Zero)
    /** A tela própria da folha, usada com o lápis ligado. Vive aqui para não perder o lugar quando o documento recarrega. */
    val folha = FolhaPropria()
    /** Destaques do marca-texto, da prévia e da busca: o visor desenha os dele, e a tela própria desenha estes. */
    var destaques by mutableStateOf<List<androidx.pdf.Highlight>>(emptyList())
    /** Seleção de texto própria (o componente de PDF não mostra alças) e as áreas tocáveis dela. */
    var selTexto by mutableStateOf<SelTexto?>(null)
    var zonasSel by mutableStateOf(listOf<androidx.compose.ui.geometry.Rect>())

    // ---- Edição (lápis)

    /** A barra de edição está ligada, e recolhida (continua editando, só sai da frente). */
    var barra by mutableStateOf(false)
    var recolhida by mutableStateOf(false)
    /** Faixa Desenhar (ligado) ou Marcar texto. */
    var desenhando by mutableStateOf(false)
    var ferramenta by mutableStateOf<Ferramenta?>(null)
    /** Todas as marcações em edição, na ordem em que são desenhadas. Antes de mudar, chamar [guardar]. */
    val marcas = mutableStateListOf<Marca>()
    /** Histórico: a lista de marcações como era antes de cada mudança (Desfazer) e depois dela (Refazer). */
    val passos = mutableStateListOf<List<Marca>>()
    val refazer = mutableStateListOf<List<Marca>>()
    /** A forma cuja cor ou grossura está sendo mudada: mexer várias vezes seguidas é um passo só no histórico. */
    var doEstilo: Marca? = null
    /** Os desenhos estão escondidos (o olho da barra). */
    var escondido by mutableStateOf(false)

    // Cor e grossura de cada ferramenta.
    var caneta by mutableStateOf(Pincel(coresDesenho[1], 4))
    var marcador by mutableStateOf(Pincel(coresDesenho[3], 24))
    var pincelForma by mutableStateOf(Pincel(coresDesenho[1], 3))
    var forma by mutableStateOf(Forma.Quadrado)
    /** Quadrado e círculo novos (e o escolhido) saem com o de dentro pintado. */
    var preencher by mutableStateOf(false)
    /** Com preenchimento, desenhar ou não a borda (vale para as próximas formas e para a escolhida). */
    var comBorda by mutableStateOf(true)
    /** Opacidade do preenchimento, de 0,05 a 1. */
    var forcaPreenche by mutableStateOf(com.wenes.leitorpdf.pdf.ALFA_PREENCHIMENTO)
    val coresEscolhidas = androidx.compose.runtime.mutableStateMapOf<Ferramenta, Color>()
    /** Painel de grossura e suavidade: some quando o desenho começa. */
    var painelPincel by mutableStateOf(false)

    fun corDe(f: Ferramenta?): Color = coresEscolhidas[f]
        ?: if (f == Ferramenta.Marcar || f == Ferramenta.Comentario) coresMarcar[0] else coresDesenho[1]
    /** A cor da ferramenta ligada. */
    val cor get() = corDe(ferramenta)

    // ---- O que está acontecendo na página agora

    /** Texto ou comentário escolhido. */
    var selCaixa by mutableStateOf<Marca?>(null)
    /** Forma ou traço escolhido para arrastar (o último feito ou o tocado). */
    var selForma by mutableStateOf<Marca?>(null)
    /** Ferramenta Selecionar: os desenhos escolhidos juntos. */
    var selVarias by mutableStateOf<List<Marca>>(emptyList())
    /** O retângulo que o dedo está puxando para escolher vários. */
    var retanguloSel by mutableStateOf<Pair<PdfPoint, PdfPoint>?>(null)
    /** Os escolhidos como estavam quando o dedo desceu em cima deles: o arrasto parte sempre daí. */
    var arrastoSel: List<Marca>? = null
    /** O que o arrasto dos escolhidos faz: mover, mudar o tamanho ou girar. */
    internal var acaoSel = AcaoDoConjunto.Mover
    /** Quanto o quadro em volta dos escolhidos está girado, em graus (0 quando se escolhe de novo), e quanto estava ao começar o arrasto. */
    var giroSel by mutableStateOf(0f)
    var giroSelPartida = 0f
    /** Uma alça da forma escolhida está sendo puxada. */
    var esticando by mutableStateOf(false)
    /** Traço ou forma que ainda está sendo feito. */
    var tracoAtual by mutableStateOf<TracoPdf?>(null)
    /** Último traço à mão: se a caneta perde o contato por um instante e volta ao lado, o traço continua. */
    var ultimoTraco: UltimoTraco? = null
    /** Ponto em que a forma que está sendo puxada encaixou: ganha um anel. */
    var imaAtivo by mutableStateOf<PdfPoint?>(null)
    /** Guias tracejadas do encaixe: pares de pontos que cada linha liga. */
    var guiaIgual by mutableStateOf<List<PdfPoint>?>(null)
    /** Enquanto a forma gira: o ângulo, em graus, que aparece ao lado da bolinha. */
    var anguloGiro by mutableStateOf<Float?>(null)
    /** Riscado ou sublinhado em andamento (enquanto o dedo arrasta). */
    var previaLinhas by mutableStateOf<List<LinhaPdf>>(emptyList())
    /** Linha de base e tamanho da letra do texto, para o riscado e o sublinhado caírem no lugar certo. */
    lateinit var medidor: Medidor

    // Prévia da marcação de texto: uma conta por vez. O ponto que chega durante a conta espera em [proxima],
    // e [geracao] muda quando o dedo solta, para uma prévia atrasada não aparecer depois da marcação pronta.
    var ocupado = false
    var proxima: Triple<Ferramenta, PdfPoint, PdfPoint>? = null
    var geracao = 0

    // ---- Busca

    var buscando by mutableStateOf(false)
    var consulta by mutableStateOf("")
    var achados by mutableStateOf<List<Achado>>(emptyList())
    /** Qual dos achados está em destaque. */
    var atual by mutableIntStateOf(0)
    /** A busca do texto que está no campo já foi feita. */
    var buscou by mutableStateOf(false)
    val foco = FocusRequester()

    // ---- Caixas e folhas abertas

    var folhaMenu by mutableStateOf(false)
    var folhaVisual by mutableStateOf(false)
    var folhaMarcadores by mutableStateOf(false)
    var painelSumario by mutableStateOf(false)
    var dialogoSalvar by mutableStateOf(false)
    var dialogoRenomear by mutableStateOf(false)
    var dialogoPagina by mutableStateOf(false)
    var dialogoInfo by mutableStateOf(false)
    /** Pôr ou tirar a senha do arquivo. */
    var dialogoSenha by mutableStateOf(false)
    /** O arquivo pediu senha para abrir. */
    var pedirSenha by mutableStateOf(false)
    var senhaErrada by mutableStateOf(false)
    var confirmaLimpar by mutableStateOf(false)
    var confirmaSair by mutableStateOf(false)
    var confirmaForm by mutableStateOf(false)
    /** Onde entra o texto ou comentário que está sendo digitado. */
    var pontoTexto by mutableStateOf<PdfPoint?>(null)
    /** Texto ou comentário, e cota, cujo texto está sendo editado. */
    var editandoCaixa by mutableStateOf<Marca?>(null)
    var editarCota by mutableStateOf<Marca?>(null)

    fun aviso(t: String) = Toast.makeText(ctx, t, Toast.LENGTH_SHORT).show()

    /** Há marcação feita, mudada ou apagada desde que o arquivo foi aberto para edição. */
    fun mudouMarcas() = marcas.toList() != iniciais
}
