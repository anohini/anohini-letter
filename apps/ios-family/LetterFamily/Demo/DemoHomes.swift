#if DEBUG
    import FamilyCore
    import UIKit

    /// Debug builds only: the screens with made-up homes, without Firebase (for looking at
    /// the layout on a simulator). Launch arguments: `-demoHomes` (two homes: the overview),
    /// `-demoOneHome` (one home's TODAY), `-demoPairing` (the first pairing screen). Nothing
    /// is written anywhere: "Send" only pretends (a moment's wait, then "Sent to ..."),
    /// pairing does nothing, and the tab chosen is not kept.
    enum DemoHomes: String, CaseIterable {
        case two = "-demoHomes"
        case one = "-demoOneHome"
        case pairing = "-demoPairing"

        static var requested: DemoHomes? {
            ProcessInfo.processInfo.arguments.lazy.compactMap(DemoHomes.init(rawValue:)).first
        }

        @MainActor
        func model() -> FamilyModel {
            let model = FamilyModel(services: nil, hooks: .none)
            let now = currentTimeMillis()
            let zone = TimeZone.current
            let mom = Home(householdId: "demo-mom", label: "Mom")
            let dad = Home(householdId: "demo-dad", label: "Dad's parents")
            let homes: [Home] = switch self {
            case .two: [mom, dad]
            case .one: [mom]
            case .pairing: []
            }
            let feeds = [
                mom.householdId: HomeFeed(householdId: mom.householdId, services: nil, initial: Self.momState(now: now, zone: zone)),
                dad.householdId: HomeFeed(householdId: dad.householdId, services: nil, initial: Self.dadState(now: now, zone: zone))
            ].filter { id, _ in homes.contains { $0.householdId == id } }
            model.showDemo(homes: HomeList(homes), feeds: feeds)
            return model
        }

        private static func at(_ day: LocalDay, _ hour: Int, _ minute: Int, _ zone: TimeZone) -> Int64 {
            day.millis(hour: hour, minute: minute, timeZone: zone)
        }

        private static func momState(now: Int64, zone: TimeZone) -> HomeFeedState {
            let today = LocalDay(millis: now, timeZone: zone)
            let yesterday = today.adding(days: -1)
            let earlier = today.adding(days: -2)
            let letters = [
                sampleLetter(nowMillis: now, timeZone: zone),
                DailyLetter(
                    id: earlier.description, day: earlier,
                    text: "Teruko spent the morning in the field and had a long call in the afternoon. The cat slept on the veranda.",
                    source: .inCloud, upAtMillis: at(yesterday, 6, 25, zone)
                )
            ]
            let captions = [
                CaptionEntry(id: "m1", capturedAtMillis: at(today, 7, 10, zone), text: "Teruko seems to be having breakfast at the table.", source: .onDevice),
                CaptionEntry(id: "m2", capturedAtMillis: at(today, 9, 40, zone), text: "She seems to be watering the plants by the window.", source: .onDevice),
                CaptionEntry(id: "m3", capturedAtMillis: at(today, 10, 55, zone), text: "Teruko came back with a basket of vegetables.", source: .inCloud),
                CaptionEntry(id: "m4", capturedAtMillis: at(today, 12, 20, zone), text: "She seems to be resting on the sofa with tea.", source: .onDevice)
            ]
            return HomeFeedState()
                .withLetters(letters)
                .withCaptions(captions.filter { $0.capturedAtMillis <= now })
                .withNotices([])
                .withPhotos([SentPhoto(id: "demo-photo", addedAtMillis: now, jpeg: demoPhoto(), note: "We won on Sunday!")])
        }

        private static func dadState(now: Int64, zone: TimeZone) -> HomeFeedState {
            let today = LocalDay(millis: now, timeZone: zone)
            let earlier = today.adding(days: -2)
            let letter = DailyLetter(
                id: earlier.description, day: earlier,
                text: "Kazuo read the newspaper by the window for most of the morning, then went out with Yoshiko after lunch. They came back with flowers for the table.",
                source: .onDevice
            )
            return HomeFeedState()
                .withLetters([letter])
                .withCaptions([])
                .withNotices([AnomalyNotice(id: "late", detectedAtMillis: at(today, 9, 0, zone), kind: .lateWakeUp, message: "No movement seen yet this morning.")])
        }

        /// A made-up photo: warm stripes, as a JPEG.
        private static func demoPhoto() -> Data {
            let size = CGSize(width: 640, height: 480)
            let image = UIGraphicsImageRenderer(size: size).image { context in
                let colors: [UIColor] = [.systemOrange, .systemYellow, .systemTeal, .systemGreen]
                for (index, color) in colors.enumerated() {
                    color.setFill()
                    context.fill(CGRect(x: 0, y: CGFloat(index) * size.height / 4, width: size.width, height: size.height / 4))
                }
            }
            return image.jpegData(compressionQuality: 0.8) ?? Data()
        }
    }
#endif
