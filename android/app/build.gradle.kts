plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "tn.alaa.translate"
    compileSdk = 35
    defaultConfig {
        applicationId = "tn.alaa.translate"
        minSdk = 28
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
    }
}
