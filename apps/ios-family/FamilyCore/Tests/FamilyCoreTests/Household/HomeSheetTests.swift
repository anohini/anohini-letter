import Testing
@testable import FamilyCore

@Suite("Home sheet and fold")
struct HomeSheetTests {
    @Test("the home's sheet: its name, Rename, the picture character, Remove this home")
    func sheetParts() {
        #expect(homeSheetParts(hasCharacter: true) == [.name, .rename, .character, .remove])
        #expect(homeSheetParts(hasCharacter: false) == [.name, .rename, .remove])
    }

    @Test("All notes keeps only today's other notes and the weekly digest")
    func foldParts() {
        #expect(FamilyCore.foldParts(hasDigest: true) == [.notes, .digest])
        #expect(FamilyCore.foldParts(hasDigest: false) == [.notes])
    }

    @Test("the felt dots open the shown home's sheet; none on All")
    func dotsTarget() {
        #expect(settingsHomeId(shown: .home("h1")) == "h1")
        #expect(settingsHomeId(shown: .all) == nil)
        #expect(settingsHomeId(shown: .add) == nil)
        #expect(settingsHomeId(shown: nil) == nil)
    }

    @Test("VoiceOver names the sheet's home")
    func label() {
        #expect(homeSettingsLabel("Mom") == "Home settings, Mom")
    }
}
