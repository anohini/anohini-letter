import Foundation
@testable import KioskCore

/// The letter tests' zone and day, as on Android.
let letterZone = TimeZone(identifier: "Asia/Tokyo")!
let letterDay = LocalDate(year: 2026, month: 11, day: 29)

/// Epoch millis of `hour:minute` on `date` in Tokyo.
func letterAt(_ date: LocalDate, _ hour: Int, _ minute: Int = 0) -> Int64 {
    date.millis(at: LocalTime(hour: hour, minute: minute), in: letterZone)
}

let minuteMillis: Int64 = 60_000
