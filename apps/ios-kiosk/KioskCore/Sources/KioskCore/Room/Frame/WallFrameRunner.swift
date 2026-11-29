/// True when `hung` is a photo no longer among the family's `photoIds` (deleted, or none left).
public func isWithdrawn(_ hung: String?, photoIds: [String]) -> Bool {
    guard let hung else { return false }
    return !photoIds.contains(hung)
}

/// The photo to put back on the wall after a restart: the `saved` one, if it is still among the family's `photoIds`.
public func restoredHung(_ saved: String?, photoIds: [String]) -> String? {
    guard let saved, photoIds.contains(saved) else { return nil }
    return saved
}

/// Keeps the family photo on the wall (port of Android's `WallFrameRunner`; main thread):
/// - at start, puts the photo that hung before the restart (`store`) back on the wall
///   without clips, behind a fade, if the family still has it; the next swap is then a
///   swap interval away. Otherwise the first photo is hung right away;
/// - runs the `WallFrameSchedule` over `photoIds` (newest first; nil until the family's
///   photos have loaded, which counts as none) with the frame state of `stage`; before a
///   plan starts, the photo she carries in is prepared for the renderer (`prepare`:
///   decoded into the stage; false if it cannot be), and a photo that cannot be is left
///   out from then on, so it never blocks the wall;
/// - takes a hung photo off the wall at once when the family deleted it (or no photos are
///   left), behind a fade through dark, as soon as she rests on a clip without the frame;
/// - saves the hung photo in `store` whenever it changes (cleared while none hangs).
///
/// `allowed` is the ambient rule for frame changes (`mayStartFramePlan` with the current
/// night and writing state).
public final class WallFrameRunner {
    private let director: AnoDirector
    private let stage: RoomStage
    private let photoIds: RoomSignal<[String]?>
    private let prepare: (String, @escaping (Bool) -> Void) -> Void
    private let allowed: (AnoState) -> Bool
    private let fade: RoomFade
    private let store: HungPhotoStore?
    private let scheduler: RoomScheduler
    private let nextInterval: () -> Int64
    private let failed = RoomSignal<Set<String>>([])
    private let job = RoomCancelBag()
    private var schedule: WallFrameSchedule?
    private var running = false
    private var cancelled = false
    private var lastSavedHung: String??

    public init(
        director: AnoDirector,
        stage: RoomStage,
        photoIds: RoomSignal<[String]?>,
        prepare: @escaping (String, @escaping (Bool) -> Void) -> Void,
        allowed: @escaping (AnoState) -> Bool,
        fade: RoomFade,
        store: HungPhotoStore? = nil,
        scheduler: RoomScheduler,
        nextInterval: @escaping () -> Int64 = { frameSwapIntervalMillis() }
    ) {
        self.director = director
        self.stage = stage
        self.photoIds = photoIds
        self.prepare = prepare
        self.allowed = allowed
        self.fade = fade
        self.store = store
        self.scheduler = scheduler
        self.nextInterval = nextInterval
    }

    /// Starts everything; does nothing without the frame clips.
    public func run() {
        guard !running, !cancelled, let clips = stage.wallClips else { return }
        running = true
        // Read before anything changes the wall.
        let saved = store?.load()
        if let store { rememberHung(in: store) }
        if let saved {
            restore(saved) { [weak self] restored in
                self?.startSchedule(clips, firstWait: restored ? (self?.nextInterval() ?? 0) : 0)
            }
        } else {
            startSchedule(clips, firstWait: 0)
        }
        takeDownWithdrawnPhotos()
    }

    public func cancel() {
        cancelled = true
        job.cancel()
        schedule?.cancel()
        schedule = nil
    }

    /// Debug: the next frame change (first hang or swap) now, if one is due and allowed.
    public func changeNow(done: @escaping (Bool) -> Void = { _ in }) {
        guard let clips = stage.wallClips,
              let plan = nextFramePlan(stage.wallFrame.value, photoIds: usableIds(), clips: clips),
              allowed(director.value)
        else { return done(false) }
        start(plan, done: done)
    }

    // MARK: - Private

    private func usableIds() -> [String] {
        let bad = failed.value
        return (photoIds.value ?? []).filter { !bad.contains($0) }
    }

