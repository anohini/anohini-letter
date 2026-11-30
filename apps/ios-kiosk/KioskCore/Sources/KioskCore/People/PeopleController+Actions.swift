import Foundation

extension PeopleController {

    /// "Add a person" opened: the last try's problem or result goes (a running try stays).
    public func addDialogOpened() {
        if !adding.busy { adding = .idle }
    }

    /// "Take photo" with `rawName`: checks the name and the room for a new person
    /// (`addPlan`), then takes the shot (`shoot`: the next camera frame, made into the face
    /// photo; it is the person's consent), stores the person (a known name gets the new
    /// photo) and draws their portrait first. The outcome is in `adding`. Ignored while a
    /// try runs.
    public func addPerson(rawName: String, shoot: @MainActor () async -> FaceShot) async {
        guard !adding.busy else { return }
        guard let householdId else {
            adding = adding.failed(.notPaired)
            return
        }
        let existing: Person?
        let name: String
        switch addPlan(rawName: rawName, people: people) {
        case .invalidName:
            adding = adding.failed(.invalidName)
            return
        case .full:
            adding = adding.failed(.full)
            return
        case .add(let typed):
            (existing, name) = (nil, typed)
        case .replace(let person):
            (existing, name) = (person, person.name)
        }
        adding = adding.started()
        let shot = await shoot()
        guard case .photo(let face) = shot else {
            adding = adding.failed(AddPersonProblem(shot) ?? .failed)
            return
        }
        guard self.householdId == householdId else {
            adding = adding.failed(.failed)
            return
        }
        await store(name: name, face: face, existing: existing, householdId: householdId)
    }

    private func store(name: String, face: Data, existing: Person?, householdId: String) async {
        let personId: String
        do {
            if let existing {
                try await repository.replaceFace(householdId: householdId, personId: existing.id, name: name, face: face)
                personId = existing.id
            } else {
                personId = try await repository.addPerson(householdId: householdId, name: name, face: face)
            }
        } catch {
            log("A person could not be stored", error)
            adding = adding.failed(.failed)
            return
        }
        // Shown at once; the listener confirms it.
        let stored = Person(id: personId, name: name, face: face, addedAtMillis: existing?.addedAtMillis ?? clock(), addedBy: existing?.addedBy ?? "")
        people = sortedPeople(people.filter { $0.id != personId } + [stored])
        adding = adding.succeeded(personId: personId)
        log("Person stored (\(shortId(personId))); drawing the portrait", nil)
        jobs = jobs.enqueued(personId, first: true)
        startNextDrawing()
    }

    /// "Draw again": the stored photo goes to the image model once more, before any quiet drawing.
    public func drawAgain(_ personId: String) {
        guard householdId != nil, personIds.contains(personId), !jobs.isDrawing(personId) else { return }
        jobs = jobs.enqueued(personId, first: true)
        startNextDrawing()
    }

    /// "Forget <Name>": the person and their portrait are deleted here and for the family
    /// phones. Gone from the screens at once; a drawing still running is not saved.
    public func forget(_ personId: String) async {
        guard let householdId else { return }
        people = people.filter { $0.id != personId }
        portraits = portraits.filter { $0.key != personId }
        jobs = jobs.keeping(personIds)
        do {
            try await repository.forget(householdId: householdId, personId: personId)
            log("Person forgotten (\(shortId(personId)))", nil)
        } catch {
            log("A person could not be forgotten", error)
        }
    }

    /// Starts the next waiting drawing unless one runs.
    func startNextDrawing() {
        guard let householdId, let step = jobs.next() else { return }
        jobs = step.jobs
        let personId = step.personId
        Task { await self.draw(personId, householdId: householdId) }
    }

    private func draw(_ personId: String, householdId: String) async {
        let stored = await drawAndStore(personId, householdId: householdId)
        // Paired anew meanwhile: the new run has its own drawings.
        guard self.householdId == householdId else { return }
        jobs = jobs.finished(personId, failedAtMillis: stored ? nil : clock())
        startNextDrawing()
    }

    /// True when the portrait is stored, or the person is gone (nothing left to draw).
    private func drawAndStore(_ personId: String, householdId: String) async -> Bool {
        guard let face = people.first(where: { $0.id == personId })?.face else { return true }
        guard let styleReference else {
            log("No style reference; the portrait is not drawn (\(shortId(personId)))", nil)
            return false
        }
        let drawing: Data?
        do {
            let images = portraitImages(styleReference: styleReference, face: face)
            drawing = try await painter.paint(prompt: characterPrompt(), images: images)
        } catch {
            log("A portrait could not be drawn (\(shortId(personId)))", error)
            return false
        }
        guard let drawing else {
            log("The model drew no portrait (\(shortId(personId)))", nil)
            return false
        }
        // Forgotten (here or on a family phone) while it was drawn: it is not kept.
        guard self.householdId == householdId, personIds.contains(personId) else { return true }
        do {
            try await repository.savePortrait(householdId: householdId, personId: personId, image: drawing, model: painter.modelName)
        } catch {
            log("A portrait could not be stored (\(shortId(personId)))", error)
            return false
        }
        let portrait = Portrait(personId: personId, image: drawing, createdAtMillis: clock())
        portraits = portraits.merging([personId: portrait]) { _, new in new }
        log("Portrait stored (\(shortId(personId)))", nil)
        return true
    }
}
