# androidx.pdf usa serviço isolado (AIDL) e reflexão: não deixar o R8 apagar.
-keep class androidx.pdf.** { *; }
-dontwarn androidx.pdf.**

# DataStore
-keep class androidx.datastore.** { *; }
