package com.wenes.leitorpdf.pdf

import com.wenes.leitorpdf.dados.copiarParaPastaDoApp
import com.wenes.leitorpdf.dados.criarEmDocumentos
import com.wenes.leitorpdf.dados.naPastaDoApp
import android.content.Context
import android.net.Uri
import android.util.Log
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import java.io.File

// O documento inteiro: criar folhas em branco e pôr ou tirar a senha.

/** PDF com [folhas] folhas A4 em branco, para escrever e desenhar, em Documentos/Leitor PDF. */
fun criarPdfEmBranco(ctx: Context, nome: String, folhas: Int): Uri? {
    val novo = criarEmDocumentos(ctx, "$nome.pdf") ?: return null
    return try {
        PDFBoxResourceLoader.init(ctx)
        PDDocument().use { d ->
            repeat(folhas) { d.addPage(PDPage(PDRectangle.A4)) }
            (ctx.contentResolver.openOutputStream(novo, "wt") ?: throw IllegalStateException("sem acesso ao destino")).use { d.save(it) }
        }
        novo
    } catch (e: Exception) {
        Log.e("LeitorPdf", "pdf em branco", e)
        ctx.contentResolver.delete(novo, null, null)
        null
    }
}

/** Deixa o documento protegido com [senha] (AES de 128 bits) quando for gravado. */
internal fun protegerCom(doc: PDDocument, senha: String) {
    val politica = StandardProtectionPolicy(
        senha, senha, AccessPermission(),
    )
    politica.encryptionKeyLength = 128
    politica.isPreferAES = true
    doc.protect(politica)
}

/** Resultado de pôr ou tirar a senha: o endereço final do arquivo, ou nulo se falhou. */
fun definirSenhaPdf(ctx: Context, origem: Uri, nome: String, senhaAtual: String?, novaSenha: String?): Uri? {
    val temp = File(ctx.cacheDir, "senha.pdf")
    return try {
        PDFBoxResourceLoader.init(ctx)
        val entrada = File(ctx.cacheDir, "senha-entrada.pdf")
        ctx.contentResolver.openInputStream(origem)?.use { i -> entrada.outputStream().use { o -> i.copyTo(o) } }
            ?: return null
        PDDocument.load(entrada, senhaAtual ?: "").use { doc ->
            if (novaSenha != null) {
                protegerCom(doc, novaSenha)
            } else {
                doc.isAllSecurityToBeRemoved = true
            }
            doc.save(temp)
        }
        entrada.delete()
        // Fora da pasta do app o original não é alterado: a mudança vai para uma cópia, com o nome recebido.
        val gravou = naPastaDoApp(ctx, origem) && try {
            ctx.contentResolver.openOutputStream(origem, "wt")?.use { o -> temp.inputStream().use { it.copyTo(o) } } != null
        } catch (_: Exception) {
            false
        }
        if (gravou) origem else copiarParaPastaDoApp(ctx, Uri.fromFile(temp), nome)
    } catch (e: Exception) {
        Log.e("LeitorPdf", "senha", e)
        null
    } finally {
        // a cópia para a pasta do app já terminou aqui
        temp.delete()
    }
}
