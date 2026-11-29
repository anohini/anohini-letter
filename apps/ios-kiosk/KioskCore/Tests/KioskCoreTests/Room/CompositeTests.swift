import Foundation
import Testing
@testable import KioskCore

@Suite("Homography")
struct HomographyTests {
    private let tilted = ClipQuad(topLeft: ClipPoint(323, 1393), topRight: ClipPoint(606, 1408), bottomRight: ClipPoint(596, 1603), bottomLeft: ClipPoint(313, 1589))
    private let perspective = ClipQuad(topLeft: ClipPoint(100, 100), topRight: ClipPoint(300, 120), bottomRight: ClipPoint(320, 260), bottomLeft: ClipPoint(90, 240))

    private func close(_ expected: ClipPoint, _ actual: ClipPoint?, _ tolerance: Double = 1e-6) -> Bool {
        guard let actual else { return false }
        return abs(expected.x - actual.x) <= tolerance && abs(expected.y - actual.y) <= tolerance
    }

    @Test("unit square corners map onto the quad corners")
    func corners() throws {
        for quad in [tilted, perspective] {
            let h = try #require(Homography.unitSquareToQuad(quad))
            #expect(close(quad.topLeft, h.map(ClipPoint(0, 0))))
            #expect(close(quad.topRight, h.map(ClipPoint(1, 0))))
            #expect(close(quad.bottomRight, h.map(ClipPoint(1, 1))))
            #expect(close(quad.bottomLeft, h.map(ClipPoint(0, 1))))
        }
    }

    @Test("quad to unit square is the inverse")
    func inverse() throws {
        let h = try #require(Homography.quadToUnitSquare(perspective))
        #expect(close(ClipPoint(0, 0), h.map(perspective.topLeft)))
        #expect(close(ClipPoint(1, 1), h.map(perspective.bottomRight)))
        let round = try #require(Homography.unitSquareToQuad(perspective)?.map(ClipPoint(0.3, 0.7)))
        #expect(close(ClipPoint(0.3, 0.7), h.map(round)))
    }

    @Test("a parallelogram maps affinely; a degenerate quad has no homography")
    func affineAndDegenerate() throws {
        let quad = ClipQuad(topLeft: ClipPoint(0, 0), topRight: ClipPoint(4, 0), bottomRight: ClipPoint(6, 2), bottomLeft: ClipPoint(2, 2))
        #expect(close(ClipPoint(3, 1), try #require(Homography.unitSquareToQuad(quad)).map(ClipPoint(0.5, 0.5))))
        let line = ClipQuad(topLeft: ClipPoint(0, 0), topRight: ClipPoint(1, 0), bottomRight: ClipPoint(2, 0), bottomLeft: ClipPoint(3, 0))
        #expect(Homography.quadToUnitSquare(line) == nil)
    }

    @Test("the shader matrix is column major; a matrix needs nine values")
    func columnMajor() {
        #expect(Homography([1, 2, 3, 4, 5, 6, 7, 8, 9])?.columnMajor() == [1, 4, 7, 2, 5, 8, 3, 6, 9])
        #expect(Homography([Double](repeating: 0, count: 8)) == nil)
    }

    @Test("quad size is the mean of opposite sides")
    func quadSize() {
        let quad = ClipQuad(topLeft: ClipPoint(0, 0), topRight: ClipPoint(4, 0), bottomRight: ClipPoint(4, 2), bottomLeft: ClipPoint(0, 2))
        #expect(quad.width == 4)
        #expect(quad.height == 2)
        #expect(quad.aspect == 2)
    }
}

@Suite("PhotoQuadTable")
struct PhotoQuadTableTests {
    private let header = "# comment\nclip,frame,confidence,x0,y0,x1,y1,x2,y2,x3,y3,keyR,keyG,keyB,keyed,edge"

    private func row(_ clip: String, _ frame: Int, keyed: Int = 1, edge: Int = 0) -> String {
        "\(clip),\(frame),0.950,10.00,20.00,110.00,22.00,108.00,95.00,8.00,93.00,127,126,125,\(keyed),\(edge)"
    }

    private func empty(_ clip: String, _ frame: Int) -> String { "\(clip),\(frame),0,,,,,,,,,,,,," }

    private func table(_ rows: [String]) throws -> PhotoQuadTable {
        try parsePhotoQuads(([header] + rows).joined(separator: "\n"))
    }

