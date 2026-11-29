import Foundation
import os
import Testing
@testable import KioskCore

/// The prompts each model got, and what it answers.
private final class FakeTextModels: Sendable {
    private let answers: [ModelChoice: Result<String?, TestFailure>]
    private let asked = OSAllocatedUnfairLock(initialState: [(ModelChoice, String)]())

    init(_ answers: [ModelChoice: Result<String?, TestFailure>]) {
        self.answers = answers
    }

    var prompts: [(ModelChoice, String)] { asked.withLock { $0 } }

    var call: TextModelCall {
        { prompt, choice in
            self.asked.withLock { $0.append((choice, prompt)) }
            return try (self.answers[choice] ?? .failure(TestFailure(message: "no model"))).get()
        }
    }
}

private let onDeviceThenCloud: @Sendable () -> [ModelChoice] = { [.appleOnDevice, .geminiThroughFoundationModels] }
private let cloudOnly: @Sendable () -> [ModelChoice] = { [.geminiDirect] }

private let goodLetter = "Teruko seemed to make tea in the morning. The cat came to the veranda again."

@Suite("ModelLetterAuthor")
struct ModelLetterAuthorTests {
    private let notes = [
        DayNote(id: "a", capturedAtMillis: letterAt(letterDay, 7, 40), text: "Teruko seems to be making tea.", source: .onDevice)
    ]

    private func author(_ models: FakeTextModels, plan: @escaping @Sendable () -> [ModelChoice], names: @escaping @Sendable () throws -> [String] = { ["Teruko"] }) -> ModelLetterAuthor {
        ModelLetterAuthor(
            runner: TieredGeneration(cooldown: TierCooldown(clock: { 0 })),
            plan: plan,
            call: models.call,
            registeredNames: names,
            timeZone: { letterZone }
        )
    }

    @Test("on the device the notes go in as they are, and the letter is on device")
    func onDevice() async throws {
        let models = FakeTextModels([.appleOnDevice: .success("\"\(goodLetter)\"\n\nWarmly,\nAno")])
        let draft = try await author(models, plan: onDeviceThenCloud).write(notes: notes)
        #expect(draft == LetterDraft(text: goodLetter, source: .onDevice))
        #expect(models.prompts.map(\.1) == [letterPrompt(["07:40 (morning) Teruko seems to be making tea."], people: .asInNotes)])
    }

    @Test("the cloud gets the notes without the registered names, never asked to name anyone")
    func cloud() async throws {
        let models = FakeTextModels([.geminiDirect: .success("Someone seemed to make tea in the morning.")])
        let draft = try await author(models, plan: cloudOnly).write(notes: notes)
        #expect(draft == LetterDraft(text: "Someone seemed to make tea in the morning.", source: .inCloud))
        #expect(models.prompts.map(\.1) == [letterPrompt(["07:40 (morning) Someone seems to be making tea."], people: .anonymous)])
    }

    @Test("an empty or unusable answer falls through to the next tier")
    func fallsThrough() async throws {
        let models = FakeTextModels([
            .appleOnDevice: .success("Please call her."),
            .geminiThroughFoundationModels: .success(goodLetter)
        ])
        let draft = try await author(models, plan: onDeviceThenCloud).write(notes: notes)
        #expect(draft.source == .inCloud)
        #expect(models.prompts.map(\.0) == [.appleOnDevice, .geminiThroughFoundationModels])
    }

    @Test("without the registered names the cloud is not asked")
    func namesUnavailable() async {
        let models = FakeTextModels([.geminiDirect: .success(goodLetter)])
        await #expect(throws: NamesUnavailableError.self) {
            try await author(models, plan: cloudOnly, names: { throw TestFailure(message: "locked") }).write(notes: notes)
        }
        #expect(models.prompts.isEmpty)
    }

    @Test("when every model fails, the letter is not written")
    func everyModelFails() async {
        let models = FakeTextModels([.appleOnDevice: .success(nil), .geminiThroughFoundationModels: .failure(TestFailure(message: "offline"))])
        await #expect(throws: TestFailure.self) { try await author(models, plan: onDeviceThenCloud).write(notes: notes) }
    }
}

@Suite("ModelSceneAuthor")
struct ModelSceneAuthorTests {
    private let letter = "Teruko seemed to rest on the sofa with a cup of tea. The cat came to the veranda again."
    private let answer = #"{"place": "sofa", "activity": "resting with tea", "objects": ["cup"], "timeOfDay": "afternoon"}"#

    private func author(_ models: FakeTextModels, plan: @escaping @Sendable () -> [ModelChoice], names: @escaping @Sendable () throws -> [String] = { ["Teruko"] }) -> ModelSceneAuthor {
        ModelSceneAuthor(runner: TieredGeneration(cooldown: TierCooldown(clock: { 0 })), plan: plan, call: models.call, registeredNames: names)
    }

    @Test("the scene comes from the finished letter, on the device as it is")
    func onDevice() async throws {
        let models = FakeTextModels([.appleOnDevice: .success(answer)])
        let scene = try await author(models, plan: onDeviceThenCloud).describe(letterText: letter)
        #expect(scene == LetterScene(place: "sofa", activity: "resting with tea", objects: ["cup"], timeOfDay: .afternoon))
        #expect(models.prompts.map(\.1) == [scenePrompt(letter)])
    }

    @Test("the cloud gets the letter without the registered names")
    func cloud() async throws {
        let models = FakeTextModels([.geminiDirect: .success(answer)])
        _ = try await author(models, plan: cloudOnly).describe(letterText: letter)
        #expect(models.prompts.map(\.1) == [scenePrompt("Someone seemed to rest on the sofa with a cup of tea. The cat came to the veranda again.")])
    }

    @Test("an invalid answer is no scene, and the cloud is not asked")
    func invalidAnswer() async throws {
        let models = FakeTextModels([.appleOnDevice: .success("a sofa"), .geminiThroughFoundationModels: .success(answer)])
        #expect(try await author(models, plan: onDeviceThenCloud).describe(letterText: letter) == nil)
        #expect(models.prompts.map(\.0) == [.appleOnDevice])
    }

    @Test("without the registered names there is no scene")
    func namesUnavailable() async throws {
        let models = FakeTextModels([.appleOnDevice: .success(answer)])
        #expect(try await author(models, plan: onDeviceThenCloud, names: { throw TestFailure(message: "locked") }).describe(letterText: letter) == nil)
        #expect(models.prompts.isEmpty)
    }
}
