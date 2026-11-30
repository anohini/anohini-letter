import CoreGraphics
import Foundation
import KioskCore

/// Wait before re-attaching the photo listener after an error (e.g. offline at start).
private let photoRetryDelayMillis: Int64 = 30_000

extension KioskModel {

    /// Starts the household session and the per-household work once (the photo listener, the
    /// late wake-up notice, the home's people); they run for the life of the app.
    func start() {
        guard householdTask == nil else { return }
        let household = self.household
        householdTask = Task { await household.run() }
        Task { [weak self] in
            for await householdId in household.householdIds() {
                self?.restartPerHousehold(householdId)
            }
        }
        startLetters()
        KioskLog.caption.info(OnDeviceProbe.summary())
        // The route patch until this run's first caption (route only, never a note's text).
        KioskLog.caption.info("Route patch at start: \(earlierNote.map { "\($0.source.rawValue), remembered" } ?? "none")")
    }

    /// The camera runs only while the kiosk is in front. Coming back to the front also
    /// forgets on-device failures seen meanwhile (as on Android).
    /// Idempotent: repeated calls start or stop the feed once.
    func setInForeground(_ inForeground: Bool) {
        framesWanted = inForeground
        guard inForeground else {
            if framesRunning {
                dependencies.feed.stop()
                framesRunning = false
            }
            return
        }
        dependencies.tierCooldown.clear()
        guard !framesStarting, !framesRunning else { return }
        framesStarting = true
        Task { await startFrames() }
    }

    // MARK: Frames

    private func startFrames() async {
        let analyzer = self.analyzer ?? makeAnalyzer()
        self.analyzer = analyzer
        do {
            try await dependencies.feed.start(analyzer: analyzer)
            framesStarting = false
            setCameraError(nil)
        } catch {
            framesStarting = false
            setCameraError(describeError(error))
            KioskLog.camera.error("Camera could not start: \(describeError(error))")
            return
        }
        // Sent to the background while starting: stop again.
        guard framesWanted else {
            dependencies.feed.stop()
            return
        }
        framesRunning = true
        #if DEBUG
            if KioskModel.debugArgument("-probeOnDevice"), let frame = await analyzer.nextFrame() {
                await OnDeviceDiagnostics.run(frame: frame)
            }
            if SceneDiagnostics.isRequested, let frame = await analyzer.nextFrame() {
                await SceneDiagnostics.run(frame: frame)
            }
            if SceneDiagnostics.watchRequested, sceneWatchTask == nil {
                let gate = dependencies.sceneGate
                sceneWatchTask = Task.detached(priority: .utility) { await SceneDiagnostics.watch(analyzer: analyzer, gate: gate) }
            }
        #endif
        if captionOnLaunch {
            captionOnLaunch = false
            captionNow()
        }
    }

    /// The analyzer reports only numbers (motion, the mean luma); an admitted frame comes
    /// back here on the main actor.
    private func makeAnalyzer() -> FrameAnalyzer {
        let light = RoomLightMonitor(
            clock: dependencies.clock,
            log: { KioskLog.roomLight.info($0) },
            onUpdate: { [weak self] update in Task { @MainActor in self?.apply(update) } }
        )
        let motion = dependencies.motion
        return FrameAnalyzer(
            gate: dependencies.gate,
            observers: FrameObservers(
                onFrameObserved: motion.onFrameObserved,
                onMotion: {
                    motion.onMotion()
                    #if DEBUG
                        KioskLog.camera.info("Motion")
                    #endif
                },
                onLuma: light.onLuma
            ),
            clock: dependencies.clock,
            onFrame: { [weak self] frame, reason in Task { @MainActor in self?.onFrameCaptured(frame, reason: reason) } }
        )
    }

    // MARK: Notes

    /// An admitted frame: one note, then the gate is finished. The frame lives only in this task.
    func onFrameCaptured(_ frame: CGImage, reason: CaptureReason) {
        updateCaption { $0.started() }
        Task { await writeNote(frame, reason: reason) }
    }

