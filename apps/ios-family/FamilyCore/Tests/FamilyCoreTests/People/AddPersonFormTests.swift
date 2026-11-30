import Foundation
import Testing
@testable import FamilyCore

/// "Add a person to Mom's home" as steps, and the words of the people screens.
@Suite("Add a person form")
struct AddPersonFormTests {

    private let photo = EncodedPhoto(jpeg: fakeJpeg(7), width: 576, height: 768)

    private var ready: AddPersonForm {
        let picking = AddPersonForm().withName("Ken").picking()
        return picking.prepared(.ready(photo), pick: picking.pick, id: "photo-1")
    }

    @Test("Send and draw needs a name and a photo, and nothing under way")
    func canSend() {
        #expect(!AddPersonForm().canSend)
        #expect(!AddPersonForm().withName("Ken").canSend)
        #expect(ready.canSend)
        #expect(!ready.withName("Ken2").canSend)
        #expect(!ready.picking().canSend)
        #expect(!ready.sending().canSend)
    }

    @Test("the button names the person once there is a name")
    func label() {
        #expect(AddPersonForm().sendLabel == "Send and draw")
        #expect(AddPersonForm().withName("  Ken ").sendLabel == "Send and draw Ken")
    }

    @Test("the name field keeps one line of 20 characters")
    func nameLimit() {
        #expect(AddPersonForm().withName(String(repeating: "a", count: 30)).name.count == 20)
    }

    @Test("a slower earlier photo never replaces a later one")
    func latestPhotoWins() {
        let first = AddPersonForm().withName("Ken").picking()
        let second = first.picking()
        let stale = second.prepared(.ready(photo), pick: first.pick, id: "old")
        #expect(stale == second)
        let fresh = second.prepared(.ready(photo), pick: second.pick, id: "new")
        #expect(fresh.photo?.id == "new")
        #expect(!fresh.isPreparing)
    }

    @Test("a photo that cannot be used keeps the one before and says so")
    func unusable() {
        let picking = ready.picking()
        let failed = picking.prepared(.failed(.unreadable), pick: picking.pick, id: "x")
        #expect(failed.photo?.id == "photo-1")
        #expect(failed.message == personPhotoUnusableText)
        #expect(failed.withName("Kenta").message == nil)
    }

    @Test("nothing changes while sending")
    func whileSending() {
        let sending = ready.sending()
        #expect(sending.isSending)
        #expect(sending.withName("Hana") == sending)
        #expect(sending.picking() == sending)
    }

    @Test("a send that did not add the person says why and can be tried again")
    func notAdded() {
        let failed = ready.sending().notAdded(.nameTaken, home: "Mom")
        #expect(!failed.isSending)
        #expect(failed.canSend)
        #expect(failed.message == "Someone at Mom's home is already called Ken.")
        #expect(ready.sending().notAdded(.failed(.network), home: "Mom").message == pictureNetworkText)
        #expect(ready.sending().notAdded(.failed(.denied), home: "Mom").message == "Couldn't add Ken now. Try again soon.")
        #expect(ready.sending().notAdded(.full, home: "Mom").message == "Up to 4 people.")
        #expect(ready.sending().notAdded(.invalidName, home: "Mom").message == personNameInvalidText)
        #expect(ready.sending().notAdded(.faceUnusable, home: "Mom").message == personPhotoUnusableText)
    }

    @Test("the consent line and the board's words, exactly")
    func words() {
        #expect(addPersonConsentText("Mom") == "Use a photo only with this person's OK. Sending it shares it with Mom's terminal, and the cloud draws them from it.")
        #expect(addPersonTitle("Mom") == "Add a person to Mom's home")
        #expect(peopleSectionTitle("Mom") == "People at Mom's home")
        #expect(peopleSectionNote == "Ano names them in the notes and draws them in the letters.")
        #expect(personOriginText(.homeTerminal) == "Added on the home terminal")
        #expect(personOriginText(.thisPhone) == "Added by you")
        #expect(personOriginText(.family) == "Added by family")
        #expect(personCardLine("Ken", home: "Mom") == "Mom's terminal names Ken in the notes. Ano draws Ken like this in Mom's letters.")
        #expect(personCardNote("Ken", home: "Mom") == "Draw again sends Ken's photo to the cloud once more. Remove Ken takes Ken's photo and picture off Mom's home, on the terminal too.")
        #expect(portraitDrawingText("Ken") == "Ano is drawing Ken...")
        #expect(portraitFailedText == "Couldn't draw the picture now.")
        #expect(removePersonLabel("Ken") == "Remove Ken")
    }
}
