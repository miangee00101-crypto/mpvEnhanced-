import com.android.build.api.variant.FilterConfiguration
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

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
}

room {
    schemaDirectory("$projectDir/schemas")
}
