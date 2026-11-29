import KioskCore
import SwiftUI

extension EnvironmentValues {
    /// What the room's felt clock shows (Android's `LocalRoomClock`): real time, unless a
    /// debug build set it to 7:05 ("Clock: 7:05", `DebugClock`). Nothing else on screen reads it.
    @Entry var roomClock: DebugClock = .real
}
