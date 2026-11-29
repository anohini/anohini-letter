import Testing
@testable import KioskCore

private func luma(_ width: Int = 40, _ height: Int = 30, _ value: (Int) -> Int) -> LumaFrame {
    guard let frame = LumaFrame(width: width, height: height, pixels: (0..<(width * height)).map { UInt8(clamping: value($0)) }) else {
        preconditionFailure("bad test frame")
    }
    return frame
}

private func uniform(_ value: Int) -> LumaFrame { luma { _ in value } }

@Suite("downsampleLuma")
struct LumaExtractionTests {

    /// A Y plane where each pixel value is row * 10 + column, with row padding.
    private func plane(width: Int, height: Int, rowStride: Int, pixelStride: Int = 1) -> [UInt8] {
        var bytes = [UInt8](repeating: 0x7F, count: rowStride * height)
        for y in 0..<height {
            for x in 0..<width { bytes[y * rowStride + x * pixelStride] = UInt8(y * 10 + x) }
        }
        return bytes
    }

    private func sample(_ bytes: [UInt8], _ width: Int, _ height: Int, rowStride: Int, pixelStride: Int = 1, step: Int) -> LumaFrame? {
        bytes.withUnsafeBytes { downsampleLuma(plane: $0, width: width, height: height, rowStride: rowStride, pixelStride: pixelStride, step: step) }
    }

    @Test("step 1 copies the plane and skips row padding")
    func stepOne() throws {
        let frame = try #require(sample(plane(width: 3, height: 2, rowStride: 8), 3, 2, rowStride: 8, step: 1))
        #expect(frame.width == 3 && frame.height == 2)
        #expect(frame.pixels == [0, 1, 2, 10, 11, 12])
    }

    @Test("step 2 samples every other pixel and row")
    func stepTwo() throws {
        let frame = try #require(sample(plane(width: 4, height: 4, rowStride: 6), 4, 4, rowStride: 6, step: 2))
        #expect(frame.pixels == [0, 2, 20, 22])
    }

    @Test("pixel stride is honoured")
    func pixelStride() throws {
        let frame = try #require(sample(plane(width: 2, height: 2, rowStride: 4, pixelStride: 2), 2, 2, rowStride: 4, pixelStride: 2, step: 1))
        #expect(frame.pixels == [0, 1, 10, 11])
    }

    @Test("a plane too small for its size is rejected, not read past")
    func tooSmall() {
        #expect(sample([1, 2, 3], 4, 4, rowStride: 4, step: 1) == nil)
        #expect(sample([1, 2, 3, 4], 2, 2, rowStride: 2, step: 0) == nil)
    }

    @Test("step is chosen to reach the target width")
    func steps() {
        #expect(lumaStep(width: 640, targetWidth: 80) == 8)
        #expect(lumaStep(width: 480) == 6)
        #expect(lumaStep(width: 40, targetWidth: 80) == 1)
    }

    @Test("mean luma reads every pixel as unsigned")
    func meanLuma() {
        #expect(uniform(0).meanLuma == 0)
        #expect(uniform(255).meanLuma == 255)
        #expect(LumaFrame(width: 4, height: 1, pixels: [0, 255, 100, 45])?.meanLuma == 100)
        #expect(LumaFrame(width: 2, height: 2, pixels: [10, 20, 200, 250])?.meanLuma == 120)
    }

    @Test("an empty or mismatched frame is rejected")
    func invalidFrames() {
        #expect(LumaFrame(width: 0, height: 1, pixels: []) == nil)
        #expect(LumaFrame(width: 2, height: 2, pixels: [1, 2, 3]) == nil)
    }
}

@Suite("MotionDetector")
struct MotionDetectorTests {
    private let detector = MotionDetector()

    @Test("first frame never reports motion; a static frame neither")
    func staticFrames() {
        let first = detector.evaluate(state: MotionState(), frame: uniform(100), nowMillis: 0)
        #expect(!first.motion)
        #expect(!detector.evaluate(state: first.state, frame: uniform(100), nowMillis: 500).motion)
    }

    @Test("a large change reports motion")
    func largeChange() {
        let first = detector.evaluate(state: MotionState(), frame: uniform(60), nowMillis: 0)
        let moved = luma { $0 % 40 < 20 ? 200 : 60 }
        #expect(detector.evaluate(state: first.state, frame: moved, nowMillis: 500).motion)
    }

    @Test("sensor noise and a few specks report no motion")
    func noise() {
        let first = detector.evaluate(state: MotionState(), frame: uniform(100), nowMillis: 0)
        #expect(!detector.evaluate(state: first.state, frame: luma { 100 + ($0 % 7) - 3 }, nowMillis: 500).motion)
        #expect(!detector.evaluate(state: first.state, frame: luma { $0 < 5 ? 255 : 100 }, nowMillis: 500).motion)
    }

    @Test("luma is treated as unsigned")
    func unsigned() {
        let first = detector.evaluate(state: MotionState(), frame: uniform(127), nowMillis: 0)
        #expect(!detector.evaluate(state: first.state, frame: uniform(128), nowMillis: 500).motion)
    }

    @Test("one movement inside the cooldown is one event; after it a new one")
    func cooldown() {
        let s1 = detector.evaluate(state: MotionState(), frame: uniform(60), nowMillis: 0)
        let s2 = detector.evaluate(state: s1.state, frame: uniform(200), nowMillis: 500)
        let inside = detector.evaluate(state: s2.state, frame: uniform(60), nowMillis: 1_000)
        let after = detector.evaluate(state: s2.state, frame: uniform(60), nowMillis: 3_500)
        #expect(s2.motion)
        #expect(!inside.motion)
        #expect(after.motion)
    }

    @Test("a frame size change resets the reference without motion")
    func sizeChange() {
        let s1 = detector.evaluate(state: MotionState(), frame: uniform(60), nowMillis: 0)
        let s2 = detector.evaluate(state: s1.state, frame: luma(20, 15) { _ in 200 }, nowMillis: 500)
        #expect(!s2.motion)
        #expect(s2.state.lastMotionAtMillis == nil)
    }
}

@Suite("MotionActivity")
struct MotionActivityTests {

    @Test("starts empty; the first observed frame marks the start; motion records the latest time")
    func timeline() {
        let clock = ManualClock(100)
        let activity = MotionActivity(wallClock: { clock.now })
        #expect(activity.snapshot() == MotionSnapshot(observingSinceMillis: nil, lastMotionAtMillis: nil))
        activity.onFrameObserved()
        clock.advance(by: 50)
        activity.onFrameObserved()
        #expect(activity.snapshot().observingSinceMillis == 100)
        activity.onMotion()
        clock.advance(by: 10)
        activity.onMotion()
        #expect(activity.snapshot() == MotionSnapshot(observingSinceMillis: 100, lastMotionAtMillis: 160))
    }

    @Test("motion also counts as observing")
    func motionObserves() {
        let activity = MotionActivity(wallClock: { 7 })
        activity.onMotion()
        #expect(activity.snapshot() == MotionSnapshot(observingSinceMillis: 7, lastMotionAtMillis: 7))
    }
}
