package com.anohini.letter.kiosk

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.anohini.letter.core.CaptionEntry
import com.anohini.letter.kiosk.caption.CaptionEngine
import com.anohini.letter.kiosk.caption.DroppedCaptionException
import com.anohini.letter.kiosk.caption.LastNoteRouteStore
import com.anohini.letter.kiosk.caption.toEntry
import com.anohini.letter.kiosk.caption.writtenRoute
import com.anohini.letter.kiosk.clock.DebugClock
import com.anohini.letter.kiosk.clock.DebugClockSwitch
import com.anohini.letter.kiosk.faces.FaceController
import com.anohini.letter.kiosk.household.CaptionUploader
import com.anohini.letter.kiosk.household.HouseholdSession
import com.anohini.letter.kiosk.people.PeopleHousehold
import com.anohini.letter.kiosk.people.PeopleSync
import com.anohini.letter.kiosk.letter.DailyLetters
import com.anohini.letter.kiosk.letter.debugText
import com.anohini.letter.kiosk.motion.FrameRequests
import com.anohini.letter.kiosk.motion.MotionActivity
import com.anohini.letter.kiosk.night.RoomLightMonitor
import com.anohini.letter.kiosk.notice.LateWakeUpMonitor
import com.anohini.letter.kiosk.photos.HomePhoto
import com.anohini.letter.kiosk.photos.PhotoSource
import com.anohini.letter.kiosk.photos.decodeForFrame
import com.anohini.letter.kiosk.photos.decodeSampled
import com.anohini.letter.kiosk.room.AnoClipGraph
import com.anohini.letter.kiosk.room.AnoDirector
import com.anohini.letter.kiosk.room.AnoPose
import com.anohini.letter.kiosk.room.AutoWriting
import com.anohini.letter.kiosk.room.ClipGraph
import com.anohini.letter.kiosk.room.DailyLetterPost
import com.anohini.letter.kiosk.room.RoomFade
import com.anohini.letter.kiosk.room.RoomNight
import com.anohini.letter.kiosk.room.RoomPhase
import com.anohini.letter.kiosk.room.RoomScenes
import com.anohini.letter.kiosk.room.RoomScenesState
import com.anohini.letter.kiosk.room.RoomStage
import com.anohini.letter.kiosk.room.RoomVideoSetup
import com.anohini.letter.kiosk.room.ShownCut
import com.anohini.letter.kiosk.room.composite.Motion2WallFrame
import com.anohini.letter.kiosk.room.composite.matForWall
import com.anohini.letter.kiosk.room.frame.HungPhotoStore
import com.anohini.letter.kiosk.room.frame.HungWallPhoto
import com.anohini.letter.kiosk.room.frame.WallFrameClips
import com.anohini.letter.kiosk.room.frame.WallFrameRunner
import com.anohini.letter.kiosk.room.frame.hungWallPhotoFor
import com.anohini.letter.kiosk.room.frame.mayStartFramePlan
import com.anohini.letter.kiosk.room.frame.wallNotes
import com.anohini.letter.kiosk.room.frame.wallWordsFor
import com.anohini.letter.kiosk.room.isAtRestForNight
import com.anohini.letter.kiosk.room.mayPostDailyLetter
import com.anohini.letter.kiosk.room.nihi.NihiVisitClips
import com.anohini.letter.kiosk.room.nihi.NihiVisitRunner
import com.anohini.letter.kiosk.room.nihi.mayStartNihiVisit
import com.anohini.letter.kiosk.pipeline.CaptionChangeCheck
import com.anohini.letter.kiosk.pipeline.CaptureGate
import com.anohini.letter.kiosk.pipeline.CaptureReason
import com.anohini.letter.kiosk.pipeline.SendPolicy
import com.anohini.letter.kiosk.pipeline.TierCooldown
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

private const val TAG = "KioskViewModel"

/** The family photo on the wall is decoded about this large (the frame's picture is about 500 x 360 video pixels). */
private const val WALL_PHOTO_DECODE_PX = 1024

/** Wait before re-attaching the photo listener after an error (e.g. offline at start). */
private const val PHOTO_RETRY_DELAY_MILLIS = 30_000L

/**
 * The wall's picture ids: the family's [photos] (null until they have loaded) while [real]
 * or without sample pictures ([sampleIds] null), else the sample pictures' ids.
 */
