import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.google.services)
}

// Dev-only values from local.properties (git-ignored). All optional:
//   nanowallet.cloudModel=gemini-3.5-flash-lite   # cloud model for fallback + month analysis
//   nanowallet.inferenceMode=PREFER_ON_DEVICE     # PREFER_ON_DEVICE | PREFER_IN_CLOUD | ONLY_ON_DEVICE | ONLY_IN_CLOUD
//   nanowallet.appCheckDebugToken=<uuid>          # debug builds only, see buildTypes.debug
val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
fun devValue(key: String, default: String): String = localProps.getProperty(key, default)

// google-services.json is git-ignored. If missing, copy the committed placeholder so the project
// still configures; AI calls fail at runtime until the real file replaces it.
val googleServicesJson = layout.projectDirectory.file("google-services.json").asFile
if (!googleServicesJson.exists()) {
    layout.projectDirectory.file("google-services.json.template").asFile
        .copyTo(googleServicesJson, overwrite = false)
    logger.warn("NanoWallet: app/google-services.json missing -> copied PLACEHOLDER template. See README.")
}

android {
    namespace = "com.nanowallet.app"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "com.nanowallet.app"
        minSdk = 26 // required by firebase-ai-ondevice (ML Kit Prompt API)
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"

        buildConfigField("String", "CLOUD_MODEL", "\"${devValue("nanowallet.cloudModel", "gemini-3.5-flash-lite")}\"")
        buildConfigField("String", "INFERENCE_MODE", "\"${devValue("nanowallet.inferenceMode", "PREFER_ON_DEVICE")}\"")
    }

    buildTypes {
        debug {
            // Optional fixed App Check debug token (register it ONCE in Firebase console > App Check >
            // Manage debug tokens). Lets every install of this debug APK (emulator, test phone, judges)
            // pass App Check. Leave unset to get the SDK's random per-install token.
            buildConfigField("String", "APP_CHECK_DEBUG_TOKEN", "\"${devValue("nanowallet.appCheckDebugToken", "")}\"")
        }
        release {
            buildConfigField("String", "APP_CHECK_DEBUG_TOKEN", "\"\"")
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        optIn.add("com.google.firebase.ai.type.PublicPreviewAPI")
    }
}


dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    val composeBom = platform(libs.androidx.compose.bom)
    implementation(composeBom)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons)
    debugImplementation(libs.androidx.compose.ui.tooling)

    // On-device storage of parsed transactions
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // Firebase AI Logic: hybrid inference (Gemini Nano on-device, cloud Gemini fallback)
    implementation(libs.firebase.ai)
    implementation(libs.firebase.ai.ondevice)
    ksp(libs.firebase.ai.ksp.processor) // generates firebaseAISchema() for @Generable classes

    // App Check: debug provider for debug builds, Play Integrity for release builds.
    debugImplementation(libs.firebase.appcheck.debug)
    releaseImplementation(libs.firebase.appcheck.playintegrity)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
}