    private func writeNote(_ frame: CGImage, reason: CaptureReason) async {
        let capturedAtMillis = currentTimeMillis()
        var started = false
        do {
            let result = try await dependencies.notes.write(frame: frame, reason: reason, capturedAtMillis: capturedAtMillis) { @MainActor [weak self] in
                started = true
                self?.noteHub.send(.writingStarted)
            }
            apply(result, reason: reason)
            if started { noteHub.send(.finished(sent: result.outcome.send)) }
        } catch {
            // A dropped caption is no caption; the engine logs it, in debug builds only.
            if !(error is DroppedCaptionError) {
                KioskLog.caption.warning("Caption failed (\(reason.rawValue)): \(describeError(error))")
            }
            updateCaption { $0.failed(describeError(error)) }
            if started { noteHub.send(.finished(sent: false)) }
        }
        dependencies.gate.finish()
    }

    private func apply(_ result: NoteResult, reason: CaptureReason) {
        KioskLog.caption.info("Note \(reason.rawValue) -> \(result.outcome.rawValue)\(result.scene.map { " (scene: \($0.detail))" } ?? "")")
        if let entry = result.entry {
            updateCaption { $0.withCaption(entry) }
            keepNote(entry)
            #if DEBUG
                KioskLog.caption.info("Caption (\(entry.source.rawValue)): \(entry.text)")
            #endif
        }
        updateCaption { $0.withResult(result, reason: reason) }
        guard result.outcome.send, let entry = result.entry else { return }
        updateCaption { $0.withNoteSent(SentNote(atMillis: currentTimeMillis(), source: entry.source)) }
        upload(entry)
    }

    /// Fire and forget: waits for the household, then writes the caption. Offline writes are
    /// queued by Firestore. A failure is logged and shown; inference is never retried.
    private func upload(_ entry: CaptionEntry) {
        Task {
            do {
                let householdId = try await waitForHouseholdId()
                updateUpload(for: entry, .uploading)
                try await dependencies.uploader.upload(householdId: householdId, entry: entry)
                updateUpload(for: entry, .sent)
                KioskLog.caption.info("Caption uploaded (\(entry.id.prefix(8)))")
            } catch {
                KioskLog.caption.warning("Caption upload failed: \(describeError(error))")
                updateUpload(for: entry, .failed(describeError(error)))
            }
        }
    }

    /// Only the caption on screen shows its upload status.
    private func updateUpload(for entry: CaptionEntry, _ status: UploadStatus) {
        guard caption.lastCaption?.id == entry.id else { return }
        updateCaption { $0.withUpload(status) }
    }

    private func waitForHouseholdId() async throws -> String {
        while true {
            if let householdId = household.state.householdId { return householdId }
            try await Task.sleep(for: .seconds(1))
        }
    }

    // MARK: Per household

    private func restartPerHousehold(_ householdId: String) {
        perHouseholdTasks.forEach { $0.cancel() }
        var tasks = [Task { [weak self] in
            guard let self else { return }
            await self.listenToPhotos(householdId)
        }]
        if let lateWakeUp = dependencies.lateWakeUp {
            tasks.append(Task { await lateWakeUp.run(householdId: householdId) })
        }
        // The home's people live while paired; their missing portraits are drawn at the start.
        if let people = dependencies.people {
            tasks.append(Task { await people.run(householdId: householdId) })
        }
        perHouseholdTasks = tasks
    }

    /// Keeps `photos` in step with Firestore; re-attaches after an error.
    private func listenToPhotos(_ householdId: String) async {
        guard let source = dependencies.photoSource else { return }
        while !Task.isCancelled {
            do {
                for try await list in source.photos(householdId: householdId) {
                    setPhotos(list)
                }
            } catch {
                KioskLog.household.warning("Photo listener failed; retrying: \(describeError(error))")
            }
            try? await Task.sleep(for: .milliseconds(photoRetryDelayMillis))
        }
    }
}
