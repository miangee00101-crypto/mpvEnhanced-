import com.android.build.api.variant.FilterConfiguration
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.devtools.ksp")
    id("androidx.room")
    id("com.mikepenz.aboutlibraries.plugin")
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
