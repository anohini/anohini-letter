import CoreGraphics
import Foundation
import KioskCore
import os

/// The app half of Android's `MotionAnalyzer`: runs `FrameTriage` on each frame, and for an
/// admitted frame makes the upright image and hands it to `onFrame` with the reason. The
/// gate stays in flight until the caption pipeline finishes it; a frame that cannot be
/// converted finishes the gate at once.
///
/// A pending one-shot request (`nextFrame()`, e.g. the debug probe) is served first,
/// outside the gate. `@unchecked Sendable`: `handle` is only called on the feed's serial
/// queue; the request slot is locked.
final class FrameAnalyzer: @unchecked Sendable {
    private let triage: FrameTriage
    private let gate: CaptureGate
    private let clock: @Sendable () -> Int64
    private let onFrame: @Sendable (CGImage, CaptureReason) -> Void
    private let pending = OSAllocatedUnfairLock<CheckedContinuation<CGImage?, Never>?>(initialState: nil)

    init(
        gate: CaptureGate,
        observers: FrameObservers,
        clock: @escaping @Sendable () -> Int64,
        onFrame: @escaping @Sendable (CGImage, CaptureReason) -> Void
    ) {
        self.triage = FrameTriage(gate: gate, observers: observers)
        self.gate = gate
        self.clock = clock
        self.onFrame = onFrame
    }

    /// Called by the feed for every frame, on its serial queue.
    func handle(_ frame: some AnalyzableFrame) {
        if let request = pending.withLock({ slot in defer { slot = nil }; return slot }) {
            request.resume(returning: try? frame.uprightImage())
            return
        }
        guard case .caption(let reason) = triage.handle(nowMillis: clock(), luma: { frame.luma() }) else { return }
        do {
            onFrame(try frame.uprightImage(), reason)
        } catch {
            KioskLog.camera.warning("Could not convert the camera frame: \(describeError(error))")
            gate.finish()
        }
    }

    /// The next frame, outside the caption pipeline; nil if it could not be converted or
    /// another request replaced this one. Waits for the feed: call only while it runs.
    func nextFrame() async -> CGImage? {
        await withCheckedContinuation { continuation in
            let replaced = pending.withLock { slot in defer { slot = continuation }; return slot }
            replaced?.resume(returning: nil)
        }
    }

    /// The next frame as `nextFrame()`, or nil when none came within `timeoutMillis` (the
    /// camera stopped or never started).
    func nextFrame(timeoutMillis: Int) async -> CGImage? {
        let timeout = Task { [weak self] in
            try? await Task.sleep(for: .milliseconds(timeoutMillis))
            guard !Task.isCancelled else { return }
            self?.cancelPendingFrame()
        }
        defer { timeout.cancel() }
        return await nextFrame()
    }

    /// Ends a waiting `nextFrame()` with nil.
    private func cancelPendingFrame() {
        pending.withLock { slot in defer { slot = nil }; return slot }?.resume(returning: nil)
    }
}
