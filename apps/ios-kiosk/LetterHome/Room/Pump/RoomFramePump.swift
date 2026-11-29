import KioskCore
import QuartzCore
import UIKit

/// Shows what `AnoDirector` decides, frame by frame (port of Android's `AnoPlaylist`; the
/// plan's "frame pump"). One `ClipReader` decodes the clip on screen, another the clip queued
/// after it (opened as soon as the director's `next` changes), and a display link shows frame
/// k of a clip k/24 s after its first: at a clip's end the queued clip's first frame follows
/// at once (gapless); with nothing queued, the last frame (the pose keyframe) stays while she
/// rests and the director hears `clipEnded()`. Starting from rest opens the new clip; the rest
/// frame stays until its first frame (the same keyframe) replaces it. A cut drops the readers
/// and shows the new clip's first frame, paused when she rests at its start; that first frame
/// tells `shownCut` the cut is on screen, before it is drawn, so the wall and the theme turn
/// with the picture. Nothing plays while the room is not active; a motion asked for meanwhile
/// waits on its first frame. A watch (`PlaybackWatch`) restarts the room from the director's
/// state when it should move but shows no new frame for 5 s.
///
/// Every change is mirrored into `stage`: the clip on screen (anchored when its first frame
/// shows) and the wall frame as clips start and end. Main thread only.
@MainActor
final class RoomFramePump {
    private enum AnchorFrom {
        case wallFrame
        case clipStart
    }

    private static let frameDuration: CFTimeInterval = 1 / clipFrameRate
    /// A clip whose reader fails mid-clip goes on with a new reader at most this often.
    private static let maxRecoveries = 3

    private let director: AnoDirector
    private let stage: RoomStage
    private let shownCut: ShownCut
    private let scheduler: RoomScheduler
    private let clipURL: (String) -> URL?
    private var graph: ClipGraph { director.graph }

    /// Something new to draw (a new frame, or a cut's first frame).
    var onNewPicture: (() -> Void)?

    /// The frame on screen, and what the renderer draws over it.
    private(set) var picture: ClipFrameBuffer?
    private(set) var pictureRef: RoomFrameRef?
    private var pictureAnchorId = -1

    private var current: ClipReader?
    private var currentAnchor = AnchorFrom.wallFrame
    private var currentShown = false
    private var currentIndex = -1
    private var queued: ClipReader?

    private var atRest = false
    private var active = false
    /// The room was paused since it last played (its readers are reopened on resume).
    private var wasPaused = false
    private var running = false
    private var placedCutId = 0
    private var cutToReport: Int?
    private var nextFrameDue: CFTimeInterval?
    private var framesShown = 0
    /// Frames of the clip on screen that were not decoded in time (for the log).
    private var lateFrames = 0
    private var clipFrames = 0
    /// New readers the clip on screen has needed after a failure (`maxRecoveries`).
    private var recoveries = 0
    private var watch = PlaybackWatch()
    private var subscription: RoomCancellable?
    private var watchTimer: RoomCancellable?
    private var displayLink: CADisplayLink?
    private var loggedState: AnoState?

    init(director: AnoDirector, stage: RoomStage, shownCut: ShownCut, scheduler: RoomScheduler, clipURL: @escaping (String) -> URL? = RoomBundle.clipURL) {
        self.director = director
        self.stage = stage
        self.shownCut = shownCut
        self.scheduler = scheduler
        self.clipURL = clipURL
    }

    /// The overlay to draw over the frame on screen, with the stage's latest changes (a photo
    /// restored or taken down) when the frame belongs to the stage's sequence.
    var currentRef: RoomFrameRef? {
        guard let picture else { return nil }
        if stage.anchorId == pictureAnchorId { return stage.sequence.at(position: 0, index: picture.index) ?? pictureRef }
        return pictureRef
    }

