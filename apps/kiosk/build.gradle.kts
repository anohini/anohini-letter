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
        // Send policy (docs/decisions.md): no motion capture while the last sent caption
        // is younger than 10 minutes; a heartbeat caption after 60 minutes without a send.
        buildConfigField("long", "MIN_SEND_INTERVAL_MILLIS", "600000L")
        buildConfigField("long", "HEARTBEAT_INTERVAL_MILLIS", "3600000L")
        // Registered faces named in on-device captions (docs/decisions.md). Set false to turn
        // the feature off: captions then behave exactly as without any registered face.
        buildConfigField("boolean", "FACE_NAMES_ENABLED", "true")
        // Daily letter (docs/decisions.md): the room must stay dark this long before Ano writes it.
        buildConfigField("long", "LETTER_DARK_SETTLE_MILLIS", "600000L")
    }
    buildTypes {
        debug {
            // Faster iteration on the real device; release keeps the spec interval.
            buildConfigField("long", "CAPTION_INTERVAL_MILLIS", "60000L")
            buildConfigField("long", "MIN_SEND_INTERVAL_MILLIS", "60000L")
            buildConfigField("long", "HEARTBEAT_INTERVAL_MILLIS", "300000L")
            buildConfigField("long", "LETTER_DARK_SETTLE_MILLIS", "60000L")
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
    implementation(libs.lifecycle.runtime.compose)
    // Ano's room video: gapless clip playlist (ExoPlayer) drawn into a TextureView.
    implementation(libs.media3.exoplayer)
    // PlayerView, for the debug effect test screens.
    implementation(libs.media3.ui)
    // GL video effect: a photo composited into a tracked grey picture area of a clip.
    implementation(libs.media3.effect)
    // Camera frames for non-AI motion detection (ImageAnalysis). A Preview is bound only
    // while "Add a person" is open, drawn on the kiosk screen and never stored or sent.
    implementation(libs.camera.core)
    implementation(libs.camera.camera2)
    implementation(libs.camera.lifecycle)
    implementation(libs.camera.view)
    // Face detection for registering household faces on the kiosk (bundled model, on-device).
    implementation(libs.mlkit.face.detection)
    // ListenableFuture.await() for ProcessCameraProvider (CameraX 1.4 has no suspend getter).
    implementation(libs.kotlinx.coroutines.guava)
    // Hybrid inference: on-device captioning with cloud fallback (Firebase AI Logic).
    implementation(libs.firebase.ai)
    implementation(libs.firebase.ai.ondevice)
    // Household pairing and caption upload (text only). Versions from the Firebase BoM.
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.firestore)
    implementation(libs.firebase.auth)
    // App Check: required by AI Logic. Debug provider stays out of release builds.
    implementation(libs.firebase.appcheck.playintegrity)
    debugImplementation(libs.firebase.appcheck.debug)
    implementation(libs.kotlinx.coroutines.play.services)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}
