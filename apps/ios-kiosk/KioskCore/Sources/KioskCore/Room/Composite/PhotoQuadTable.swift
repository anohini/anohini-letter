import Foundation

/// The photo fades in (and out) over this many frames where a print dissolves in (out) mid-clip.
public let fadeFrames = 8

/// The grey picture area in one frame (port of Android's `QuadFrame`). `keyRgb` is its
/// colour (0xRRGGBB, the median of the grey). When `keyed` is false the print is dissolving
/// in or out and its picture is not grey yet: draw by the quad alone, without the key.
/// `edgeCut`: the picture is cut by the edge of the video (its cut side is extrapolated).
public struct QuadFrame: Equatable, Sendable {
    public let quad: ClipQuad
    public let confidence: Float
    public let keyRgb: UInt32
    public let keyed: Bool
    public let edgeCut: Bool

    /// True when `keyRgb` is within `tolerance` (0...255) of `grey` (0xRRGGBB) on every channel.
    public func keyIsNear(_ grey: UInt32, tolerance: Int) -> Bool {
        [16, 8, 0].allSatisfy { shift in
            abs(Int((keyRgb >> UInt32(shift)) & 0xFF) - Int((grey >> UInt32(shift)) & 0xFF)) <= tolerance
        }
    }
}

/// Per-clip, per-frame picture quads, as tracked offline by
/// apps/kiosk/scripts/track-photo-quads.py (port of Android's `PhotoQuadTable`). A nil
/// frame has no picture area in view.
public struct PhotoQuadTable: Sendable {
    private let clips: [String: [QuadFrame?]]

    public init(_ clips: [String: [QuadFrame?]]) {
        self.clips = clips
    }

    public func frameCount(_ clip: String) -> Int { clips[clip]?.count ?? 0 }

    /// The clips that have tracked quads.
    public var clipNames: Set<String> { Set(clips.keys) }

    public func frame(_ clip: String, _ index: Int) -> QuadFrame? {
        guard let frames = clips[clip], frames.indices.contains(index) else { return nil }
        return frames[index]
    }

    /// How much of the photo shows in frame `index` of `clip`: 0 without a quad, rising over
    /// `fadeFrames` frames where a run of quads starts mid-clip with the print dissolving in
    /// (unkeyed frames), falling over the last `fadeFrames` where it ends mid-clip dissolving
    /// out, 1 otherwise. A run touching the clip's start or end, one starting (ending) at the
    /// edge of the video, and one starting (ending) keyed does not fade.
    public func fadeAt(_ clip: String, _ index: Int) -> Float {
        guard let frames = clips[clip], frames.indices.contains(index), frames[index] != nil else { return 0 }
        var start = index
        while start > 0 && frames[start - 1] != nil { start -= 1 }
        var end = index
        while end < frames.count - 1 && frames[end + 1] != nil { end += 1 }
        let fadeIn: Float = start == 0 || !dissolves(frames[start]) ? 1 : Float(index - start + 1) / Float(fadeFrames)
        let fadeOut: Float = end == frames.count - 1 || !dissolves(frames[end]) ? 1 : Float(end - index + 1) / Float(fadeFrames)
        return min(fadeIn, fadeOut, 1)
    }

    /// The same table without the runs of quads (consecutive frames with one) that never show
    /// the picture's `grey`: where every quad of a run is keyed on another grey (more than
    /// `tolerance` off on a channel), the tracker followed some other flat grey (the back
    /// board of the wall frame as she carries it out), and the composite, keyed on that
    /// colour, would draw the photo on it. A run that shows `grey` anywhere is the picture and
    /// stays whole, also where its grey darkens and warms as it turns away from the light (as
    /// far off as the back board), so the photo stays on the front to its last frame. Unkeyed
    /// quads (a print dissolving, not grey yet) count as the picture. Runs touching a clip's
    /// start or end are judged on this clip's frames alone.
    public func keepingPicture(grey: UInt32, tolerance: Int) -> PhotoQuadTable {
        PhotoQuadTable(clips.mapValues { keepingRunsShowing($0, grey: grey, tolerance: tolerance) })
    }

    /// True for the dissolving print at a run's end: unkeyed and not cut by the edge of the video.
    private func dissolves(_ frame: QuadFrame?) -> Bool {
        guard let frame else { return false }
        return !frame.keyed && !frame.edgeCut
    }
}