    /// Starts from the director's state; plays once active.
    func start() {
        guard !running else { return }
        running = true
        let state = director.value
        RoomLog.pump.info("Start: \(state.summary)")
        loggedState = state
        subscription = director.state.observe { [weak self] _ in self?.sync() }
        place(from: state)
    }

    func stop() {
        running = false
        setActive(false)
        subscription?.cancel()
        subscription = nil
        current?.cancel()
        queued?.cancel()
        current = nil
        queued = nil
    }

    /// The room is on screen and the app active (or not): only then does anything play.
    func setActive(_ isActive: Bool) {
        guard isActive != active, running || !isActive else { return }
        active = isActive
        RoomLog.pump.info(isActive ? "Resume" : "Pause")
        if isActive {
            watch = PlaybackWatch()
            reopenAfterPause()
            sync()
            if !atRest && nextFrameDue != nil { nextFrameDue = CACurrentMediaTime() + Self.frameDuration }
            startDisplayLink()
            scheduleWatch()
        } else {
            wasPaused = true
            displayLink?.invalidate()
            displayLink = nil
            watchTimer?.cancel()
            watchTimer = nil
        }
    }

    // MARK: - Following the director

    /// Applies the director's state; cheap and idempotent.
    private func sync() {
        guard running else { return }
        let state = director.value
        logState(state)
        if state.cutId != placedCutId {
            applyCut(state)
            return
        }
        if atRest && !state.resting { startFromRest(state.playing) }
        queueNext(state.resting ? nil : state.next)
    }

    /// Starts from the director's state (at start, and for a stuck room).
    private func place(from state: AnoState) {
        placedCutId = state.cutId
        if state.resting {
            showRest(state)
        } else {
            open(state.playing, at: 0, anchor: .clipStart)
            atRest = false
        }
        queueNext(state.resting ? nil : state.next)
    }

    /// The rest frame, paused: the clip's first frame after a cut, else the first frame of the
    /// pose's hold clip (the pose keyframe), else the last frame of the clip she rests after.
    private func showRest(_ state: AnoState) {
        if state.restingAtStart {
            open(state.playing, at: 0, anchor: .wallFrame)
        } else if let hold = graph.hold(of: state.current) {
            open(hold, at: 0, anchor: .wallFrame)
        } else {
            open(state.playing, at: state.playing.frameCount - 1, anchor: .clipStart)
        }
        atRest = true
        nextFrameDue = nil
    }

    private func applyCut(_ state: AnoState) {
        RoomLog.pump.info("Cut to \(state.playing.name)")
        placedCutId = state.cutId
        cutToReport = state.cutId
        stage.cut()
        if state.resting {
            showRest(state)
        } else {
            open(state.playing, at: 0, anchor: .clipStart)
            atRest = false
            stage.clipStarted(state.playing)
        }
        queueNext(state.resting ? nil : state.next)
    }

    private func startFromRest(_ clip: AnoClip) {
        RoomLog.pump.info("From rest: \(clip.name)")
        atRest = false
        stage.clipStarted(clip)
        if let reader = current, reader.clip == clip, pausedOnFirstFrame(reader) {
            // Paused on this clip's first frame (a cut, a hold's keyframe): it plays on from there.
            currentAnchor = .clipStart
            if currentShown {
                anchor(clip, from: .clipStart)
                nextFrameDue = CACurrentMediaTime() + Self.frameDuration
            }
            return
        }
        open(clip, at: 0, anchor: .clipStart)
    }

    /// True when `reader` holds the clip paused on its first frame (a cut, a hold's keyframe):
    /// not shown yet from frame 0, shown at frame 0, or going on from frame 1 after a pause.
    private func pausedOnFirstFrame(_ reader: ClipReader) -> Bool {
        if reader.startIndex == 0 { return !currentShown || currentIndex == 0 }
        return reader.startIndex == 1 && currentShown && currentIndex == 0
    }

