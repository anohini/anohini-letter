import Testing
@testable import KioskCore

@Suite("People dialogs")
struct PeopleDialogTests {

    @Test("the panel's steps close back to it; a cancelled Forget returns to the person; the panel closes")
    func afterClose() {
        #expect(PeopleDialog.people.afterClose == nil)
        #expect(PeopleDialog.addPerson.afterClose == .people)
        #expect(PeopleDialog.person("a").afterClose == .people)
        #expect(PeopleDialog.confirmForget("a").afterClose == .person("a"))
    }

    @Test("a stored person turns Add a person to their card, nothing else")
    func added() {
        #expect(PeopleDialog.addPerson.added("a") == .person("a"))
        #expect(PeopleDialog.people.added("a") == .people)
        #expect(PeopleDialog.person("b").added("a") == .person("b"))
    }

    @Test("forgetting a person goes back to the panel")
    func forgotten() {
        #expect(PeopleDialog.confirmForget("a").forgotten("a") == .people)
        #expect(PeopleDialog.person("a").forgotten("a") == .people)
        #expect(PeopleDialog.person("b").forgotten("a") == .person("b"))
        #expect(PeopleDialog.addPerson.forgotten("a") == .addPerson)
    }

    @Test("a person removed on a family phone closes their card to the panel")
    func following() {
        #expect(PeopleDialog.person("a").following(personIds: ["b"]) == .people)
        #expect(PeopleDialog.confirmForget("a").following(personIds: []) == .people)
        #expect(PeopleDialog.person("a").following(personIds: ["a"]) == .person("a"))
        #expect(PeopleDialog.addPerson.following(personIds: []) == .addPerson)
        #expect(PeopleDialog.people.following(personIds: []) == .people)
    }

    @Test("the owner's exact words")
    func words() {
        #expect(peopleNote == "Only with the person's OK. Shared with the family's phones. Tap a person to see them.")
        #expect(addPersonConsent == "Taking the photo means this person agrees: it is shared with the family's phones, and sent to the cloud so Ano can draw them.")
        #expect(personCardLine("Hana") == "Ano draws Hana like this into the family's letters.")
        #expect(personCardNote("Hana") == "Draw again sends Hana's photo to the cloud once more. Forget Hana removes Hana's photo and picture from this home, here and on the family's phones.")
        #expect(forgetQuestion("Hana") == "Forget Hana?")
        #expect(forgetPersonLabel("Hana") == "Forget Hana")
        #expect(drawingText("Hana") == "Ano is drawing Hana...")
        #expect(portraitFailedText == "Couldn't draw the picture now.")
        #expect(personPhotoCaption == "Photo")
        #expect(personPictureCaption == "Ano's picture")
    }

    @Test("the iOS terminal never claims face naming")
    func noFaceNaming() {
        #expect(!personCardLine("Hana").contains("names"))
        #expect(!addPersonIntro.contains("on this device"))
    }
}

@Suite("Add a person state")
struct AddPersonStateTests {

    @Test("Take photo works with a typed name while nothing runs")
    func canTakePhoto() {
        #expect(AddPersonState.idle.canTakePhoto(name: "Hana"))
        #expect(!AddPersonState.idle.canTakePhoto(name: "  "))
        #expect(!AddPersonState.idle.started().canTakePhoto(name: "Hana"))
        #expect(AddPersonState.idle.failed(.noFace).canTakePhoto(name: "Hana"))
    }

    @Test("a try is busy, then ends with a problem or the stored person")
    func transitions() {
        let busy = AddPersonState.idle.started()
        #expect(busy == AddPersonState(busy: true))
        #expect(busy.failed(.manyFaces) == AddPersonState(problem: .manyFaces))
        #expect(busy.succeeded(personId: "a") == AddPersonState(added: "a"))
        #expect(busy.failed(.noFace).started() == AddPersonState(busy: true))
    }

    @Test("a shot without a photo is its problem")
    func shotProblems() {
        #expect(AddPersonProblem(.photo(fakeJpeg(1))) == nil)
        #expect(AddPersonProblem(.noFrame) == .noFrame)
        #expect(AddPersonProblem(.noFace) == .noFace)
        #expect(AddPersonProblem(.manyFaces) == .manyFaces)
        #expect(AddPersonProblem(.unusable) == .failed)
    }

    @Test("each problem has its calm sentence")
    func messages() {
        #expect(AddPersonProblem.invalidName.message == "Please use 1 to 20 letters. Spaces, hyphens and apostrophes are fine.")
        #expect(AddPersonProblem.full.message == "Up to 4 people can be remembered. Please forget one first.")
        #expect(AddPersonProblem.noFace.message == "No face was found. Please face the camera in good light and try again.")
        #expect(AddPersonProblem.manyFaces.message == "More than one face was found. Please make sure only one person is in view.")
        #expect(AddPersonProblem.noFrame.message == "The camera is not ready yet. Please try again in a moment.")
        #expect(AddPersonProblem.failed.message == "The photo could not be saved. Please try again.")
        #expect(!AddPersonProblem.notPaired.message.isEmpty)
    }
}
