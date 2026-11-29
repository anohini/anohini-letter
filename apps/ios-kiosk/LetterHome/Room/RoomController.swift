import CoreGraphics
import KioskCore
import MetalKit
import Observation

/// Ano's room (port of the room half of Android's `KioskViewModel` and `AnoRoomVideo`): owns
/// the director, the frame pump, night and morning, the wall frame and Nihi, and draws the
/// room into the `RoomView`.
///
/// Inputs, all from the pipeline (`KioskPipeline`, read through Observation and its note
/// events): the family's photos (nil = not loaded yet), the room's light (`isDark`), the
/// note events (writing, sent, kept), the daily letters delivered (`lettersSent`: she posts
/// each one, `DailyLetterPost`) and the sample family message; plus `setActive` (the app is
/// active and the room on screen) from whoever shows it, and the hung photo's store. The room
/// tells the pipeline its phase (`roomPhaseChanged`), which the daily letter follows.
///
/// Outputs for the screens: `shownPhase` (what the room shows: the theme follows it),
/// `phase` (the rules' day or night), `wallWords` (the felt card under the clock),
/// `hungPhoto` (the photo a tap on the wall frame shows large, `decodeLargeWallPhoto`),
/// `fadeDark` (the fade through dark, drawn by `RoomView`), the director's state and the
/// menu poses, and the debug actions ("Night now", "Morning now", the wall photo, posting a
/// letter, Nihi, the sample pictures). Main actor.
@MainActor
@Observable
final class RoomController {
    private(set) var shownPhase = RoomPhase.day
    private(set) var phase = RoomPhase.day
    private(set) var wallWords: KioskMessage?
    /// The photo that hangs on the wall now (day and night), with its words: a tap on the frame shows it large.
    private(set) var hungPhoto: HungWallPhoto?
    private(set) var fadeDark = false
    private(set) var anoState: AnoState
    private(set) var wallUsesRealPhotos: Bool
    /// Debug: the sample family message is the words of every wall picture without its own.
    private(set) var showsSampleMessage = false

    @ObservationIgnored let director: AnoDirector
    @ObservationIgnored let stage: RoomStage
    @ObservationIgnored private let scheduler: RoomScheduler
    @ObservationIgnored private let shownCut = ShownCut()
    @ObservationIgnored private let roomNight: RoomNight
    @ObservationIgnored private let fade: RoomFade
    @ObservationIgnored private let wallFrames: WallFrameRunner
    @ObservationIgnored private let nihi: NihiVisitRunner?
    @ObservationIgnored private let letterPost: DailyLetterPost
    /// The pipeline's delivered-letter count she has posted for so far.
    @ObservationIgnored private var lettersPosted = 0
    @ObservationIgnored private let restTimer: RestTimer
    @ObservationIgnored private let pump: RoomFramePump
    @ObservationIgnored private let wallIds = RoomSignal<[String]?>(nil)
    @ObservationIgnored private let placeholders: [(id: String, image: CGImage)]?
    @ObservationIgnored private weak var pipeline: (any KioskPipeline)?
    @ObservationIgnored private var autoWriting = AutoWriting()
    @ObservationIgnored private var subscriptions: [RoomCancellable] = []
    @ObservationIgnored private var tasks: [Task<Void, Never>] = []
    @ObservationIgnored private var scenes: RoomScenes?
    @ObservationIgnored private var renderer: RoomRenderer?
    @ObservationIgnored private weak var metalView: MTKView?
    @ObservationIgnored private var started = false
    @ObservationIgnored private let hasNightClips: Bool