    private func queueNext(_ clip: AnoClip?) {
        if queued?.clip == clip { return }
        queued?.cancel()
        queued = nil
        guard let clip, let url = clipURL(clip.name) else { return }
        let reader = ClipReader(clip: clip, url: url)
        reader.open()
        queued = reader
    }

    /// The pump shows `clip` from frame `index` once its first frame is decoded; the frame on
    /// screen stays until then.
    private func open(_ clip: AnoClip, at index: Int, anchor: AnchorFrom) {
        current?.cancel()
        current = nil
        currentShown = false
        currentIndex = -1
        currentAnchor = anchor
        guard let url = clipURL(clip.name) else {
            RoomLog.pump.warning("No clip \(clip.name) in the bundle")
            return
        }
        let reader = ClipReader(clip: clip, url: url, startIndex: index)
        reader.open()
        current = reader
    }

    /// After a pause (the app in the background) the readers' decoders are gone (iOS gives the
    /// hardware decoder to the app in front; decoding fails with "Operation Interrupted"):
    /// the clip waiting for its first frame starts again, the clip on screen goes on from the
    /// frame after the one shown, and the queued clip is opened again, all with new readers.
    private func reopenAfterPause() {
        guard wasPaused else { return }
        wasPaused = false
        if let reader = current {
            if currentShown {
                continueCurrent()
            } else {
                open(reader.clip, at: reader.startIndex, anchor: currentAnchor)
            }
        }
        if let reader = queued {
            queued = nil
            reader.cancel()
            queueNext(reader.clip)
        }
    }

    /// The clip on screen goes on from the frame after the one shown with a new reader; the
    /// frame on screen, the anchor and the timing stay. Nothing to do on its last frame.
    private func continueCurrent() {
        guard let reader = current, currentShown, currentIndex + 1 < reader.clip.frameCount,
              let url = clipURL(reader.clip.name)
        else { return }
        reader.cancel()
        let next = ClipReader(clip: reader.clip, url: url, startIndex: currentIndex + 1)
        next.open()
        current = next
    }

    // MARK: - Frames

