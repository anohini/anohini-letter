import Testing
@testable import KioskCore

/// The analyzer samples a frame this often.
private let step: Int64 = 250
/// Lights off, a lit room (the Pixel, 2026-11-28), and a value between the thresholds.
private let dark: Float = 8
private let bright: Float = 150
private let mid: Float = (darkLuma + brightLuma) / 2
/// The smoothed luma has followed a step change by then (three time constants).
private let settle: Int64 = 3 * lightSmoothingMillis
/// A caption in flight: the analyzer skips frames for this long.
private let captionPause: Int64 = 8_000

extension RoomLightState {
    /// Feeds `luma` every `step` from `from` to `to` (both included).
    func feed(_ luma: Float, from: Int64, to: Int64, config: RoomLightConfig = .standard) -> RoomLightState {
        stride(from: from, through: to, by: Int(step)).reduce(self) { state, now in
            nextRoomLight(state, meanLuma: luma, nowMillis: now, config: config)
        }
    }
}

/// A state already decided `light`, its last sample at `at` (no smoothed luma yet).
private func settled(_ light: RoomLight, at: Int64 = 0) -> RoomLightState {
    RoomLightState(light: light, lastSampleAtMillis: at)
}

@Suite("RoomLight")
struct RoomLightTests {

    @Test("the room turns dark, and light again, after 20 s each (owner, 2026-11-28)")
    func holds() {
        #expect(darkHoldMillis == 20_000 && brightHoldMillis == 20_000)
    }

    // Smoothing

    @Test("the first sample is taken as it is")
    func firstSample() {
        #expect(smoothLuma(previous: nil, meanLuma: bright, elapsedMillis: 0, smoothingMillis: 2_000) == bright)
        #expect(nextRoomLight(RoomLightState(), meanLuma: bright, nowMillis: 0).smoothedLuma == bright)
    }

    @Test("the average moves by 1 - exp(-dt / tau) toward the sample")
    func average() {
        #expect(abs(smoothLuma(previous: 100, meanLuma: 0, elapsedMillis: 2_000, smoothingMillis: 2_000) - 36.787945) < 0.001)
        #expect(abs(smoothLuma(previous: 90, meanLuma: 8, elapsedMillis: 250, smoothingMillis: 2_000) - (90 - 82 * 0.117503)) < 0.001)
        #expect(smoothLuma(previous: 50, meanLuma: 50, elapsedMillis: 250, smoothingMillis: 2_000) == 50)
    }

    @Test("the real time between samples is used; after a long pause it jumps")
    func realTime() {
        let fourFrames = (1...4).reduce(Float(90)) { luma, _ in smoothLuma(previous: luma, meanLuma: 8, elapsedMillis: 250, smoothingMillis: 2_000) }
        #expect(abs(smoothLuma(previous: 90, meanLuma: 8, elapsedMillis: 1_000, smoothingMillis: 2_000) - fourFrames) < 0.001)
        #expect(abs(smoothLuma(previous: 90, meanLuma: 8, elapsedMillis: 60_000, smoothingMillis: 2_000) - 8) < 0.001)
        #expect(smoothLuma(previous: 90, meanLuma: 8, elapsedMillis: 0, smoothingMillis: 2_000) == 90)
        #expect(smoothLuma(previous: 90, meanLuma: 8, elapsedMillis: 250, smoothingMillis: 0) == 8)
    }

    // Warm-up

    @Test("unknown before the first decision; dark, bright or mid decided after the warm-up")
    func warmUp() {
        #expect(RoomLightState().feed(dark, from: 0, to: lightWarmupMillis - step).light == nil)
        let darkStart = RoomLightState().feed(dark, from: 0, to: lightWarmupMillis)
        #expect(darkStart.light == .dark)
        #expect(darkStart.pendingMillis == nil)
        #expect(RoomLightState().feed(bright, from: 0, to: lightWarmupMillis).light == .bright)
        #expect(RoomLightState().feed(mid, from: 0, to: lightWarmupMillis).light == .bright)
    }

    @Test("one bright frame during a dark warm-up keeps it dark; the smoothed luma at the end decides")
    func warmUpSmoothing() {
        let blip = RoomLightState().feed(dark, from: 0, to: 4_000).feed(bright, from: 4_250, to: 4_250).feed(dark, from: 4_500, to: lightWarmupMillis)
        #expect(blip.light == .dark)
        let half = lightWarmupMillis / 2
        #expect(RoomLightState().feed(bright, from: 0, to: half).feed(dark, from: half + step, to: lightWarmupMillis).light == .dark)
        #expect(RoomLightState().feed(dark, from: 0, to: half).feed(bright, from: half + step, to: lightWarmupMillis).light == .bright)
    }

