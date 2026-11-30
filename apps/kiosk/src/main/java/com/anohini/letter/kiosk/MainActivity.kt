package com.anohini.letter.kiosk

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.anohini.letter.designsystem.AnohiniTheme
import com.anohini.letter.kiosk.faces.FaceController
import com.anohini.letter.kiosk.motion.KioskCamera
import com.anohini.letter.kiosk.motion.LivePreview
import com.anohini.letter.kiosk.motion.MotionAnalyzer
import com.anohini.letter.kiosk.photos.HomePhoto
import com.anohini.letter.kiosk.room.RoomPhase
import com.anohini.letter.kiosk.ui.CameraAccess
import com.anohini.letter.kiosk.ui.DebugScreen
import com.anohini.letter.kiosk.ui.FaceMenu
import com.anohini.letter.kiosk.ui.HomeBackground
import com.anohini.letter.kiosk.ui.KioskActions
import com.anohini.letter.kiosk.ui.KioskHomeScreen
import com.anohini.letter.kiosk.ui.LargeWallPhoto
import com.anohini.letter.kiosk.ui.LocalRoomClock
import com.anohini.letter.kiosk.ui.MenuEntry

/**
 * Home terminal (kiosk).
 *
 * Idle state is Ano's room (her video, with the clock and the latest caption on the
 * wall above her), or, chosen in the menu, a photo frame of the family's photos.
 * A black screen is never shown.
 * Motion (non-AI, front camera) triggers captioning; the caption model runs
 * on-device first (Firebase AI Logic, PREFER_ON_DEVICE) and the raw frame is discarded.
 *
 * Kiosk form: Lock Task only (startLockTask). No Device Owner provisioning,
 * so the same build runs on any stock device for judging.
 *
 * Household: anonymous sign-in, a 6-digit pairing code on screen until a family
 * member joins (or on request from the menu), caption text uploaded to Firestore
 * under the send policy (never images), the family's photos as the idle slideshow,
 * and the late wake-up notice rule.
 */
class MainActivity : ComponentActivity() {

    private val viewModel: KioskViewModel by viewModels {
        viewModelFactory {
            initializer { createKioskViewModel(applicationContext) }
        }
    }

    private val camera by lazy { KioskCamera(applicationContext) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent {
            // Deep Indigo ground while Ano's room shows the night (the room went dark, or debug
            // "Night now"): it switches on the first frame of the room's cut, not before it.
            val shownPhase by viewModel.roomShownPhase.collectAsState()
            // Real time, or (debug, "Clock: 7:05") the room's clock set to 7:05 and running on.
            val roomClock by viewModel.roomClock.collectAsState()
            AnohiniTheme(kiosk = true, night = shownPhase == RoomPhase.NIGHT) {
                CompositionLocalProvider(LocalRoomClock provides roomClock) {
                    KioskRoute(
                        viewModel = viewModel,
                        hasCameraPermission = ::hasCameraPermission,
                        startCamera = ::startCamera,
                        livePreview = camera
                    )
                }
            }
        }
        // Pin the app for unattended use. Exits with the system pinning gesture + PIN.
        // Debug builds skip pinning so the device stays usable while testing.
        if (!BuildConfig.DEBUG) startLockTask()
    }

    override fun onResume() {
        super.onResume()
        // Back in front: forget on-device failures seen while in the background.
        viewModel.onAppForeground()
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
            onFrame = viewModel::onFrameCaptured,
            onFrameObserved = viewModel.motionActivity::onFrameObserved,
            onMotion = viewModel.motionActivity::onMotion,
            onLuma = viewModel::onRoomLuma,
            frameRequests = viewModel.frameRequests
        )
        camera.start(owner = this, analyzer = analyzer, onError = viewModel::onCameraError)
    }
}

