import KioskCore
import SwiftUI

/// The fake kiosk behind the UI-only launch: what the screen shows, changed by its own
/// menu and debug actions, so the felt UI can be tried without Firebase or the camera.
@MainActor
@Observable
final class FakeKiosk {
    private(set) var state: RoomScreenState
    private(set) var progress = MenuPoseProgress(currentId: "idle", targetId: "idle", isPending: false)
    let people: FakePeople

    static let poses = [
        MenuPose(id: "idle", label: "Idle", holdable: true),
        MenuPose(id: "writeLetter", label: "Write a letter", holdable: true),
        MenuPose(id: "stretch", label: "Stretch", holdable: false),
        MenuPose(id: "nap", label: "Nap", holdable: true),
        MenuPose(id: "away", label: "Step out", holdable: true),
        MenuPose(id: "tea", label: "Tea", holdable: true),
        MenuPose(id: "waterPlant", label: "Water the plant", holdable: true)
    ]

    init(scenario: UIOnlyScenario) {
        state = FakeKiosk.state(for: scenario)
        people = FakePeople(drawing: ![.person, .nightPerson, .addFlow].contains(scenario), failed: scenario == .personFailed)
    }

    /// The People dialog the scenario starts on.
    static func openPeople(_ scenario: UIOnlyScenario) -> PeopleDialog? {
        switch scenario {
        case .people: .people
        case .addPerson, .addFlow: .addPerson
        case .person, .nightPerson: .person("hana")
        case .personDrawing: .person("yui")
        case .personFailed: .person("ken")
        case .forgetPerson: .confirmForget("hana")
        default: nil
        }
    }

    /// The debug sample photo hangs on the (fake) wall, with the sample words.
    static let samplePhoto = HungWallPhoto(id: UIOnlySamplePhoto.id, words: sampleFamilyMessage)

    private static func state(for scenario: UIOnlyScenario) -> RoomScreenState {
        let debug = "Debug: tap to caption the next frame | last MOTION: NEW (sent) | light 137 (bright)"
        switch scenario {
        case .day, .menuTop, .menuDebug, .photos, .people, .addPerson, .person, .personDrawing, .personFailed, .forgetPerson, .addFlow:
            return RoomScreenState(route: .onDevice, debugStatus: debug)
        case .nightPerson:
            return RoomScreenState(night: true, route: .cloud, debugStatus: debug)
        case .words:
            return RoomScreenState(route: .onDevice, wallWords: sampleFamilyMessage, hungPhoto: samplePhoto, debugStatus: debug)
        case .largePhoto:
            return RoomScreenState(route: .onDevice, wallWords: sampleFamilyMessage, hungPhoto: samplePhoto, debugStatus: debug)
        case .nightLargePhoto:
            return RoomScreenState(night: true, route: .cloud, hungPhoto: samplePhoto, debugStatus: debug)
        case .night, .nightMenu:
            return RoomScreenState(night: true, route: .cloud, debugStatus: debug)
        case .pairing:
            return RoomScreenState(pairingCode: "817 962", debugStatus: debug)
        case .pairingDone:
            return RoomScreenState(route: .cloud, pairingCode: "817 962", isExtraPairing: true, debugStatus: debug)
        case .nightPairing:
            return RoomScreenState(night: true, route: .onDevice, pairingCode: "817 962", isExtraPairing: true, debugStatus: debug)
        }
    }

    private func update(
        night: Bool? = nil,
        route: NoteRoute? = nil,
        pairingCode: String?? = nil,
        isExtraPairing: Bool? = nil,
        wallWords: KioskMessage?? = nil
    ) {
        state = RoomScreenState(
            night: night ?? state.night,
            route: route ?? state.route,
            pairingCode: pairingCode ?? state.pairingCode,
            isExtraPairing: isExtraPairing ?? state.isExtraPairing,
            wallWords: wallWords ?? state.wallWords,
            hungPhoto: state.hungPhoto,
            debugStatus: state.debugStatus
        )
    }

    var actions: KioskActions {
        KioskActions(
            onPairAnotherPhone: { [weak self] in self?.update(pairingCode: .some("204 518"), isExtraPairing: true) },
            onPairingDone: { [weak self] in self?.update(pairingCode: .some(nil), isExtraPairing: false) },
            onDebugCapture: { [weak self] in self?.toggleRoute() },
            onShowBackground: { _ in },
            onDebugFamilyMessage: { [weak self] in self?.update(wallWords: .some(sampleFamilyMessage)) },
            onDebugNight: { [weak self] in self?.update(night: true) },
            onDebugMorning: { [weak self] in self?.update(night: false) }
        )
    }

