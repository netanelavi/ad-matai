import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "app.admatai"
    compileSdk = 36
    defaultConfig {
        applicationId = "app.admatai"
        minSdk = 26
        targetSdk = 35
        versionCode = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
        versionName = "0.1.$versionCode"
    }
    // Public debug key on purpose: every CI build must be signed alike so updates keep the timer state.
    signingConfigs.getByName("debug") {
        storeFile = file("../debug.keystore")
        storeType = "pkcs12"
        storePassword = "android"
        keyAlias = "androiddebugkey"
        keyPassword = "android"
    }
    // Content and themes live at the repo root and are shared with the iOS app.
    sourceSets["main"].assets.srcDirs("../../content", "../../themes")
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

dependencies {
    implementation(project(":ui"))
    implementation("androidx.activity:activity-compose:1.9.3")
}
