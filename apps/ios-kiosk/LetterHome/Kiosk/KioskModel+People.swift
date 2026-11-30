@preconcurrency import AVFoundation
import CoreGraphics
import KioskCore

/// How long "Take photo" waits for the next camera frame (Android's `FRAME_TIMEOUT_MILLIS`).
private let personShotTimeoutMillis = 5_000

extension KioskModel {
    /// The production People controller: Firestore and Gemini, logged without names.
    static func makePeople() -> PeopleController {
        PeopleController(
            repository: FirestorePeopleRepository(),
            painter: GeminiPortraitPainter(),
            styleReference: bundledPortraitStyleReference,
            log: { message, error in
                if let error {
                    KioskLog.people.warning("\(message): \(describeError(error))")
                } else {
                    KioskLog.people.info(message)
                }
            }
        )
    }

    /// The home's people (People panel); nil in builds without them.
    var people: PeopleController? { dependencies.people }

    /// The front camera's session for "Add a person"'s live picture; nil without a camera.
    var cameraPreviewSession: AVCaptureSession? { dependencies.feed.previewSession }

    /// "Take photo": the next camera frame becomes the person's face photo (one face, head
    /// and shoulders) and they are stored and drawn (`PeopleController.addPerson`).
    func addPerson(rawName: String) {
        guard let people else { return }
        Task { await people.addPerson(rawName: rawName) { await self.takePersonShot() } }
    }

    /// The next camera frame made into the face photo, off the main thread; the frame is
    /// dropped once the photo is made.
    private func takePersonShot() async -> FaceShot {
        guard framesRunning, let analyzer else { return .noFrame }
        guard let frame = await analyzer.nextFrame(timeoutMillis: personShotTimeoutMillis) else { return .noFrame }
        return await Task.detached(priority: .userInitiated) { FacePhotoMaker.shot(from: frame) }.value
    }
}
