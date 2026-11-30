import Foundation

/*
 * The style reference for portraits (owner, 2026-11-30): one fixed sheet in Anohini's house
 * style that goes with every portrait request, first, so the model copies its style, framing
 * and level of detail instead of reading them from the words alone. It shows two other
 * people side by side with different hair, so no one hairstyle carries over; the prompt
 * says to take the hair only from the photo. A day's picture never carries it. Android
 * sends the same sheet.
 */

/// The bundled style reference (a 1024 x 512 JPEG: two square portraits side by side), read
/// once from the package's resources; nil only when the app was built without them.
public let bundledPortraitStyleReference: Data? = Bundle.module
    .url(forResource: "portrait_style_reference", withExtension: "jpg")
    .flatMap { try? Data(contentsOf: $0) }

/// What goes to the image model for a portrait: the style reference first, then the
/// person's face photo, then `characterPrompt()` (1:1). Never a name.
public func portraitPaintRequest(styleReference: Data, face: Data) -> PaintRequest {
    PaintRequest(kind: .portrait, prompt: characterPrompt(), references: [styleReference, face])
}
