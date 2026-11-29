import Foundation
import Testing
@testable import FamilyCore

func sentPhoto(_ id: String, _ millis: Int64, from: String? = nil, note: String? = nil) -> SentPhoto {
    SentPhoto(id: id, addedAtMillis: millis, jpeg: Data([1]), note: note, from: from)
}

@Suite("Photos sent to a home")
struct PhotoListingTests {
    private let now = tokyoMillis("2026-11-29", 15, 0)
    private let nov27 = tokyoMillis("2026-11-27", 18, 0)
    private let nov24 = tokyoMillis("2026-11-24", 9, 30)
    private let nov20 = tokyoMillis("2026-11-20", 12, 0)

    @Test("newest first by when they were sent; the newest carries the frame tag")
    func order() {
        let listing = PhotoListing([sentPhoto("b", nov24), sentPhoto("a", nov27), sentPhoto("c", nov20)])
        #expect(listing.tiles.map(\.id) == ["a", "b", "c"])
        #expect(listing.tiles.map(\.onFrame) == [true, false, false])
        #expect(listing.ids == ["a", "b", "c"])
        #expect(listing.count == 3)
        #expect(!listing.isEmpty)
        #expect(listing.framePhoto?.id == "a")
    }

    @Test("photos sent at the same moment keep the order they came in")
    func ties() {
        let listing = PhotoListing([sentPhoto("x", nov24), sentPhoto("y", nov24), sentPhoto("z", nov27)])
        #expect(listing.ids == ["z", "x", "y"])
    }

    @Test("no photos: nothing on the frame")
    func empty() {
        let listing = PhotoListing([])
        #expect(listing.isEmpty)
        #expect(listing.count == 0)
        #expect(listing.framePhoto == nil)
        #expect(listing.tiles.isEmpty)
    }

    @Test("the detail's frame shows the very photo that carries the tag")
    func sameRuleAsDetail() {
        let photos = [sentPhoto("old", nov20), sentPhoto("new", nov27)]
        let state = HomeFeedState().withPhotos(photos)
        #expect(state.latestPhoto?.id == "new")
        #expect(state.latestPhoto?.id == PhotoListing(photos).framePhoto?.id)
    }

    @Test("the photos are loaded once the listener answered, even with none")
    func loaded() {
        #expect(!HomeFeedState().photosLoaded)
        #expect(HomeFeedState().withPhotos([]).photosLoaded)
    }

    @Test("VoiceOver hears who sent it, when, and whether it is on the frame or chosen")
    func spoken() {
        let haruto = sentPhoto("a", nov27, from: "Haruto")
        #expect(photoSpoken(haruto, onFrame: true, chosen: false, nowMillis: now, timeZone: tokyo) == "Photo from Haruto, Nov 27, on the frame now")
        #expect(photoSpoken(sentPhoto("b", nov24, from: "Miho"), onFrame: false, chosen: true, nowMillis: now, timeZone: tokyo) == "Photo from Miho, Nov 24, chosen")
        #expect(photoSpoken(haruto, onFrame: true, chosen: true, nowMillis: now, timeZone: tokyo) == "Photo from Haruto, Nov 27, on the frame now, chosen")
        #expect(photoSpoken(sentPhoto("c", nov20), onFrame: false, chosen: false, nowMillis: now, timeZone: tokyo) == "Photo, Nov 20")
        #expect(photoSpoken(sentPhoto("d", 0, from: "Haruto"), onFrame: false, chosen: false, nowMillis: now, timeZone: tokyo) == "Photo from Haruto")
        let lastYear = sentPhoto("e", tokyoMillis("2025-12-30", 10, 0), from: "Haruto")
        #expect(photoSpoken(lastYear, onFrame: false, chosen: false, nowMillis: now, timeZone: tokyo) == "Photo from Haruto, Dec 30, 2025")
    }

    @Test("under a large photo: who sent it and when")
    func byline() {
        #expect(photoByline(sentPhoto("a", nov27, from: "Haruto"), nowMillis: now, timeZone: tokyo) == "Haruto \u{00B7} Nov 27")
        #expect(photoByline(sentPhoto("a", nov27), nowMillis: now, timeZone: tokyo) == "Nov 27")
        #expect(photoByline(sentPhoto("a", 0, from: "Haruto"), nowMillis: now, timeZone: tokyo) == "Haruto")
        #expect(photoByline(sentPhoto("a", 0), nowMillis: now, timeZone: tokyo) == nil)
    }

    @Test("the count, the way in from the detail, and the empty screen")
    func words() {
        #expect(photoCountSpoken(12) == "12 photos")
        #expect(photoCountSpoken(1) == "1 photo")
        #expect(allPhotosSpoken(count: 12, label: "Mom") == "All 12 photos sent to Mom")
        #expect(allPhotosSpoken(count: 1, label: "Mom") == "1 photo sent to Mom")
        #expect(noPhotosLine("Mom") == "No photos on Mom's frame yet.")
        #expect(noPhotosLine("Grandparents") == "No photos on Grandparents' frame yet.")
        #expect(onFrameTagLabel == "On the frame")
    }
}
