package com.anohini.letter.kiosk

import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import android.util.Log
import com.anohini.letter.kiosk.caption.CaptionEngineConfig
import com.anohini.letter.kiosk.caption.FirebaseCaptionEngine
import com.anohini.letter.kiosk.caption.FirebaseTextModel
import com.anohini.letter.kiosk.caption.PrefsLastNoteRouteStore
import com.anohini.letter.kiosk.clock.DebugClockSwitch
import com.anohini.letter.kiosk.clock.PrefsDebugClockStore
import com.anohini.letter.kiosk.faces.FaceController
import com.anohini.letter.kiosk.faces.FaceRegistry
import com.anohini.letter.kiosk.faces.FaceStore
import com.anohini.letter.kiosk.faces.MlKitFaceDetector
import com.anohini.letter.kiosk.household.FirebaseKioskAuth
import com.anohini.letter.kiosk.household.FirestoreCaptionUploader
import com.anohini.letter.kiosk.household.FirestoreHouseholdRepository
import com.anohini.letter.kiosk.household.FirestoreLetterSender
import com.anohini.letter.kiosk.household.FirestoreNoticeWriter
import com.anohini.letter.kiosk.household.FirestorePeopleRepository
import com.anohini.letter.kiosk.household.FirestorePhotoSource
import com.anohini.letter.kiosk.household.HouseholdSession
import com.anohini.letter.kiosk.household.PrefsHouseholdIdStore
import com.anohini.letter.kiosk.letter.DailyLetters
import com.anohini.letter.kiosk.letter.FileLetterStore
import com.anohini.letter.kiosk.letter.FirebaseLetterAuthor
import com.anohini.letter.kiosk.letter.FirebaseSceneAuthor
import com.anohini.letter.kiosk.letter.LETTER_NIGHT_WRITE_FROM
import com.anohini.letter.kiosk.letter.LetterConfig
import com.anohini.letter.kiosk.letter.LetterOutbox
import com.anohini.letter.kiosk.letter.LetterSchedule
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
import com.anohini.letter.kiosk.people.FilePersonLinkStore
import com.anohini.letter.kiosk.people.PeopleSync
import com.anohini.letter.kiosk.pictures.BundledStyleReference
import com.anohini.letter.kiosk.pictures.GeminiPortraitPainter
import com.anohini.letter.kiosk.pipeline.CaptionChangeCheck
import com.anohini.letter.kiosk.pipeline.CaptureGate
import com.anohini.letter.kiosk.pipeline.InferenceThrottle
import com.anohini.letter.kiosk.pipeline.SendPolicy
import com.anohini.letter.kiosk.pipeline.TierCooldown
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull

private const val TAG = "KioskGraph"
private const val LETTER_TAG = "DailyLetter"
private const val PEOPLE_TAG = "PeopleSync"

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
    // Debug only: the room's clock at 7:05 on request (filming a morning), remembered across restarts.
    val debugClock = if (BuildConfig.DEBUG) DebugClockSwitch(PrefsDebugClockStore(appContext)) else null
    val auth = FirebaseKioskAuth()
    val household = HouseholdSession(
        auth = auth,
        repository = FirestoreHouseholdRepository(
            onDeleteFailed = { Log.w(TAG, "Pairing code delete failed", it) }
        ),
        store = PrefsHouseholdIdStore(appContext),
        onFailure = { message, error -> Log.w(TAG, message, error) }
    )
    // The home's people and their portraits, kept in step with Firestore (needs the face registry).
    val people = faceRegistry?.let { createPeopleSync(appContext, it, auth) }
    return KioskViewModel(
        engine = FirebaseCaptionEngine(captionConfig, tierCooldown, referenceFaces = faceRegistry),
        gate = CaptureGate(
            InferenceThrottle(BuildConfig.CAPTION_INTERVAL_MILLIS, SystemClock::elapsedRealtime),
            sendPolicy
        ),
        sendPolicy = sendPolicy,
        changeCheck = CaptionChangeCheck(
            model = FirebaseTextModel(captionConfig, tierCooldown),
            // Captions may name registered people; the cloud tier gets them as "someone".
            registeredNames = { faceRegistry?.names().orEmpty() },
            onFailure = { Log.w(TAG, "Change check failed; sending the caption", it) }
        ),
        motionActivity = motionActivity,
        household = household,
        uploader = FirestoreCaptionUploader(),
        photoSource = FirestorePhotoSource(),
        lateWakeUp = LateWakeUpMonitor(
            rule = LateWakeUpRule(LateWakeUpConfig()),
            motion = motionActivity::snapshot,
            writer = FirestoreNoticeWriter(),
            onFailure = { Log.w(TAG, "Late wake-up notice write failed", it) }
        ),
        // Ano's daily letter: notes kept on the kiosk, one letter at night, sent in the morning.
        letters = createDailyLetters(appContext, captionConfig, tierCooldown, faceRegistry, household, debugClock),
        faces = faceRegistry?.let { registry ->
            FaceController(
                registry = registry,
                frames = frameRequests,
                // Debug only: the owner pushes sample photos here with adb.
                sampleDirectory = if (BuildConfig.DEBUG) appContext.getExternalFilesDir(SAMPLE_FACES_DIR) else null,
                people = people
            )
        },
        people = people,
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
        hungPhotoStore = PrefsHungPhotoStore(appContext),
        // The patch under the clock keeps the last note's route across restarts (route and time only).
        noteRouteStore = PrefsLastNoteRouteStore(appContext),
        debugClock = debugClock
    )
}

