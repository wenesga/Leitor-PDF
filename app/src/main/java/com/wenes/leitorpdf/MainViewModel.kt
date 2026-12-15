package com.wenes.leitorpdf

import com.wenes.leitorpdf.dados.Config
import com.wenes.leitorpdf.dados.Miniaturas
import com.wenes.leitorpdf.dados.PdfItem
import com.wenes.leitorpdf.dados.descreverLocal
import com.wenes.leitorpdf.dados.ehLocal
import com.wenes.leitorpdf.dados.ehNuvem
import com.wenes.leitorpdf.dados.lerInfo
import com.wenes.leitorpdf.dados.lerModificado
import com.wenes.leitorpdf.dados.mesmoConteudo
import com.wenes.leitorpdf.dados.paraItens
import com.wenes.leitorpdf.dados.paraJson
import com.wenes.leitorpdf.dados.paraJsonTexto
import com.wenes.leitorpdf.dados.paraTextos
import com.wenes.leitorpdf.dados.varrerPasta
import com.wenes.tema.CorDestaque
import com.wenes.tema.FundoEscuro
import com.wenes.tema.ModoTema
import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// O que vale para o app inteiro: a lista de PDFs, as pastas, as Configurações, o arquivo aberto e o que espera para abrir.

private val android.content.Context.dataStore by preferencesDataStore("leitor")

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val ds = app.dataStore
    private val kItens = stringPreferencesKey("itens")
    private val kPastas = stringPreferencesKey("pastas")
    private val kOcultos = stringPreferencesKey("ocultos")
    private val kTema = intPreferencesKey("tema")
    private val kFundo = intPreferencesKey("fundo")
    private val kDestaque = intPreferencesKey("destaque")
    // Escolhas do tema pelo nome (módulo Tema-Padrao); as chaves numéricas acima são só para migrar.
    private val kModoNome = stringPreferencesKey("modoTema")
    private val kFundoNome = stringPreferencesKey("fundoEscuro")
    private val kCorNome = stringPreferencesKey("corDestaque")
    private val kOrdem = intPreferencesKey("ordem")
    private val kUltimo = stringPreferencesKey("ultimo")
    private val kNoturno = booleanPreferencesKey("noturno")
    private val kLeitura = booleanPreferencesKey("leitura")
    private val kAcoes = intPreferencesKey("acoes")
    private val kCheia = booleanPreferencesKey("cheia")
    private val kGuia = booleanPreferencesKey("guia")
    private val kSuavidade = intPreferencesKey("suavidade")
    private val kSoCaneta = booleanPreferencesKey("so_caneta")

    /** Nulo até ler o DataStore, para a tela não piscar com o tema errado. */
    val config: StateFlow<Config?> = ds.data.map {
        Config(
            modoDe(it[kModoNome], it[kTema]), fundoDe(it[kFundoNome], it[kFundo]), corDe(it[kCorNome], it[kDestaque]), it[kOrdem] ?: 0,
            it[kNoturno] ?: false, it[kLeitura] ?: false, (it[kAcoes] ?: 0).coerceIn(0, 2),
            it[kCheia] ?: true, (it[kSuavidade] ?: 8).coerceIn(0, 10), it[kSoCaneta] ?: false,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val itens: StateFlow<List<PdfItem>> = ds.data.map { it[kItens].paraItens() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val pastas: StateFlow<List<String>> = ds.data.map { it[kPastas].paraTextos() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val achados = MutableStateFlow<List<PdfItem>>(emptyList())

    /** PDFs tirados da lista Todos (o arquivo no aparelho não é apagado). */
    private val ocultos: StateFlow<Set<String>> = ds.data.map { it[kOcultos].paraTextos().toSet() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    /** Aba da tela inicial; fica aqui para não voltar a Recentes depois de ler um PDF. */
    val aba = MutableStateFlow(0)

    /** Tudo que o app conhece: PDFs das pastas escolhidas + os abertos avulsos. */
    val todos: StateFlow<List<PdfItem>> = combine(itens, achados, ocultos) { guardados, varridos, tirados ->
        val porUri = guardados.associateBy { it.uri }
        val dasPastas = varridos.map { v -> porUri[v.uri]?.copy(nome = v.nome, tamanho = v.tamanho, data = v.data) ?: v }
        val uris = dasPastas.map { it.uri }.toSet()
        (dasPastas + guardados.filter { it.uri !in uris }).filter { it.uri !in tirados }
    }.flowOn(kotlinx.coroutines.Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Arquivo aberto no leitor (uri), ou nulo na tela inicial. */
    val aberto = MutableStateFlow<String?>(null)
    /** Muda quando outro app manda um arquivo: o leitor começa do zero, sem nada do arquivo anterior. */
    var sessao = 0
        private set
    /** Arquivo mandado por outro app enquanto há um aberto: o leitor pergunta antes se salva o que mudou. */
    val esperando = MutableStateFlow<Uri?>(null)
    /** PDF recém-criado em branco: o leitor abre já com o lápis. */
    val desenhar = MutableStateFlow<String?>(null)

    init {
        viewModelScope.launch {
            pastas.collect { lista ->
                achados.value = withContext(Dispatchers.IO) {
                    lista.flatMap { varrerPasta(getApplication(), Uri.parse(it)) }
                }
            }
        }
    }

    init {
        instalarGuia()
        // Reabre o PDF que estava aberto quando o app foi fechado (um "Abrir com" tem prioridade).
        viewModelScope.launch {
            val ultimo = ds.data.first()[kUltimo]
            if (!ultimo.isNullOrEmpty() && aberto.value == null) aberto.value = ultimo
        }
    }

    /**
     * Instalação limpa: põe o guia do app na lista de Recentes. Quem já usava o app não recebe,
     * e quem remover o guia não o vê voltar (a marca fica guardada).
     */
    private fun instalarGuia() {
        viewModelScope.launch {
            val p = ds.data.first()
            if (p[kGuia] == true) return@launch
            val limpa = p[kItens].paraItens().isEmpty() && p[kPastas].paraTextos().isEmpty() && p[kUltimo].isNullOrEmpty()
            if (!limpa) {
                ds.edit { it[kGuia] = true }
                return@launch
            }
            val guia = withContext(Dispatchers.IO) {
                try {
                    val ctx = getApplication<Application>()
                    val arquivo = java.io.File(java.io.File(ctx.filesDir, "guia").apply { mkdirs() }, "Guia do Leitor PDF.pdf")
                    ctx.assets.open("guia.pdf").use { i -> arquivo.outputStream().use { o -> i.copyTo(o) } }
                    PdfItem(
                        uri = androidx.core.content.FileProvider.getUriForFile(ctx, "${ctx.packageName}.arquivos", arquivo).toString(),
                        nome = arquivo.name, tamanho = arquivo.length(), data = 0, abertoEm = System.currentTimeMillis(),
                    )
                } catch (e: Exception) {
                    android.util.Log.e("LeitorPdf", "guia", e)
                    null
                }
            }
            // Se a cópia falhou, não marca: tenta de novo na próxima abertura.
            if (guia != null) ds.edit { it[kItens] = listOf(guia).paraJson(); it[kGuia] = true }
        }
    }

    val atualizando = MutableStateFlow(false)

    /** Puxar para atualizar: relê pastas, tamanhos, miniaturas e cadeados. */
    fun recarregar() {
        if (atualizando.value) return
        viewModelScope.launch {
            atualizando.value = true
            withContext(Dispatchers.IO) {
                Miniaturas.esquecerTudo(getApplication())
                val lidos = itens.value.map { it.copy(tamanho = lerInfo(getApplication(), Uri.parse(it.uri)).tamanho) }
                    .filter { it.tamanho > 0 }.associateBy { it.uri }
                alterarItens { l -> l.map { i -> lidos[i.uri]?.let { i.copy(tamanho = it.tamanho) } ?: i } }
            }
            atualizar()
            kotlinx.coroutines.delay(600)
            atualizando.value = false
        }
    }

    fun atualizar() {
        viewModelScope.launch {
            achados.value = withContext(Dispatchers.IO) {
                pastas.value.flatMap { varrerPasta(getApplication(), Uri.parse(it)) }
            }
            // Tira dos Recentes o que não abre mais (apagado, movido ou sem permissão). Favoritos ficam.
            val quebrados = withContext(Dispatchers.IO) {
                itens.value.filter { !favoritoOuLegivel(it) }.map { it.uri }.toSet()
            }
            if (quebrados.isNotEmpty()) alterarItens { l -> l.filter { it.uri !in quebrados } }
        }
    }

    private fun favoritoOuLegivel(item: PdfItem): Boolean {
        if (item.favorito) return true
        if (!ehLocal(getApplication(), Uri.parse(item.uri))) return true
        return try {
            getApplication<Application>().contentResolver.openFileDescriptor(Uri.parse(item.uri), "r")?.use { true } ?: false
        } catch (_: Exception) {
            false
        }
    }

    private fun alterarItens(f: (List<PdfItem>) -> List<PdfItem>) {
        viewModelScope.launch { ds.edit { p -> p[kItens] = f(p[kItens].paraItens()).paraJson() } }
    }

    private fun List<PdfItem>.com(item: PdfItem): List<PdfItem> =
        if (any { it.uri == item.uri }) map { if (it.uri == item.uri) item else it } else this + item

    private var abrindo: kotlinx.coroutines.Job? = null

    fun abrir(uri: Uri, persistir: Boolean) = abrir(uri, persistir, novaSessao = false)

    private fun abrir(uri: Uri, persistir: Boolean, novaSessao: Boolean) {
        if (persistir) guardarPermissao(uri)
        // Na ordem dos pedidos: a cópia recém-salva não pode passar na frente do arquivo aberto depois dela.
        val anterior = abrindo
        abrindo = viewModelScope.launch {
            anterior?.join()
            val info = withContext(Dispatchers.IO) { lerInfo(getApplication(), uri) }
            val agora = System.currentTimeMillis()
            alterarItens { lista ->
                val atual = lista.firstOrNull { it.uri == info.uri }
                lista.com((atual ?: info).copy(nome = info.nome, tamanho = info.tamanho, abertoEm = agora))
            }
            if (novaSessao) sessao++
            aberto.value = info.uri
            ds.edit { p ->
                p[kUltimo] = info.uri
                // Abrir de novo um arquivo removido da lista traz ele de volta.
                p[kOcultos] = p[kOcultos].paraTextos().filter { it != info.uri }.paraJsonTexto()
            }
        }
    }

    /** Vários arquivos escolhidos de uma vez: entram em Recentes, sem abrir nenhum. */
    fun adicionarVarios(uris: List<Uri>) {
        uris.forEach { guardarPermissao(it) }
        viewModelScope.launch {
            val infos = withContext(Dispatchers.IO) { uris.map { lerInfo(getApplication(), it) } }
            val agora = System.currentTimeMillis()
            alterarItens { lista ->
                infos.foldIndexed(lista) { i, acc, info ->
                    val atual = acc.firstOrNull { it.uri == info.uri }
                    acc.com((atual ?: info).copy(nome = info.nome, tamanho = info.tamanho, abertoEm = agora - i))
                }
            }
            val novos = infos.map { it.uri }.toSet()
            ds.edit { p -> p[kOcultos] = p[kOcultos].paraTextos().filter { it !in novos }.paraJsonTexto() }
        }
    }

    /**
     * PDF vindo de outro app ("Abrir com"). Se o Android só deu permissão temporária, guarda uma cópia
     * no próprio app: sem isso, o favorito ou o recente deixa de abrir depois de um tempo.
     */
    fun abrirExterno(uri: Uri) {
        viewModelScope.launch {
            val guardados = ds.data.first()[kItens].paraItens()
            val destino = withContext(Dispatchers.IO) { jaGuardado(uri, guardados) ?: garantirAcesso(uri) }
            when (aberto.value) {
                null -> abrir(destino, persistir = false, novaSessao = true)
                // Já é o que está na tela.
                destino.toString() -> esperando.value = null
                else -> esperando.value = destino
            }
        }
    }

    /** Nada mais a salvar no arquivo atual: abre o que estava esperando. */
    fun abrirEsperando() {
        val uri = esperando.value ?: return
        esperando.value = null
        abrir(uri, persistir = false, novaSessao = true)
    }

    /** A pessoa preferiu continuar no arquivo atual. */
    fun dispensarEsperando() {
        esperando.value = null
    }

    private fun nomeSeguro(nome: String) = nome.replace(Regex("[^\\p{L}\\p{N}._ ()-]"), "_").ifBlank { "arquivo.pdf" }

    /** Mesma pasta, ou pelo menos um dos dois endereços não diz onde está. */
    private fun podeSerOMesmoLugar(a: Uri, b: Uri): Boolean {
        val semLugar = setOf("-", "Desconhecido", "Recebido de outro app")
        val la = descreverLocal(getApplication(), a)
        val lb = descreverLocal(getApplication(), b)
        return la == lb || la in semLugar || lb in semLugar
    }

    /**
     * Outros apps dão um endereço novo a cada vez para o mesmo arquivo. Se um item da lista tem o mesmo nome,
     * tamanho e conteúdo, devolve o endereço dele: o cartão é um só. Cartões repetidos que já existiam são
     * juntados nesse (os arquivos não são apagados).
     */
    private fun jaGuardado(uri: Uri, guardados: List<PdfItem>): Uri? {
        val ctx = getApplication<Application>()
        return try {
            val info = lerInfo(ctx, uri)
            if (info.tamanho <= 0) return null
            val nome = nomeSeguro(info.nome)
            val iguais = guardados.sortedByDescending { it.abertoEm }.filter {
                val outro = Uri.parse(it.uri)
                nomeSeguro(it.nome) == nome && it.tamanho == info.tamanho && !ehNuvem(outro) &&
                    podeSerOMesmoLugar(uri, outro) && mesmoConteudo(ctx, uri, outro)
            }
            val fica = iguais.firstOrNull { it.uri == uri.toString() } ?: iguais.firstOrNull() ?: return null
            if (iguais.size > 1) {
                val junto = fica.copy(
                    favorito = iguais.any { it.favorito },
                    marcadores = iguais.flatMap { it.marcadores }.distinct().sorted(),
                )
                val sobram = iguais.map { it.uri }.toSet() - fica.uri
                alterarItens { l -> l.filter { it.uri !in sobram }.map { if (it.uri == fica.uri) junto else it } }
            }
            Uri.parse(fica.uri)
        } catch (_: Exception) {
            null
        }
    }

    /** Escolhido em "Abrir": o mesmo arquivo pode vir com outro endereço (Downloads, Recentes do sistema...). */
    fun abrirEscolhido(uri: Uri) {
        viewModelScope.launch {
            val guardados = ds.data.first()[kItens].paraItens()
            val igual = withContext(Dispatchers.IO) { jaGuardado(uri, guardados) }
            if (igual != null) abrir(igual, persistir = false) else abrir(uri, persistir = true)
        }
    }

    private fun garantirAcesso(uri: Uri): Uri {
        val ctx = getApplication<Application>()
        val autoridade = "${ctx.packageName}.arquivos"
        if (uri.authority == autoridade) return uri
        guardarPermissao(uri)
        if (ctx.contentResolver.persistedUriPermissions.any { it.uri == uri }) return uri
        return try {
            val info = lerInfo(ctx, uri)
            val pasta = java.io.File(ctx.filesDir, "recebidos/" + uri.toString().hashCode().toUInt()).apply { mkdirs() }
            val arquivo = java.io.File(pasta, nomeSeguro(info.nome))
            // Copia de novo se o original mudou (tamanho ou data de modificação).
            val modOrigem = lerModificado(ctx, uri)
            val igual = arquivo.exists() &&
                (info.tamanho <= 0 || arquivo.length() == info.tamanho) &&
                (modOrigem <= 0 || arquivo.lastModified() == modOrigem)
            if (!igual) {
                ctx.contentResolver.openInputStream(uri)?.use { entrada ->
                    arquivo.outputStream().use { saida -> entrada.copyTo(saida) }
                } ?: return uri
                if (modOrigem > 0) arquivo.setLastModified(modOrigem)
            }
            androidx.core.content.FileProvider.getUriForFile(ctx, autoridade, arquivo)
        } catch (e: Exception) {
            android.util.Log.e("LeitorPdf", "copiar recebido", e)
            uri
        }
    }

    fun abrirItem(item: PdfItem) = abrir(Uri.parse(item.uri), persistir = false)

    /** O arquivo foi renomeado: troca o endereço e o nome guardados e continua no leitor. */
    fun renomeado(antigo: String, novo: Uri, nome: String) {
        alterarItens { lista ->
            lista.map { if (it.uri == antigo) it.copy(uri = novo.toString(), nome = nome) else it }
        }
        aberto.value = novo.toString()
        viewModelScope.launch { ds.edit { it[kUltimo] = novo.toString() } }
        atualizar()
    }

    /** Cópia criada pela lista: entra nos recentes sem abrir, e o original continua lá. */
    fun juntar(uri: Uri) {
        viewModelScope.launch {
            val info = withContext(Dispatchers.IO) { lerInfo(getApplication(), uri) }
            alterarItens { it.com(info.copy(abertoEm = System.currentTimeMillis())) }
            atualizar()
        }
    }

    /** Renomeado pela lista: troca o endereço e o nome guardados e relê as pastas. */
    fun renomearItem(antigo: String, novo: Uri, nome: String) {
        alterarItens { lista ->
            lista.map { if (it.uri == antigo) it.copy(uri = novo.toString(), nome = nome) else it }
        }
        atualizar()
    }

    /** O arquivo mudou por dentro (senha posta ou tirada): guarda o tamanho novo para o cartão refazer a miniatura e o cadeado. */
    fun arquivoMudou(uri: String) {
        viewModelScope.launch {
            val tamanho = withContext(Dispatchers.IO) {
                val t = lerInfo(getApplication(), Uri.parse(uri)).tamanho
                // A marca de senha é guardada pela chave com o tamanho: refaz com o tamanho novo, senão o cartão não a acha.
                if (Miniaturas.lembraSenha(uri)) Miniaturas.marcarSenha(getApplication(), uri)
                t
            }
            alterarItens { lista -> lista.map { if (it.uri == uri) it.copy(tamanho = tamanho) else it } }
            atualizar()
        }
    }

    fun fechar() {
        aberto.value = null
        esperando.value = null
        viewModelScope.launch { ds.edit { it.remove(kUltimo) } }
    }

    fun alternarFavorito(item: PdfItem) =
        alterarItens { it.com(item.copy(favorito = !item.favorito)) }

    fun remover(item: PdfItem) {
        alterarItens { l -> l.filter { it.uri != item.uri } }
        viewModelScope.launch {
            ds.edit { p -> p[kOcultos] = (p[kOcultos].paraTextos() + item.uri).distinct().paraJsonTexto() }
        }
    }

    /** Tira vários da lista de uma vez (os arquivos continuam no aparelho). */
    fun removerVarios(uris: Set<String>) {
        alterarItens { l -> l.filter { it.uri !in uris } }
        viewModelScope.launch {
            ds.edit { p -> p[kOcultos] = (p[kOcultos].paraTextos() + uris).distinct().paraJsonTexto() }
        }
    }

    fun salvarPagina(uri: String, pagina: Int) = alterarItens { l ->
        l.map { if (it.uri == uri) it.copy(pagina = pagina) else it }
    }

    /** Guarda a permissão de leitura e, se o sistema der, de escrita (para renomear). */
    private fun guardarPermissao(uri: Uri) {
        val resolver = getApplication<Application>().contentResolver
        try {
            resolver.takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        } catch (_: Exception) {
            try {
                resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {
            }
        }
    }

    fun adicionarPasta(uri: Uri) {
        guardarPermissao(uri)
        viewModelScope.launch {
            ds.edit { p ->
                val atual = p[kPastas].paraTextos()
                if (uri.toString() !in atual) p[kPastas] = (atual + uri.toString()).paraJsonTexto()
            }
        }
    }

    fun removerPasta(uri: String) {
        viewModelScope.launch {
            ds.edit { p -> p[kPastas] = p[kPastas].paraTextos().filter { it != uri }.paraJsonTexto() }
        }
    }

    fun definirTema(v: ModoTema) { viewModelScope.launch { ds.edit { it[kModoNome] = v.name } } }
    fun definirFundo(v: FundoEscuro) { viewModelScope.launch { ds.edit { it[kFundoNome] = v.name } } }
    fun definirCheia(v: Boolean) { viewModelScope.launch { ds.edit { it[kCheia] = v } } }
    fun definirDestaque(v: CorDestaque) { viewModelScope.launch { ds.edit { it[kCorNome] = v.name } } }
    fun definirOrdem(v: Int) { viewModelScope.launch { ds.edit { it[kOrdem] = v } } }
    fun definirNoturno(v: Boolean) { viewModelScope.launch { ds.edit { it[kNoturno] = v } } }
    fun definirAcoes(v: Int) { viewModelScope.launch { ds.edit { it[kAcoes] = v } } }
    fun definirLeitura(v: Boolean) { viewModelScope.launch { ds.edit { it[kLeitura] = v } } }
    fun definirSuavidade(v: Int) { viewModelScope.launch { ds.edit { it[kSuavidade] = v.coerceIn(0, 10) } } }
    fun definirSomenteCaneta(v: Boolean) { viewModelScope.launch { ds.edit { it[kSoCaneta] = v } } }

    /** Põe ou tira um marcador na página (0 é a primeira). */
    fun alternarMarcador(uri: String, pagina: Int) = alterarItens { l ->
        l.map {
            if (it.uri != uri) it
            else it.copy(marcadores = if (pagina in it.marcadores) it.marcadores - pagina else (it.marcadores + pagina).sorted())
        }
    }
}

// Leitura das escolhas do tema: pelo nome; sem nome, converte a posição antiga na lista.
private fun modoDe(nome: String?, antigo: Int?) =
    ModoTema.entries.firstOrNull { it.name == nome } ?: ModoTema.entries[(antigo ?: 1).coerceIn(0, 2)]

/** A ordem antiga dos fundos é a mesma do módulo (a Ardósia vira Petróleo). */
private fun fundoDe(nome: String?, antigo: Int?) =
    if (nome != null) FundoEscuro.deNome(nome) else FundoEscuro.entries[(antigo ?: 2).coerceIn(0, FundoEscuro.entries.size - 1)]

/** Cores antigas: Automática, Vermelho, Azul, Verde, Roxo, Turquesa, Laranja. */
private fun corDe(nome: String?, antigo: Int?): CorDestaque {
    if (nome != null) return CorDestaque.deNome(nome)
    val antigas = listOf(CorDestaque.AUTOMATICA, CorDestaque.VINHO, CorDestaque.AZUL_ACO, CorDestaque.SALVIA, CorDestaque.INDIGO, CorDestaque.TURQUESA, CorDestaque.MARROM)
    return antigas[(antigo ?: 5).coerceIn(antigas.indices)]
}
