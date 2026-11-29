import AVFoundation
import QuartzCore
import CoreVideo
import KioskCore

/// One decoded frame of a clip: frame `index` (from 0, at 24 fps) as a BGRA, Metal-compatible
/// pixel buffer. Immutable once decoded, so it may be handed from the decode queue to main.
struct ClipFrameBuffer: @unchecked Sendable {
    let index: Int
    let pixelBuffer: CVPixelBuffer
}

/// Decodes one clip ahead of the frame pump (the plan's "one `AVAssetReader` per clip on a
/// serial decode queue with a small ring"): frames go into a ring of `capacity` on its own
/// queue; the pump takes them on the main thread (`take`), which lets the queue decode the
/// next ones. `startIndex` > 0 starts at that frame (the reader seeks there).
///
/// Thread-safe: the ring and the flags are behind a lock; the reader lives on its queue.
final class ClipReader: @unchecked Sendable {
    let clip: AnoClip
    private let url: URL
    let startIndex: Int
    /// When it was opened (for the log: how long the first frame took).
    let openedAt = CACurrentMediaTime()
    private let capacity: Int
    private let queue: DispatchQueue
    private let lock = NSLock()

    // Behind `lock`.
    private var ring: [ClipFrameBuffer] = []
    private var finished = false
    private var failure: String?
    private var cancelled = false

    // On `queue` only.
    private var reader: AVAssetReader?
    private var output: AVAssetReaderTrackOutput?
    private var trackStart = CMTime.zero
    private var filling = false

    init(clip: AnoClip, url: URL, startIndex: Int = 0, capacity: Int = 6) {
        self.clip = clip
        self.url = url
        self.startIndex = max(0, min(startIndex, clip.frameCount - 1))
        self.capacity = capacity
        self.queue = DispatchQueue(label: "com.anohini.letter.kiosk.room.reader.\(clip.name)", qos: .userInteractive)
    }

    /// Opens the clip and starts decoding (asynchronously).
    func open() {
        let asset = AVURLAsset(url: url)
        Task.detached(priority: .userInitiated) { [self] in
            do {
                guard let track = try await asset.loadTracks(withMediaType: .video).first else {
                    return self.fail("no video track")
                }
                let range = try await track.load(.timeRange)
                let opened = OpenedTrack(track: track)
                self.queue.async { self.startReading(asset: asset, track: opened.track, start: range.start) }
            } catch {
                self.fail("could not open: \(error.localizedDescription)")
            }
        }
    }

    /// The next decoded frame, if one is ready (main thread); lets the queue decode on.
    func take() -> ClipFrameBuffer? {
        let frame: ClipFrameBuffer? = lock.withLock { ring.isEmpty ? nil : ring.removeFirst() }
        if frame != nil { queue.async { self.fill() } }
        return frame
    }

    /// The next decoded frame, left in the ring.
    var peek: ClipFrameBuffer? { lock.withLock { ring.first } }

    /// True once every frame has been decoded and taken.
    var isExhausted: Bool { lock.withLock { finished && ring.isEmpty } }

    /// Why the clip could not be read, if it could not.
    var failed: String? { lock.withLock { failure } }

    /// Stops decoding and drops the frames not taken.
    func cancel() {
        lock.withLock {
            cancelled = true
            ring = []
        }
        queue.async {
            self.reader?.cancelReading()
            self.reader = nil
            self.output = nil
        }
    }

    // MARK: - Decode queue

    private func startReading(asset: AVURLAsset, track: AVAssetTrack, start: CMTime) {
        guard !lock.withLock({ cancelled }) else { return }
        do {
            let reader = try AVAssetReader(asset: asset)
            let output = AVAssetReaderTrackOutput(track: track, outputSettings: [
                kCVPixelBufferPixelFormatTypeKey as String: kCVPixelFormatType_32BGRA,
                kCVPixelBufferMetalCompatibilityKey as String: true,
                kCVPixelBufferIOSurfacePropertiesKey as String: [String: Any](),
            ])
            output.alwaysCopiesSampleData = false
            guard reader.canAdd(output) else { return fail("cannot read the video track") }
            reader.add(output)
            if startIndex > 0 {
                // Half a frame early, so the frame itself is decoded; the one before it, which
                // the reader may return first (its time covers the start), is dropped in `fill`.
                let seconds = (Double(startIndex) - 0.5) / clipFrameRate
                reader.timeRange = CMTimeRange(start: start + CMTime(seconds: seconds, preferredTimescale: 24_000), duration: .positiveInfinity)
            }
            guard reader.startReading() else { return fail("could not start: \(reader.error?.localizedDescription ?? "unknown")") }
            self.reader = reader
            self.output = output
            self.trackStart = start
            fill()
        } catch {
            fail("could not read: \(error.localizedDescription)")
        }
    }

    private func fill() {
        guard !filling, let output else { return }
        filling = true
        defer { filling = false }
        while true {
            let room: Bool = lock.withLock { !cancelled && !finished && ring.count < capacity }
            guard room else { return }
            guard let sample = output.copyNextSampleBuffer() else {
                let error = reader?.status == .failed ? reader?.error?.localizedDescription : nil
                lock.withLock {
                    finished = true
                    if let error { failure = "decoding failed: \(error)" }
                }
                return
            }
            guard let pixelBuffer = CMSampleBufferGetImageBuffer(sample) else { continue }
            let time = CMSampleBufferGetPresentationTimeStamp(sample) - trackStart
            let index = Int((time.seconds * clipFrameRate).rounded())
            guard index >= startIndex else { continue }
            lock.withLock { ring.append(ClipFrameBuffer(index: index, pixelBuffer: pixelBuffer)) }
        }
    }

    private func fail(_ reason: String) {
        lock.withLock {
            failure = reason
            finished = true
        }
        RoomLog.pump.warning("Clip \(clip.name) \(reason)")
    }
}

/// A loaded track handed to the decode queue (AVAssetTrack is immutable once loaded).
private struct OpenedTrack: @unchecked Sendable {
    let track: AVAssetTrack
}