    private func startSchedule(_ clips: WallFrameClips, firstWait: Int64) {
        guard !cancelled else { return }
        let schedule = WallFrameSchedule(
            director: director,
            photoIds: { [weak self] in self?.usableIds() ?? [] },
            frame: stage.wallFrame,
            watching: [photoIds, failed],
            clips: clips,
            allowed: allowed,
            start: { [weak self] plan, done in
                guard let self else { return done(false) }
                self.start(plan, done: done)
            },
            nextInterval: nextInterval,
            scheduler: scheduler
        )
        self.schedule = schedule
        schedule.run(initialWaitMillis: firstWait)
    }

    /// Puts the `saved` photo back on the wall with no clips, and says whether it did: only
    /// once the family's photos have loaded and if they still have it and it decodes; then
    /// once she rests on a clip without the frame in the video, behind a fade. Not held back
    /// by `allowed`: a restore at night is fine, as a hung frame stays through the night.
    private func restore(_ saved: String, done: @escaping (Bool) -> Void) {
        job.add(RoomWait.until({ [photoIds] in photoIds.value != nil }, watching: [photoIds]) { [weak self] _ in
            guard let self, !self.cancelled else { return }
            guard let photo = restoredHung(saved, photoIds: self.photoIds.value ?? []) else { return done(false) }
            self.ensurePrepared(photo) { [weak self] prepared in
                guard let self, !self.cancelled else { return }
                guard prepared else { return done(false) }
                self.restoreWhenResting(photo, done: done)
            }
        })
    }

    private func restoreWhenResting(_ photo: String, done: @escaping (Bool) -> Void) {
        let director = self.director
        job.add(RoomWait.until({ director.value.resting && director.value.playing.frameUse == .none }, watching: [director.state]) { [weak self] _ in
            guard let self, !self.cancelled else { return }
            if isWithdrawn(photo, photoIds: self.photoIds.value ?? []) {
                self.stage.photos[photo] = nil
                return done(false)
            }
            self.job.add(self.fade.through({ [weak self] in self?.stage.restoreHung(photo) }, done: { done(true) }))
        })
    }

    private func start(_ plan: FramePlan, done: @escaping (Bool) -> Void) {
        // A withdrawn photo comes off the wall first (takeDownWithdrawnPhotos), not in a swap.
        if isWithdrawn(stage.wallFrame.value.hung, photoIds: photoIds.value ?? []) { return done(false) }
        guard let incoming = plan.incoming else { return begin(plan, done: done) }
        ensurePrepared(incoming) { [weak self] prepared in
            guard let self, !self.cancelled else { return done(false) }
            guard prepared else {
                self.failed.update { $0.union([incoming]) }
                return done(false)
            }
            self.begin(plan, done: done)
        }
    }

    private func begin(_ plan: FramePlan, done: (Bool) -> Void) {
        // Preparing took a moment: she may have got busy meanwhile.
        guard allowed(director.value) else { return done(false) }
        stage.incoming = plan.incoming
        let keep = Set([stage.wallFrame.value.hung, stage.wallFrame.value.carried, plan.incoming].compactMap { $0 })
        stage.photos = stage.photos.filter { keep.contains($0.key) }
        director.requestPlan(plan.clips)
        done(true)
    }

    /// A photo list that has not loaded yet counts as no photos. It never takes a restored
    /// photo down: a restore puts one back only from a loaded list that has it.
    private func takeDownWithdrawnPhotos() {
        let director = self.director
        let stage = self.stage
        let photoIds = self.photoIds
        job.add(RoomWait.until({
            isWithdrawn(stage.wallFrame.value.hung, photoIds: photoIds.value ?? [])
                && director.value.resting && director.value.playing.frameUse == .none
        }, watching: [director.state, photoIds, stage.wallFrame]) { [weak self] _ in
            guard let self, !self.cancelled else { return }
            self.job.add(self.fade.through({ stage.takeDownHung() }, done: { [weak self] in self?.takeDownWithdrawnPhotos() }))
        })
    }

    /// Saves the hung photo whenever it changes, and clears it once none hangs (from the start
    /// of a swap's `r19-to-r18c` on). The empty wall at start is not saved: it would forget the
    /// photo before it is restored.
    private func rememberHung(in store: HungPhotoStore) {
        job.add(stage.wallFrame.observe(initial: true) { [weak self] frame in
            guard let self else { return }
            let hung = frame.hung
            if self.lastSavedHung == nil && hung == nil { return }
            if let last = self.lastSavedHung, last == hung { return }
            self.lastSavedHung = .some(hung)
            store.save(hung)
        })
    }

    private func ensurePrepared(_ id: String, done: @escaping (Bool) -> Void) {
        if stage.photos[id] != nil { return done(true) }
        prepare(id, done)
    }
}
