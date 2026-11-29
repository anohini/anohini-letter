import Testing
@testable import KioskCore

@Suite("LargeWallPhoto")
struct LargeWallPhotoTests {
    private let clips = motion2WallClips
    private let haruto = KioskMessage(from: "Haruto", text: "We won on Sunday!")
    private var notes: [String: KioskMessage] { ["p1": haruto] }
    private let ids = ["p2", "p1"]

    @Test("only a photo that hangs can be shown large, with its words")
    func hungOnly() {
        #expect(hungWallPhoto(hungPhotoId: "p1", wallIds: ids, notes: notes) == HungWallPhoto(id: "p1", words: haruto))
        #expect(hungWallPhoto(hungPhotoId: "p2", wallIds: ids, notes: notes) == HungWallPhoto(id: "p2", words: nil), "no words: no card")
        #expect(hungWallPhoto(hungPhotoId: nil, wallIds: ids, notes: notes) == nil, "an empty wall")
    }

    @Test("not while she carries the frame in, only once it is hung; not once she takes it down")
    func carried() {
        let carrying = WallFrame().after(clips.toAway, clips, incoming: "p1").onClipStarted(clips.carryIn, clips, incoming: "p1")
        let holdingUp = carrying.onClipFinished(clips.carryIn, clips).onClipStarted(clips.hang, clips, incoming: "p1")
        let hung = holdingUp.onClipFinished(clips.hang, clips)
        #expect(hungWallPhoto(hungPhotoId: carrying.hung, wallIds: ids, notes: notes) == nil)
        #expect(hungWallPhoto(hungPhotoId: holdingUp.hung, wallIds: ids, notes: notes) == nil, "still hanging it")
        #expect(hungWallPhoto(hungPhotoId: hung.hung, wallIds: ids, notes: notes)?.id == "p1")
        let takingDown = hung.onClipStarted(clips.takeDown, clips, incoming: "p2")
        #expect(hungWallPhoto(hungPhotoId: takingDown.hung, wallIds: ids, notes: notes) == nil)
    }

    @Test("not once the family deleted it, even before it comes off the wall")
    func deleted() {
        #expect(hungWallPhoto(hungPhotoId: "p1", wallIds: ["p2"], notes: notes) == nil)
    }

    @Test("it opens on the photo that hangs, and not on an empty wall")
    func open() {
        let open = LargePhotoViewer().open(hungPhotoId: "p1", nowMillis: 1_000)
        #expect(open.isOpen)
        #expect(open.photoId == "p1")
        #expect(!LargePhotoViewer().open(hungPhotoId: nil, nowMillis: 1_000).isOpen)
    }

    @Test("the close button or Back closes it, even while a finger is on it")
    func close() {
        let open = LargePhotoViewer().open(hungPhotoId: "p1", nowMillis: 0)
        #expect(open.closed() == LargePhotoViewer())
        #expect(open.closed().closesAtMillis == nil)
        #expect(open.pressed(nowMillis: 5).closed() == LargePhotoViewer(), "pressing the close button presses the photo first")
    }

    @Test("it closes by itself 30 s after the last touch")
    func timeout() {
        let open = LargePhotoViewer().open(hungPhotoId: "p1", nowMillis: 1_000)
        #expect(largePhotoTimeoutMillis == 30_000)
        #expect(open.closesAtMillis == 31_000)
        #expect(open.at(nowMillis: 30_999).isOpen)
        #expect(!open.at(nowMillis: 31_000).isOpen)
    }

    @Test("it never closes by itself while a finger is on it (a pinch, a pan, a long look)")
    func held() {
        let held = LargePhotoViewer().open(hungPhotoId: "p1", nowMillis: 0).pressed(nowMillis: 20_000)
        #expect(held.closesAtMillis == nil)
        #expect(held.at(nowMillis: 80_000).isOpen, "a minute on, still held")
        #expect(held.pressed(nowMillis: 25_000) == LargePhotoViewer(photoId: "p1", lastTouchMillis: 25_000, held: true), "another finger down keeps it held")
    }

    @Test("every touch starts the 30 s again once the fingers are lifted")
    func released() {
        let released = LargePhotoViewer().open(hungPhotoId: "p1", nowMillis: 0).pressed(nowMillis: 20_000).released(nowMillis: 90_000)
        #expect(released.closesAtMillis == 120_000)
        #expect(released.at(nowMillis: 119_999).isOpen)
        #expect(!released.at(nowMillis: 120_000).isOpen)
        let again = released.pressed(nowMillis: 100_000).released(nowMillis: 101_000)
        #expect(again.closesAtMillis == 131_000, "a double tap or another pinch")
    }

