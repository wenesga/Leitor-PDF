# Leitor PDF

App Android simples só para **ler PDF**. Sem anúncios, sem criar nem converter arquivos.

## Recursos

- Lista de PDFs em cartões com miniatura: Recentes, Favoritos e Todos
- Abrir arquivo, abrir pasta e receber PDF pelo Compartilhar ou "Abrir com"
- Leitor com rolagem contínua, zoom por pinça e toque duplo, e contador de páginas
- Seleção de texto com alças, Copiar e Enviar
- Busca no documento
- Modo noturno e modo leitura
- Marca-texto, sublinhado, riscado, texto e comentário (salvos numa cópia do arquivo)
- Lembra a última página lida
- Selecionar vários cartões e remover da lista
- Tema claro, escuro ou do sistema, com fundo escuro e cor de destaque à escolha

## Requisitos

Android 13 ou mais novo.

## Instalar

Baixe o APK mais recente em [Releases](../../releases/latest) e abra no celular.

## Compilar

```
./gradlew assembleDebug
```

O APK sai em `app/build/outputs/apk/debug/`.

## Tecnologias

Kotlin, Jetpack Compose, Material 3 e a biblioteca `androidx.pdf`.
