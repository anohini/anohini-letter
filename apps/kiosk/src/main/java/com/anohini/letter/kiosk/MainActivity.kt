package com.anohini.letter.kiosk

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Log
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.anohini.letter.designsystem.AnohiniTheme
import com.anohini.letter.kiosk.caption.CaptionEngineConfig
import com.anohini.letter.kiosk.caption.FirebaseCaptionEngine
import com.anohini.letter.kiosk.household.FirebaseKioskAuth
import com.anohini.letter.kiosk.household.FirestoreCaptionUploader
import com.anohini.letter.kiosk.household.FirestoreHouseholdRepository
import com.anohini.letter.kiosk.household.HouseholdSession
import com.anohini.letter.kiosk.household.PrefsHouseholdIdStore
import com.anohini.letter.kiosk.motion.KioskCamera
import com.anohini.letter.kiosk.motion.MotionAnalyzer
import com.anohini.letter.kiosk.ui.CameraAccess
import com.anohini.letter.kiosk.ui.KioskHomeScreen

private const val TAG = "KioskMainActivity"

/**
 * Home terminal (kiosk).
 *
 * Idle state is a photo frame: family photos fill the screen, with the clock and
 * a one-line family message overlaid. A black screen is never shown.
 * Motion (non-AI, front camera) triggers captioning; the caption model runs
 * on-device first (Firebase AI Logic, PREFER_ON_DEVICE) and the raw frame is discarded.
 *
 * Kiosk form: Lock Task only (startLockTask). No Device Owner provisioning,
 * so the same build runs on any stock device for judging.
 *
 * Household: anonymous sign-in, a 6-digit pairing code on screen until a family
 * member joins, and caption text uploaded to Firestore (never images).
 *
 * TODO(hackathon): photo frame slideshow from synced FramePhotos.
 */
class MainActivity : ComponentActivity() {

    private val viewModel: KioskViewModel by viewModels {
        viewModelFactory {
            initializer {
                KioskViewModel(
                    engine = FirebaseCaptionEngine(CaptionEngineConfig(privacyFirst = false)),
                    captionIntervalMillis = BuildConfig.CAPTION_INTERVAL_MILLIS,
                    household = HouseholdSession(
                        auth = FirebaseKioskAuth(),
                        repository = FirestoreHouseholdRepository(
                            onDeleteFailed = { Log.w(TAG, "Pairing code delete failed", it) }
                        ),
                        store = PrefsHouseholdIdStore(applicationContext),
                        onFailure = { message, error -> Log.w(TAG, message, error) }
                    ),
                    uploader = FirestoreCaptionUploader()
                )
            }
        }
    }

    private val camera by lazy { KioskCamera(applicationContext) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent {
            AnohiniTheme(kiosk = true) {
                KioskRoute(
                    viewModel = viewModel,
                    hasCameraPermission = ::hasCameraPermission,
                    startCamera = ::startCamera
                )
            }
        }
        // Pin the app for unattended use. Exits with the system pinning gesture + PIN.
        // Debug builds skip pinning so the device stays usable while testing.
        if (!BuildConfig.DEBUG) startLockTask()
    }

    override fun onDestroy() {
        camera.shutdown()
        super.onDestroy()
    }

    private fun hasCameraPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED

    private fun startCamera() {
        val analyzer = MotionAnalyzer(
            gate = viewModel.gate,
            onFrame = viewModel::onFrameCaptured
        )
        camera.start(owner = this, analyzer = analyzer, onError = viewModel::onCameraError)
    }
}

@Composable
private fun KioskRoute(
    viewModel: KioskViewModel,
    hasCameraPermission: () -> Boolean,
    startCamera: () -> Unit
) {
    var cameraAccess by remember {
        mutableStateOf(if (hasCameraPermission()) CameraAccess.GRANTED else CameraAccess.PENDING)
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        cameraAccess = if (granted) CameraAccess.GRANTED else CameraAccess.DENIED
    }
    LaunchedEffect(Unit) {
        if (cameraAccess == CameraAccess.PENDING) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }
    LaunchedEffect(cameraAccess) {
        if (cameraAccess == CameraAccess.GRANTED) startCamera()
    }
    val state by viewModel.state.collectAsState()
    KioskHomeScreen(
        state = state,
        cameraAccess = cameraAccess,
        onDebugTap = if (BuildConfig.DEBUG) viewModel::requestImmediateCapture else null
    )
}
