import Foundation

/*
 * A home's photos (the "12 >" beside the photo on her frame now): every photo the family
 * sent to that home, newest first, the newest tagged "On the frame" (the kiosk shows the
 * newest; the detail's frame shows the same one).
 */

/// One square on the photos screen.
public struct PhotoTile: Equatable, Sendable, Identifiable {
    public let photo: SentPhoto
    /// The photo on the home's frame now.
    public let onFrame: Bool

    public var id: String { photo.id }

    public init(photo: SentPhoto, onFrame: Bool) {
        self.photo = photo
        self.onFrame = onFrame
    }
}

/// Every photo sent to a home, newest first by when it was sent (photos sent at the same
/// moment keep the order they came in); the first is on the frame. Immutable.
public struct PhotoListing: Equatable, Sendable {
    public let tiles: [PhotoTile]

    public init(_ photos: [SentPhoto]) {
        let newestFirst = photos.enumerated()
            .sorted { lhs, rhs in
                lhs.element.addedAtMillis != rhs.element.addedAtMillis
                    ? lhs.element.addedAtMillis > rhs.element.addedAtMillis
                    : lhs.offset < rhs.offset
            }
            .map(\.element)
        tiles = newestFirst.enumerated().map { PhotoTile(photo: $0.element, onFrame: $0.offset == 0) }
    }

    public var ids: [String] { tiles.map(\.id) }
    public var count: Int { tiles.count }
    public var isEmpty: Bool { tiles.isEmpty }

    /// The photo on the home's frame now: the newest.
    public var framePhoto: SentPhoto? { tiles.first?.photo }
}

public let onFrameTagLabel = "On the frame"

/// "Nov 27" (with the year when it is not this year's); nil without a time.
public func photoDayLabel(_ millis: Int64, nowMillis: Int64, timeZone: TimeZone) -> String? {
    guard millis > 0 else { return nil }
    let day = LocalDay(millis: millis, timeZone: timeZone)
    let label = letterDayLabel(day)
    return day.year == LocalDay(millis: nowMillis, timeZone: timeZone).year ? label : "\(label), \(day.year)"
}

/// VoiceOver for a square: "Photo from Haruto, Nov 27, on the frame now", ", chosen".
public func photoSpoken(_ photo: SentPhoto, onFrame: Bool, chosen: Bool, nowMillis: Int64, timeZone: TimeZone) -> String {
    let who = trimmedOrNil(photo.from).map { "Photo from \($0)" } ?? "Photo"
    return [
        who,
        photoDayLabel(photo.addedAtMillis, nowMillis: nowMillis, timeZone: timeZone),
        onFrame ? "on the frame now" : nil,
        chosen ? "chosen" : nil
    ]
    .compactMap { $0 }
    .joined(separator: ", ")
}

/// Under a photo shown large: "Haruto · Nov 27", either alone, or nil.
public func photoByline(_ photo: SentPhoto, nowMillis: Int64, timeZone: TimeZone) -> String? {
    let parts = [trimmedOrNil(photo.from), photoDayLabel(photo.addedAtMillis, nowMillis: nowMillis, timeZone: timeZone)].compactMap { $0 }
    return parts.isEmpty ? nil : parts.joined(separator: " \u{00B7} ")
}

/// "12 photos", "1 photo".
public func photoCountSpoken(_ count: Int) -> String {
    count == 1 ? "1 photo" : "\(count) photos"
}

/// VoiceOver for the "12 >" beside the photo on the frame now.
public func allPhotosSpoken(count: Int, label: String) -> String {
    count == 1 ? "1 photo sent to \(label)" : "All \(count) photos sent to \(label)"
}

/// The photos screen without any photo.
public func noPhotosLine(_ label: String) -> String {
    "No photos on \(possessive(label)) frame yet."
}
