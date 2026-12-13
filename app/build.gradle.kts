import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
}

val localProperties = Properties().apply {
    val localPropertiesFile = rootProject.file("local.properties")
    if (localPropertiesFile.exists()) {
        localPropertiesFile.inputStream().use { load(it) }
    }
}

val supabaseUrl = (localProperties.getProperty("SUPABASE_URL") ?: "")
    .trim()
    .let { if (it.isNotEmpty() && !it.endsWith("/")) "$it/" else it }
    .replace("\"", "\\\"")

val supabaseAnonKey = (localProperties.getProperty("SUPABASE_ANON_KEY") ?: "")
    .trim()
    .replace("\"", "\\\"")

android {
    namespace = "pt.ubi.di.pdm.comunidadealerta"
    compileSdk = 37

    defaultConfig {
        applicationId = "pt.ubi.di.pdm.comunidadealerta"
        minSdk = 29
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "SUPABASE_URL", "\"$supabaseUrl\"")
        buildConfigField("String", "SUPABASE_ANON_KEY", "\"$supabaseAnonKey\"")
    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(libs.activity.ktx)
    implementation(libs.appcompat)
    implementation(libs.constraintlayout)
    implementation(libs.material)

    // Room Database
    implementation(libs.room.runtime)
    annotationProcessor(libs.room.compiler)

    // Osmdroid Map
    implementation(libs.osmdroid.android)

    // Google Play Services Location
    implementation(libs.play.services.location)

    // Retrofit & Gson (Supabase)
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.okhttp.logging)

    // Glide (Image Loading)
    implementation(libs.glide)
    annotationProcessor(libs.glide.compiler)

    testImplementation(libs.junit)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.ext.junit)
}
