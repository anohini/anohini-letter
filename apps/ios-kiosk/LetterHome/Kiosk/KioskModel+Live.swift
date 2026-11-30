import CoreGraphics
import Darwin
import Foundation
import KioskCore

extension KioskModel {
    /// The production graph: Firebase adapters around the KioskCore logic.
    static func live() -> KioskModel {
        let auth = FirebaseKioskAuth()
        let household = HouseholdSession(
            auth: auth,
            repository: FirestoreHouseholdRepository(),
            store: KeyValueHouseholdIdStore(storage: KeychainStorage.household, legacy: UserDefaultsHouseholdIdStore()),
            onFailure: { message, error in
                KioskLog.household.warning("\(message): \(describeError(error))")
            }
        )
        let sendPolicy = makeSendPolicy()
        let cooldown = TierCooldown(clock: monotonicMillis)
        let motion = MotionActivity()
        let sceneGate = VisionSceneGate()
        let debugClock = makeDebugClock()
        return KioskModel(dependencies: KioskDependencies(
            household: household,
            notes: makeNotePipeline(cooldown: cooldown, sendPolicy: sendPolicy, sceneGate: sceneGate),
            gate: CaptureGate(throttle: InferenceThrottle(intervalMillis: captionInterval, clock: monotonicMillis), policy: sendPolicy),
            uploader: FirestoreCaptionUploader(),
            feed: makeFrameFeed(),
            tierCooldown: cooldown,
            motion: motion,
            photoSource: FirestorePhotoSource(),
            lateWakeUp: LateWakeUpMonitor(
                rule: LateWakeUpRule(),
                motion: { motion.snapshot() },
                writer: FirestoreNoticeWriter(),
                onFailure: { KioskLog.household.warning("Late wake-up notice failed: \(describeError($0))") }
            ),
            sceneGate: sceneGate,
            // The daily letter shares the captions' route and cooldown (text only).
            letters: LetterGraph.dailyLetters(household: household, cooldown: cooldown, debugClock: debugClock),
            // The patch under the clock keeps the last note's route across restarts (route and time only).
            routeStore: UserDefaultsLastNoteRouteStore(),
            people: makePeople(),
            debugClock: debugClock,
            clock: monotonicMillis,
            currentUid: { auth.currentUid }
        ))
    }

    /// Captions and the text check share one tier cooldown, so both follow the same route.
    /// Without Apple's on-device model the change check is Vision's, before captioning.
    private static func makeNotePipeline(cooldown: TierCooldown, sendPolicy: SendPolicy, sceneGate: VisionSceneGate) -> NotePipeline<CGImage> {
        let runner = TieredGeneration(cooldown: cooldown) { tier, error in
            KioskLog.caption.warning("Tier \(tier) failed; falling through: \(describeError(error))")
        }
        let engine = FirebaseCaptionEngine(runner: runner)
        let textCheck = CaptionChangeCheck(model: FirebaseTextModel(runner: runner)) { error in
            KioskLog.caption.warning("Change check failed; sending anyway: \(describeError(error))")
        }
        let forceScene = debugArgument("-sceneCheck")
        return NotePipeline(
            caption: { try await engine.caption(frame: $0) },
            textCheck: textCheck,
            sceneGate: sceneGate,
            mode: { forceScene || !OnDeviceProbe.current().isModelAvailable ? .scene : .text },
            sendPolicy: sendPolicy,
            newId: { UUID().uuidString.lowercased() }
        )
    }

    /// Debug only: the room's clock at 7:05 on request (filming a morning), remembered across restarts.
    private static func makeDebugClock() -> DebugClockSwitch? {
        #if DEBUG
            DebugClockSwitch(store: UserDefaultsDebugClockStore())
        #else
            nil
        #endif
    }

    private static func makeFrameFeed() -> any FrameFeed {
        #if DEBUG && targetEnvironment(simulator)
            SampleFrameSource()
        #else
            FrontCamera()
        #endif
    }

    private static var captionInterval: Int64 {
        #if DEBUG
            debugCaptionIntervalMillis
        #else
            defaultCaptionIntervalMillis
        #endif
    }

    private static func makeSendPolicy() -> SendPolicy {
        #if DEBUG
            SendPolicy(
                minSendIntervalMillis: debugMinSendIntervalMillis,
                heartbeatIntervalMillis: debugHeartbeatIntervalMillis,
                clock: monotonicMillis
            )
        #else
            SendPolicy(clock: monotonicMillis)
        #endif
    }
}

/// Milliseconds since an arbitrary point, still counting while the device sleeps
/// (Android's `elapsedRealtime`).
@Sendable
func monotonicMillis() -> Int64 {
    Int64(clock_gettime_nsec_np(CLOCK_MONOTONIC) / 1_000_000)
}
