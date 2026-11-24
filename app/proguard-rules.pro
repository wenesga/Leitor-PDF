# androidx.pdf usa serviço isolado (AIDL) e reflexão: não deixar o R8 apagar.
-keep class androidx.pdf.** { *; }
-dontwarn androidx.pdf.**

# DataStore
-keep class androidx.datastore.** { *; }

# PdfBox-Android: usa reflexão (filtros, fontes, mapas de glifos) e recursos internos.
-keep class com.tom_roush.pdfbox.** { *; }
-dontwarn com.tom_roush.pdfbox.**
-dontwarn com.gemalto.jp2.**
