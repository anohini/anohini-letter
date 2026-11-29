import Foundation
import KioskCore

/// The daily letter as the live kiosk runs it (Android's `createDailyLetters`): on the
/// captions' route and cooldown (`textModelPlan`: Apple's on-device model where it is
/// available, else Gemini in the cloud; text only, the day's notes in). The day's notes and
/// the waiting letter live in `Application Support/letter`, excluded from backups and never
/// uploaded; only the finished letter is sent, once the household is ready. Faces are off on
/// iOS, so there are no registered names (the cloud prompt still never names anyone).
/// Debug builds shorten the dark settle and drop the evening and next-morning rules, so the
/// light can be tried at any hour, and log the letter's text and scene for prompt work; their
/// morning time follows the debug clock (`debugClock`, "Clock: 7:05"), and nothing else does.
enum LetterGraph {
    static func dailyLetters(household: HouseholdSession, cooldown: TierCooldown, debugClock: DebugClockSwitch?) -> DailyLetters? {
        guard let directory = letterDirectory() else {
            KioskLog.letter.error("No Application Support directory: the daily letter is off")
            return nil
        }
        let runner = TieredGeneration(cooldown: cooldown) { tier, error in
            KioskLog.letter.warning("Tier \(tier) failed; falling through: \(describeError(error))")
        }
        // Debug `-letterOnCloud`: the letter takes the iOS 18 route (Gemini through
        // `GenerativeModel`, IN_CLOUD) even where Apple's on-device model is available.
        let onCloud = letterOnCloud
        let plan: @Sendable () -> [ModelChoice] = { onCloud ? textModelPlan(.unsupported) : textModelPlan(OnDeviceProbe.current()) }
        return DailyLetters(
            store: FileLetterStore(directory: directory),
            author: ModelLetterAuthor(runner: runner, plan: plan, call: call(.letter)),
            // The scene of Ano's illustration, from the finished letter's text (docs/experience.md section 7).
            scenes: ModelSceneAuthor(runner: runner, plan: plan, call: call(.scene)),
            outbox: HouseholdLetterOutbox(household: household, sender: FirestoreLetterSender()),
            schedule: LetterSchedule(config: config),
            upAt: { realMillis in debugClock?.upAtMillis(realMillis) ?? realMillis },
            log: { message, error in
                if let error {
                    KioskLog.letter.warning("\(message): \(describeError(error))")
                } else {
                    KioskLog.letter.info(message)
                }
            },
            onWritten: { letter in
                #if DEBUG
                    KioskLog.letter.info("Letter for \(letter.day) (\(letter.source.rawValue)): \(letter.text) | scene: \(sceneText(letter.scene))")
                #endif
            }
        )
    }

    private static var letterOnCloud: Bool {
        #if DEBUG
            ProcessInfo.processInfo.arguments.contains("-letterOnCloud")
        #else
            false
        #endif
    }

    private static var config: LetterConfig {
        #if DEBUG
            .debug
        #else
            LetterConfig()
        #endif
    }

    private static func call(_ config: CallConfig) -> TextModelCall {
        { prompt, choice in
            let answer = try await ModelCalls.longText(prompt, on: choice, config: config)
            KioskLog.letter.info("Answered by \(choice.rawValue) -> \(choice.source.rawValue) (\(answer?.count ?? 0) chars)")
            return answer
        }
    }

    /// `Application Support/letter` (created on the first write).
    private static func letterDirectory() -> URL? {
        guard let support = try? FileManager.default.url(for: .applicationSupportDirectory, in: .userDomainMask, appropriateFor: nil, create: true) else {
            return nil
        }
        return FileLetterStore.directory(applicationSupport: support)
    }

    private static func sceneText(_ scene: LetterScene?) -> String {
        guard let scene else { return "none" }
        return "\(scene.place) / \(scene.activity) / \(scene.objects.joined(separator: ", ")) / \(scene.timeOfDay.wire)"
    }
}
