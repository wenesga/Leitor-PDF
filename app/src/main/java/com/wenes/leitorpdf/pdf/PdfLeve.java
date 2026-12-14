package com.wenes.leitorpdf.pdf;

import com.tom_roush.pdfbox.cos.COSArray;
import com.tom_roush.pdfbox.cos.COSBase;
import com.tom_roush.pdfbox.cos.COSDictionary;
import com.tom_roush.pdfbox.cos.COSName;
import com.tom_roush.pdfbox.cos.COSObject;
import com.tom_roush.pdfbox.io.IOUtils;
import com.tom_roush.pdfbox.io.MemoryUsageSetting;
import com.tom_roush.pdfbox.io.RandomAccessBufferedFileInputStream;
import com.tom_roush.pdfbox.io.ScratchFile;
import com.tom_roush.pdfbox.pdfparser.PDFParser;
import com.tom_roush.pdfbox.pdmodel.PDDocument;

import java.io.Closeable;
import java.io.File;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Abre o PDF sem ler o conteúdo das páginas (texto, imagens e fontes): só páginas, anotações e sumário.
 * Arquivo com muitas figuras abre em uma fração do tempo do PDDocument.load, que lê tudo.
 * O documento não serve para regravar o arquivo inteiro (save) nem para desenhar: só para consultar e para
 * acrescentar no fim do arquivo (saveIncremental), depois de [completar] cada dicionário que será regravado.
 *
 * Em Java porque parseDictObjects recebe um vararg nulo da própria biblioteca, que o Kotlin recusa.
 */
final class PdfLeve extends PDFParser implements Closeable {

    private static final Set<COSName> FORA = new HashSet<>(Arrays.asList(
            COSName.RESOURCES, COSName.CONTENTS, COSName.THUMB, COSName.METADATA, COSName.STRUCT_TREE_ROOT,
            COSName.AP, COSName.DR, COSName.getPDFName("PieceInfo")));

    private PDDocument doc;

    private PdfLeve(RandomAccessBufferedFileInputStream fonte, String senha, ScratchFile memoria) throws IOException {
        super(fonte, senha, memoria);
    }

    static PdfLeve abrir(File arquivo, String senha) throws IOException {
        RandomAccessBufferedFileInputStream fonte = new RandomAccessBufferedFileInputStream(arquivo);
        ScratchFile memoria = new ScratchFile(MemoryUsageSetting.setupMainMemoryOnly());
        try {
            PdfLeve leve = new PdfLeve(fonte, senha == null ? "" : senha, memoria);
            leve.parse();
            leve.doc = leve.getPDDocument();
            return leve;
        } catch (IOException | RuntimeException e) {
            IOUtils.closeQuietly(fonte);
            IOUtils.closeQuietly(memoria);
            throw e;
        }
    }

    PDDocument getDoc() {
        return doc;
    }

    @Override
    protected void parseDictObjects(COSDictionary raiz, COSName... ignorados) throws IOException {
        percorrer(raiz, true);
    }

    /** Lê os objetos citados direto em [dic], sem entrar neles: sem isso a referência sairia com número errado. */
    void completar(COSDictionary dic) throws IOException {
        percorrer(dic, false);
    }

    private void percorrer(COSDictionary raiz, boolean fundo) throws IOException {
        ArrayDeque<COSBase> fila = new ArrayDeque<>();
        Set<COSBase> vistos = Collections.newSetFromMap(new IdentityHashMap<>());
        fila.add(raiz);
        vistos.add(raiz);
        COSBase atual;
        while ((atual = fila.poll()) != null) {
            if (atual instanceof COSObject) {
                COSObject obj = (COSObject) atual;
                COSBase lido = parseObjectDynamically(obj, false);
                if (lido != null && obj.getObject() == null) obj.setObject(lido);
                if (fundo && (lido instanceof COSDictionary || lido instanceof COSArray)
                        && vistos.add(lido)) fila.add(lido);
            } else if (atual instanceof COSDictionary) {
                for (Map.Entry<COSName, COSBase> e : ((COSDictionary) atual).entrySet()) {
                    if (fundo && FORA.contains(e.getKey())) continue;
                    juntar(e.getValue(), fila, vistos);
                }
            } else if (atual instanceof COSArray) {
                for (COSBase b : (COSArray) atual) juntar(b, fila, vistos);
            }
        }
    }

    private static void juntar(COSBase b, ArrayDeque<COSBase> fila, Set<COSBase> vistos) {
        // Cada um entra uma vez só: o carimbo aponta de volta para a página.
        if ((b instanceof COSObject || b instanceof COSDictionary || b instanceof COSArray) && vistos.add(b)) fila.add(b);
    }

    @Override
    public void close() throws IOException {
        doc.close();
    }
}