/**
 * The daily letter, on the same hybrid route and cooldown as captions. The day's notes and
 * the waiting letter live in `noBackupFilesDir/letter` (never uploaded, synced or backed up);
 * only the finished letter is sent, once the household is ready. Debug builds shorten the
 * dark settle and drop the evening and next-morning rules, so the light can be tried at any
 * hour, and log the letter's text and scene for prompt work; their morning time follows the
 * debug clock ([debugClock], "Clock: 7:05"), and nothing else does.
 */
private fun createDailyLetters(
    context: Context,
    captionConfig: CaptionEngineConfig,
    tierCooldown: TierCooldown,
    faceRegistry: FaceRegistry?,
    household: HouseholdSession,
    debugClock: DebugClockSwitch?
): DailyLetters {
    val sender = FirestoreLetterSender()
    return DailyLetters(
        store = FileLetterStore(FileLetterStore.directory(context.noBackupFilesDir)),
        author = FirebaseLetterAuthor(captionConfig, tierCooldown, registeredNames = { faceRegistry?.names().orEmpty() }),
        // The scene of Ano's illustration, from the finished letter's text (docs/experience.md section 7).
        scenes = FirebaseSceneAuthor(captionConfig, tierCooldown, registeredNames = { faceRegistry?.names().orEmpty() }),
        outbox = LetterOutbox { letter -> sender.send(household.state.mapNotNull { it.householdId }.first(), letter) },
        schedule = LetterSchedule(
            LetterConfig(
                darkSettleMillis = BuildConfig.LETTER_DARK_SETTLE_MILLIS,
                nightWriteFrom = if (BuildConfig.DEBUG) null else LETTER_NIGHT_WRITE_FROM,
                morningSendsNextDayOnly = !BuildConfig.DEBUG
            )
        ),
        upAt = { realMillis -> debugClock?.upAtMillis(realMillis) ?: realMillis },
        log = { message, error -> if (error == null) Log.i(LETTER_TAG, message) else Log.w(LETTER_TAG, message, error) },
        onWritten = { letter ->
            if (BuildConfig.DEBUG) Log.d(LETTER_TAG, "Letter for ${letter.day}: ${letter.text} | scene: ${letter.scene}")
        }
    )
}

/** Debug sample photos (jpg files) are read from the "faces" folder in the external files dir. */
private const val SAMPLE_FACES_DIR = "faces"

/**
 * The home's one list of people (`people`) and their portraits (`portraits`), shared with the
 * family's phones: faces added elsewhere are registered here, and this terminal's people are
 * uploaded and drawn (in the cloud, from the fixed style reference and their face photo;
 * names never go to a model) once a family phone is paired. Which registered name is which
 * person is noted beside the face index in `noBackupFilesDir/faces` (never synced or backed
 * up). Its work runs on its own scope, closed with the face controller.
 */
private fun createPeopleSync(context: Context, registry: FaceRegistry, auth: FirebaseKioskAuth): PeopleSync =
    PeopleSync(
        faces = registry,
        links = FilePersonLinkStore(FaceRegistry.directory(context.noBackupFilesDir)),
        repository = FirestorePeopleRepository(auth),
        painter = GeminiPortraitPainter(),
        // The one style-reference drawing, sent first with every portrait (shared/core, read once).
        styleReference = BundledStyleReference(context),
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
        log = { message, error -> if (error == null) Log.i(PEOPLE_TAG, message) else Log.w(PEOPLE_TAG, message, error) }
    )

/** Reference faces live in `noBackupFilesDir/faces`: never uploaded, synced, or backed up. */
private fun createFaceRegistry(context: Context): FaceRegistry =
    FaceRegistry(
        store = FaceStore(FaceRegistry.directory(context.noBackupFilesDir)),
        detector = MlKitFaceDetector()
    )
