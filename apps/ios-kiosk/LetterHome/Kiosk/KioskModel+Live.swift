import Darwin
import KioskCore

extension KioskModel {
    /// The production graph: Firebase adapters around the KioskCore logic.
    static func live() -> KioskModel {
        let auth = FirebaseKioskAuth()
        let household = HouseholdSession(
            auth: auth,
            repository: FirestoreHouseholdRepository(),
            store: UserDefaultsHouseholdIdStore(),
            onFailure: { message, error in
                KioskLog.household.warning("\(message): \(describeError(error))")
            }
        )
        // One cooldown for captions and the change check, so both follow the same route.
        let cooldown = TierCooldown(clock: monotonicMillis)
        let runner = TieredGeneration(cooldown: cooldown) { tier, error in
            KioskLog.caption.warning("Tier \(tier) failed; falling through: \(describeError(error))")
        }
        let changeCheck = CaptionChangeCheck(model: FirebaseTextModel(runner: runner)) { error in
            KioskLog.caption.warning("Change check failed; sending anyway: \(describeError(error))")
        }
        return KioskModel(
            household: household,
            engine: FirebaseCaptionEngine(runner: runner),
            changeCheck: changeCheck,
            sendPolicy: makeSendPolicy(),
            uploader: FirestoreCaptionUploader(),
            camera: makeFrameSource(),
            tierCooldown: cooldown,
            currentUid: { auth.currentUid }
        )
    }

    private static func makeFrameSource() -> any FrameSource {
        #if DEBUG && targetEnvironment(simulator)
            SampleFrameSource()
        #else
            FrontCamera()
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