    @Test("a pause in the warm-up pauses it, counting one sample step at most")
    func warmUpPause() {
        let pausedAt: Int64 = 4_000
        let resumedAt = pausedAt + captionPause
        let decidedAt = resumedAt + lightWarmupMillis - pausedAt - maxLightSampleStepMillis
        let almost = RoomLightState().feed(dark, from: 0, to: pausedAt).feed(dark, from: resumedAt, to: decidedAt - step)
        #expect(almost.light == nil)
        #expect(almost.feed(dark, from: decidedAt, to: decidedAt).light == .dark)
    }

    // Holds

    @Test("dark for the dark hold turns a bright room dark, and back")
    func switches() {
        let toDark = settled(.bright).feed(dark, from: step, to: darkHoldMillis)
        #expect(toDark.light == .bright)
        #expect(toDark.feed(dark, from: darkHoldMillis + step, to: darkHoldMillis + step).light == .dark)
        let toBright = settled(.dark).feed(bright, from: step, to: brightHoldMillis)
        #expect(toBright.light == .dark)
        #expect(toBright.feed(bright, from: brightHoldMillis + step, to: brightHoldMillis + step).light == .bright)
    }

    @Test("dark shorter than the hold keeps the room bright, and the light back cancels it")
    func shortDark() {
        let darkUntil = darkHoldMillis / 2
        let brightUntil = darkUntil + lightSmoothingMillis
        let state = settled(.bright).feed(dark, from: step, to: darkUntil).feed(bright, from: darkUntil + step, to: brightUntil)
        #expect(state.light == .bright)
        #expect(state.pendingMillis == nil)
        #expect(state.feed(dark, from: brightUntil + step, to: brightUntil + darkHoldMillis).light == .bright)
    }

    @Test("a 1 s dark dip does not break the bright hold; 5 s does")
    func dips() {
        let dipFrom = brightHoldMillis / 2
        let shortDipUntil = dipFrom + 1_000 - step
        let short = settled(.dark).feed(bright, from: step, to: dipFrom - step).feed(dark, from: dipFrom, to: shortDipUntil).feed(bright, from: shortDipUntil + step, to: brightHoldMillis)
        #expect(short.light == .dark)
        #expect(short.feed(bright, from: brightHoldMillis + step, to: brightHoldMillis + step).light == .bright)

        let longDipUntil = dipFrom + 5_000 - step
        let long = settled(.dark).feed(bright, from: step, to: dipFrom - step).feed(dark, from: dipFrom, to: longDipUntil)
        #expect(long.light == .dark && long.pendingMillis == nil)
        let atOldEnd = long.feed(bright, from: longDipUntil + step, to: brightHoldMillis + step)
        #expect(atOldEnd.light == .dark)
        #expect(atOldEnd.feed(bright, from: brightHoldMillis + 2 * step, to: longDipUntil + brightHoldMillis + settle).light == .bright)
    }

    @Test("values between the thresholds keep the state and cancel a pending switch")
    func between() {
        let midFrom = darkHoldMillis / 2
        let midUntil = midFrom + settle
        let brightRoom = settled(.bright).feed(dark, from: step, to: midFrom - step).feed(mid, from: midFrom, to: midUntil)
        #expect(brightRoom.light == .bright && brightRoom.pendingMillis == nil)
        #expect(brightRoom.feed(dark, from: midUntil + step, to: midUntil + darkHoldMillis).light == .bright)
        let darkRoom = settled(.dark).feed(mid, from: step, to: 10 * brightHoldMillis)
        #expect(darkRoom.light == .dark && darkRoom.pendingMillis == nil)
    }

    @Test("hysteresis in both directions")
    func hysteresis() {
        let long = 10 * brightHoldMillis
        #expect(settled(.dark).feed(brightLuma, from: step, to: long).light == .dark)
        #expect(settled(.dark).feed(brightLuma + 1, from: step, to: long).light == .bright)
        #expect(settled(.bright).feed(darkLuma, from: step, to: long).light == .bright)
        #expect(settled(.bright).feed(darkLuma - 1, from: step, to: long).light == .dark)
    }

    // Pauses

    @Test("a caption pause in the bright hold pauses it")
    func captionPauseInHold() {
        let pausedAt = brightHoldMillis / 2
        let resumedAt = pausedAt + captionPause
        let observed = pausedAt - step + maxLightSampleStepMillis
        let switchAt = resumedAt + brightHoldMillis - observed
        let almost = settled(.dark).feed(bright, from: step, to: pausedAt).feed(bright, from: resumedAt, to: switchAt - step)
        #expect(almost.light == .dark)
        #expect(almost.pendingMillis == brightHoldMillis - step)
        #expect(almost.feed(bright, from: switchAt, to: switchAt).light == .bright)
    }

    @Test("a long pause neither counts nor resets the dark hold; a changed light cancels it")
    func longPause() {
        let pausedAt = darkHoldMillis / 2
        let resumed = settled(.bright).feed(dark, from: step, to: pausedAt).feed(dark, from: pausedAt + 300_000, to: pausedAt + 300_000)
        #expect(resumed.light == .bright)
        #expect(resumed.pendingMillis == pausedAt - step + maxLightSampleStepMillis)
        let cancelled = settled(.bright).feed(dark, from: step, to: pausedAt).feed(bright, from: pausedAt + captionPause, to: pausedAt + captionPause)
        #expect(cancelled.light == .bright && cancelled.pendingMillis == nil)
    }