    /// `placeholders` (debug builds): sample pictures the wall can show instead of the
    /// family's photos (`setWallUsesRealPhotos`, `toggleRealWallPhotos`); nil: only the
    /// family's photos. The wall starts on the family's photos unless `startsOnPlaceholders`
    /// (the room alone, which has no family photos).
    init(
        pipeline: (any KioskPipeline)?,
        hungPhotoStore: HungPhotoStore? = UserDefaultsHungPhotoStore(),
        placeholders: [(id: String, image: CGImage)]? = nil,
        startsOnPlaceholders: Bool = false,
        graph: ClipGraph = RoomBundle.availableGraph(),
        scheduler: RoomScheduler = MainRoomScheduler(),
        restInterval: @escaping () -> Int64 = { restIntervalMillis() }
    ) {
        let stage = RoomStage(wallClips: WallFrameClips.motion2(graph))
        let director = AnoDirector(graph: graph) { stage.frameHung }
        let nihiClips = NihiVisitClips.motion2(graph)
        let fade = RoomFade(scheduler: scheduler)
        self.stage = stage
        self.director = director
        self.scheduler = scheduler
        self.pipeline = pipeline
        self.placeholders = placeholders
        self.fade = fade
        self.anoState = director.value
        self.wallUsesRealPhotos = placeholders == nil || !startsOnPlaceholders
        self.hasNightClips = graph.clip(named: nightClip.name) != nil
        // The night waits for Nihi to leave (at most 60 s), then for her to come to rest (at most 15 s).
        self.roomNight = RoomNight(
            director: director,
            scheduler: scheduler,
            shownCut: shownCut.id,
            busy: { nihiClips?.inProgress($0) == true },
            settled: isAtRestForNight
        )
        self.restTimer = RestTimer(director: director, scheduler: scheduler, nextInterval: restInterval)
        self.pump = RoomFramePump(director: director, stage: stage, shownCut: shownCut, scheduler: scheduler)
        let rules = RoomRules()
        self.wallFrames = WallFrameRunner(
            director: director,
            stage: stage,
            photoIds: wallIds,
            prepare: { id, done in rules.prepare?(id, done) ?? done(false) },
            allowed: { rules.mayChangeFrame?($0) ?? false },
            fade: fade,
            store: hungPhotoStore,
            scheduler: scheduler
        )
        self.nihi = nihiClips.map { clips in
            NihiVisitRunner(director: director, clips: clips, allowed: { rules.mayVisit?($0) ?? false }, scheduler: scheduler)
        }
        // After the morning's walk-in and stretch, at her desk with nothing else going on.
        self.letterPost = DailyLetterPost(
            director: director,
            allowed: { rules.mayPostLetter?($0) ?? false },
            watching: [roomNight.sequenceActive, roomNight.phase]
        )
        rules.prepare = { [weak self] id, done in self?.prepareWallPicture(id, done: done) ?? done(false) }
        rules.mayChangeFrame = { [weak self] state in
            guard let self else { return false }
            return mayStartFramePlan(state, night: self.roomNight.phase.value == .night, writing: self.autoWriting.active)
        }
        rules.mayVisit = { [weak self] state in
            guard let self else { return false }
            return mayStartNihiVisit(state, night: self.roomNight.phase.value == .night, writing: self.autoWriting.active)
        }
        rules.mayPostLetter = { [weak self] state in
            guard let self else { return false }
            return mayPostDailyLetter(
                state,
                night: self.roomNight.phase.value == .night,
                writing: self.autoWriting.active,
                inRoomSequence: self.roomNight.inSequence
            )
        }
    }

    /// Starts the room (once): the scenes load, the wall frame and Nihi run, the pipeline is followed.
    func start() {
        guard !started else { return }
        started = true
        follow()
        loadScenes()
        updateWallIds()
        pump.onNewPicture = { [weak self] in self?.redraw() }
        pump.start()
        wallFrames.run()
        nihi?.run()
        letterPost.run()
        followPipeline()
        RoomLog.room.info("Room started with \(director.graph.clips.count) clips, wall frame \(stage.wallClips != nil), Nihi \(nihi != nil), wall \(wallSource)")
    }

    /// The app is active and the room on screen (or not): only then does anything play, and the rest timer runs.
    func setActive(_ active: Bool) {
        pump.setActive(active)
        if active { restTimer.start() } else { restTimer.stop() }
    }

    // MARK: - Pipeline events

    /// Captioning started: she writes (`AutoWriting`).
    func captioningStarted() {
        drive { $0.onCaptioningStarted(self.director.value) }
    }

    /// The note is finished: she posts the letter when it was sent, else puts the pen down.
    func noteFinished(sent: Bool) {
        drive { $0.onNoteFinished(self.director.value, sent: sent) }
    }

    /// The room's light decided (nil: not yet, or no camera; then nothing changes).
    func roomDarkChanged(_ isDark: Bool?) {
        guard let isDark else { return }
        roomNight.nightSignal(isDark)
    }

    /// The family's photos changed (nil until the first snapshot).
    func photosChanged() {
        updateWallIds()
        updateWallWords()
    }

    // MARK: - Menu and debug

    var reachablePoses: [AnoPose] {
        _ = anoState
        return director.reachablePoses()
    }

    func request(_ pose: AnoPose) {
        director.request(pose)
    }

