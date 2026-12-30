plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "tn.alaa.translate"
    compileSdk = 35
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    defaultConfig {
        applicationId = "tn.alaa.translate"
        minSdk = 28
        targetSdk = 35
        versionCode = 6
        versionName = "0.6.0"
        ndk {
            abiFilters += listOf("arm64-v8a")
        }
    }
}
dependencies {
    implementation(project(":translate-kit"))
    implementation("com.github.k2-fsa.sherpa-onnx:sherpa-onnx:v1.13.5")
    implementation("org.apache.commons:commons-compress:1.27.1")
}

val generatedLicenseAssets = layout.buildDirectory.dir("generated/thirdPartyAssets")
android.sourceSets.getByName("main").assets.srcDir(generatedLicenseAssets)

val copyThirdPartyNotices by tasks.registering(Copy::class) {
    val repoRoot = rootProject.projectDir.parentFile
    from(rootProject.projectDir.resolve("LICENSE")) {
        rename { "Alaa.Translate-GPL-3.0.txt" }
    }
    from(repoRoot.resolve("THIRD_PARTY_NOTICES.md")) {
        rename { "THIRD_PARTY_NOTICES.md" }
    }
    from(repoRoot.resolve("TTS_MODEL_ATTRIBUTION.md")) {
        rename { "TTS_MODEL_ATTRIBUTION.md" }
    }
    from(rootProject.projectDir.resolve("third_party/translate-kit/LICENSE")) {
        rename { "translate-kit-APACHE-2.0.txt" }
    }
    from(rootProject.projectDir.resolve("third_party/translate-kit/NOTICE")) {
        rename { "translate-kit-NOTICE.txt" }
    }
    from(rootProject.projectDir.resolve("third_party/translate-kit/THIRD_PARTY_LICENSES.md")) {
        rename { "translate-kit-THIRD_PARTY_LICENSES.md" }
    }
    from(rootProject.projectDir.resolve("third_party/translate-kit/third_party/translations/LICENSE")) {
        rename { "mozilla-translations-MPL-2.0.txt" }
    }
    into(generatedLicenseAssets.map { it.dir("licenses") })
}
tasks.named("preBuild").configure {
    dependsOn(copyThirdPartyNotices)
}