    @Test("a whole night: dark, then the morning light")
    func wholeNight() {
        let evening = lightWarmupMillis + 50_000
        let dawn = evening + step + darkHoldMillis + settle
        let night = RoomLightState().feed(bright, from: 0, to: evening).feed(dark, from: evening + step, to: dawn)
        #expect(night.light == .dark)
        #expect(night.feed(bright, from: dawn + step, to: dawn + brightHoldMillis + settle).light == .bright)
    }

    @Test("the pending switch and its remaining observed time")
    func pending() {
        #expect(pendingRoomLight(RoomLightState()) == nil)
        #expect(pendingRoomLight(RoomLightState().feed(dark, from: 0, to: 4_000)) == nil)
        #expect(pendingRoomLight(settled(.bright)) == nil)
        let darkRoom = settled(.dark).feed(bright, from: step, to: 12_000 + step)
        #expect(pendingRoomLight(darkRoom) == PendingRoomLight(light: .bright, remainingMillis: brightHoldMillis - 12_000))
    }

    @Test("the config is used; invalid configs are rejected")
    func config() throws {
        let config = try #require(RoomLightConfig(darkLuma: 100, brightLuma: 200, darkHoldMillis: 0))
        #expect(nextRoomLight(settled(.bright), meanLuma: 90, nowMillis: step, config: config).light == .dark)
        #expect(RoomLightConfig(darkLuma: 50, brightLuma: 40) == nil)
        #expect(RoomLightConfig(smoothingMillis: -1) == nil)
        #expect(RoomLightConfig(maxSampleStepMillis: 0) == nil)
        #expect(RoomLightConfig() == RoomLightConfig.standard)
    }
}

@Suite("Room light log and monitor")
struct RoomLightMonitorTests {

    @Test("calibration text with and without a pending switch")
    func calibration() {
        let settledBright = RoomLightState(light: .bright, smoothedLuma: 90)
        #expect(calibrationText(meanLuma: 90, state: settledBright, range: .of(90)) == "mean luma 90.0 (smoothed 90.0, min 90.0, max 90.0), bright")
        #expect(calibrationText(meanLuma: 30, state: RoomLightState(), range: .of(30)) == "mean luma 30.0 (smoothed 30.0, min 30.0, max 30.0), unknown")
        let pendingDark = RoomLightState(light: .bright, pendingMillis: 11_500, smoothedLuma: 12)
        #expect(calibrationText(meanLuma: 12, state: pendingDark, range: LumaRange(min: 12, max: 140.3)) == "mean luma 12.0 (smoothed 12.0, min 12.0, max 140.3), bright, dark in 9 s")
        #expect(LumaRange.of(50).including(12).including(140.3) == LumaRange(min: 12, max: 140.3))
    }

    @Test("unknown until the warm-up, then dark; each change logged; reading refreshed once a second")
    func monitor() {
        let clock = ManualClock()
        let logs = TierLog()
        let updates = TierLog()
        let monitor = RoomLightMonitor(clock: { clock.now }, log: { logs.record($0) }, onUpdate: { updates.record("\($0.isDark.map(String.init) ?? "nil") \($0.reading.debugText)") })
        #expect(monitor.isDark == nil)
        #expect(monitor.reading == RoomLightReading())
        monitor.onLuma(37.4)
        #expect(monitor.reading == RoomLightReading(meanLuma: 37, light: nil))
        clock.advance(by: 250)
        monitor.onLuma(50)
        #expect(monitor.reading.meanLuma == 37)
        while clock.now < lightWarmupMillis + 1_000 {
            clock.advance(by: 250)
            monitor.onLuma(5)
        }
        #expect(monitor.isDark == true)
        #expect(logs.names.contains { $0.hasPrefix("now dark (mean luma 5.0)") })
        #expect(logs.names.first == "mean luma 37.4 (smoothed 37.4, min 37.4, max 37.4), unknown")
        #expect(updates.names.contains("true light 5 (dark)"))
    }

    @Test("no samples, no signal")
    func noSamples() {
        let logs = TierLog()
        let monitor = RoomLightMonitor(clock: { 0 }, log: { logs.record($0) })
        #expect(monitor.isDark == nil)
        #expect(logs.names.isEmpty)
    }

    @Test("the debug text")
    func debugText() {
        #expect(RoomLightReading().debugText == "light -")
        #expect(RoomLightReading(meanLuma: 30).debugText == "light 30 (warming up)")
        #expect(RoomLightReading(meanLuma: 137, light: .bright).debugText == "light 137 (bright)")
        #expect(RoomLightReading(meanLuma: 8, light: .dark).debugText == "light 8 (dark)")
    }
}