@Composable
private fun KioskRoute(
    viewModel: KioskViewModel,
    hasCameraPermission: () -> Boolean,
    startCamera: () -> Unit,
    livePreview: LivePreview
) {
    // Saved across rotation, so turning the device never asks for the camera again
    // after the person has already answered.
    var cameraAccess by rememberSaveable {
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
    // Ano's room by default; the family photos on request from the menu. Not persisted.
    var background by rememberSaveable { mutableStateOf(HomeBackground.ROOM) }
    val state by viewModel.state.collectAsState()
    val photos by viewModel.photos.collectAsState()
    val faceMenu = viewModel.faces?.let { rememberFaceMenu(it, livePreview) }
    // Debug builds only: a test screen covers the room while it plays.
    var openTest by remember { mutableStateOf<DebugScreen?>(null) }
    Box(modifier = Modifier.fillMaxSize()) {
        KioskHome(state, photos, cameraAccess, viewModel, faceMenu, background, { background = it }) { openTest = it }
        openTest?.content?.invoke { openTest = null }
    }
}

@Composable
private fun KioskHome(
    state: KioskUiState,
    photos: List<HomePhoto>,
    cameraAccess: CameraAccess,
    viewModel: KioskViewModel,
    faceMenu: FaceMenu?,
    background: HomeBackground,
    onShowBackground: (HomeBackground) -> Unit,
    onOpenTest: (DebugScreen) -> Unit
) {
    KioskHomeScreen(
        state = state,
        photos = photos,
        cameraAccess = cameraAccess,
        actions = KioskActions(
            onPairAnotherPhone = viewModel::pairAnotherPhone,
            onPairingDone = viewModel::dismissExtraPairing,
            onDebugCapture = if (BuildConfig.DEBUG) viewModel::requestImmediateCapture else null,
            onShowBackground = onShowBackground,
            onDebugFamilyMessage = if (BuildConfig.DEBUG) viewModel::showSampleFamilyMessage else null,
            debugTests = debugScreens.map { test -> MenuEntry(test.label) { onOpenTest(test) } },
            onDebugNight = if (BuildConfig.DEBUG) viewModel::nightNow else null,
            onDebugMorning = if (BuildConfig.DEBUG) viewModel::morningNow else null,
            onDebugWriteLetter = if (BuildConfig.DEBUG) viewModel::writeLetterNow else null,
            onDebugSendLetter = if (BuildConfig.DEBUG) viewModel::sendLetterNow else null,
            onDebugWallPhoto = if (BuildConfig.DEBUG) viewModel::changeWallPhotoNow else null,
            onDebugPostLetter = if (BuildConfig.DEBUG) viewModel::postLetterNow else null,
            onDebugNihi = if (BuildConfig.DEBUG) viewModel::nihiComesNow else null,
            onDebugToggleRealWallPhotos = if (BuildConfig.DEBUG) viewModel::toggleRealWallPhotos else null,
            debugRealWallPhotos = viewModel.wallUsesRealPhotos.collectAsState().value,
            onDebugToggleClock = if (BuildConfig.DEBUG) viewModel::toggleDebugClock else null,
            debugClockSet = viewModel.roomClock.collectAsState().value.isSet
        ),
        background = background,
        director = viewModel.ano,
        roomFade = viewModel.roomFade,
        roomVideo = viewModel.roomVideo,
        faceMenu = faceMenu,
        wallWords = viewModel.wallWords.collectAsState().value,
        largePhoto = LargeWallPhoto(hung = viewModel.hungWallPhoto.collectAsState().value, decode = viewModel::decodeLargeWallPhoto)
    )
}

@Composable
private fun rememberFaceMenu(faces: FaceController, livePreview: LivePreview): FaceMenu {
    val faceState by faces.state.collectAsState()
    return FaceMenu(
        state = faceState,
        // Drawing for Ano's pictures stays off until its switch is designed (owner OKs the mockups first).
        onRemember = { name -> faces.remember(name, drawInPictures = false) },
        onForget = faces::forget,
        // Debug builds only (the sample directory is null in release).
        onImportSamples = if (faces.sampleDirectory != null) faces::importSamples else null,
        onDialogOpened = {
            faces.clearMessage()
            // Quiet: reads character/main only while someone is in Ano's pictures.
            faces.checkPictures()
        },
        // Face crops for the People panel, read on this terminal only.
        loadFace = faces::loadFace,
        // "Add a person"'s live picture: drawn on this screen only, never kept or sent.
        livePreview = livePreview
    )
}
