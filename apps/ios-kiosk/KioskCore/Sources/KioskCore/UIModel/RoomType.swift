/// Zen Maru Gothic's cap height as a share of the font size (OS/2 sCapHeight 700 of
/// unitsPerEm 1000, both bundled weights). Used to centre things on the middle of capitals.
public let roomFontCapHeightEm = 0.7

/// Zen Maru Gothic's text box per em (hhea ascender 1160 + descender 288 of 1000 units, both
/// bundled weights, no line gap). One line of room text is this tall whatever its line
/// height, on Android (Compose keeps the full ascent and descent) and on iOS alike.
public let roomFontBoxEm = 1.448

/// The two bundled weights; nothing else is synthesized.
public enum RoomFontWeight: Sendable {
    case medium
    case bold
}

/// One style of the felt UI's type: size and line height in points (Android sp), weight.
public struct RoomTextStyle: Equatable, Sendable {
    public let size: Double
    public let lineHeight: Double
    public let weight: RoomFontWeight

    public init(size: Double, lineHeight: Double, weight: RoomFontWeight = .medium) {
        self.size = size
        self.lineHeight = lineHeight
        self.weight = weight
    }

    /// One line of this style at font scale 1: the font's box.
    public var oneLineHeight: Double { size * roomFontBoxEm }

    /// Spacing to add between lines so they are `lineHeight` apart (negative when the
    /// font's box is taller than the line; iOS may clamp that to zero).
    public var extraLineSpacing: Double { lineHeight - oneLineHeight }
}

/// Type sizes shared by `RoomType` and the card heights (pt).
public let roomLabelSize = 14.0
public let roomLabelLineHeight = 24.0
public let wordsBodySize = 17.0
public let wordsBodyLineHeight = 22.0
public let pairingHintSize = 12.0
public let pairingHintLineHeight = 16.0
public let menuSettingSize = 17.0
public let menuSettingLineHeight = 24.0

/// The felt UI's whole type scale (Android's `RoomType`), tuned here only. Sized for
/// reading from across a living room.
public enum RoomType {
    /// The date under the embroidered clock.
    public static let date = RoomTextStyle(size: 26, lineHeight: 32, weight: .bold)
    /// The room card's words (family words, "Ano told your family.").
    public static let note = RoomTextStyle(size: 22, lineHeight: 32, weight: .bold)
    /// The room card's greeting: smaller and calmer than `note`.
    public static let greeting = RoomTextStyle(size: 18, lineHeight: 26)
    /// Small labels: who a message is from, when, "Writing...", card titles, hints.
    public static let label = RoomTextStyle(size: roomLabelSize, lineHeight: roomLabelLineHeight)
    /// The family's words in Ano's room: a little smaller than `note`, so two lines fit.
    public static let wordsNote = RoomTextStyle(size: wordsBodySize, lineHeight: wordsBodyLineHeight, weight: .bold)
    /// The compact pairing card's hint beside the code.
    public static let pairingHint = RoomTextStyle(size: pairingHintSize, lineHeight: pairingHintLineHeight)
    /// Pose pills in the menu.
    public static let menuItem = RoomTextStyle(size: 20, lineHeight: 24, weight: .bold)
    /// Settings pills and dialog buttons.
    public static let menuSetting = RoomTextStyle(size: menuSettingSize, lineHeight: menuSettingLineHeight, weight: .bold)
    /// A small felt pill's words (the pairing card's Done).
    public static let smallPill = RoomTextStyle(size: roomLabelSize, lineHeight: roomLabelLineHeight, weight: .bold)
    /// Second lines in the menu ("Plays once"), the debug line.
    public static let menuSmall = RoomTextStyle(size: 13, lineHeight: 16)
    /// Dialog titles.
    public static let title = RoomTextStyle(size: 22, lineHeight: 32, weight: .bold)
    /// Dialog and pairing card body text.
    public static let body = RoomTextStyle(size: 17, lineHeight: 24)
    /// A dialog's small print (the People dialogs' consent and notes), muted.
    public static let fine = RoomTextStyle(size: 13, lineHeight: 19)
    /// A small bold caption over a picture tile ("Photo", "Ano's picture").
    public static let tileCaption = RoomTextStyle(size: 13, lineHeight: 16, weight: .bold)
}