internal fun wallPictureIds(photos: List<HomePhoto>?, real: Boolean, sampleIds: List<String>?): List<String>? =
    if (real || sampleIds == null) photos?.map(HomePhoto::id) else sampleIds

/**
 * Caption pipeline state holder: frame -> caption -> on-screen timeline -> send
 * decision -> Firestore. Also runs the household's photo frame listener and the
 * late wake-up rule once the household is ready, and Ano's daily letter (every note
 * kept on the kiosk, one letter written at night, sent in the morning, and posted by Ano
 * in the room once it has gone out).
 *
 * [household] and everything that needs Firestore are optional and run beside
 * captioning: if sign-in or Firestore is unavailable, captions still appear on screen.
 */
class KioskViewModel(
    private val engine: CaptionEngine,
    val gate: CaptureGate,
    private val sendPolicy: SendPolicy,
    private val changeCheck: CaptionChangeCheck,
    val motionActivity: MotionActivity,
    private val household: HouseholdSession? = null,
    private val uploader: CaptionUploader? = null,
    private val photoSource: PhotoSource? = null,
    private val lateWakeUp: LateWakeUpMonitor? = null,
    /** Ano's daily letter; follows the room's night and morning ([roomPhase]). Null: no letter. */
    private val letters: DailyLetters? = null,
    /** Registered faces (menu "People"); null when FACE_NAMES_ENABLED is off. */
    val faces: FaceController? = null,
    /** The home's people and portraits, followed while there is a household ([household]); null: faces stay here only. */
    private val people: PeopleSync? = null,
    /** One-shot frame requests served by the camera analyzer before the caption gate. */
    val frameRequests: FrameRequests<Bitmap> = FrameRequests(),
    /** Shared on-device tier cooldown; cleared when the kiosk returns to the foreground. */
    private val tierCooldown: TierCooldown? = null,
    /**
     * The room's light seen by the camera ([onRoomLuma]); night and morning in Ano's room
     * (and the night theme) follow it. Null: always day.
     */
    private val roomLight: RoomLightMonitor? = null,
    /** Ano's clips that are imported (the motion-2 graph limited to them). */
    clipGraph: ClipGraph = AnoClipGraph,
    /** Raw clips by name, for the room video. Null: no room video (tests). */
    clipResources: ((String) -> Int?)? = null,
    /** Loads the room video's GL effects (off the main thread). Null: the video plays without them. */
    loadScenes: (suspend (RoomStage) -> RoomScenes?)? = null,
    /**
     * Debug builds: sample pictures the wall can show instead of the family's photos, on
     * request only ([toggleRealWallPhotos]); the wall starts on the family's photos. Null: only
     * the family's photos.
     */
    private val wallPictures: List<Pair<String, Bitmap>>? = null,
    /** Remembers the photo on the wall across restarts. Null: not remembered (every start hangs the first photo). */
    hungPhotoStore: HungPhotoStore? = null,
    /**
     * Remembers the last note's route across restarts, for the patch under the clock. Null:
     * not remembered (the patch is empty after a start until the first note).
     */
    private val noteRouteStore: LastNoteRouteStore? = null,
    /**
     * Debug builds: the room clock's "Clock: now" / "Clock: 7:05" switch (the daily letter
     * shares it for its morning time). Null (release builds): the room's clock is real time.
     */
    private val debugClock: DebugClockSwitch? = null,
    private val wallClock: () -> Long = System::currentTimeMillis,
    private val newId: () -> String = { UUID.randomUUID().toString() }
) : ViewModel() {

    private val _state = MutableStateFlow(KioskUiState(earlierNote = noteRouteStore?.load()))
    val state: StateFlow<KioskUiState> = _state.asStateFlow()

    /**
     * Family photos for the idle photo frame, newest first. Never camera frames. Null until
     * the first snapshot of the household's photos (from Firestore's cache or the server).
     */
    private val _photos = MutableStateFlow<List<HomePhoto>?>(null)
    val photos: StateFlow<List<HomePhoto>> =
        _photos.map { it.orEmpty() }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** The room's state shared with the video's GL effects: the wall frame, the clips playing, decoded photos. */
    private val stage = RoomStage(WallFrameClips.motion2(clipGraph))

    /** Ano's clip state machine for the room video; kept here so it survives rotation. */
    val ano: AnoDirector = AnoDirector(clipGraph) { stage.frameHung }

    private val _roomScenes = MutableStateFlow<RoomScenesState>(RoomScenesState.Loading)

    /** The director's cut the room's video shows: its playlist reports each cut on the cut's first frame. */
    private val shownCut = ShownCut()

    /** What the room video needs; null without clip resources (tests). */
    val roomVideo: RoomVideoSetup? = clipResources?.let { RoomVideoSetup(stage, it, _roomScenes.asStateFlow(), shownCut) }

    /**
     * The wall shows the family's photos from the start, in every build (owner, 2026-11-29);
     * debug builds switch to the sample pictures only on request.
     */
    private val _wallUsesRealPhotos = MutableStateFlow(true)

    /** Debug builds: whether the wall shows the family's photos (true from the start) instead of the sample pictures. */
    val wallUsesRealPhotos: StateFlow<Boolean> = _wallUsesRealPhotos.asStateFlow()

    /** What the room's felt clock shows: real time, or (debug, on request) 7:05 running on ([DebugClock]). */
    val roomClock: StateFlow<DebugClock> = debugClock?.clock ?: MutableStateFlow(DebugClock.REAL).asStateFlow()

    /**
     * The pictures for the wall: the family's photos, or (debug, on request) the sample
     * pictures; ids, newest first ([wallPictureIds]). Null while the family's photos have
     * not loaded yet. One source ([_photos]), so "loaded" and the ids always change together.
     * A sample picture saved as hung by an earlier run is not among the family's photos, so
     * it is not restored: the first family photo is hung once they load.
     */
    private val wallPhotoIds: StateFlow<List<String>?> = wallPictures?.map { it.first }.let { sampleIds ->
        combine(_photos, _wallUsesRealPhotos) { photos, real -> wallPictureIds(photos, real, sampleIds) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, wallPictureIds(_photos.value, _wallUsesRealPhotos.value, sampleIds))
    }


    /** Ano writes while a note is written ([AutoWriting]); read and written on the main thread only. */
    private var autoWriting = AutoWriting()

    /** The fade through dark over the room (the wall photo restored or taken down; night and morning cut without it). */
    val roomFade: RoomFade = RoomFade()

    /** Nihi's visit clips in the director's graph; null while any is missing (then he never comes). */
    private val nihiClips: NihiVisitClips? = NihiVisitClips.motion2(ano.graph)

    /**
     * Night and morning in the room; runs on the main thread (viewModelScope), like the director.
     * The night does not cut into Nihi's visit: its cut waits until he has gone, at most a minute,
     * and then, mid-motion, until she comes to rest (at most 15 s), so from the day rest only the
     * light changes. What the room shows turns once the room's video has drawn the cut (at most a
     * second later).
     */
    private val roomNight = RoomNight(
        ano,
        viewModelScope,
        shownCut.id,
        busy = { nihiClips?.inProgress(it) == true },
        settled = ::isAtRestForNight
    )

    /** Day or night in Ano's room for the scheduling rules: it turns at once (and so debug "Night now"). */
    val roomPhase: StateFlow<RoomPhase> = roomNight.phase

    /**
     * Day or night as the room shows it: it turns on the first frame of the night's and the
     * morning's cut (the room's video reports it), not before; the night theme follows it.
     */
    val roomShownPhase: StateFlow<RoomPhase> = roomNight.shownPhase

    private val wallFrames = WallFrameRunner(
        director = ano,
        stage = stage,
        photoIds = wallPhotoIds,
        prepare = { id -> prepareWallPicture(id, wallPictures) },
        allowed = { mayStartFramePlan(it, night = roomNight.phase.value == RoomPhase.NIGHT, writing = autoWriting.active) },
        fade = roomFade,
        store = hungPhotoStore
    )

    /**
     * The family's few words for the felt card under the room clock, while their photo
     * hangs ([wallWordsFor]). Debug builds: the menu's sample stands in as the words of
     * any wall picture without its own ([wallNotes]).
     */
    val wallWords: StateFlow<KioskMessage?> = combine(
        stage.wallFrame,
        roomNight.phase,
        wallPhotoIds,
        _photos,
        _state.map { it.familyMessage }.distinctUntilChanged()
    ) { frame, phase, ids, photos, sample ->
        val wallIds = ids.orEmpty()
        wallWordsFor(frame, phase, wallIds, wallNotes(photos.orEmpty(), wallIds, sample))
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /**
     * The photo that hangs on the wall now, which a tap on the frame shows large, with its
     * words ([hungWallPhotoFor]: day and night, not while she carries a frame, not once the
     * family deleted it). Debug builds: the menu's sample stands in as its words, as on the card.
     */
    val hungWallPhoto: StateFlow<HungWallPhoto?> = combine(
        stage.wallFrame,
        wallPhotoIds,
        _photos,
        _state.map { it.familyMessage }.distinctUntilChanged()
    ) { frame, ids, photos, sample ->
        val wallIds = ids.orEmpty()
        hungWallPhotoFor(frame, wallIds, wallNotes(photos.orEmpty(), wallIds, sample))
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Nihi, the postal cat, collects the letters Ano posts; null without his clips. Main thread. */
    private val nihiVisits: NihiVisitRunner? = nihiClips?.let { clips ->
        NihiVisitRunner(
            director = ano,
            clips = clips,
            allowed = { mayStartNihiVisit(it, night = roomNight.phase.value == RoomPhase.NIGHT, writing = autoWriting.active) }
        )
    }

    /**
     * Ano posts the daily letter once it has gone out (the morning's send, or any other),
     * when she is at her desk after the morning's walk-in and stretch; Nihi then comes for it
     * as for any posted letter. Main thread.
     */
    private val dailyLetterPost = DailyLetterPost(ano) {
        mayPostDailyLetter(
            it,
            night = roomNight.phase.value == RoomPhase.NIGHT,
            writing = autoWriting.active,
            inRoomSequence = roomNight.inSequence
        )
    }

    init {
        household?.let { session ->
            viewModelScope.launch { session.run() }
            viewModelScope.launch {
                session.state.collect { householdState -> _state.update { it.withHousehold(householdState) } }
            }
            launchPerHousehold(session) { householdId -> listenToPhotos(householdId) }
            lateWakeUp?.let { monitor -> launchPerHousehold(session) { monitor.run(it) } }
            // Uploads and drawings only once a family phone is paired (people-spec).
            people?.let { sync ->
                viewModelScope.launch(Dispatchers.Default) {
                    sync.run(session.state.map { PeopleHousehold(it.householdId, paired = it.hasFamilyMember) })
                }
            }
        }
        roomLight?.let { light -> followRoomLight(light) }
        letters?.let { runner -> runLetters(runner) }
        debugClock?.let { switch ->
            viewModelScope.launch { switch.clock.collect { clock -> _state.update { it.withClock(clock.debugText()) } } }
        }
        if (roomVideo != null) {
            viewModelScope.launch(Dispatchers.IO) {
                val scenes = loadScenes?.invoke(stage)
                _roomScenes.value = scenes?.let { RoomScenesState.Ready(it) } ?: RoomScenesState.Unavailable
            }
            viewModelScope.launch { wallFrames.run() }
            nihiVisits?.let { runner -> viewModelScope.launch { runner.run() } }
        }
    }

    /** Debug only: switch the wall between the family's photos and the sample pictures (the hung one fades off). */
    fun toggleRealWallPhotos() {
        _wallUsesRealPhotos.update { !it }
    }

    /** Debug only: the room's clock to 7:05 now (then running on), or back to real time at once. */
    fun toggleDebugClock() {
        debugClock?.toggle()
    }

    /** Debug only: the next change of the wall photo now (hang the first, or swap), if she is free. */
    fun changeWallPhotoNow() {
        viewModelScope.launch { wallFrames.changeNow() }
    }

    /**
     * Debug only: Ano posts a letter into the mailbox now (writing first if she is not), without
     * writing or sending a note; Nihi then counts it like any posting.
     */
    fun postLetterNow() {
        ano.request(AnoPose.LETTER_DONE)
    }

    /** Debug only: Nihi comes for the letters in the mailbox now (once she is free); nothing without a letter. */
    fun nihiComesNow() {
        nihiVisits?.comeNow()
    }

    /**
     * Decodes the wall picture [id] into the stage for the GL effects; false if it cannot be.
     * Portrait and square pictures are matted to the print's shape ([matForWall]), so every
     * effect shows them whole; landscape ones go in as they are (cropped to fill).
     */
    private suspend fun prepareWallPicture(id: String, pictures: List<Pair<String, Bitmap>>?): Boolean {
        val picture = decodeWallPicture(id, pictures) ?: return false
        val printAspect = wallPrintAspect()
        val bitmap = withContext(Dispatchers.Default) { matForWall(picture, printAspect) }
        stage.photos = stage.photos + (id to bitmap)
        return true
    }

    private suspend fun decodeWallPicture(id: String, pictures: List<Pair<String, Bitmap>>?): Bitmap? {
        pictures?.firstOrNull { it.first == id }?.let { return it.second }
        val photo = _photos.value?.firstOrNull { it.id == id } ?: return null
        return withContext(Dispatchers.Default) { decodeSampled(photo.jpeg, WALL_PHOTO_DECODE_PX, WALL_PHOTO_DECODE_PX) }
    }

    /**
     * The wall picture [id] whole (never matted or cropped) for the large view on a screen of
     * [widthPx] x [heightPx]: the family's photo decoded just large enough for it
     * ([decodeForFrame]), or (debug) the sample picture; null if it cannot be decoded.
     */
    suspend fun decodeLargeWallPhoto(id: String, widthPx: Int, heightPx: Int): Bitmap? {
        wallPictures?.firstOrNull { it.first == id }?.let { return it.second }
        val photo = _photos.value?.firstOrNull { it.id == id } ?: return null
        return try {
            withContext(Dispatchers.Default) { decodeForFrame(photo.jpeg, widthPx, heightPx) }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w(TAG, "Wall photo $id could not be decoded for the large view", error)
            null
        }
    }

    /** The print's shape the effects crop the wall photo to; the overlay hole's until the scenes are loaded. */
    private fun wallPrintAspect(): Float =
        (_roomScenes.value as? RoomScenesState.Ready)?.scenes?.printAspect ?: Motion2WallFrame.HOLE_PRINT_ASPECT

    /** Debug only: Ano writes the daily letter now, from today's notes so far (they are then deleted). */
    fun writeLetterNow() {
        letters?.let { runner -> viewModelScope.launch(Dispatchers.IO) { runner.writeNow() } }
    }

    /** Debug only: the waiting letter goes out now, as if the morning were now. */
    fun sendLetterNow() {
        letters?.let { runner -> viewModelScope.launch(Dispatchers.IO) { runner.sendNow() } }
    }

    /**
     * The letter follows the room's night and morning (the phase turns at once, like the
     * scheduling rules); its files are read and written off the main thread. The debug line
     * shows its state (counts and days, never its text).
     */
    private fun runLetters(runner: DailyLetters) {
        viewModelScope.launch(Dispatchers.IO) { runner.run(roomNight.phase) }
        viewModelScope.launch { runner.status.collect { status -> _state.update { it.withLetter(status.debugText()) } } }
        if (roomVideo != null) {
            viewModelScope.launch { dailyLetterPost.run() }
            // Each letter delivered since start (a count: a send before this collects is not lost).
            viewModelScope.launch { runner.sent.filter { it > 0 }.collect { dailyLetterPost.letterSent() } }
        }
    }

    /** Debug only: night in the room now (until "Morning now", or the room turns dark and then bright again). */
    fun nightNow() {
        roomNight.night()
    }

    /** Debug only: morning in the room now. */
    fun morningNow() {
        roomNight.morning()
    }

    /**
     * The kiosk activity is in front again. AICore refuses on-device calls while the app
     * is in the background, so failures remembered then must not keep the on-device
     * models skipped (and captions on the cloud) now that it is back.
     */
    fun onAppForeground() {
        tierCooldown?.clear()
    }

    /** Debug only: caption the next camera frame, bypassing the send policy and throttle. */
    fun requestImmediateCapture() {
        gate.requestForced()
    }

    fun pairAnotherPhone() {
        household?.requestExtraPairing()
    }

    fun dismissExtraPairing() {
        household?.dismissExtraPairing()
    }

    /**
     * Called on the analysis thread with the mean luma (0..255) of each frame sampled for
     * motion. Only that number comes here; the frame is not kept.
     */
    fun onRoomLuma(meanLuma: Float) {
        roomLight?.onLuma(meanLuma)
    }

    /** Dark: night in the room; bright again after a night: morning. The debug line shows the light. */
    private fun followRoomLight(light: RoomLightMonitor) {
        viewModelScope.launch { roomNight.follow(light.isDark.filterNotNull()) }
        viewModelScope.launch { light.reading.collect { reading -> _state.update { it.withLight(reading) } } }
    }

    fun onCameraError(error: Exception) {
        Log.w(TAG, "Camera could not start", error)
        _state.update { it.withError("Camera could not start.") }
    }

    /**
     * Called on the analysis thread after [gate] admitted a frame.
     * Takes ownership of [frame]: it is recycled as soon as captioning ends.
     * The gate stays in flight until the send decision is made.
     */
    fun onFrameCaptured(frame: Bitmap, reason: CaptureReason) {
        val capturedAtMillis = wallClock()
        _state.update { it.captioningStarted() }
        driveAno { it.onCaptioningStarted(ano.state.value) }
        viewModelScope.launch(Dispatchers.Default) {
            try {
                val entry = captionAndDiscard(frame, capturedAtMillis)
                _state.update { it.withCaption(entry) }
                // The patch under the clock shows this route after a restart, until the next note.
                noteRouteStore?.save(entry.writtenRoute())
                // Every note goes into the day's letter, sent to the family or not (kept on the kiosk only).
                letters?.keep(entry)
                val sent = decideAndSend(reason, entry)
                driveAno { it.onNoteFinished(ano.state.value, sent) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // A dropped caption is no caption; the engine logs it, in debug builds only.
                if (e !is DroppedCaptionException) Log.w(TAG, "Caption failed ($reason)", e)
                _state.update { it.withError(describe(e)) }
                driveAno { it.onNoteFinished(ano.state.value, sent = false) }
            } finally {
                gate.finish()
            }
        }
    }

    private suspend fun captionAndDiscard(frame: Bitmap, capturedAtMillis: Long): CaptionEntry =
        try {
            engine.caption(frame).toEntry(newId(), capturedAtMillis)
        } finally {
            // Image discarded after captioning: the frame is freed here and was never
            // written to disk or kept anywhere. Only the sentence survives.
            frame.recycle()
        }

    /**
     * Debug builds: shows the sample family message on the photo frame's card, and in Ano's
     * room as the words of the photo on the wall ([wallWords]) while one hangs.
     */
    fun showSampleFamilyMessage() {
        _state.update { it.withFamilyMessage(SAMPLE_FAMILY_MESSAGE) }
    }

    /** Applies an [AutoWriting] step on the main thread (the director is not thread-safe). */
    private fun driveAno(step: (AutoWriting) -> Pair<AutoWriting, AnoPose?>) {
        viewModelScope.launch(Dispatchers.Main) {
            val (next, request) = step(autoWriting)
            autoWriting = next
            request?.let(ano::request)
        }
    }

    /** SAME captions stay on the kiosk screen but are not uploaded. Returns whether it was sent. */
    private suspend fun decideAndSend(reason: CaptureReason, entry: CaptionEntry): Boolean {
        val outcome = changeCheck.decide(reason, sendPolicy.lastSentText(), entry.text)
        Log.i(TAG, "Caption $reason -> $outcome")
        if (outcome.send) {
            sendPolicy.recordSent(entry.text)
            upload(entry)
            _state.update { it.withNoteSent(atMillis = wallClock(), source = entry.source) }
        }
        _state.update { it.withSendOutcome(reason, outcome) }
        return outcome.send
    }

    /**
     * Fire and forget: waits for the household, then writes the caption. Offline writes
     * are queued by Firestore. A failure is logged and shown; inference is never retried.
     */
    private fun upload(entry: CaptionEntry) {
        val session = household ?: return
        val captionUploader = uploader ?: return
        viewModelScope.launch {
            try {
                val householdId = session.state.mapNotNull { it.householdId }.first()
                captionUploader.upload(householdId, entry)
                _state.update { it.withUploadSucceeded() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Caption upload failed", e)
                _state.update { it.withUploadFailed(describe(e)) }
            }
        }
    }

    /** Runs [block] for the current household, restarting it if the household ever changes. */
    private fun launchPerHousehold(session: HouseholdSession, block: suspend (String) -> Unit) {
        viewModelScope.launch {
            session.state.mapNotNull { it.householdId }.distinctUntilChanged().collectLatest { block(it) }
        }
    }

    private suspend fun listenToPhotos(householdId: String) {
        val source = photoSource ?: return
        source.photos(householdId)
            .retryWhen { cause, _ ->
                Log.w(TAG, "Photo listener failed; retrying", cause)
                delay(PHOTO_RETRY_DELAY_MILLIS)
                true
            }
            .collect { _photos.value = it }
    }

    override fun onCleared() {
        faces?.close()
        super.onCleared()
    }

    private fun describe(error: Exception): String =
        listOfNotNull(error.javaClass.simpleName, error.message).joinToString(": ")
}
