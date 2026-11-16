plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.google.services)
}

android {
    namespace = "com.anohini.letter.kiosk"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.anohini.letter.kiosk"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
        // Spec: AI inference runs at most once per 5 minutes.
        buildConfigField("long", "CAPTION_INTERVAL_MILLIS", "300000L")
    }
    buildTypes {
        debug {
            // Faster iteration on the real device; release keeps the spec interval.
            buildConfigField("long", "CAPTION_INTERVAL_MILLIS", "60000L")
        }
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(project(":shared:designsystem"))
    implementation(project(":shared:core"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.runtime.ktx)
    implementation(libs.lifecycle.viewmodel.ktx)
    // Camera frames for non-AI motion detection (ImageAnalysis only, no preview).
    implementation(libs.camera.core)
    implementation(libs.camera.camera2)
    implementation(libs.camera.lifecycle)
    // ListenableFuture.await() for ProcessCameraProvider (CameraX 1.4 has no suspend getter).
    implementation(libs.kotlinx.coroutines.guava)
    // Hybrid inference: on-device captioning with cloud fallback (Firebase AI Logic).
    implementation(libs.firebase.ai)
    implementation(libs.firebase.ai.ondevice)
    // Household pairing and caption upload (text only). Versions from the Firebase BoM.
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.firestore)
    implementation(libs.firebase.auth)
    implementation(libs.kotlinx.coroutines.play.services)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}
