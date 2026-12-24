import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val sherpaAar = file("libs/sherpa-onnx-static-link-onnxruntime-2.0.4.aar")
if (!sherpaAar.exists()) logger.warn("Hindi speech AAR not found ($sherpaAar): building without it")

android {
    // Hindi streaming speech (sherpa-onnx); the AAR is in app/libs, not in git (docs/REVIEW_indic_lekhan_asr.md).
    // Without it the app still builds: src/nosherpa holds a SherpaEngine that always fails, so the model's own
    // ear is used for Hindi too.
    sourceSets["main"].java.srcDir(if (sherpaAar.exists()) "src/sherpa/java" else "src/nosherpa/java")
    // 32-bit x86 only: sherpa-onnx ships its own libonnxruntime.so there, clashing with onnxruntime-android's.
    // No phone we target is 32-bit x86 (OPPO arm64, emulator x86_64).
    packaging { jniLibs {
        excludes += "lib/x86/**"
        // -PnoOnnx: a build without ONNX Runtime and sherpa-onnx's native code (the x86 emulator's arm
        // translation crashes loading them). The app then uses the model's ear and keyword search.
        if (project.hasProperty("noOnnx")) excludes += listOf("**/libonnxruntime.so", "**/libonnxruntime4j_jni.so", "**/libsherpa-onnx-jni.so")
    } }
    namespace = "ai.anulm.mobile"
    compileSdk = 36
    defaultConfig {
        applicationId = "ai.anulm.mobile"
        minSdk = 26
        targetSdk = 36
        versionCode = 21
        versionName = "0.6.4"
        ndk { abiFilters += listOf("arm64-v8a") }
    }
    // Release signing: put storeFile/storePassword/keyAlias/keyPassword in android/keystore.properties
    // (git-ignored, never committed). Without it the release build is signed with the debug key and
    // is fit for testing only, not for a store.
    val ks = rootProject.file("keystore.properties").takeIf { it.exists() }?.let { f -> Properties().apply { f.inputStream().use { load(it) } } }
    signingConfigs {
        if (ks != null) create("release") {
            storeFile = rootProject.file(ks.getProperty("storeFile"))
            storePassword = ks.getProperty("storePassword")
            keyAlias = ks.getProperty("keyAlias")
            keyPassword = ks.getProperty("keyPassword")
        }
    }
    buildTypes {
        // The Gemma test app (Pawan, 24 Dec 2026): the debug app plus Gemma (LiteRT-LM) behind the same TextModel as AnuLM,
        // with its own id so it installs beside the app. `assembleGemma`; the debug and release builds do not change.
        create("gemma") {
            initWith(getByName("debug"))
            applicationIdSuffix = ".gemma"
            versionNameSuffix = "-gemma"
            matchingFallbacks += "debug"
        }
        release {
            // R8 shrinks the code and unused resources. ExecuTorch, fbjni, ONNX Runtime, sherpa-onnx and the
            // SDK's SQLite find Java classes from native code by name: proguard-rules.pro keeps them, and
            // drops Log.v/d/i lines (they can print what the child asked). Keep mapping.txt per shipped build.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = if (ks != null) signingConfigs.getByName("release") else signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    androidResources { noCompress += listOf("json") }
    assetPacks += listOf(":model_pack")
    buildFeatures { compose = true; buildConfig = true }
}

dependencies {
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.32.0")  // meaning search (EmbeddingGemma)
    if (sherpaAar.exists()) implementation(files(sherpaAar))  // Hindi speech: ONNX Runtime linked inside
    "gemmaImplementation"("com.google.ai.edge.litertlm:litertlm-android:0.19.1")   // Gemma, the test app only (0.20+ is Java 25 bytecode, past this AGP's D8)
    implementation(project(":anulm-sdk"))       // runtime, gated tools, model downloader
    implementation(project(":anulm-study"))     // on-device event log
    // Page scan and copy check: printed and handwritten text in a photo, on the phone (ML Kit, bundled model, offline).
    implementation("com.google.mlkit:text-recognition-devanagari:16.0.1")
    implementation("com.google.mlkit:text-recognition:16.0.1")   // reads handwritten 0-9 and signs far better (the copy check)
    implementation("com.facebook.soloader:soloader:0.10.5")
    implementation("com.facebook.fbjni:fbjni:0.7.0")

    implementation(platform("androidx.compose:compose-bom:2025.10.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.4")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.4")
    // अनु and the celebrations play Lottie files we make ourselves (tools/lottie); Rive waits for a designer's .riv
    implementation("com.airbnb.android:lottie-compose:6.7.1")

    // JVM unit tests (AgentTest): the real org.json, since Android's is a stub off the phone.
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}

// AgentTest reads the golden plans straight from src/main/assets: rerun it when they change.
tasks.withType<Test>().configureEach { inputs.dir("src/main/assets") }

// LiteRT-LM 0.21 is built with Kotlin 2.4; this build's compiler is 2.2. Only the Gemma test app reads it.
tasks.matching { it.name == "compileGemmaKotlin" }.configureEach {
    (this as org.jetbrains.kotlin.gradle.tasks.KotlinCompile).compilerOptions.freeCompilerArgs.add("-Xskip-metadata-version-check")
}
