plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.devtools.ksp") version "1.9.0-1.0.13"
    id("androidx.room") version "2.6.1"
    id("com.mikepenz.aboutlibraries.plugin") version "11.2.2"
}

android {
    namespace = "app.marlboroadvance.mpvex"
    compileSdk = 36

    defaultConfig {
        applicationId = "app.marlboroadvance.mpvex"
        minSdk = 26
        targetSdk = 36
        versionCode = 127
        versionName = "1.2.7"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

room {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.appcompat:appcompat:1.6.1")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.constraintlayout:constraintlayout:2.1.4")
}