    @Test("parses corners, key and the keyed and edge flags")
    func parses() throws {
        let t = try table([row("a", 0, edge: 1), row("a", 1, keyed: 0), empty("a", 2)])
        let frame = try #require(t.frame("a", 0))
        #expect(frame.quad.topLeft == ClipPoint(10, 20))
        #expect(frame.quad.bottomLeft == ClipPoint(8, 93))
        #expect(frame.keyRgb == 0x7F7E7D)
        #expect(abs(frame.confidence - 0.95) < 1e-6)
        #expect(frame.keyed)
        #expect(frame.edgeCut)
        #expect(t.frame("a", 1)?.keyed == false)
        #expect(t.frame("a", 1)?.edgeCut == false)
        #expect(t.frame("a", 2) == nil)
        #expect(t.frameCount("a") == 3)
    }

    @Test("unknown clips and frames out of range have no quad")
    func unknown() throws {
        let t = try table([row("a", 0)])
        #expect(t.frame("b", 0) == nil)
        #expect(t.frame("a", 1) == nil)
        #expect(t.frame("a", -1) == nil)
        #expect(t.frameCount("b") == 0)
    }

    @Test("malformed tables are refused")
    func malformed() {
        #expect(throws: PhotoQuadsError.self) { try table([row("a", 1)]) }
        #expect(throws: PhotoQuadsError.self) { try table(["a,0,0.5,1,2"]) }
        #expect(throws: PhotoQuadsError.self) { try table(["a,0,0.9,x,20,110,22,108,95,8,93,127,126,125,1,0"]) }
        #expect(throws: PhotoQuadsError.self) { try table(["a,0,0.9,10,20,110,22,108,95,8,93,300,126,125,1,0"]) }
        #expect(throws: PhotoQuadsError.self) { try table([row("a", 0, edge: 2)]) }
        #expect(throws: PhotoQuadsError.self) { try parsePhotoQuads(row("a", 0)) }
    }

    @Test("fade is full for a run that spans the clip")
    func fullFade() throws {
        let t = try table((0..<3).map { row("hold", $0) })
        #expect(t.fadeAt("hold", 0) == 1)
        #expect(t.fadeAt("hold", 2) == 1)
        #expect(t.fadeAt("other", 0) == 0)
    }

    @Test("fade rises over the first frames of a run that dissolves in mid clip")
    func fadeIn() throws {
        let rows = (0..<2).map { empty("lift", $0) } + (2..<4).map { row("lift", $0, keyed: 0) } + (4..<12).map { row("lift", $0) }
        let t = try table(rows)
        #expect(t.fadeAt("lift", 1) == 0)
        #expect(abs(t.fadeAt("lift", 2) - 1 / Float(fadeFrames)) < 1e-6)
        #expect(abs(t.fadeAt("lift", 5) - 4 / Float(fadeFrames)) < 1e-6)
        #expect(t.fadeAt("lift", 9) == 1)
        #expect(t.fadeAt("lift", 11) == 1)
    }

    @Test("fade falls over the last frames of a run that dissolves out mid clip")
    func fadeOut() throws {
        let rows = (0..<8).map { row("lower", $0) } + (8..<10).map { row("lower", $0, keyed: 0) } + (10..<12).map { empty("lower", $0) }
        let t = try table(rows)
        #expect(t.fadeAt("lower", 0) == 1)
        #expect(abs(t.fadeAt("lower", 9) - 1 / Float(fadeFrames)) < 1e-6)
        #expect(abs(t.fadeAt("lower", 8) - 2 / Float(fadeFrames)) < 1e-6)
        #expect(t.fadeAt("lower", 10) == 0)
    }

    @Test("a run that starts or ends keyed, or at the edge of the video, does not fade")
    func noFade() throws {
        let turn = try table((0..<2).map { empty("turn", $0) } + (2..<8).map { row("turn", $0) } + (8..<10).map { empty("turn", $0) })
        #expect(turn.fadeAt("turn", 2) == 1)
        #expect(turn.fadeAt("turn", 7) == 1)
        #expect(turn.fadeAt("turn", 8) == 0)
        let carry = try table((0..<2).map { empty("carry", $0) } + [row("carry", 2, keyed: 0, edge: 1)] + (3..<12).map { row("carry", $0) })
        #expect(carry.fadeAt("carry", 2) == 1)
        let out = try table((0..<9).map { row("out", $0) } + [row("out", 9, keyed: 0, edge: 1)] + (10..<12).map { empty("out", $0) })
        #expect(out.fadeAt("out", 9) == 1)
    }

