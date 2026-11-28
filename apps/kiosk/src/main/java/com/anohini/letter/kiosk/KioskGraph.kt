package com.anohini.letter.kiosk

import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import android.util.Log
import com.anohini.letter.kiosk.caption.CaptionEngineConfig
import com.anohini.letter.kiosk.caption.FirebaseCaptionEngine
import com.anohini.letter.kiosk.caption.FirebaseTextModel
import com.anohini.letter.kiosk.faces.FaceController
import com.anohini.letter.kiosk.faces.FaceRegistry
import com.anohini.letter.kiosk.faces.FaceStore
import com.anohini.letter.kiosk.faces.MlKitFaceDetector
import com.anohini.letter.kiosk.household.FirebaseKioskAuth
import com.anohini.letter.kiosk.household.FirestoreCaptionUploader
import com.anohini.letter.kiosk.household.FirestoreHouseholdRepository
import com.anohini.letter.kiosk.household.FirestoreNoticeWriter
import com.anohini.letter.kiosk.household.FirestorePhotoSource
import com.anohini.letter.kiosk.household.HouseholdSession
import com.anohini.letter.kiosk.household.PrefsHouseholdIdStore
import com.anohini.letter.kiosk.motion.FrameRequests
import com.anohini.letter.kiosk.motion.MotionActivity
import com.anohini.letter.kiosk.night.RoomLightMonitor
import com.anohini.letter.kiosk.room.AnoClipGraph
import com.anohini.letter.kiosk.room.AnoClipResources
import com.anohini.letter.kiosk.room.frame.PrefsHungPhotoStore
import com.anohini.letter.kiosk.room.loadRoomScenes
import com.anohini.letter.kiosk.notice.LateWakeUpConfig
import com.anohini.letter.kiosk.notice.LateWakeUpMonitor
import com.anohini.letter.kiosk.notice.LateWakeUpRule
import com.anohini.letter.kiosk.pipeline.CaptionChangeCheck
import com.anohini.letter.kiosk.pipeline.CaptureGate
import com.anohini.letter.kiosk.pipeline.InferenceThrottle
import com.anohini.letter.kiosk.pipeline.SendPolicy
import com.anohini.letter.kiosk.pipeline.TierCooldown

private const val TAG = "KioskGraph"

/** Composition root: wires the production (Firebase) implementations into the view model. */
fun createKioskViewModel(context: Context): KioskViewModel {
    val appContext = context.applicationContext
    // Captioning and the change check share one config, so they share one processing route.
    val captionConfig = CaptionEngineConfig(privacyFirst = false)
    // One cooldown for both: an on-device (AICore) failure applies to captioning and the change check.
    val tierCooldown = TierCooldown(clock = SystemClock::elapsedRealtime)
    val sendPolicy = SendPolicy(
        minSendIntervalMillis = BuildConfig.MIN_SEND_INTERVAL_MILLIS,
        heartbeatIntervalMillis = BuildConfig.HEARTBEAT_INTERVAL_MILLIS,
        clock = SystemClock::elapsedRealtime
    )
    val motionActivity = MotionActivity()
    val clipResources = AnoClipResources(appContext)
    val frameRequests = FrameRequests<Bitmap>()
    // Off switch: without a registry, captions behave exactly as before faces existed.
    val faceRegistry = if (BuildConfig.FACE_NAMES_ENABLED) createFaceRegistry(appContext) else null
    return KioskViewModel(
        engine = FirebaseCaptionEngine(captionConfig, tierCooldown, referenceFaces = faceRegistry),
        gate = CaptureGate(
            InferenceThrottle(BuildConfig.CAPTION_INTERVAL_MILLIS, SystemClock::elapsedRealtime),
            sendPolicy
        ),
        sendPolicy = sendPolicy,
        changeCheck = CaptionChangeCheck(
            model = FirebaseTextModel(captionConfig, tierCooldown),
            onFailure = { Log.w(TAG, "Change check failed; sending the caption", it) }
        ),
        motionActivity = motionActivity,
        household = HouseholdSession(
            auth = FirebaseKioskAuth(),
            repository = FirestoreHouseholdRepository(
                onDeleteFailed = { Log.w(TAG, "Pairing code delete failed", it) }
            ),
            store = PrefsHouseholdIdStore(appContext),
            onFailure = { message, error -> Log.w(TAG, message, error) }
        ),
        uploader = FirestoreCaptionUploader(),
        photoSource = FirestorePhotoSource(),
        lateWakeUp = LateWakeUpMonitor(
            rule = LateWakeUpRule(LateWakeUpConfig()),
            motion = motionActivity::snapshot,
            writer = FirestoreNoticeWriter(),
            onFailure = { Log.w(TAG, "Late wake-up notice write failed", it) }
        ),
        faces = faceRegistry?.let { registry ->
            FaceController(
                registry = registry,
                frames = frameRequests,
                // Debug only: the owner pushes sample photos here with adb.
                sampleDirectory = if (BuildConfig.DEBUG) appContext.getExternalFilesDir(SAMPLE_FACES_DIR) else null
            )
        },
        frameRequests = frameRequests,
        tierCooldown = tierCooldown,
        // Night and morning in Ano's room, and the night theme, follow the room's light (the camera's mean luma).
        roomLight = RoomLightMonitor(),
        // Ano's room plays the motion-2 clips that are imported (looked up by name).
        clipGraph = AnoClipGraph.onlyAvailable(clipResources::isAvailable),
        clipResources = clipResources::resolve,
        loadScenes = { stage -> loadRoomScenes(appContext, stage) },
        wallPictures = debugWallPictures(),
        // The photo on the wall survives a restart (only its id is kept on the device).
        hungPhotoStore = PrefsHungPhotoStore(appContext)
    )
}

/** Debug sample photos (jpg files) are read from the "faces" folder in the external files dir. */
private const val SAMPLE_FACES_DIR = "faces"

/** Reference faces live in `noBackupFilesDir/faces`: never uploaded, synced, or backed up. */
private fun createFaceRegistry(context: Context): FaceRegistry =
    FaceRegistry(
        store = FaceStore(FaceRegistry.directory(context.noBackupFilesDir)),
        detector = MlKitFaceDetector()
    )
