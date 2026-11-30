import CoreGraphics
import KioskCore
import Vision

/// Makes the "Add a person" shot into the person's face photo, on this phone: Apple's Vision
/// finds the faces in the camera frame (exactly one is needed, as the Android terminal's
/// registration asks: a second face is someone who did not agree), then the frame is cropped
/// to their head and shoulders (`headAndShouldersCrop`) and encoded without metadata
/// (`facePhotoJpeg`). The frame itself is dropped when this returns. Call off the main thread.
enum FacePhotoMaker {
    static func shot(from frame: CGImage) -> FaceShot {
        guard let faces = detectFaces(frame) else { return .unusable }
        guard let face = faces.first, faces.count == 1 else {
            return faces.isEmpty ? .noFace : .manyFaces
        }
        let crop = headAndShouldersCrop(face: pixelRect(face.boundingBox, frame: frame), imageWidth: frame.width, imageHeight: frame.height)
        do {
            return .photo(try facePhotoJpeg(frame, crop: crop))
        } catch {
            KioskLog.people.warning("The face photo could not be made: \(describeError(error))")
            return .unusable
        }
    }

    /// The faces Vision finds; nil when the request failed.
    private static func detectFaces(_ frame: CGImage) -> [VNFaceObservation]? {
        let request = VNDetectFaceRectanglesRequest()
        #if targetEnvironment(simulator)
            // No Neural Engine context in the simulator: run on the CPU there.
            if let stages = try? request.supportedComputeStageDevices {
                for (stage, devices) in stages {
                    if let cpu = devices.first(where: { if case .cpu = $0 { true } else { false } }) {
                        request.setComputeDevice(cpu, for: stage)
                    }
                }
            }
        #endif
        do {
            try VNImageRequestHandler(cgImage: frame, orientation: .up).perform([request])
            return request.results ?? []
        } catch {
            KioskLog.people.warning("Face detection failed: \(describeError(error))")
            return nil
        }
    }

    /// Vision's normalized box (origin at the bottom left) in the frame's pixels (origin at the top left).
    private static func pixelRect(_ box: CGRect, frame: CGImage) -> ImageRect {
        let width = Double(frame.width)
        let height = Double(frame.height)
        return ImageRect(
            x: Int((box.minX * width).rounded()),
            y: Int(((1 - box.maxY) * height).rounded()),
            width: Int((box.width * width).rounded()),
            height: Int((box.height * height).rounded())
        )
    }
}
