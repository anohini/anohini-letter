import KioskCore
import MetalKit
import SwiftUI

/// Ano's room (port of Android's `AnoRoomVideo`): the video fitted to the width and aligned
/// to the bottom, the wall colour above it with a gradient hiding the seam (all drawn by
/// `RoomController`'s Metal renderer, so the wall turns on the frame the picture does), and
/// the fade through dark over the whole room (the wall photo restored or taken down; night
/// and morning cut without it). Taps go through to the screen behind (debug tap-to-caption).
struct RoomView: View {
    let controller: RoomController

    var body: some View {
        RoomMetalView(controller: controller)
            .overlay {
                Color(red: 0x3E / 255, green: 0x3C / 255, blue: 0x52 / 255)
                    .opacity(controller.fadeDark ? 1 : 0)
                    .animation(.linear(duration: Double(roomFadeMillis) / 1_000), value: controller.fadeDark)
                    .allowsHitTesting(false)
            }
            .ignoresSafeArea()
    }
}

/// The Metal view the controller draws into, drawn on demand (each new video frame).
private struct RoomMetalView: UIViewRepresentable {
    let controller: RoomController

    func makeCoordinator() -> Coordinator {
        Coordinator(controller: controller)
    }

    func makeUIView(context: Context) -> MTKView {
        let view = MTKView(frame: .zero, device: MTLCreateSystemDefaultDevice())
        view.isPaused = true
        view.enableSetNeedsDisplay = false
        view.framebufferOnly = true
        // The picture commits with the SwiftUI screen (the night theme turns on the cut's frame).
        view.presentsWithTransaction = true
        view.autoResizeDrawable = true
        view.isUserInteractionEnabled = false
        view.isOpaque = true
        view.backgroundColor = UIColor(red: 0xEC / 255, green: 0xD4 / 255, blue: 0xCC / 255, alpha: 1)
        view.delegate = context.coordinator
        controller.attach(view)
        return view
    }

    func updateUIView(_ view: MTKView, context: Context) {}

    static func dismantleUIView(_ view: MTKView, coordinator: Coordinator) {
        coordinator.controller.detach(view)
    }

    @MainActor
    final class Coordinator: NSObject, MTKViewDelegate {
        let controller: RoomController

        init(controller: RoomController) {
            self.controller = controller
        }

        func mtkView(_ view: MTKView, drawableSizeWillChange size: CGSize) {
            DispatchQueue.main.async { [weak self] in self?.controller.redraw() }
        }

        func draw(in view: MTKView) {
            controller.render(in: view)
        }
    }
}
