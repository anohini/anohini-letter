import Foundation
import Testing
@testable import FamilyCore

/// The same cases as Android's `CharacterMakerTest`.
@Suite("Character maker")
struct CharacterMakerTests {

    private let jpeg = Data([0xFF, 0xD8, 1])

    @Test("opening asks for consent first, unticked")
    func opening() {
        #expect(CharacterMaker.idle().opened() == .asking(agreed: false))
    }

    @Test("a photo can only be picked once consent is ticked")
    func consentFirst() {
        let asking = CharacterMaker.idle().opened()
        #expect(!asking.canPick)
        #expect(asking.photoPicked() == asking)
        let agreed = asking.agreed(true)
        #expect(agreed.canPick)
        #expect(agreed.photoPicked() == .drawing)
        #expect(!agreed.agreed(false).canPick)
    }

    @Test("ticking clears an earlier message")
    func tickClears() {
        #expect(CharacterMaker.asking(agreed: true, message: "x").agreed(true) == .asking(agreed: true))
    }

    @Test("a drawn character is proposed")
    func proposed() {
        let proposed = CharacterMaker.drawing.drawn(.drawn(jpeg))
        #expect(proposed == .proposed(jpeg: jpeg))
        #expect(proposed.canPick)
    }

    @Test("a failed drawing goes back to picking, consent kept, with a calm line")
    func failedDrawing() {
        #expect(CharacterMaker.drawing.drawn(.noImage) == .asking(agreed: true, message: characterNoImageText))
        #expect(CharacterMaker.drawing.drawn(.unreadable) == .asking(agreed: true, message: characterPhotoUnreadableText))
        #expect(CharacterMaker.drawing.drawn(.failed(.network)) == .asking(agreed: true, message: pictureNetworkText))
        #expect(CharacterMaker.drawing.drawn(.failed(.other)) == .asking(agreed: true, message: characterDrawFailedText))
    }

    @Test("a drawing that ends after cancel changes nothing")
    func lateResult() {
        let idle = CharacterMaker.idle()
        #expect(idle.drawn(.drawn(jpeg)) == idle)
    }

    @Test("try again picks another photo from the proposal")
    func tryAgain() {
        #expect(CharacterMaker.proposed(jpeg: jpeg).photoPicked() == .drawing)
    }

    @Test("use saves the proposal, and saving ends the maker")
    func useSaves() {
        let saving = CharacterMaker.proposed(jpeg: jpeg).using()
        #expect(saving == .saving(jpeg: jpeg))
        #expect(saving.saved(.saved) == .idle())
    }

    @Test("a failed save keeps the proposal with a line")
    func failedSave() {
        #expect(CharacterMaker.saving(jpeg: jpeg).saved(.failed(.denied)) == .proposed(jpeg: jpeg, message: characterSaveFailedText))
        #expect(CharacterMaker.saving(jpeg: jpeg).saved(.failed(.network)) == .proposed(jpeg: jpeg, message: pictureNetworkText))
    }

    @Test("use only works on a proposal, and a save result only while saving")
    func onlyOnProposal() {
        let asking = CharacterMaker.asking(agreed: true)
        #expect(asking.using() == asking)
        #expect(asking.saved(.saved) == asking)
    }

    @Test("cancel always closes the maker")
    func cancel() {
        for step in [CharacterMaker.asking(agreed: true), .drawing, .proposed(jpeg: jpeg), .saving(jpeg: jpeg)] {
            #expect(step.cancelled() == .idle())
        }
    }

    @Test("the maker is open in every step but idle")
    func isOpen() {
        #expect(!CharacterMaker.idle().isOpen)
        #expect(CharacterMaker.asking().isOpen)
        #expect(CharacterMaker.drawing.isOpen)
        #expect(CharacterMaker.saving(jpeg: jpeg).isOpen)
    }

    @Test("opening an open maker leaves it as it is")
    func openTwice() {
        #expect(CharacterMaker.drawing.opened() == .drawing)
    }
}
