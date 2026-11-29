import Testing
@testable import KioskCore

@Suite("BrandPalette")
struct BrandPaletteTests {

    @Test("brand tokens are the BRAND.md screen values")
    func tokens() {
        #expect(AnohiniColors.deepIndigo == BrandColor(hex: 0x3E3C52))
        #expect(AnohiniColors.warmGold.hexRGB == 0xD2A64C)
        #expect(AnohiniColors.softSilver.hexRGB == 0xC4C5C7)
        #expect(AnohiniColors.warmIvory.hexRGB == 0xEFEAEA)
        #expect(AnohiniColors.paperRaised.hexRGB == 0xFAF7F5)
        #expect(AnohiniColors.inkMuted.hexRGB == 0x6E6B80)
        #expect(AnohiniColors.notice.hexRGB == 0xB3261E)
    }

    @Test("a colour from hex keeps its channels and takes a new alpha without changing them")
    func hex() {
        let indigo = BrandColor(hex: 0x3E3C52)
        #expect(abs(indigo.red - 62.0 / 255) < 1e-9)
        #expect(abs(indigo.green - 60.0 / 255) < 1e-9)
        #expect(abs(indigo.blue - 82.0 / 255) < 1e-9)
        #expect(indigo.alpha == 1)
        let veiled = indigo.withAlpha(0.4)
        #expect(veiled.alpha == 0.4)
        #expect(veiled.hexRGB == indigo.hexRGB)
    }

    @Test("day and night roles flip the ground and the ink")
    func roles() {
        #expect(BrandRoles.day.ground == AnohiniColors.warmIvory)
        #expect(BrandRoles.day.ink == AnohiniColors.deepIndigo)
        #expect(BrandRoles.day.hairline == AnohiniColors.deepIndigo.withAlpha(0.12))
        #expect(!BrandRoles.day.isNight)
        #expect(BrandRoles.night.ground == AnohiniColors.deepIndigo)
        #expect(BrandRoles.night.ink == AnohiniColors.warmIvory)
        #expect(BrandRoles.night.inkMuted == AnohiniColors.softSilver)
        #expect(BrandRoles.night.hairline == AnohiniColors.softSilver.withAlpha(0.28))
        #expect(BrandRoles.night.isNight)
        #expect(BrandRoles.forNight(true) == .night)
        #expect(BrandRoles.forNight(false) == .day)
    }

    @Test("the room type scale is the Android one, Medium or Bold only")
    func typeScale() {
        #expect(RoomType.date == RoomTextStyle(size: 26, lineHeight: 32, weight: .bold))
        #expect(RoomType.label == RoomTextStyle(size: 14, lineHeight: 24, weight: .medium))
        #expect(RoomType.wordsNote == RoomTextStyle(size: 17, lineHeight: 22, weight: .bold))
        #expect(RoomType.pairingHint == RoomTextStyle(size: 12, lineHeight: 16, weight: .medium))
        #expect(RoomType.menuItem == RoomTextStyle(size: 20, lineHeight: 24, weight: .bold))
        #expect(RoomType.menuSetting == RoomTextStyle(size: 17, lineHeight: 24, weight: .bold))
        #expect(RoomType.smallPill == RoomTextStyle(size: 14, lineHeight: 24, weight: .bold))
        #expect(RoomType.menuSmall == RoomTextStyle(size: 13, lineHeight: 16, weight: .medium))
    }

    @Test("a text style's extra line spacing makes its lines the given height, never negative")
    func lineSpacing() {
        #expect(abs(RoomType.date.extraLineSpacing - (32 - 26 * roomFontBoxEm)) < 1e-9)
        #expect(RoomType.wordsNote.extraLineSpacing < 0)
        #expect(abs(RoomType.date.oneLineHeight - 26 * roomFontBoxEm) < 1e-9)
    }
}
