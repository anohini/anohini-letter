import Foundation

/// How drawing a day's picture ended.
public enum DrawOutcome: Sendable, Equatable {
    case drawn(Illustration)
    /// The model drew nothing; the letter stays without a picture.
    case noImage
    case failed(RemoteErrorKind)
}

/// Ano's picture of a letter's day, drawn in the cloud: the portraits of the people the scene
/// names (as images, in order; none for a scene without people), then the fixed template
/// with the checked scene. Nothing else is sent: no names, no letter text, no notes, no
/// camera image (none exists on the family side). The first family phone to store the day's
/// picture wins; a later one shows that one. Never throws. Android: `pictures/DailyPictureFlow.kt`.
public struct DailyPictureFlow: Sendable {
    private let repository: any PictureRepository
    private let painter: any PicturePainter

    public init(repository: any PictureRepository, painter: any PicturePainter) {
        self.repository = repository
        self.painter = painter
    }

    public func draw(householdId: String, request: DrawRequest) async -> DrawOutcome {
        do {
            if let theirs = try await repository.findIllustration(householdId: householdId, day: request.day) {
                return .drawn(theirs)
            }
            return try await paintAndSave(householdId: householdId, request: request)
        } catch {
            return .failed(error.remoteFailure.kind)
        }
    }

    private func paintAndSave(householdId: String, request: DrawRequest) async throws -> DrawOutcome {
        let portraits = request.portraits.map(\.jpeg)
        let prompt = scenePrompt(request.scene, portraitCount: portraits.count)
        let paint = PaintRequest(kind: .scene, prompt: prompt, references: portraits)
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
