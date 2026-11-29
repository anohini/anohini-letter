import Foundation
import Testing
@testable import FamilyCore

@Suite("Choosing photos to take off")
struct PhotoChoosingTests {
    /// The photos on the screen, newest first.
    private let ids = ["c", "b", "a"]
    private var choosing: PhotoChoosing { PhotoChoosing().choosing() }

    @Test("Choose starts with none chosen; Cancel leaves with none")
    func chooseAndCancel() {
        #expect(!PhotoChoosing().isChoosing)
        #expect(choosing.isChoosing)
        #expect(choosing.count == 0)
        #expect(!choosing.canTakeOff)
        #expect(choosing.toggling("b").cancelled() == PhotoChoosing())
    }

    @Test("a long-press starts choosing with that photo chosen; another adds it")
    func longPress() {
        let pressed = PhotoChoosing().choosing(with: "b")
        #expect(pressed.isChoosing)
        #expect(pressed.chosenIds(in: ids) == ["b"])
        #expect(pressed.canTakeOff)
        #expect(pressed.choosing(with: "a").chosenIds(in: ids) == ["b", "a"])
        #expect(pressed.choosing(with: "b").chosenIds(in: ids) == ["b"])
    }

    @Test("a tap chooses a photo or lets it go, only while choosing; in the screen's order")
    func toggling() {
        #expect(PhotoChoosing().toggling("a") == PhotoChoosing())
        let two = choosing.toggling("a").toggling("c")
        #expect(two.chosenIds(in: ids) == ["c", "a"])
        #expect(two.isChosen("a"))
        #expect(!two.isChosen("b"))
        #expect(two.toggling("a").chosenIds(in: ids) == ["c"])
        #expect(two.count == 2)
    }

    @Test("Choose all, Choose none, and the line saying how many")
    func all() {
        let every = choosing.choosingAll(ids)
        #expect(every.chosenIds(in: ids) == ids)
        #expect(every.choosingNone().count == 0)
        #expect(every.choosingNone().isChoosing)
        #expect(PhotoChoosing().choosingAll(ids) == PhotoChoosing())
        #expect(chooseAllOrNoneLabel(chosen: 3, total: 3) == "Choose none")
        #expect(chooseAllOrNoneLabel(chosen: 1, total: 3) == "Choose all")
        #expect(chooseAllOrNoneLabel(chosen: 0, total: 0) == "Choose all")
        #expect(chosenCountLabel(3) == "3 chosen")
        #expect(chosenCountLabel(0) == "0 chosen")
    }

    @Test("photos gone meanwhile drop out")
    func within() {
        let every = choosing.choosingAll(ids).within(["c", "a"])
        #expect(every.chosenIds(in: ["c", "a"]) == ["c", "a"])
        #expect(every.count == 2)
        #expect(choosing.toggling("b").within(["c", "a"]).canTakeOff == false)
    }

    @Test("the red button names how many and whose frame; the dialog asks the same")
    func labels() {
        #expect(takeOffLabel(count: 3, homeLabel: "Mom") == "Take 3 photos off Mom's frame")
        #expect(takeOffLabel(count: 1, homeLabel: "Mom") == "Take 1 photo off Mom's frame")
        #expect(takeOffLabel(count: 0, homeLabel: "Mom") == "Take photos off Mom's frame")
        #expect(takeOffQuestion(count: 3, homeLabel: "Mom") == "Take 3 photos off Mom's frame?")
        #expect(takeOffQuestion(count: 1, homeLabel: "Grandparents") == "Take 1 photo off Grandparents' frame?")
        #expect(takeOffConfirmLabel(count: 3) == "Take them off")
        #expect(takeOffConfirmLabel(count: 1) == "Take it off")
        #expect(takingOffLabel(count: 3) == "Taking 3 photos off...")
        #expect(takingOffLabel(count: 1) == "Taking 1 photo off...")
        #expect(takeOffNote == "They are deleted for everyone in the family.")
        #expect(takenOffSpoken(count: 3) == "3 photos taken off.")
        #expect(takenOffSpoken(count: 1) == "1 photo taken off.")
    }

    @Test("taking off: progress on the button; nothing changes meanwhile")
    func removing() {
        let removing = choosing.toggling("a").toggling("b").removing(in: ids)
        #expect(removing.isRemoving)
        #expect(removing.removingIds == ["b", "a"])
        #expect(!removing.canTakeOff)
        #expect(removing.toggling("c") == removing)
        #expect(removing.choosing(with: "c") == removing)
        #expect(removing.choosingAll(ids) == removing)
        #expect(removing.choosingNone() == removing)
        #expect(removing.cancelled() == removing)
        #expect(removing.removing(in: ids) == removing)
        #expect(choosing.removing(in: ids) == choosing)
    }

    @Test("all taken off: choosing ends, nothing to say")
    func allTakenOff() {
        let removing = choosing.toggling("a").toggling("b").removing(in: ids)
        #expect(removing.removed(PhotoRemoveResult(removed: ["b", "a"])) == PhotoChoosing())
    }

    @Test("left to the connection: choosing ends with a calm line")
    func pending() {
        let removing = choosing.toggling("a").toggling("b").removing(in: ids)
        let after = removing.removed(PhotoRemoveResult(pending: ["b", "a"]))
        #expect(!after.isChoosing)
        #expect(!after.isRemoving)
        #expect(after.message == "They will be taken off when the connection is back.")
        #expect(after.choosing().message == nil)
    }

    @Test("some could not be taken off: they stay chosen, with a calm line")
    func partial() {
        let removing = choosing.choosingAll(ids).removing(in: ids)
        let after = removing.removed(PhotoRemoveResult(removed: ["c", "b"], failed: ["a"]))
        #expect(after.isChoosing)
        #expect(!after.isRemoving)
        #expect(after.chosenIds(in: ids) == ["a"])
        #expect(after.canTakeOff)
        #expect(after.message == "2 of 3 taken off. Try again for the rest.")
        #expect(after.toggling("b").message == nil)
        #expect(after.cancelled().message == nil)
    }

    @Test("a result while not taking off is ignored")
    func stray() {
        #expect(choosing.removed(PhotoRemoveResult(removed: ["a"])) == choosing)
    }

    @Test("one calm line per kind of result")
    func messages() {
        #expect(photoRemoveMessage(PhotoRemoveResult(removed: ["a", "b"])) == nil)
        #expect(photoRemoveMessage(PhotoRemoveResult()) == nil)
        #expect(photoRemoveMessage(PhotoRemoveResult(pending: ["a"])) == "It will be taken off when the connection is back.")
        #expect(photoRemoveMessage(PhotoRemoveResult(removed: ["a"], pending: ["b"])) == "They will be taken off when the connection is back.")
        #expect(photoRemoveMessage(PhotoRemoveResult(removed: ["a"], pending: ["b"], failed: ["c"])) == "2 of 3 taken off. Try again for the rest.")
        #expect(photoRemoveMessage(PhotoRemoveResult(failed: ["a", "b"])) == "Couldn't take them off. Try again.")
        #expect(photoRemoveMessage(PhotoRemoveResult(failed: ["a"])) == "Couldn't take it off. Try again.")
        #expect(PhotoRemoveResult(removed: ["a"], pending: ["b"], failed: ["c"]).total == 3)
    }
}