    @Test("runs of quads that never show the picture's grey are taken out; whole runs that do stay")
    func keepingPicture() throws {
        func turn(_ frame: Int, _ key: String, keyed: Int = 1) -> String {
            "turn,\(frame),0.950,10.00,20.00,110.00,22.00,108.00,95.00,8.00,93.00,\(key),\(keyed),0"
        }
        // 0-6 one run: the picture's grey (4 is 10 off on a channel), then its front turning
        // away from the light, darker and warmer (5-6, as far off as the back board); 7-8 edge
        // on; 9-11 the frame's back board (never the picture's grey); 13-14 a dissolving print
        // (unkeyed, not grey yet); 16 a lone key 11 off on one channel; 18 one 10 off.
        let tracked = try table(
            (0..<3).map { turn($0, "126,127,128") }
                + [turn(3, "125,123,125"), turn(4, "117,127,137"), turn(5, "117,112,109"), turn(6, "108,98,94")]
                + [empty("turn", 7), empty("turn", 8)]
                + [turn(9, "108,98,94"), turn(10, "110,103,100"), turn(11, "117,112,109"), empty("turn", 12)]
                + [turn(13, "160,154,149", keyed: 0), turn(14, "150,150,150", keyed: 0), empty("turn", 15)]
                + [turn(16, "127,127,138"), empty("turn", 17), turn(18, "117,127,137")]
        )
        let picture = tracked.keepingPicture(grey: 0x7F7F7F, tolerance: 10)
        let kept = Set(Array(0...6) + [13, 14, 18])
        for index in 0..<19 {
            let expected = kept.contains(index) ? tracked.frame("turn", index) : nil
            #expect(picture.frame("turn", index) == expected, "\(index)")
        }
        #expect(picture.frameCount("turn") == 19)
        #expect(picture.clipNames == tracked.clipNames)
        // The tracked table stays as it was.
        #expect(tracked.frame("turn", 9) != nil)
        #expect(placementAt(picture, ClipFrame("turn", 9)) == nil)
        // The front stays whole to its last frame: no fade where a keyed run ends.
        #expect(placementAt(picture, ClipFrame("turn", 6))?.alpha == 1)
    }

    @Test("each clip's runs are judged on their own")
    func runsByClip() throws {
        func quad(_ clip: String, _ frame: Int, _ key: String) -> String {
            "\(clip),\(frame),0.950,10.00,20.00,110.00,22.00,108.00,95.00,8.00,93.00,\(key),1,0"
        }
        let tracked = try table([quad("a", 0, "126,126,126"), quad("a", 1, "108,98,94"), quad("b", 0, "108,98,94")])
        let picture = tracked.keepingPicture(grey: 0x7F7F7F, tolerance: 10)
        #expect(picture.frame("a", 1) != nil)
        #expect(picture.frame("b", 0) == nil)
        #expect(picture.frameCount("b") == 1)
    }

    @Test("a key is near a grey when every channel is within the tolerance")
    func keyNear() throws {
        let frame = try #require(try table([row("a", 0)]).frame("a", 0))
        #expect(frame.keyRgb == 0x7F7E7D)
        #expect(frame.keyIsNear(0x7F7F7F, tolerance: 2))
        #expect(!frame.keyIsNear(0x7F7F7F, tolerance: 1))
        #expect(!frame.keyIsNear(0x6C625E, tolerance: 10))
    }

    @Test("placement maps the quad onto the unit square")
    func placement() throws {
        let t = try parsePhotoQuads([
            "clip,frame,confidence,x0,y0,x1,y1,x2,y2,x3,y3,keyR,keyG,keyB,keyed,edge",
            "lift,0,0,,,,,,,,,,,,,",
            "lift,1,0.300,100,200,300,200,300,350,100,350,128,128,128,0,0",
        ].joined(separator: "\n"))
        #expect(placementAt(t, nil) == nil)
        #expect(placementAt(t, ClipFrame("lift", 0)) == nil)
        #expect(placementAt(t, ClipFrame("other", 1)) == nil)
        let placement = try #require(placementAt(t, ClipFrame("lift", 1)))
        let centre = try #require(placement.videoToPhoto.map(ClipPoint(200, 275)))
        #expect(abs(centre.x - 0.5) < 1e-9 && abs(centre.y - 0.5) < 1e-9)
        #expect(placement.quadWidth == 200)
        #expect(placement.quadHeight == 150)
        #expect(placement.keyRgb == 0x808080)
        #expect(!placement.keyed)
        #expect(abs(placement.alpha - 1 / Float(fadeFrames)) < 1e-6)
    }
}

