#if DEBUG
    import FamilyCore
    import Observation
    import SwiftUI

    /// Debug builds only: fixed pictures, people and digests per demo home, without Firebase.
    /// Adding a person, drawing a portrait and removing a person only pretend (a moment's
    /// wait, then a demo drawing); nothing is sent or written anywhere.
    @MainActor
    final class DemoExtras: HomeExtrasSlot, HomesLifecycle {
        private let pictures: [String: DemoPictureModel]
        private let digests: [String: DemoDigestModel]

        init(pictures: [String: DemoPictureModel], digests: [String: DemoDigestModel]) {
            self.pictures = pictures
            self.digests = digests
        }

        func pictures(for home: HomeContext) -> (any PictureSource)? {
            pictures[home.householdId]
        }

        func digest(for home: HomeContext) -> (any DigestSource)? {
            digests[home.householdId]
        }

        func homesChanged(_ homes: [HomeContext]) {}
    }

    /// The uids of the demo: this phone and the home terminal.
    let demoMyUid = "demo-me"
    let demoKioskUid = "demo-kiosk"

    /// One demo home's pictures: its people with their portraits, and Ano's pictures by day.
    @MainActor
    @Observable
    final class DemoPictureModel: PictureSource {
        private(set) var state: PictureUiState
        @ObservationIgnored private var added = 0

        init(people: [Person] = [], portraits: [Portrait] = [], illustrations: [Illustration]) {
            state = PictureUiState(
                people: PeopleState().withList(people).withPortraits(portraits).withUids(my: demoMyUid, kiosk: demoKioskUid),
                illustrations: Dictionary(illustrations.map { ($0.day, $0) }, uniquingKeysWith: { _, last in last }),
                illustrationsLoaded: true
            )
        }

        /// Pretends to write the person, then to draw them.
        func addPerson(name: String, face: EncodedPhoto) async -> PersonAddOutcome {
            let checkedName: String
            switch checkNewPerson(rawName: name, people: state.people.list) {
            case let .ok(checked): checkedName = checked
            case .invalidName: return .invalidName
            case .nameTaken: return .nameTaken
            case .full: return .full
            }
            try? await Task.sleep(nanoseconds: 700_000_000)
            added += 1
            let person = Person(id: "demo-added-\(added)", name: checkedName, face: face.jpeg, addedBy: demoMyUid, addedAtMillis: currentTimeMillis())
            state = state.withPeople { $0.withList($0.list + [person]) }
            drawPortraitAgain(person.id)
            return .added(person)
        }

        /// Pretends to draw: the demo's character after a moment.
        func drawPortraitAgain(_ personId: String) {
            guard !state.people.drawing.contains(personId) else { return }
            state = state.withPeople { $0.drawingStarted(personId) }
            Task {
                try? await Task.sleep(nanoseconds: 2_000_000_000)
                let drawn = Portrait(personId: personId, jpeg: sketchJPEG(DemoSketches.kenCharacter, pixelWidth: 512), model: "demo")
                state = state.withPeople { $0.drawingFinished(personId, outcome: .drawn(drawn)) }
            }
        }

        func removePerson(_ personId: String) async -> Bool {
            try? await Task.sleep(nanoseconds: 600_000_000)
            state = state.withPeople { $0.removing(personId).withList($0.list.filter { $0.id != personId }) }
            return true
        }
    }

    /// One demo home's weekly digest, already written.
    @MainActor
    @Observable
    final class DemoDigestModel: DigestSource {
        private(set) var card: DigestCardState

        init(card: DigestCardState) {
            self.card = card
        }

        func write() {}
        func retry() {}
    }
#endif