    func nightNow() { roomNight.night() }

    func morningNow() { roomNight.morning() }

    func changeWallPhotoNow() { wallFrames.changeNow() }

    func postLetterNow() { director.request(.letterDone) }

    /// The pipeline has delivered `count` daily letters since start: each new one is posted by
    /// her at the next free moment (letters sent before she could post them make one posting).
    private func lettersDelivered(_ count: Int) {
        guard count > lettersPosted else { return }
        lettersPosted = count
        RoomLog.room.info("Daily letter sent (\(count) since start): she posts it when she is free")
        letterPost.letterSent()
    }

    func nihiComesNow() { nihi?.comeNow() }

    func toggleRealWallPhotos() {
        setWallUsesRealPhotos(!wallUsesRealPhotos)
    }

    /// Debug: the wall shows the family's photos (true) or the sample pictures (false; only
    /// with `placeholders`).
    func setWallUsesRealPhotos(_ real: Bool) {
        guard real != wallUsesRealPhotos, real || placeholders != nil else { return }
        wallUsesRealPhotos = real
        RoomLog.room.info("Wall now shows \(wallSource)")
        updateWallIds()
        updateWallWords()
    }

    func setShowsSampleMessage(_ shows: Bool) {
        showsSampleMessage = shows
        updateWallWords()
    }

    // MARK: - Drawing

    /// The view the room draws into (`RoomView`).
    func attach(_ view: MTKView) {
        if renderer == nil, let device = view.device ?? MTLCreateSystemDefaultDevice() {
            renderer = RoomRenderer(device: device)
            if renderer == nil { RoomLog.room.warning("Metal renderer unavailable") }
        }
        view.device = renderer?.device
        view.colorPixelFormat = RoomRenderer.pixelFormat
        metalView = view
        redraw()
    }

    func detach(_ view: MTKView) {
        if metalView === view { metalView = nil }
    }

    /// Draws the room now into the attached view (once it has a size: before layout there is
    /// no drawable to draw into).
    func redraw() {
        guard let view = metalView, view.drawableSize.width > 0, view.drawableSize.height > 0 else { return }
        view.draw()
    }

    /// Called by the view's delegate: draws what the pump shows.
    func render(in view: MTKView) {
        let drawing = RoomDrawing(
            frame: pump.picture?.pixelBuffer,
            ref: pump.currentRef,
            scenes: scenes,
            wall: roomWall(night: shownPhase == .night, hasNightClips: hasNightClips),
            photos: stage.photos
        )
        renderer?.draw(drawing, in: view)
    }

    // MARK: - Private

    private func follow() {
        subscriptions.append(roomNight.shownPhase.observe(initial: true) { [weak self] shown in
            self?.shownPhase = shown
            self?.redraw()
        })
        subscriptions.append(roomNight.phase.observe(initial: true) { [weak self] phase in
            self?.phase = phase
            self?.updateWallWords()
            self?.pipeline?.roomPhaseChanged(phase)
        })
        subscriptions.append(fade.dark.observe(initial: true) { [weak self] dark in self?.fadeDark = dark })
        subscriptions.append(director.state.observe(initial: true) { [weak self] state in self?.anoState = state })
        subscriptions.append(stage.wallFrame.observe { [weak self] _ in
            self?.updateWallWords()
            self?.redraw()
        })
    }

    private func loadScenes() {
        tasks.append(Task { [weak self] in
            let scenes = await Task.detached(priority: .userInitiated) { RoomScenes.load() }.value
            guard let self else { return }
            self.scenes = scenes
            RoomLog.room.info(scenes.map { "Room scenes loaded: print \($0.printAspect), night tint \($0.nightTint)" } ?? "Room scenes unavailable")
            self.redraw()
        })
    }

    /// Follows the pipeline: its note events, and (through Observation) its photos, the room's light and the sample message.
    private func followPipeline() {
        guard let pipeline else { return }
        let events = pipeline.noteEvents()
        tasks.append(Task { [weak self] in
            for await event in events {
                guard let self else { return }
                switch event {
                case .writingStarted: self.captioningStarted()
                case .finished(let sent): self.noteFinished(sent: sent)
                }
            }
        })
        observePipeline()
    }

