plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.wenes.leitorpdf"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.wenes.leitorpdf"
        // O androidx.pdf precisa do Android 13 ou mais novo.
        minSdk = 33
        targetSdk = 37
        versionCode = 36
        versionName = "1.9.5"
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("debug")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    testImplementation(libs.junit)

    implementation(project(":tema"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.documentfile)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)

    implementation(libs.androidx.pdf.compose)
    implementation(libs.androidx.pdf.core)
    implementation(libs.androidx.pdf.document.service)

    // Grava texto e comentário de verdade (em vetor) no PDF salvo.
    implementation("com.tom-roush:pdfbox-android:2.0.27.0")
    implementation(libs.mlkit.document.scanner)
}
