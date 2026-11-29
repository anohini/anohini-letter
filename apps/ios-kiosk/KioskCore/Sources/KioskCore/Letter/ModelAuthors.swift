import Foundation

/// One text-only prompt on one model choice; nil or empty when the model gave no text.
public typealias TextModelCall = @Sendable (_ prompt: String, _ choice: ModelChoice) async throws -> String?

/// Thrown when a model returned nothing usable as a letter, so the next tier is tried.
public struct EmptyLetterError: Error, LocalizedError {
    public init() {}

    public var errorDescription: String? { "The model returned no usable letter." }
}

/// Thrown when the registered names cannot be read: the cloud is not asked for the letter.
public struct NamesUnavailableError: Error, LocalizedError {
    public init() {}

    public var errorDescription: String? { "Registered names could not be read; the cloud is not asked for the letter." }
}

/// Writes the daily letter on the captions' route and cooldown (port of Android's
/// `FirebaseLetterAuthor`): the models of `plan` in order (`textModelPlan`: Apple's on-device
/// model when it is available, then Gemini in the cloud), the first usable letter wins. Text
/// only: the day's notes go in, never an image. On the device the prompt names people as the
/// notes do; the cloud gets the notes with every registered name replaced by "someone"
/// (`withoutNames`), as captions never give the cloud names. If the names cannot be read, the
/// cloud is not asked. An answer `cleanLetter` leaves nothing of counts as that tier failing.
public struct ModelLetterAuthor: LetterAuthor {
    private let runner: TieredGeneration
    private let plan: @Sendable () -> [ModelChoice]
    private let call: TextModelCall
    private let registeredNames: @Sendable () throws -> [String]
    private let timeZone: @Sendable () -> TimeZone

    public init(
        runner: TieredGeneration,
        plan: @escaping @Sendable () -> [ModelChoice],
        call: @escaping TextModelCall,
        registeredNames: @escaping @Sendable () throws -> [String] = { [] },
        timeZone: @escaping @Sendable () -> TimeZone = { .current }
    ) {
        self.runner = runner
        self.plan = plan
        self.call = call
        self.registeredNames = registeredNames
        self.timeZone = timeZone
    }

    public func write(notes: [DayNote]) async throws -> LetterDraft {
        let zone = timeZone()
        let onDevicePrompt = letterPrompt(noteLines(notes, timeZone: zone), people: .asInNotes)
        let cloudPrompt = (try? registeredNames()).map { names in
            letterPrompt(noteLines(notes.map { $0.with(text: withoutNames($0.text, names)) }, timeZone: zone), people: .anonymous)
        }
        let call = self.call
        let tiers = plan().map { choice in
            GenerationTier<LetterDraft>(name: choice.tierName(withImage: false), onDevice: choice.source == .onDevice) {
                let prompt: String
                if choice.source == .onDevice {
                    prompt = onDevicePrompt
                } else if let cloudPrompt {
                    prompt = cloudPrompt
                } else {
                    throw NamesUnavailableError()
                }
                guard let text = cleanLetter(try await call(prompt, choice)) else { throw EmptyLetterError() }
                return LetterDraft(text: text, source: choice.source)
            }
        }
        return try await runner.run(tiers)
    }
}

/// Writes the scene of Ano's illustration on the captions' route and cooldown (port of
/// Android's `FirebaseSceneAuthor`). Text only: the finished letter goes in, never an image.
/// The cloud gets the letter with every registered name replaced by "someone"
/// (`withoutNames`); if the names cannot be read there is no scene, as the names check needs
/// them.
///
/// Only a model that fails falls through to the next tier; an answer that is not a valid
/// scene (`sceneFrom`) is no scene, so a weak answer never puts the on-device model on
/// cooldown or sends the letter to the cloud.
public struct ModelSceneAuthor: SceneAuthor {
    private let runner: TieredGeneration
    private let plan: @Sendable () -> [ModelChoice]
    private let call: TextModelCall
    private let registeredNames: @Sendable () throws -> [String]

    public init(
        runner: TieredGeneration,
        plan: @escaping @Sendable () -> [ModelChoice],
        call: @escaping TextModelCall,
        registeredNames: @escaping @Sendable () throws -> [String] = { [] }
    ) {
        self.runner = runner
        self.plan = plan
        self.call = call
        self.registeredNames = registeredNames
    }

    public func describe(letterText: String) async throws -> LetterScene? {
        guard let names = try? registeredNames() else { return nil }
        let onDevicePrompt = scenePrompt(letterText)
        let cloudPrompt = scenePrompt(withoutNames(letterText, names))
        let call = self.call
        let tiers = plan().map { choice in
            GenerationTier<String?>(name: choice.tierName(withImage: false), onDevice: choice.source == .onDevice) {
                try await call(choice.source == .onDevice ? onDevicePrompt : cloudPrompt, choice)
            }
        }
        return sceneFrom(try await runner.run(tiers), letterText: letterText, names: names)
    }
}
