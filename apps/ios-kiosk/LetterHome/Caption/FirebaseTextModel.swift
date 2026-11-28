import KioskCore

/// Text-only prompts (the NEW / SAME change check) on the same route as captions, but
/// without an image, so Apple's on-device model is used whenever it is available.
/// Only caption text is sent here, never an image. Share the runner's cooldown with the
/// caption engine.
struct FirebaseTextModel: TextModel {
    let runner: TieredGeneration

    func generate(prompt: String) async throws -> String? {
        let tiers = textModelPlan(OnDeviceProbe.current()).map { choice in
            GenerationTier<String?>(name: choice.tierName(withImage: false), onDevice: choice.source == .onDevice) {
                let answer = try await ModelCalls.text(prompt, on: choice)
                KioskLog.caption.info("Change check answered by \(choice.rawValue): \(answer ?? "(none)")")
                return answer
            }
        }
        return try await runner.run(tiers)
    }
}