@Suite("Photo crop and mat")
struct PhotoMatTests {
    private let print: Float = 1.4

    private func close(_ a: CropRect, _ b: CropRect) -> Bool {
        abs(a.left - b.left) < 1e-6 && abs(a.top - b.top) < 1e-6 && abs(a.width - b.width) < 1e-6 && abs(a.height - b.height) < 1e-6
    }

    @Test("the centre crop keeps the print's shape")
    func centreCrops() {
        #expect(close(CropRect(left: 0.125, top: 0, width: 0.75, height: 1), centreCrop(photoWidth: 1600, photoHeight: 900, targetAspect: 4.0 / 3)))
        #expect(close(CropRect(left: 0, top: 0.21875, width: 1, height: 0.5625), centreCrop(photoWidth: 900, photoHeight: 1200, targetAspect: 4.0 / 3)))
        #expect(close(.whole, centreCrop(photoWidth: 800, photoHeight: 600, targetAspect: 4.0 / 3)))
        #expect(close(.whole, centreCrop(photoWidth: 0, photoHeight: 600, targetAspect: 4.0 / 3)))
        #expect(close(.whole, centreCrop(photoWidth: 800, photoHeight: 600, targetAspect: 0)))
    }

    @Test("portrait and square photos are matted whole, as on Android")
    func matted() {
        #expect(matLayout(photoWidth: 768, photoHeight: 1024, printAspect: print) == MatLayout(width: 1024, height: 731, photo: MatRect(left: 281, top: 58, right: 742, bottom: 672), bevel: 3))
        #expect(matLayout(photoWidth: 576, photoHeight: 1024, printAspect: print) == MatLayout(width: 1024, height: 731, photo: MatRect(left: 339, top: 58, right: 684, bottom: 672), bevel: 3))
        #expect(matLayout(photoWidth: 1024, photoHeight: 1024, printAspect: print) == MatLayout(width: 1024, height: 731, photo: MatRect(left: 205, top: 58, right: 819, bottom: 672), bevel: 3))
        #expect(matLayout(photoWidth: 1100, photoHeight: 1000, printAspect: print) == MatLayout(width: 1100, height: 786, photo: MatRect(left: 187, top: 63, right: 913, bottom: 723), bevel: 3))
        #expect(matLayout(photoWidth: 1190, photoHeight: 1000, printAspect: print) != nil)
        #expect(matLayout(photoWidth: 768, photoHeight: 1024, printAspect: Motion2WallFrame.holePrintAspect) != nil)
    }

    @Test("landscape photos, unknown sizes and tiny photos keep the crop")
    func cropped() {
        for (w, h) in [(1200, 1000), (1024, 768), (1600, 900), (1400, 1000), (0, 1024), (768, 0), (-768, 1024), (1, 1), (3, 4)] {
            #expect(matLayout(photoWidth: w, photoHeight: h, printAspect: print) == nil, "\(w) x \(h)")
        }
        for aspect: Float in [0, -1.4, .nan, .infinity] {
            #expect(matLayout(photoWidth: 768, photoHeight: 1024, printAspect: aspect) == nil)
        }
    }

    @Test("a small photo gets a thinner bevel; a tall print keeps its long side upright")
    func smallAndTall() throws {
        #expect(try #require(matLayout(photoWidth: 30, photoHeight: 40, printAspect: print)).bevel < matBevelPx)
        let tall = try #require(matLayout(photoWidth: 600, photoHeight: 1000, printAspect: 0.8))
        #expect(tall.height == 1000)
        #expect(tall.width == 800)
    }

    @Test("darken scales the colour channels and keeps alpha")
    func darkens() {
        #expect(darken(0xFFFA_F7F5, 0.08) == 0xFFE6_E3E1)
        #expect(darken(0x80FF_FFFF, 1) == 0x8000_0000)
        #expect(darken(0xFF12_3456, 0) == 0xFF12_3456)
    }

    @Test("a quad in clip pixels lands where the clip is shown")
    func quadInShownFrame() {
        let frame = RoomVideoFrame(left: 10, top: 100, width: 362, height: 618)
        let quad = ClipQuad(topLeft: ClipPoint(100, 200), topRight: ClipPoint(300, 200), bottomRight: ClipPoint(300, 400), bottomLeft: ClipPoint(100, 400))
        let shown = quadInFrame(quad, frame, clipWidth: 724)
        #expect(shown.topLeft == ClipPoint(60, 200))
        #expect(shown.bottomRight == ClipPoint(160, 300))
    }
}

