import Foundation
import Testing
@testable import FamilyCore

@Suite("Send form")
struct SendFormTests {
    private let mom = Home(householdId: "h1", label: "Mom")
    private let dad = Home(householdId: "h2", label: "Dad")
    private let other = EncodedPhoto(jpeg: Data([9]), width: 3, height: 4)

    private var overview: SendForm { SendForm(targets: .start(HomeList([mom, dad]))) }
    private var today: SendForm { SendForm(targets: .start(HomeList([mom]))) }

    /// `form` with a photo picked and resized.
    private func chosen(_ form: SendForm, _ photo: EncodedPhoto = resized, id: String = "p1") -> SendForm {
        let picking = form.picking()
        return picking.prepared(.ready(photo), pick: picking.pick, id: id)
    }

    @Test("nothing chosen at first: Send is off; with one home it is already chosen")
    func start() {
        #expect(overview.photo == nil)
        #expect(overview.targets.chosenIds.isEmpty)
        #expect(!overview.canSend)
        #expect(today.targets.chosenIds == ["h1"])
        #expect(!today.canSend)
    }

    @Test("a picked photo is prepared, then shown; Send needs the photo and a home")
    func photoChosen() {
        let picking = today.picking()
        #expect(picking.isPreparing)
        #expect(!picking.canSend)
        let ready = picking.prepared(.ready(resized), pick: picking.pick, id: "p1")
        #expect(!ready.isPreparing)
        #expect(ready.photo == ChosenPhoto(id: "p1", photo: resized))
        #expect(ready.canSend)
        let fromOverview = chosen(overview)
        #expect(!fromOverview.canSend)
        #expect(fromOverview.toggling("h2").canSend)
        #expect(!fromOverview.toggling("h2").toggling("h2").canSend)
    }

    @Test("Change replaces the photo; a photo that cannot be used keeps the one before")
    func change() {
        let first = chosen(today)
        let changed = chosen(first, other, id: "p2")
        #expect(changed.photo?.id == "p2")
        let picking = changed.picking()
        #expect(picking.photo?.id == "p2")
        let failed = picking.prepared(.failed(.tooLarge), pick: picking.pick, id: "p3")
        #expect(failed.photo?.id == "p2")
        #expect(!failed.isPreparing)
        #expect(failed.message == photoPrepareMessage(.tooLarge))
        #expect(failed.picking().message == nil)
    }

    @Test("an earlier, slower pick never replaces the latest one")
    func latestPickWins() {
        let first = today.picking()
        let second = first.picking()
        let late = second.prepared(.ready(resized), pick: first.pick, id: "old")
        #expect(late == second)
        #expect(second.prepared(.ready(other), pick: second.pick, id: "new").photo?.id == "new")
    }

    @Test("the cross clears the photo (and drops a pick still being prepared)")
    func cleared() {
        let ready = chosen(today)
        let empty = ready.clearingPhoto()
        #expect(empty.photo == nil)
        #expect(!empty.canSend)
        let picking = empty.picking()
        let dropped = picking.clearingPhoto()
        #expect(!dropped.isPreparing)
        #expect(dropped.prepared(.ready(resized), pick: picking.pick, id: "late").photo == nil)
    }

    @Test("while sending nothing changes; Send needs a ready form")
    func sending() {
        #expect(overview.sending() == overview)
        let form = chosen(overview).toggling("h1").sending()
        #expect(form.isSending)
        #expect(!form.canSend)
        #expect(form.toggling("h2") == form)
        #expect(form.clearingPhoto() == form)
        #expect(form.picking() == form)
        #expect(form.sending() == form)
    }

    @Test("after the send the form starts over, with the confirmation")
    func reset() {
        let sentToday = chosen(today).sending().sent(PhotoSendResult(sent: ["h1"]))
        #expect(sentToday.photo == nil)
        #expect(!sentToday.isSending)
        #expect(sentToday.targets == .start(HomeList([mom])))
        #expect(sentToday.message == "Sent to Mom.")
        // Picks keep counting, so a pick from before can never match a later one.
        #expect(sentToday.pick == 1)

        let both = chosen(overview).toggling("h1").toggling("h2").sending()
        let sentBoth = both.sent(PhotoSendResult(sent: ["h1"], pending: ["h2"]))
        #expect(sentBoth.photo == nil)
        #expect(sentBoth.targets.chosenIds.isEmpty)
        #expect(!sentBoth.isSending)
        #expect(sentBoth.message == "Sent to Mom. Will reach Dad when the connection is back.")
        #expect(chosen(overview).toggling("h2").sending().sent(PhotoSendResult(sent: ["h2"])).message == "Sent to Dad.")
        #expect(both.sent(PhotoSendResult(sent: ["h1", "h2"])).message == "Sent to 2 home frames.")
    }

    @Test("a home that was missed keeps the photo, with only that home chosen, to try again")
    func missed() {
        let both = chosen(overview).toggling("h1").toggling("h2").sending()
        let after = both.sent(PhotoSendResult(sent: ["h1"], failed: ["h2"]))
        #expect(after.photo?.id == "p1")
        #expect(after.targets.chosenIds == ["h2"])
        #expect(after.canSend)
        #expect(after.message == "Sent to Mom. Couldn't send to Dad. Please try again.")
        #expect(chosen(overview).sent(PhotoSendResult(sent: ["h1"])) == chosen(overview))
    }

    @Test("a home removed meanwhile is dropped, from the tiles and the start")
    func removedHome() {
        let form = chosen(overview).toggling("h1").toggling("h2").within(HomeList([dad]))
        #expect(form.targets.homes == [dad])
        #expect(form.targets.chosenIds == ["h2"])
        #expect(form.sending().sent(PhotoSendResult(sent: ["h2"])).targets.homes == [dad])
    }
}
