import Foundation

/*
 * The part of the day a note's local time falls in, given with each note line of the letter
 * prompt ("17:33 (evening) ..."; port of Android's `letter/PartOfDay.kt`). A small on-device
 * model copies the times it sees, so it is handed the words instead of converting a clock
 * time itself. The letter prompt's time rule names the matching plain words ("in the
 * morning", "around noon", "in the afternoon", "in the evening", "at night").
 */

/// A part of the day, with the `label` the note line carries.
public enum PartOfDay: CaseIterable, Sendable {
    case morning
    case aroundNoon
    case afternoon
    case evening
    case night

    public var label: String {
        switch self {
        case .morning: "morning"
        case .aroundNoon: "around noon"
        case .afternoon: "afternoon"
        case .evening: "evening"
        case .night: "night"
        }
    }
}

/// Morning 04:00-10:59, around noon 11:00-12:59, afternoon 13:00-16:59, evening 17:00-20:59, night 21:00-03:59.
public func partOfDay(_ time: LocalTime) -> PartOfDay {
    switch time.hour {
    case 4...10: .morning
    case 11...12: .aroundNoon
    case 13...16: .afternoon
    case 17...20: .evening
    default: .night
    }
}
