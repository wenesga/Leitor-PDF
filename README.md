<div align="center">

<img src="docs/icone.png" width="120" alt="Ícone do Leitor PDF">

# Leitor PDF

**Um leitor de PDF simples e rápido para Android** 📄

Abra, leia e guarde seus PDFs. Sem anúncios, sem conta e sem complicação.

[![Release](https://img.shields.io/github/v/release/wenesga/Leitor-PDF?color=33C48F&label=vers%C3%A3o)](https://github.com/wenesga/Leitor-PDF/releases/latest)
![Android](https://img.shields.io/badge/Android-13%2B-33C48F?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-Compose-44484F?logo=kotlin&logoColor=white)

<img src="docs/tela-inicial.png" width="23%" alt="Tela inicial, com Abrir, Pasta e Escanear, as abas Recentes, Favoritos e Todos e os cartões dos PDFs"> <img src="docs/tela-leitor.png" width="23%" alt="Leitor, com um PDF aberto, o botão de menu e o contador de páginas"> <img src="docs/tela-menu.png" width="23%" alt="Menu do leitor, em cartões, com os grupos Leitura e Arquivo"> <img src="docs/tela-configuracoes.png" width="23%" alt="Tela de configurações, com tema, cor de destaque e estilo das ações">

</div>

---

## ✨ O que ele faz

Abra um PDF, leia com rolagem contínua e volte sempre de onde parou. O que importa fica à vista: Recentes, Favoritos e Todos.

### 🏠 Tela inicial

- 🗂️ **Recentes, Favoritos e Todos** em cartões com miniatura. Deslize para o lado para trocar de aba.
- 📂 **Abrir** um ou vários arquivos, **Pasta** para listar todos os PDFs de uma pasta e **Escanear** para criar um PDF com a câmera.
- 📝 **Novo PDF** cria uma folha em branco e abre pronta para desenhar.
- 🔍 **Busca** pelo nome, ordenação por nome, data ou tamanho.
- ✅ Segure um cartão para **selecionar vários** e remover da lista.
- ⋮ Em cada cartão: **Compartilhar**, **Renomear**, **Propriedades** e **Remover**.
- 🎛️ Escolha em Configurações como ficam as ações: **Botões**, **Cartões** ou **Cartões coloridos**.

### 📖 Leitor

- 📜 Rolagem vertical contínua, **zoom** por pinça e toque duplo, e contador de páginas ("3 / 12") com barra para ir longe.
- 🔎 **Busca** no documento e **seleção de texto** com alças, Copiar e Enviar.
- 🔖 **Marcadores** por página, **Ir para a página** e lembrança da última página lida.
- 🌙 **Modo noturno** e **modo leitura**, **tela cheia** e **Apresentar** (um slide por vez, com links funcionando).
- 🖨️ **Imprimir**, **Compartilhar**, **Abrir com** outro app e **Salvar em Download**.
- 📥 Recebe PDF de outros apps pelo **Abrir com** e pelo Compartilhar.

### ✍️ Marcações

- 🖍️ **Marca-texto**, **sublinhado** e **riscado**.
- 💬 **Texto** e **comentário** (balão), que você move, redimensiona e edita.
- ✏️ **Caneta** e **marcador**, com grossura e suavidade ajustáveis, e o modo **Só caneta**, em que o dedo só rola e dá zoom.
- 📐 **Formas**: linhas, arco, quadrado, círculo, setas e **cota** com a medida em centímetros ou o texto que você quiser. As pontas se encaixam e se alinham.
- 👆 Com **Formas** ligada, toque num desenho, traço à mão inclusive, para mover, mudar o tamanho, a cor ou a grossura.
- ↩️ **Desfazer e refazer** qualquer mudança.
- 🔁 As marcações **continuam editáveis** depois de salvar.
- 💾 O **original não é alterado**: as marcações vão para uma cópia em Documentos/Leitor PDF, em vetor, nítidas em qualquer zoom.

### 🔒 Senha

- Abre PDF **protegido por senha** e mostra um cadeado no cartão.
- **Proteger com senha** e **Remover senha**, pelo menu do leitor. A criptografia é AES de 128 bits.

### 📷 Escanear

- Câmera com recorte automático da folha, ajuste dos cantos e giro da página.
- Também importa imagens da galeria, com até 30 páginas por PDF.
- O PDF fica em **Documentos/Leitor PDF** e abre direto no leitor.

## 🎨 Aparência

- 🌗 Tema **Sistema, Claro ou Escuro**.
- ⚫ **Sete fundos escuros** à escolha: Preto, Ardósia, Marinho, Vinho, Grafite, Verde e Roxo.
- 🌈 **Seis cores de destaque** e a **Automática**, que acompanha o papel de parede (Android 12+).
- Cartões com sombra, botões de cantos suaves, caixas de diálogo e folhas que sobem de baixo.

## 📥 Instalar

1. Baixe o APK mais recente em **[Releases](https://github.com/wenesga/Leitor-PDF/releases/latest)**.
2. Abra o arquivo no celular e permita a instalação de fontes externas, se o Android pedir.

Requer **Android 13 ou mais novo**.

## 🛠️ Tecnologia

Kotlin · Jetpack Compose · Material 3 · androidx.pdf · DataStore · PDFBox-Android · ML Kit (scanner de documento)

## 🔐 Privacidade

- O app **não usa conta nem anúncios** e não envia seus PDFs a servidor nenhum.
- Os arquivos continuam onde estão; o app guarda só a lista, os favoritos, a última página lida e os marcadores, no próprio aparelho.
- O escaneamento usa o scanner de documentos do **Google Play Services**.

## 📄 Licença

[PolyForm Noncommercial 1.0.0](LICENSE): pode ver, usar e modificar para **uso não comercial**. **Vender ou usar em produto comercial não é permitido.**

---

<div align="center">

Feito com 💚 por [Wenes](https://github.com/wenesga)

</div>
