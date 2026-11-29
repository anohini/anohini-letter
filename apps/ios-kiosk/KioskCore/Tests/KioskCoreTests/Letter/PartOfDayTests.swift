import Testing
@testable import KioskCore

/// Port of Android's `PartOfDayTest`.
@Suite("PartOfDay")
struct PartOfDayTests {
    @Test("each part of the day starts and ends where it should")
    func boundaries() {
        let cases: [(LocalTime, PartOfDay)] = [
            (LocalTime(hour: 4, minute: 0), .morning),
            (LocalTime(hour: 10, minute: 59), .morning),
            (LocalTime(hour: 11, minute: 0), .aroundNoon),
            (LocalTime(hour: 12, minute: 59), .aroundNoon),
            (LocalTime(hour: 13, minute: 0), .afternoon),
            (LocalTime(hour: 16, minute: 59), .afternoon),
            (LocalTime(hour: 17, minute: 0), .evening),
            (LocalTime(hour: 20, minute: 59), .evening),
            (LocalTime(hour: 21, minute: 0), .night),
            (LocalTime(hour: 23, minute: 59), .night),
            (LocalTime(hour: 0, minute: 0), .night),
            (LocalTime(hour: 3, minute: 59), .night)
        ]
        for (time, part) in cases {
            #expect(partOfDay(time) == part, "at \(time.hour):\(time.minute)")
        }
    }

    @Test("the labels are the words given with each note line")
    func labels() {
        #expect(PartOfDay.allCases.map(\.label) == ["morning", "around noon", "afternoon", "evening", "night"])
    }
}