    private func startDisplayLink() {
        guard displayLink == nil else { return }
        let link = CADisplayLink(target: DisplayLinkTarget(self), selector: #selector(DisplayLinkTarget.tick(_:)))
        link.preferredFrameRateRange = CAFrameRateRange(minimum: 24, maximum: 60, preferred: 60)
        link.add(to: .main, forMode: .common)
        displayLink = link
    }

    fileprivate func tick(_ now: CFTimeInterval) {
        guard active, let reader = current else { return }
        if !currentShown {
            guard let first = reader.take() else { return }
            show(first, firstOfClip: true)
            if !atRest { nextFrameDue = now + Self.frameDuration }
            return
        }
        guard !atRest, var due = nextFrameDue else { return }
        var newest: ClipFrameBuffer?
        while now >= due {
            if let frame = reader.take() {
                newest = frame
                due += Self.frameDuration
                continue
            }
            let shownIndex = newest?.index ?? currentIndex
            if reader.isExhausted, let failure = reader.failed, shownIndex < reader.clip.frameCount - 1, recoveries < Self.maxRecoveries {
                // Failed mid-clip: go on from the next frame with a new reader, not to the clip's end.
                if let newest { show(newest, firstOfClip: false) }
                recoveries += 1
                RoomLog.pump.warning("Clip \(reader.clip.name) \(failure) after frame \(shownIndex); going on with a new reader")
                continueCurrent()
                nextFrameDue = now
                return
            }
            if shownIndex >= reader.clip.frameCount - 1 || reader.isExhausted {
                if let newest { show(newest, firstOfClip: false) }
                clipEnded(due: due)
                return
            }
            // Not decoded yet: wait for it, without racing to catch up afterwards.
            lateFrames += 1
            due = now
            break
        }
        nextFrameDue = due
        if let newest { show(newest, firstOfClip: false) }
    }

    /// The last frame has had its time: the queued clip follows at once, or she rests.
    private func clipEnded(due: CFTimeInterval) {
        let state = director.value
        let playing = state.playing
        guard let nextClip = state.next else {
            RoomLog.pump.info("Clip ended: \(playing.name) (\(clipFrames) frames shown, \(lateFrames) late)")
            atRest = true
            nextFrameDue = nil
            stage.clipFinished(playing)
            director.clipEnded()
            return
        }
        queueNext(nextClip)
        guard let reader = queued, let first = reader.take() else {
            lateFrames += 1
            nextFrameDue = due
            return
        }
        RoomLog.pump.info("Next clip: \(nextClip.name) after \(playing.name) (\(clipFrames) frames shown, \(lateFrames) late)")
        stage.clipFinished(playing)
        stage.clipStarted(nextClip)
        current?.cancel()
        current = reader
        queued = nil
        currentAnchor = .clipStart
        currentShown = false
        show(first, firstOfClip: true)
        nextFrameDue = max(due, CACurrentMediaTime() - Self.frameDuration) + Self.frameDuration
        director.advance(nextClip)
    }

    private func show(_ frame: ClipFrameBuffer, firstOfClip: Bool) {
        guard let reader = current else { return }
        if firstOfClip {
            currentShown = true
            anchor(reader.clip, from: currentAnchor)
            clipFrames = 0
            lateFrames = 0
            recoveries = 0
            let waited = Int((CACurrentMediaTime() - reader.openedAt) * 1_000)
            RoomLog.pump.info("First frame of \(reader.clip.name) (frame \(frame.index)) \(waited) ms after it was opened")
        }
        clipFrames += 1
        picture = frame
        currentIndex = frame.index
        framesShown += 1
        pictureAnchorId = stage.anchorId
        pictureRef = stage.sequence.at(position: 0, index: frame.index)
        if firstOfClip, let cut = cutToReport {
            cutToReport = nil
            RoomLog.pump.info("Cut \(cut) on screen: \(reader.clip.name)")
            shownCut.shown(cut)
        }
        onNewPicture?()
    }

    private func anchor(_ clip: AnoClip, from: AnchorFrom) {
        stage.anchor([clip], frame: from == .wallFrame ? stage.wallFrame.value : stage.frameAtClipStart)
    }

    // MARK: - Watch

    private func scheduleWatch() {
        watchTimer = scheduler.after(playbackCheckMillis) { [weak self] in
            guard let self, self.active else { return }
            self.look()
            self.scheduleWatch()
        }
    }

    private func look() {
        let look = PlaybackLook(
            shouldMove: active && !atRest,
            failed: current == nil || current?.failed != nil,
            place: PlaybackPlace(clip: current?.clip.name, framesShown: framesShown)
        )
        watch = watch.next(look, nowMillis: scheduler.nowMillis)
        guard watch.stuck else { return }
        RoomLog.pump.warning("Room video stuck on \(current?.clip.name ?? "-") (\(current?.failed ?? "no frame for 5 s")); director: \(director.value.summary). Starting again.")
        watch = PlaybackWatch()
        queued?.cancel()
        queued = nil
        place(from: director.value)
    }

    private func logState(_ state: AnoState) {
        guard state != loggedState else { return }
        if let before = loggedState, before.plan.isEmpty, !state.plan.isEmpty {
            RoomLog.pump.info("Plan starts: \(state.plan.map(\.name))")
        }
        loggedState = state
        RoomLog.pump.info("Director: \(state.summary)")
    }
}

/// The display link's target: holds the pump weakly (a display link retains its target).
@MainActor
private final class DisplayLinkTarget: NSObject {
    private weak var pump: RoomFramePump?

    init(_ pump: RoomFramePump) {
        self.pump = pump
    }

    @objc func tick(_ link: CADisplayLink) {
        guard let pump else {
            link.invalidate()
            return
        }
        pump.tick(link.targetTimestamp)
    }
}
