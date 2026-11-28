import Foundation
import KioskCore
import Observation

/// The temporary kiosk screen's state: the household session, plus a single
/// "Caption now" path (camera frame -> caption -> change check -> upload). The motion
/// pipeline (motion, heartbeat, throttle) comes in the next phase.
@MainActor
@Observable
final class KioskModel {
    let household: HouseholdSession
    private(set) var caption = CaptionStatus()
    private(set) var cameraError: String?

    @ObservationIgnored private let engine: any FrameCaptioner
    @ObservationIgnored private let changeCheck: any ChangeChecker
    @ObservationIgnored private let sendPolicy: SendPolicy
    @ObservationIgnored private let uploader: any CaptionUploader
    @ObservationIgnored private let camera: any FrameSource
    @ObservationIgnored private let tierCooldown: TierCooldown
    @ObservationIgnored private let currentUid: @MainActor () -> String?
    @ObservationIgnored private var householdTask: Task<Void, Never>?
    /// Debug: one caption as soon as the camera runs (launch argument `-captionOnLaunch`).
    @ObservationIgnored private var captionOnLaunch = KioskModel.launchArguments.contains("-captionOnLaunch")

    init(
        household: HouseholdSession,
        engine: any FrameCaptioner,
        changeCheck: any ChangeChecker,
        sendPolicy: SendPolicy,
        uploader: any CaptionUploader,
        camera: any FrameSource,
        tierCooldown: TierCooldown,
        currentUid: @escaping @MainActor () -> String?
    ) {
        self.household = household
        self.engine = engine
        self.changeCheck = changeCheck
        self.sendPolicy = sendPolicy
        self.uploader = uploader
        self.camera = camera
        self.tierCooldown = tierCooldown
        self.currentUid = currentUid
    }

    /// The signed-in uid, shortened for the debug line.
    var uidPrefix: String? {
        currentUid().map { String($0.prefix(6)) }
    }

    /// Starts the household session once; it runs for the life of the app.
    func start() {
        guard householdTask == nil else { return }
        let household = self.household
        householdTask = Task { await household.run() }
        KioskLog.caption.info(OnDeviceProbe.summary())
    }

    /// The camera runs only while the kiosk is in front. Coming back to the front also
    /// forgets on-device failures seen meanwhile (as on Android).
    func setInForeground(_ inForeground: Bool) {
        guard inForeground else {
            camera.stop()
            return
        }
        tierCooldown.clear()
        Task { await startCamera() }
    }

    func captionNow() {
        guard !caption.isCaptioning else { return }
        caption = caption.started()
        Task { await runCaption(reason: .manual) }
    }

    private func startCamera() async {
        do {
            try await camera.start()
            cameraError = nil
            #if DEBUG
                if OnDeviceDiagnostics.isRequested, let frame = try? await camera.captureFrame() {
                    await OnDeviceDiagnostics.run(frame: frame)
                }
            #endif
            if captionOnLaunch {
                captionOnLaunch = false
                captionNow()
            }
        } catch {
            cameraError = describeError(error)
            KioskLog.camera.error("Camera failed to start: \(describeError(error))")
        }
    }

    private func runCaption(reason: CaptureReason) async {
        let capturedAtMillis = currentTimeMillis()
        do {
            let entry = try await captionAndDiscard(capturedAtMillis: capturedAtMillis)
            caption = caption.withCaption(entry)
            #if DEBUG
                KioskLog.caption.info("Caption (\(entry.source.rawValue)): \(entry.text)")
            #endif
            let outcome = try await changeCheck.decide(reason: reason, lastSentText: sendPolicy.lastSentText(), current: entry.text)
            KioskLog.caption.info("Caption \(reason.rawValue) -> \(outcome.rawValue)")
            guard outcome.send else {
                caption = caption.finished(upload: .notSent(outcome))
                return
            }
            sendPolicy.recordSent(entry.text)
            caption = caption.finished(upload: .waitingForHousehold)
            upload(entry)
        } catch {
            KioskLog.caption.warning("Caption failed (\(reason.rawValue)): \(describeError(error))")
            caption = caption.failed(describeError(error))
        }
    }

    /// The frame exists only inside this call: it is captured, handed to the model and
    /// dropped. It is never written to disk or kept anywhere; only the sentence survives.
    private func captionAndDiscard(capturedAtMillis: Int64) async throws -> CaptionEntry {
        let frame = try await camera.captureFrame()
        let result = try await engine.caption(frame: frame)
        return result.toEntry(id: UUID().uuidString.lowercased(), capturedAtMillis: capturedAtMillis)
    }

    /// Fire and forget: waits for the household, then writes the caption. Offline writes are
    /// queued by Firestore. A failure is logged and shown; inference is never retried.
    private func upload(_ entry: CaptionEntry) {
        Task {
            do {
                let householdId = try await waitForHouseholdId()
                updateUpload(for: entry, .uploading)
                try await uploader.upload(householdId: householdId, entry: entry)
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
        caption = caption.withUpload(status)
    }

    private func waitForHouseholdId() async throws -> String {
        while true {
            if let householdId = household.state.householdId { return householdId }
            try await Task.sleep(for: .seconds(1))
        }
    }

    private static var launchArguments: [String] {
        #if DEBUG
            ProcessInfo.processInfo.arguments
        #else
            []
        #endif
    }
}
