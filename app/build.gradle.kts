import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    id("com.google.gms.google-services")
    id("com.google.firebase.crashlytics")
}

// Claves de la base de datos: se leen de secrets.properties (no se sube a git).
val secretos = Properties().apply {
    val archivo = rootProject.file("secrets.properties")
    if (archivo.exists()) archivo.inputStream().use { load(it) }
}
fun secreto(clave: String): String = secretos.getProperty(clave, "").trim().replace("\"", "")

android {
    namespace = "com.example.appnevera"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.appnevera"
        minSdk = 24
        targetSdk = 37
        // El CI de distribución pone el número de ejecución: cada APK es más nuevo que el anterior y Android deja actualizar encima.
        val numeroVersion = System.getenv("VERSION_CODE")?.toIntOrNull() ?: 1
        versionCode = numeroVersion
        versionName = "1.$numeroVersion"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "SUPABASE_URL", "\"${secreto("supabase.url")}\"")
        buildConfigField("String", "SUPABASE_KEY", "\"${secreto("supabase.key")}\"")
    }

    // Firma de distribución: solo existe en el CI (variables de entorno con el keystore guardado como secreto).
    val ficheroClave = System.getenv("KEYSTORE_FILE")
    signingConfigs {
        if (ficheroClave != null) {
            create("distribucion") {
                storeFile = file(ficheroClave)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            // Sin R8: no hay reglas de conservación para Ktor/serialización/ML Kit y no se puede probar aquí;
            // el APK pesa más pero no se rompe en el móvil.
            if (ficheroClave != null) signingConfig = signingConfigs.getByName("distribucion")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(project(":shared"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    // El lint de release exige Fragment >= 1.3.0 para registerForActivityResult.
    implementation("androidx.fragment:fragment-ktx:1.8.5")
    implementation(platform("com.google.firebase:firebase-bom:33.7.0"))
    implementation("com.google.firebase:firebase-messaging")
    // Informes de cierres inesperados (solo se envían si el usuario tiene la app instalada con red).
    implementation("com.google.firebase:firebase-crashlytics")
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.kotlinx.datetime)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