@Suite("Wall frame geometry")
struct WallFrameGeometryTests {
    @Test("plate pixels scale to the clip and lose the top crop")
    func plateMapping() {
        let clip = PlateMapping.toClip(PixelRect(left: 0, top: 48 * 1672 / 1284, right: 941, bottom: 1672))
        #expect(abs(clip.left) < 1e-3 && abs(clip.top) < 1e-3)
        #expect(abs(clip.right - 724) < 1e-3 && abs(clip.bottom - 1236) < 1e-3)
    }

    @Test("the plate picture hole lands on the tracked grey of the hung frame; its print shape is the hung frame's")
    func hole() {
        let hole = PlateMapping.toClip(Motion2WallFrame.plateHole)
        #expect(abs(hole.left - 105.5) <= 1 && abs(hole.top - 242.5) <= 1)
        #expect(abs(hole.right - 617.5) <= 1.5 && abs(hole.bottom - 606.5) <= 1.5)
        #expect(abs(Motion2WallFrame.holePrintAspect - 511.0 / 363) < 0.01)
        #expect(printAspectOf(PixelRect(left: 10, top: 20, right: 210, bottom: 120)) == 2)
    }

    @Test("the nail cover lies inside the hole; quads have bounds")
    func nailAndBounds() {
        let g = Motion2WallFrame.geometry(photoQuad: PixelRect(left: 106, top: 243, right: 617, bottom: 606))
        let hole = PlateMapping.toClip(Motion2WallFrame.plateHole)
        #expect(g.cover.left > hole.left && g.cover.right < hole.right)
        #expect(g.cover.top > hole.top && g.cover.bottom < hole.bottom)
        let quad = ClipQuad(topLeft: ClipPoint(106, 243), topRight: ClipPoint(617, 244), bottomRight: ClipPoint(616, 606), bottomLeft: ClipPoint(105, 605))
        #expect(quad.bounds() == PixelRect(left: 105, top: 243, right: 617, bottom: 606))
        #expect(Motion2WallFrame.holeInBox == PixelRect(left: 50, top: 79, right: 717, bottom: 555))
    }

    @Test("wall match thresholds are ordered")
    func wallMatch() {
        #expect(WallMatch(low: 0.2, high: 0.1) == nil)
        #expect(WallMatch.standard.low == 0.06 && WallMatch.standard.high == 0.14)
    }

    @Test("the night tint is the mean colour ratio over the area; an empty area leaves the photo as it is")
    func nightTint() throws {
        func rgb(_ r: UInt32, _ g: UInt32, _ b: UInt32) -> UInt32 { 0xFF00_0000 | (r << 16) | (g << 8) | b }
        let day = [UInt32](repeating: rgb(200, 200, 200), count: 4)
        let night = [rgb(50, 40, 80), rgb(50, 40, 80), rgb(0, 0, 0), rgb(0, 0, 0)]
        let tint = try #require(meanColourRatio(lit: night, reference: day, width: 2, area: PixelRect(left: 0, top: 0, right: 2, bottom: 1)))
        #expect(zip(tint, [Float(0.25), 0.2, 0.4]).allSatisfy { abs($0 - $1) < 1e-6 })
        #expect(meanColourRatio(lit: day, reference: day, width: 2, area: PixelRect(left: 0, top: 0, right: 0, bottom: 0)) == [1, 1, 1])
        #expect(meanColourRatio(lit: day, reference: [], width: 2, area: PixelRect(left: 0, top: 0, right: 1, bottom: 1)) == nil)
    }
}

