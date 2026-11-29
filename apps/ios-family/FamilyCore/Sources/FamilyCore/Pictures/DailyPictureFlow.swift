import Foundation

/// How drawing a day's picture ended.
public enum DrawOutcome: Sendable, Equatable {
    case drawn(Illustration)
    /// The model drew nothing; the letter stays without a picture.
    case noImage
    case failed(RemoteErrorKind)
}

/// Ano's picture of a letter's day, drawn in the cloud: the fixed template with the checked
/// scene, and the character as the reference for the person. Nothing else is sent: no letter
/// text, no notes, no camera image (none exists on the family side). The first family phone
/// to store the day's picture wins; a later one shows that one. Never throws.
/// Android: `pictures/DailyPictureFlow.kt`.
public struct DailyPictureFlow: Sendable {
    private let repository: any PictureRepository
    private let painter: any PicturePainter

    public init(repository: any PictureRepository, painter: any PicturePainter) {
        self.repository = repository
        self.painter = painter
    }

    public func draw(householdId: String, request: DrawRequest, character: CharacterImage) async -> DrawOutcome {
        do {
            if let theirs = try await repository.findIllustration(householdId: householdId, day: request.day) {
                return .drawn(theirs)
            }
            return try await paintAndSave(householdId: householdId, request: request, character: character)
        } catch {
            return .failed(error.remoteFailure.kind)
        }
    }

    private func paintAndSave(householdId: String, request: DrawRequest, character: CharacterImage) async throws -> DrawOutcome {
        let paint = PaintRequest(kind: .scene, prompt: scenePrompt(request.scene), referenceJpeg: character.jpeg)
        guard let jpeg = try await painter.paint(paint) else { return .noImage }
        let illustration = Illustration(day: request.day, jpeg: jpeg, model: painter.modelName)
        return .drawn(try await save(householdId: householdId, illustration: illustration))
    }

    /// If another family phone stored the day first, that picture is shown.
    private func save(householdId: String, illustration: Illustration) async throws -> Illustration {
        do {
            try await repository.createIllustration(householdId: householdId, illustration: illustration)
            return illustration
        } catch {
            guard error.remoteFailure.kind == .denied,
                  let theirs = try await repository.findIllustration(householdId: householdId, day: illustration.day)
            else { throw error }
            return theirs
        }
    }
}