    @Test("a touch while closed changes nothing")
    func touchWhileClosed() {
        #expect(LargePhotoViewer().pressed(nowMillis: 5) == LargePhotoViewer())
        #expect(LargePhotoViewer().released(nowMillis: 5) == LargePhotoViewer())
        #expect(LargePhotoViewer().open(hungPhotoId: "p1", nowMillis: 0).pressed(nowMillis: 1).closed().released(nowMillis: 2) == LargePhotoViewer(), "closed, then lifted")
    }

    @Test("it follows the wall, closing once its photo no longer hangs")
    func follows() {
        let open = LargePhotoViewer().open(hungPhotoId: "p1", nowMillis: 0)
        #expect(open.following(hungPhotoId: "p1") == open)
        #expect(!open.following(hungPhotoId: nil).isOpen, "taken down or deleted")
        #expect(!open.following(hungPhotoId: "p2").isOpen, "another photo hangs")
        #expect(LargePhotoViewer().following(hungPhotoId: "p1") == LargePhotoViewer())
    }
}

@Suite("WallFrameArea")
struct WallFrameAreaTests {
    private let tolerance = 0.5

    private func near(_ a: Double, _ b: Double) -> Bool { abs(a - b) < tolerance }

    @Test("the tap area is the hung frame's overlay box, the wall frame geometry's box")
    func clipArea() {
        #expect(wallFrameClipArea == PlateMapping.toClip(Motion2WallFrame.plateBox))
        #expect(Motion2WallFrame.geometry(photoQuad: wallFrameClipArea).box == wallFrameClipArea)
    }

    @Test("on a tall phone the frame maps with the video, fitted to the width and at the bottom")
    func phone() {
        // iPhone 12 mini-sized test screen: 375 x 812 pt; the video is 375 wide, at the bottom.
        let video = roomVideoFrame(containerWidth: 375, containerHeight: 812)
        let scale = 375.0 / 724
        let area = wallFrameArea(video: video)
        #expect(near(area.left, Double(wallFrameClipArea.left) * scale))
        #expect(near(area.top, video.top + Double(wallFrameClipArea.top) * scale))
        #expect(near(area.right, Double(wallFrameClipArea.right) * scale))
        #expect(near(area.bottom, video.top + Double(wallFrameClipArea.bottom) * scale))
        // Pixel 10 Pro, as on Android: about 100 to 1011 across and 837 to 1566 down.
        let pixel = wallFrameArea(video: roomVideoFrame(containerWidth: 1_080, containerHeight: 2_410))
        #expect(near(pixel.left, 99.9) && near(pixel.top, 837.2) && near(pixel.right, 1_011.1) && near(pixel.bottom, 1_565.7))
    }

    @Test("on a screen wider than the clip the frame moves with the centred video")
    func wide() {
        let video = roomVideoFrame(containerWidth: 800, containerHeight: 1_280)
        let scale = video.width / 724
        let area = wallFrameArea(video: video)
        #expect(near(area.left, video.left + Double(wallFrameClipArea.left) * scale))
        #expect(near(area.top, Double(wallFrameClipArea.top) * scale))
    }

    @Test("a tap on the frame hits it, one on the wall around it or on Ano below does not")
    func hits() {
        let video = roomVideoFrame(containerWidth: 1_080, containerHeight: 2_410)
        #expect(isOnWallFrame(x: 555, y: 1_200, video: video), "the middle of the photo")
        #expect(isOnWallFrame(x: 101, y: 838, video: video), "just inside the top-left corner")
        #expect(!isOnWallFrame(x: 555, y: 800, video: video), "the wall above, under the clock")
        #expect(!isOnWallFrame(x: 555, y: 1_700, video: video), "Ano's head below the frame")
        #expect(!isOnWallFrame(x: 50, y: 1_200, video: video), "the wall left of the frame")
        #expect(!isOnWallFrame(x: 1_050, y: 1_200, video: video), "the wall right of the frame")
    }

    @Test("the right and bottom edges are outside, as for pixel rects")
    func edges() {
        let video = roomVideoFrame(containerWidth: 724, containerHeight: 1_236)
        let area = wallFrameArea(video: video)
        #expect(isOnWallFrame(x: area.left, y: area.top, video: video))
        #expect(!isOnWallFrame(x: area.right, y: area.top, video: video))
        #expect(!isOnWallFrame(x: area.left, y: area.bottom, video: video))
    }
}