    private func observePipeline() {
        guard let pipeline else { return }
        let (isDark, sample, lettersSent) = withObservationTracking {
            _ = pipeline.photos
            return (pipeline.isDark, pipeline.showsSampleFamilyMessage, pipeline.lettersSent)
        } onChange: { [weak self] in
            Task { @MainActor in self?.observePipeline() }
        }
        roomDarkChanged(isDark)
        showsSampleMessage = sample
        photosChanged()
        lettersDelivered(lettersSent)
    }

    /// What the wall shows, for the log.
    var wallSource: String {
        wallUsesRealPhotos || placeholders == nil ? "family photos" : "sample pictures"
    }

    private func updateWallIds() {
        let ids = wallUsesRealPhotos || placeholders == nil
            ? pipeline?.photos.map { $0.map(\.id) }
            : placeholders?.map(\.id)
        guard ids != wallIds.value else { return }
        RoomLog.room.info("Wall \(wallSource): \(ids.map { "\($0.count)" } ?? "not loaded yet")")
        wallIds.set(ids)
    }

    private func updateWallWords() {
        let ids = wallIds.value ?? []
        let photos = pipeline?.photos ?? []
        let notes = wallNotes(photos: photos, wallIds: ids, sample: showsSampleMessage ? sampleFamilyMessage : nil)
        let hungId = stage.wallFrame.value.hung
        let words = KioskCore.wallWords(hungPhotoId: hungId, isNight: phase == .night, wallIds: ids, notes: notes)
        if words != wallWords { wallWords = words }
        let hung = KioskCore.hungWallPhoto(hungPhotoId: hungId, wallIds: ids, notes: notes)
        if hung != hungPhoto { hungPhoto = hung }
    }

    /// The wall picture `id` whole (never matted or cropped) for the large view on a screen of
    /// `width` x `height` pixels: the family's photo decoded just large enough for it
    /// (`decodeForFrame`), or (debug) the sample picture; nil if it cannot be. Decodes off the
    /// main thread.
    func decodeLargeWallPhoto(id: String, width: Int, height: Int) async -> CGImage? {
        if let placeholder = placeholders?.first(where: { $0.id == id })?.image { return placeholder }
        guard let jpeg = pipeline?.photos?.first(where: { $0.id == id })?.jpeg else { return nil }
        let decoded = await Task.detached(priority: .userInitiated) {
            decodeForFrame(jpeg, frameWidth: width, frameHeight: height).map(UncheckedImage.init)
        }.value
        if decoded == nil { RoomLog.room.warning("Wall photo \(id) did not decode for the large view") }
        return decoded?.image
    }

    /// Applies an `AutoWriting` step (the director is main-thread only, like this).
    private func drive(_ step: (AutoWriting) -> (AutoWriting, AnoPose?)) {
        let (next, request) = step(autoWriting)
        autoWriting = next
        if let request { director.request(request) }
    }

    /// Decodes the wall picture `id` into the stage for the renderer; false if it cannot be.
    /// Portrait and square pictures are matted to the print's shape (`matForWall`).
    private func prepareWallPicture(_ id: String, done: @escaping (Bool) -> Void) {
        let printAspect = scenes?.printAspect ?? Motion2WallFrame.holePrintAspect
        let placeholder = placeholders?.first { $0.id == id }?.image
        let pipeline = self.pipeline
        // Not kept in `tasks`: it ends by itself, and a long run would pile them up.
        Task { [weak self] in
            var image = placeholder
            if image == nil { image = await pipeline?.decodeWallPhoto(id: id) }
            guard let image else {
                RoomLog.room.warning("Wall picture \(id) did not decode")
                return done(false)
            }
            let box = UncheckedImage(image)
            let matted = await Task.detached(priority: .userInitiated) { UncheckedImage(matForWall(box.image, printAspect: printAspect)) }.value
            guard let self else { return done(false) }
            self.stage.photos[id] = WallPicture(matted.image)
            RoomLog.room.info("Wall picture \(id) ready (\(placeholder == nil ? "family photo" : "sample picture"))")
            done(true)
        }
    }
}

/// The rules the room's runners ask, set once the controller exists (they are built in its init).
@MainActor
private final class RoomRules {
    var prepare: ((String, @escaping (Bool) -> Void) -> Void)?
    var mayChangeFrame: ((AnoState) -> Bool)?
    var mayVisit: ((AnoState) -> Bool)?
    var mayPostLetter: ((AnoState) -> Bool)?
}

/// A CGImage handed to and from a decode task.
private struct UncheckedImage: @unchecked Sendable {
    let image: CGImage

    init(_ image: CGImage) {
        self.image = image
    }
}