    var menuPoses: RoomMenuPoses {
        RoomMenuPoses(poses: Self.poses, progress: progress) { [weak self] pose in
            self?.progress = MenuPoseProgress(currentId: pose.id, targetId: pose.id, isPending: false)
        }
    }

    private func toggleRoute() {
        update(route: state.route == .onDevice ? .cloud : .onDevice)
    }
}

/// The room screen on `FakeKiosk`, at a fixed time (10:42 by day, 22:15 at night), over
/// `FakeRoom`.
struct UIOnlyRoomScreen: View {
    let scenario: UIOnlyScenario

    @State private var kiosk: FakeKiosk

    init(scenario: UIOnlyScenario) {
        self.scenario = scenario
        _kiosk = State(initialValue: FakeKiosk(scenario: scenario))
    }

    var body: some View {
        if scenario == .photos {
            UIOnlyPhotoFrame()
        } else {
            roomScreen
        }
    }

    private var roomScreen: some View {
        KioskRoomScreen(
            state: kiosk.state,
            actions: kiosk.actions,
            poses: kiosk.menuPoses,
            infoMaxBottom: FakeRoomGeometry.infoMaxBottom,
            fixedDate: fixedDate,
            openMenuPage: openMenuPage,
            openPhoto: scenario == .largePhoto || scenario == .nightLargePhoto,
            largePhoto: UIOnlySamplePhoto.decode,
            people: kiosk.people.menu,
            openPeople: FakeKiosk.openPeople(scenario)
        ) {
            FakeRoom(night: kiosk.state.night)
        }
        .task {
            guard scenario == .addFlow else { return }
            try? await Task.sleep(for: .seconds(1))
            kiosk.people.takePhotoNow("Aki")
        }
    }

    private var openMenuPage: RoomMenuPage? {
        switch scenario {
        case .menuTop: .top
        case .menuDebug, .nightMenu: .debug
        default: nil
        }
    }

    private var fixedDate: Date {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = .current
        let hour = kiosk.state.night ? 22 : 10
        let minute = kiosk.state.night ? 15 : 42
        return calendar.date(from: DateComponents(year: 2026, month: 11, day: 24, hour: hour, minute: minute)) ?? Date()
    }
}

#Preview("Day") { UIOnlyRoomScreen(scenario: .day) }
#Preview("Night") { UIOnlyRoomScreen(scenario: .night) }
#Preview("Pairing with Done") { UIOnlyRoomScreen(scenario: .pairingDone) }
#Preview("Words") { UIOnlyRoomScreen(scenario: .words) }
#Preview("Menu, debug page") { UIOnlyRoomScreen(scenario: .menuDebug) }

/// The photo frame layer over the ivory ground, with the debug sample photo (a landscape
/// picture on a portrait screen: shown whole over its blurred copy).
private struct UIOnlyPhotoFrame: View {
    private let photos: [HomePhoto] = {
        guard let url = Bundle.main.url(forResource: "sample-room", withExtension: "jpg"),
              let jpeg = try? Data(contentsOf: url),
              let size = imagePixelSize(jpeg)
        else { return [] }
        return [HomePhoto(id: "sample", jpeg: jpeg, width: size.width, height: size.height, addedAtMillis: 0)]
    }()

    var body: some View {
        ZStack {
            Palette.warmIvory
            PhotoFrameLayer(photos: photos)
        }
        .ignoresSafeArea()
        .kioskChrome()
    }
}

#Preview("Photo frame") { UIOnlyRoomScreen(scenario: .photos) }
#Preview("People") { UIOnlyRoomScreen(scenario: .people) }
#Preview("Person") { UIOnlyRoomScreen(scenario: .person) }
#Preview("Large photo") { UIOnlyRoomScreen(scenario: .largePhoto) }

/// The debug sample photo (a landscape picture) as the photo on the fake wall, decoded for the large view.
enum UIOnlySamplePhoto {
    static let id = "sample"

    @MainActor
    static func decode(_ photoId: String, _ width: Int, _ height: Int) async -> CGImage? {
        guard photoId == id, let url = Bundle.main.url(forResource: "sample-room", withExtension: "jpg") else { return nil }
        return await Task.detached(priority: .userInitiated) {
            (try? Data(contentsOf: url)).flatMap { decodeForFrame($0, frameWidth: width, frameHeight: height) }
        }.value
    }
}
