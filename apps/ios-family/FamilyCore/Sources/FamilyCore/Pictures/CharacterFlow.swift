import Foundation

/// The character, made once (docs/experience.md section 7, "Likeness without photos"): the
/// one picked photo is resized without EXIF (`encoder`), sent once with the character
/// template, and dropped; only the character the family confirms is stored. Never throws; a
/// result that arrives after Cancel is ignored by ``CharacterMaker``. Android: `pictures/CharacterFlow.kt`.
public struct CharacterFlow: Sendable {
    private let encoder: any PhotoEncoder
    private let painter: any PicturePainter
    private let repository: any PictureRepository

    public init(encoder: any PhotoEncoder, painter: any PicturePainter, repository: any PictureRepository) {
        self.encoder = encoder
        self.painter = painter
        self.repository = repository
    }

    public func draw(photo: PickedPhoto) async -> CharacterDrawOutcome {
        // PhotoError.unreadable, .tooLarge, or anything else loading the photo.
        let encoded: EncodedPhoto
        do {
            encoded = try encoder.encode(try await photo.load())
        } catch {
            return .unreadable
        }
        do {
            let drawn = try await painter.paint(PaintRequest(kind: .character, prompt: characterPrompt(), referenceJpeg: encoded.jpeg))
            return drawn.map { .drawn($0) } ?? .noImage
        } catch {
            return .failed(error.remoteFailure.kind)
        }
    }

    public func save(householdId: String, jpeg: Data) async -> CharacterSaveOutcome {
        do {
            try await repository.saveCharacter(householdId: householdId, jpeg: jpeg)
            return .saved
        } catch {
            return .failed(error.remoteFailure.kind)
        }
    }

    /// True when the character is gone. Pictures already drawn stay (the rules keep them).
    public func remove(householdId: String) async -> Bool {
        do {
            try await repository.removeCharacter(householdId: householdId)
            return true
        } catch {
            return false
        }
    }
}