@Suite("Wall frame assets")
struct WallFrameAssetTests {
    /// The tracked quads, from the Android kiosk (the source of truth).
    private var quadsFile: URL {
        URL(fileURLWithPath: #filePath)
            .deletingLastPathComponent()
            .appendingPathComponent("../../../../../kiosk/src/main/assets/ano_wall_frame_quads.csv")
            .standardizedFileURL
    }

    @Test("the hang clips are tracked frame by frame and end on the hung picture")
    func tracked() throws {
        guard let text = try? String(contentsOf: quadsFile, encoding: .utf8) else { return }
        let table = try parsePhotoQuads(text)
        for clip in ["ano_r09b_to_r18c", "ano_r18c_to_r19", "ano_r19_to_r18c", "ano_r18c_to_r09b", "ano_r19_to_r20", "ano_r20_hold", "ano_r20_to_r19"] {
            #expect(table.frameCount(clip) == 121, "\(clip)")
        }
        #expect((0..<121).allSatisfy { table.frame("ano_r18c_to_r19", $0)?.keyed == true })
        let hung = hungPhotoQuad(table, hangClip: "ano_r18c_to_r19")
        let hole = PlateMapping.toClip(Motion2WallFrame.plateHole)
        #expect(abs(hole.left - hung.left) <= 1.5 && abs(hole.top - hung.top) <= 1.5)
        #expect(abs(hole.right - hung.right) <= 2.5 && abs(hole.bottom - hung.bottom) <= 2.5)
        #expect(hungPhotoQuad(table, hangClip: "missing") == hole)
    }

    private static let carryOut = "ano_r18c_to_r09b"

    /// The frames of each frame clip where the front of the frame shows its grey picture
    /// (measured on the clips, 2026-11-29: flat grey of 85 to 150 with a channel spread of at
    /// most 16, in pieces of 150 px or more): the photo must be on every one of them, and on
    /// no other frame. The carry-out's front turns away from the light from frame 56 and is
    /// edge on from 64; from 74 to 103 its back board shows (`backFrames`). The carry-in's
    /// frame is edge on up to 47 (a sliver of 2 to 4 px at its edge from 38 to 45, untracked)
    /// and turns its front to the room at 48.
    private static let frontFrames: [String: ClosedRange<Int>] = [
        "ano_r09b_to_r18c": 48...120,
        "ano_r18c_to_r19": 0...120,
        "ano_r19_to_r18c": 0...120,
        carryOut: 0...63,
        "ano_r19_to_r20": 0...120,
        "ano_r20_hold": 0...120,
        "ano_r20_to_r19": 0...120,
    ]

    /// The carry-out's frames where its back board shows (and the tracker follows it).
    private static let backFrames = 74...103

    @Test("the photo is on the front of the frame wherever its grey shows, and never on its back")
    func frontNotBack() throws {
        guard let text = try? String(contentsOf: quadsFile, encoding: .utf8) else { return }
        let tracked = try parsePhotoQuads(text)
        let picture = Motion2WallFrame.pictureQuads(tracked)
        #expect(Set(Self.frontFrames.keys) == tracked.clipNames)
        for (clip, front) in Self.frontFrames {
            #expect(picture.frameCount(clip) == 121, "\(clip)")
            for index in 0..<121 {
                let placement = placementAt(picture, ClipFrame(clip, index))
                if front.contains(index) {
                    #expect(placement?.keyed == true && placement?.alpha == 1, "\(clip) \(index)")
                } else {
                    #expect(placement == nil, "\(clip) \(index)")
                }
            }
        }
        let grey = Motion2WallFrame.pictureGrey
        let tolerance = Motion2WallFrame.pictureKeyTolerance
        // The tracker follows the back board as if it were the picture, keyed on its own grey.
        for index in Self.backFrames {
            let back = tracked.frame(Self.carryOut, index)
            #expect(back?.keyed == true && back?.keyIsNear(grey, tolerance: tolerance) == false, "\(index)")
        }
        // The front turning away is as dark and warm as the back board: only its run tells them apart.
        for index in 56...63 {
            #expect(tracked.frame(Self.carryOut, index)?.keyIsNear(grey, tolerance: tolerance) == false, "\(index)")
        }
        // Its last strip (62-63, x 328 to 337) is cut in three by her hands, from y 722 to 1129;
        // the quad holds all of it (within the 2 px the composite grows it by).
        for index in 62...63 {
            let strip = try #require(picture.frame(Self.carryOut, index)).quad.bounds()
            #expect(strip.top <= 724 && strip.bottom >= 1127 && strip.left <= 330 && strip.right >= 335, "\(index) \(strip)")
        }
        #expect(hungPhotoQuad(picture, hangClip: "ano_r18c_to_r19") == hungPhotoQuad(tracked, hangClip: "ano_r18c_to_r19"))
    }

    @Test("the frame's picture never dissolves, so the photo shows wherever the grey is")
    func neverDissolves() throws {
        guard let text = try? String(contentsOf: quadsFile, encoding: .utf8) else { return }
        let table = try parsePhotoQuads(text)
        for clip in table.clipNames {
            for index in 0..<table.frameCount(clip) where table.frame(clip, index) != nil {
                #expect(table.frame(clip, index)?.keyed == true, "\(clip) \(index)")
                #expect(table.fadeAt(clip, index) == 1, "\(clip) \(index)")
            }
        }
    }
}
