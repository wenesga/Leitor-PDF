# androidx.pdf usa serviço isolado (AIDL) e reflexão: não deixar o R8 apagar.
-keep class androidx.pdf.** { *; }
-dontwarn androidx.pdf.**

# DataStore
-keep class androidx.datastore.** { *; }

# PdfBox-Android: usa reflexão (filtros, fontes, mapas de glifos) e recursos internos.
-keep class com.tom_roush.pdfbox.** { *; }
-dontwarn com.tom_roush.pdfbox.**
-dontwarn com.gemalto.jp2.**

# Escanear documento (ML Kit / Play Services): usa reflexão e componentes.
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.internal.mlkit_vision_** { *; }
-dontwarn com.google.mlkit.**
