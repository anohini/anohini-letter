/// Words from the family for the person at home ("From Haruto: ..."): the few words sent
/// with a photo, shown while that photo hangs on the wall (Android's `KioskMessage`).
/// `from` is the name the sender typed; nil when they gave none ("From your family").
public struct KioskMessage: Equatable, Hashable, Sendable {
    public let from: String?
    public let text: String

    public init(from: String?, text: String) {
        self.from = from
        self.text = text
    }
}

/// Debug builds: the sample family message (shown as the words of any wall picture
/// without its own, so the card can be seen without the family app).
public let sampleFamilyMessage = KioskMessage(from: "Haruto", text: "We won on Sunday!")

/// The words of each photo the family wrote a note for, by id (`HomePhoto.note`, with
/// `HomePhoto.from` when they gave a name). A `sample` (debug) is the note of every wall
/// picture in `wallIds` without words of its own.
public func wallNotes(photos: [HomePhoto], wallIds: [String], sample: KioskMessage?) -> [String: KioskMessage] {
    let written = Dictionary(
        photos.compactMap { photo in photo.note.map { (photo.id, KioskMessage(from: photo.from, text: $0)) } },
        uniquingKeysWith: { first, _ in first }
    )
    let sampled = sample.map { message in Dictionary(wallIds.map { ($0, message) }, uniquingKeysWith: { first, _ in first }) } ?? [:]
    return sampled.merging(written) { _, own in own }
}

/// The family's words for the felt card under the room clock, or nil for no card (Android's
/// `wallWordsFor`, without the room's types): the note of the photo that hangs on the wall.
/// None while nothing hangs (`hungPhotoId` nil: also while she carries a frame), none once
/// the family deleted the hung photo (it is no longer among `wallIds`), and none at night.
public func wallWords(hungPhotoId: String?, isNight: Bool, wallIds: [String], notes: [String: KioskMessage]) -> KioskMessage? {
    guard let hung = hungPhotoId, !isNight, wallIds.contains(hung) else { return nil }
    return notes[hung]
}
