#if DEBUG
    import FamilyCore
    import UIKit

    /// Debug builds only: the screens with made-up homes, without Firebase (for looking at
    /// the layout on a simulator). Launch arguments:
    /// - `-demoHomes`: Mom and Dad, both with today's letter and Ano's picture.
    /// - `-demoOneHome`: Mom alone.
    /// - `-demoStates`: every card state: Mom with a picture, Dad with a notice and his
    ///   letter's first lines, Grandma not up yet.
    /// - `-demoWaiting`: early: Mom not up yet, Dad up with his picture.
    /// - `-demoPairing`: the first run's pairing screen, filled in as in the mockup.
    /// - `-demoScreen <name>` opens a screen over them: `detail` (the first home's day),
    ///   `photos` (every photo sent to the first home), `sheet` (its settings), `call` (Call without a number: the second home's settings at
    ///   the number field), `send` (a photo and words ready for every home), `addPerson`
    ///   (its settings with Add a person over them), `person` (its settings with Teruko's
    ///   card over them), `add` (pairing another home).
    /// Nothing is written anywhere: "Send" only pretends, pairing does nothing, numbers stay
    /// in memory, photos taken off disappear from memory only.
    enum DemoHomes: String, CaseIterable {
        case two = "-demoHomes"
        case one = "-demoOneHome"
        case states = "-demoStates"
        case waiting = "-demoWaiting"
        case pairing = "-demoPairing"

        static var requested: DemoHomes? {
            ProcessInfo.processInfo.arguments.lazy.compactMap(DemoHomes.init(rawValue:)).first
        }

        /// `-demoScreen addPerson` / `person`: the people sheet that opens over the settings.
        @MainActor
        static var peoplePage: PeopleSheetPage? {
            guard requested != nil else { return nil }
            switch screen {
            case "addPerson": return .adding
            case "person": return .person("demo-teruko")
            default: return nil
            }
        }

        private static var screen: String? {
            UserDefaults.standard.string(forKey: "demoScreen")
        }

        @MainActor
        func model() -> FamilyModel {
            let now = currentTimeMillis()
            let world = DemoWorld(now: now, zone: .current, mode: self, screen: Self.screen)
            let extras = world.extras
            let model = FamilyModel(
                services: nil,
                hooks: FamilyHooks(extras: extras, lifecycle: extras),
                phones: KeyValuePhoneNumberStore(storage: MemoryStringStorage(["phone.demo-mom": "0268-00-0000"]))
            )
            model.demoSendForm = world.sendForm
            model.showDemo(homes: HomeList(world.homes), feeds: world.feeds(), screens: world.screens(), pairingForm: world.pairingForm)
            if world.screen == "send" { model.showDemoWords("We won on Sunday!") }
            return model
        }
    }

    /// The made-up homes of one demo mode.
    @MainActor
    private struct DemoWorld {
        let now: Int64
        let zone: TimeZone
        let mode: DemoHomes
        let screen: String?

        let mom = Home(householdId: "demo-mom", label: "Mom")
        let dad = Home(householdId: "demo-dad", label: "Dad")
        let grandma = Home(householdId: "demo-grandma", label: "Grandma")

        private var today: LocalDay { LocalDay(millis: now, timeZone: zone) }
        private var yesterday: LocalDay { today.adding(days: -1) }

        private func at(_ day: LocalDay, _ hour: Int, _ minute: Int) -> Int64 {
            day.millis(hour: hour, minute: minute, timeZone: zone)
        }

        var homes: [Home] {
            switch mode {
            case .two: [mom, dad]
            case .one: [mom]
            case .states: [mom, dad, grandma]
            case .waiting: [mom, dad]
            case .pairing: []
            }
        }

        var extras: DemoExtras {
            let pictureOfMom = Illustration(day: yesterday, jpeg: sketchJPEG(DemoSketches.momWatering, pixelWidth: 900), model: "demo")
            let pictureOfDad = Illustration(day: yesterday, jpeg: sketchJPEG(DemoSketches.dadReading, pixelWidth: 900), model: "demo")
            let teruko = Person(
                id: "demo-teruko", name: "Teruko",
                face: sketchJPEG(DemoSketches.facePhoto(shirt: "#8D8189", hair: "#A3A3AE"), pixelWidth: 480),
                addedBy: demoKioskUid, addedAtMillis: at(today.adding(days: -9), 10, 0)
            )
            let haruto = Person(
                id: "demo-haruto", name: "Haruto",
                face: sketchJPEG(DemoSketches.facePhoto(shirt: "#3E6FB0", hair: "#3E3C52"), pixelWidth: 480),
                addedBy: demoMyUid, addedAtMillis: at(today.adding(days: -3), 19, 0)
            )
            let momPortraits = [
                Portrait(personId: teruko.id, jpeg: sketchJPEG(DemoSketches.momCharacter, pixelWidth: 512), model: "demo"),
                Portrait(personId: haruto.id, jpeg: sketchJPEG(DemoSketches.kenCharacter, pixelWidth: 512), model: "demo")
            ]
            let digest = WeeklyDigest(
                weekStartMillis: currentWeek(nowMillis: now, timeZone: zone).startMillis,
                summaryText: "A quiet week with a rhythm: the field on most mornings, tea by the window in the afternoon. Thursday was tea with friends. The cat came by three times.",
                captionCount: 32
            )
            return DemoExtras(
                pictures: [
                    mom.householdId: DemoPictureModel(people: [teruko, haruto], portraits: momPortraits, illustrations: [pictureOfMom]),
                    dad.householdId: DemoPictureModel(illustrations: mode == .two || mode == .waiting ? [pictureOfDad] : []),
                    grandma.householdId: DemoPictureModel(illustrations: [])
                ],
                digests: [
                    mom.householdId: DemoDigestModel(card: .ready(digest)),
                    dad.householdId: DemoDigestModel(card: .canWrite())
                ]
            )
        }

        func feeds() -> [String: HomeFeed] {
            let states = [
                mom.householdId: mode == .waiting ? notUpYet() : momState(),
                dad.householdId: mode == .states ? dadWithNotice() : dadState(),
                grandma.householdId: grandmaState()
            ]
            return Dictionary(uniqueKeysWithValues: homes.map { home in
                (home.householdId, HomeFeed(householdId: home.householdId, services: nil, initial: states[home.householdId] ?? HomeFeedState()))
            })
        }

        func screens() -> Screens {
            let first = homes.first?.householdId
            switch screen {
            case "detail": return Screens().openingDetail(first)
            case "photos": return Screens().openingDetail(first).openingPhotos(first)
            case "sheet": return Screens().openingDetail(first).openingSettings(first.map { SettingsRequest(householdId: $0) })
            case "call": return Screens().openingSettings(homes.dropFirst().first.map { SettingsRequest(householdId: $0.householdId, focusPhone: true) })
            case "send": return Screens().sending(true)
            case "addPerson", "person": return Screens().openingSettings(first.map { SettingsRequest(householdId: $0) })
            case "add": return Screens().addingHome(true)
            default: return Screens()
            }
        }

        var pairingForm: PairingForm {
            guard mode == .pairing || screen == "add" else { return PairingForm() }
            return PairingForm().withCode("482913").withLabel("Mom").withPhone("0268-00-0000")
        }

        /// Send with Haruto's photo chosen for every home.
        var sendForm: SendForm? {
            guard screen == "send" else { return nil }
            let jpeg = sketchJPEG(DemoSketches.harutoPhoto, pixelWidth: 888)
            let start = homes.reduce(SendForm(targets: .start(HomeList(homes)))) { form, home in
                homes.count > 1 ? form.toggling(home.householdId) : form
            }
            let picking = start.picking()
            return picking.prepared(.ready(EncodedPhoto(jpeg: jpeg, width: 888, height: 666)), pick: picking.pick, id: "demo-send")
        }

        private func momState() -> HomeFeedState {
            let letters = [
                DailyLetter(
                    id: yesterday.description, day: yesterday,
                    text: "Teruko came back from the field around ten and had tea by the window. In the afternoon she looked at the photo Haruto sent for a while. The cat came to the veranda again.",
                    source: .onDevice, sentAtMillis: at(today, 6, 41), upAtMillis: at(today, 6, 40)
                ),
                DailyLetter(
                    id: today.adding(days: -2).description, day: today.adding(days: -2),
                    text: "Teruko spent the morning in the field and had a long call in the afternoon. The cat slept on the veranda.",
                    source: .inCloud, sentAtMillis: at(yesterday, 6, 26), upAtMillis: at(yesterday, 6, 25)
                ),
                DailyLetter(
                    id: today.adding(days: -3).description, day: today.adding(days: -3),
                    text: "A friend came by with persimmons, and they sat on the veranda until the sun went down.",
                    source: .onDevice, sentAtMillis: at(today.adding(days: -2), 6, 50), upAtMillis: at(today.adding(days: -2), 6, 50)
                )
            ]
            let captions = [
                CaptionEntry(id: "m1", capturedAtMillis: at(today, 6, 48), text: "Opening the curtains in the living room", source: .onDevice),
                CaptionEntry(id: "m2", capturedAtMillis: at(today, 6, 55), text: "Making tea in the kitchen", source: .inCloud),
                CaptionEntry(id: "m3", capturedAtMillis: at(today, 7, 5), text: "Having breakfast at the table", source: .onDevice),
                CaptionEntry(id: "m4", capturedAtMillis: at(today, 8, 31), text: "Sitting at the table with a cup", source: .onDevice),
                CaptionEntry(id: "m5", capturedAtMillis: at(today, 9, 12), text: "Watering the plants on the veranda", source: .onDevice)
            ]
            return HomeFeedState()
                .withLetters(letters)
                .withCaptions(captions.filter { $0.capturedAtMillis <= now })
                .withNotices([])
                .withPhotos(DemoPhotos.mom(today: today, zone: zone))
        }

        private func dadState() -> HomeFeedState {
            let upAt = mode == .waiting ? at(today, 5, 50) : at(today, 7, 15)
            return HomeFeedState()
                .withLetters([dadLetter(sentAt: upAt + 60_000, upAt: upAt)])
                .withCaptions([])
                .withPhotos(DemoPhotos.dad(today: today, zone: zone))
        }

        /// Early: yesterday's letter came yesterday; today's comes when she is up.
        private func notUpYet() -> HomeFeedState {
            let day = today.adding(days: -2)
            return HomeFeedState()
                .withLetters([DailyLetter(
                    id: day.description, day: day,
                    text: "Teruko spent the morning in the field and had a long call in the afternoon. The cat slept on the veranda.",
                    source: .onDevice, sentAtMillis: at(yesterday, 6, 26), upAtMillis: at(yesterday, 6, 25)
                )])
                .withCaptions([])
                .withPhotos([])
        }

        /// The kiosk sent his letter at its deadline without a morning seen, with a notice.
        private func dadWithNotice() -> HomeFeedState {
            HomeFeedState()
                .withLetters([dadLetter(sentAt: at(today, 9, 0), upAt: nil)])
                .withCaptions([])
                .withNotices([AnomalyNotice(id: "late", detectedAtMillis: at(today, 9, 0), kind: .lateWakeUp, message: "No movement yet this morning.")])
                .withPhotos(DemoPhotos.dad(today: today, zone: zone))
        }

        private func dadLetter(sentAt: Int64, upAt: Int64?) -> DailyLetter {
            DailyLetter(
                id: yesterday.description, day: yesterday,
                text: "He read the newspaper at the low table all morning and went out for a walk after lunch. A neighbour came by with persimmons in the evening, and they talked on the step for a while.",
                source: .inCloud, sentAtMillis: sentAt, upAtMillis: upAt
            )
        }

        /// Her letter came yesterday; today's comes when she is up.
        private func grandmaState() -> HomeFeedState {
            let day = today.adding(days: -2)
            return HomeFeedState()
                .withLetters([DailyLetter(
                    id: day.description, day: day, text: "She baked bread in the morning and read by the window.",
                    source: .onDevice, sentAtMillis: at(yesterday, 6, 10), upAtMillis: at(yesterday, 6, 10)
                )])
                .withCaptions([])
                .withPhotos([])
        }
    }

    /// Numbers in memory only (the demo writes nothing).
    private final class MemoryStringStorage: StringStorage, @unchecked Sendable {
        private let lock = NSLock()
        private var values: [String: String]

        init(_ values: [String: String]) {
            self.values = values
        }

        func string(forKey key: String) -> String? {
            lock.withLock { values[key] }
        }

        @discardableResult
        func set(_ value: String, forKey key: String) -> Bool {
            lock.withLock { values[key] = value }
            return true
        }

        func removeValue(forKey key: String) {
            lock.withLock { values[key] = nil }
        }
    }
#endif