/// `frames` without the runs of quads none of which shows `grey` (see `PhotoQuadTable.keepingPicture`).
private func keepingRunsShowing(_ frames: [QuadFrame?], grey: UInt32, tolerance: Int) -> [QuadFrame?] {
    let elsewhere = Set(
        quadRuns(frames)
            .filter { run in !run.contains { frames[$0]?.showsPicture(grey, tolerance: tolerance) == true } }
            .flatMap { $0 }
    )
    return frames.indices.map { elsewhere.contains($0) ? nil : frames[$0] }
}

/// The index ranges of the runs of consecutive frames with a quad.
private func quadRuns(_ frames: [QuadFrame?]) -> [Range<Int>] {
    frames.indices
        .filter { frames[$0] != nil && ($0 == 0 || frames[$0 - 1] == nil) }
        .map { start in start..<(frames[start...].firstIndex { $0 == nil } ?? frames.count) }
}

private extension QuadFrame {
    /// True when this quad is the picture: keyed on `grey` (within `tolerance`), or a print dissolving (unkeyed).
    func showsPicture(_ grey: UInt32, tolerance: Int) -> Bool {
        !keyed || keyIsNear(grey, tolerance: tolerance)
    }
}

/// A malformed photo-quads table (with the line number).
public struct PhotoQuadsError: Error, Equatable, CustomStringConvertible {
    public let description: String
}

private let quadsHeader = "clip,frame,confidence,x0,y0,x1,y1,x2,y2,x3,y3,keyR,keyG,keyB,keyed,edge"
private let quadsColumns = 16

/// Parses the CSV written by track-photo-quads.py. Lines starting with `#` are comments.
/// Frames of a clip must be listed in order from 0. Throws `PhotoQuadsError` (with the line
/// number) on anything malformed.
public func parsePhotoQuads(_ text: String) throws -> PhotoQuadTable {
    let lines = text.split(separator: "\n", omittingEmptySubsequences: false).enumerated().filter { _, line in
        let trimmed = line.trimmingCharacters(in: .whitespaces)
        return !trimmed.isEmpty && !trimmed.hasPrefix("#")
    }
    guard let first = lines.first, first.element.trimmingCharacters(in: .whitespacesAndNewlines) == quadsHeader else {
        throw PhotoQuadsError(description: "Photo quads: missing header '\(quadsHeader)'")
    }
    var clips: [String: [QuadFrame?]] = [:]
    for (lineIndex, line) in lines.dropFirst() {
        let lineNumber = lineIndex + 1
        let fields = line.split(separator: ",", omittingEmptySubsequences: false).map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }
        guard fields.count == quadsColumns else {
            throw PhotoQuadsError(description: "Photo quads line \(lineNumber): expected \(quadsColumns) columns, got \(fields.count)")
        }
        let clip = fields[0]
        let known = clips[clip] ?? []
        guard !clip.isEmpty, Int(fields[1]) == known.count else {
            throw PhotoQuadsError(description: "Photo quads line \(lineNumber): frame \(fields[1]) of '\(clip)' out of order")
        }
        clips[clip] = known + [try parseQuadFrame(fields, lineNumber)]
    }
    return PhotoQuadTable(clips)
}

private func parseQuadFrame(_ fields: [String], _ lineNumber: Int) throws -> QuadFrame? {
    if fields[3].isEmpty { return nil }
    func number(_ index: Int) throws -> Double {
        guard let value = Double(fields[index]), value.isFinite else {
            throw PhotoQuadsError(description: "Photo quads line \(lineNumber): column \(index + 1) is not a number")
        }
        return value
    }
    func channel(_ index: Int) throws -> UInt32 {
        guard let value = Int(fields[index]), (0...255).contains(value) else {
            throw PhotoQuadsError(description: "Photo quads line \(lineNumber): column \(index + 1) is not a colour channel")
        }
        return UInt32(value)
    }
    func flag(_ index: Int, _ name: String) throws -> Bool {
        switch fields[index] {
        case "1": return true
        case "0": return false
        default: throw PhotoQuadsError(description: "Photo quads line \(lineNumber): \(name) must be 0 or 1")
        }
    }
    let confidence = Float(try number(2))
    guard (0...1).contains(confidence) else {
        throw PhotoQuadsError(description: "Photo quads line \(lineNumber): confidence out of range")
    }
    let corners = try (0..<4).map { ClipPoint(try number(3 + $0 * 2), try number(4 + $0 * 2)) }
    let key = (try channel(11) << 16) | (try channel(12) << 8) | (try channel(13))
    return QuadFrame(
        quad: ClipQuad(topLeft: corners[0], topRight: corners[1], bottomRight: corners[2], bottomLeft: corners[3]),
        confidence: confidence,
        keyRgb: key,
        keyed: try flag(14, "keyed"),
        edgeCut: try flag(15, "edge")
    )
}
