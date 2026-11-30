@preconcurrency import AVFoundation
import KioskCore
import SwiftUI
import UIKit

private let frameCorner: CGFloat = 22
private let frameElevation: CGFloat = 2
/// Clear of the frame's stitch (6 pt in from its edge), with a little felt between.
private let frameInset: CGFloat = 12
private let pictureCorner = frameCorner - frameInset
/// The camera's 4:3, upright like the portrait screen.
private let pictureAspect: CGFloat = 3.0 / 4.0

let livePictureDescription = "The camera's live picture"

/// The front camera's live picture in a stitched felt frame with rounded corners (Android's
/// `LiveCameraPicture`), mirrored like a mirror (the preview layer mirrors the front camera).
/// Drawn on this screen only: nothing is kept or sent. Without a `session` (the simulator)
/// the frame shows a quiet stand-in of a head and shoulders.
struct LiveCameraPicture: View {
    let session: AVCaptureSession?

    var body: some View {
        FeltPatch(felt: .ivoryLight, shape: FeltShape(cornerRadius: frameCorner), elevation: frameElevation, stitched: true) {
            ZStack {
                Palette.softSilver
                if let session {
                    CameraPreview(session: session)
                } else {
                    PortraitStandIn()
                }
            }
            .aspectRatio(pictureAspect, contentMode: .fit)
            .clipShape(RoundedRectangle(cornerRadius: pictureCorner))
            .padding(frameInset)
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(livePictureDescription)
    }
}

/// A head and shoulders in the felt's quiet ink, where there is no camera to show.
private struct PortraitStandIn: View {
    var body: some View {
        Canvas { context, size in
            let width = size.width
            let height = size.height
            var shoulders = Path()
            shoulders.move(to: CGPoint(x: width * 0.08, y: height))
            shoulders.addCurve(
                to: CGPoint(x: width * 0.92, y: height),
                control1: CGPoint(x: width * 0.10, y: height * 0.66),
                control2: CGPoint(x: width * 0.90, y: height * 0.66)
            )
            shoulders.closeSubpath()
            context.fill(shoulders, with: .color(Palette.inkMuted.opacity(0.35)))
            let head = CGRect(x: width * 0.30, y: height * 0.28, width: width * 0.40, height: height * 0.37)
            context.fill(Path(ellipseIn: head), with: .color(Palette.inkMuted.opacity(0.25)))
        }
        .accessibilityHidden(true)
    }
}

/// An `AVCaptureVideoPreviewLayer` on the camera's running session, filling its frame,
/// upright for the portrait kiosk.
private struct CameraPreview: UIViewRepresentable {
    let session: AVCaptureSession

    func makeUIView(context: Context) -> PreviewView {
        let view = PreviewView()
        view.previewLayer.session = session
        view.previewLayer.videoGravity = .resizeAspectFill
        return view
    }

    func updateUIView(_ view: PreviewView, context: Context) {
        if view.previewLayer.session !== session { view.previewLayer.session = session }
    }

    static func dismantleUIView(_ view: PreviewView, coordinator: ()) {
        view.previewLayer.session = nil
    }

    final class PreviewView: UIView {
        override class var layerClass: AnyClass { AVCaptureVideoPreviewLayer.self }

        var previewLayer: AVCaptureVideoPreviewLayer {
            // The layer class above makes this cast always succeed.
            layer as? AVCaptureVideoPreviewLayer ?? AVCaptureVideoPreviewLayer()
        }

        override func layoutSubviews() {
            super.layoutSubviews()
            if let connection = previewLayer.connection, connection.isVideoRotationAngleSupported(90), connection.videoRotationAngle != 90 {
                connection.videoRotationAngle = 90
            }
        }
    }
}
