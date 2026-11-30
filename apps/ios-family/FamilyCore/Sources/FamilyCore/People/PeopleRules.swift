import Foundation

/*
 * The rules of a home's list of people: at most four (the kiosk's face collage holds four,
 * `MAX_FACES`), each name unique whatever its case; the list in the order the people were
 * added; and which portraits a day's picture is drawn from.
 */

/// At most this many people per home (kiosk `MAX_FACES`).
public let maxPeoplePerHome = 4

/// A day's picture shows at most this many people (the scene's `people`, 0 to 3).
public let maxScenePeople = 3

/// Whether a person can be added under `rawName`.
public enum NewPersonCheck: Sendable, Equatable {
    /// The trimmed name to store.
    case ok(String)
    /// Not 1 to 20 letters (spaces, hyphens and apostrophes are fine).
    case invalidName
    /// Someone of the home already has this name, whatever its case.
    case nameTaken
    /// The home has ``maxPeoplePerHome`` people already.
    case full
}

/// Checks a new person against the home's `people`: the list first (full), then the name.
public func checkNewPerson(rawName: String, people: [Person]) -> NewPersonCheck {
    guard people.count < maxPeoplePerHome else { return .full }
    guard let name = personNameOrNil(rawName) else { return .invalidName }
    return people.contains { isSamePersonName($0.name, name) } ? .nameTaken : .ok(name)
}

/// True while the home has room for one more person.
public func canAddPerson(_ people: [Person]) -> Bool {
    people.count < maxPeoplePerHome
}

/// The people in the order they were added (a pending time is the newest); then by ID.
public func peopleInOrder(_ people: [Person]) -> [Person] {
    people.sorted { first, second in
        let firstTime = first.addedAtMillis ?? .max
        let secondTime = second.addedAtMillis ?? .max
        return firstTime == secondTime ? first.id < second.id : firstTime < secondTime
    }
}

/// Who added `person`: this phone, the home terminal or another family phone; nil while the
/// kiosk's uid is not known yet (and the person is not this phone's).
public func personOrigin(_ person: Person, myUid: String?, kioskUid: String?) -> PersonOrigin? {
    if let myUid, !myUid.isEmpty, person.addedBy == myUid { return .thisPhone }
    guard let kioskUid, !kioskUid.isEmpty else { return nil }
    return person.addedBy == kioskUid ? .homeTerminal : .family
}

/// The portraits a day's picture is drawn from: the people the scene names, in its order,
/// matched to the home's people whatever the case; anyone without a portrait (or not in the
/// home) is skipped, and each person comes once. At most ``maxScenePeople``.
public func scenePortraits(_ scene: LetterScene, people: [Person], portraits: [String: Portrait]) -> [Portrait] {
    let chosen = scene.people.reduce(into: [Portrait]()) { chosen, name in
        guard let person = people.first(where: { isSamePersonName($0.name, name) }),
              let portrait = portraits[person.id],
              !chosen.contains(where: { $0.personId == person.id })
        else { return }
        chosen.append(portrait)
    }
    return Array(chosen.prefix(maxScenePeople))
}
