import KioskCore
import SwiftUI
import UIKit

/// A double tap zooms in or back out over this long (Android's `DOUBLE_TAP_ZOOM_MILLIS`).
private let doubleTapZoomSeconds = 0.25

/// The double tap's easing (Compose's default `tween`, FastOutSlowIn).
private let doubleTapCurve = UnitCurve.bezier(startControlPoint: UnitPoint(x: 0.4, y: 0), endControlPoint: UnitPoint(x: 0.2, y: 1))

/// `image` fitted whole in this area at 1x (Android's `ZoomablePhoto`), which two fingers
/// zoom (`PhotoZoom`: 1x to 4x around the fingers, panned while zoomed in, never past the
/// photo's edges) and a double tap zooms to 2.5x around the tapped point or back to 1x
/// (animated). Clipped to its area, so a zoomed photo never covers what is around it. A
/// single tap does nothing. `veiled`: the night veil over the photo's own pixels (it zooms
/// with them). `onTouch(true)` when the first finger goes down on it, `onTouch(false)` once
/// the last is lifted or the touch is cancelled (Android's `whileTouched`). UIKit gestures,
/// for the fingers' centre on every step of a pinch.
struct ZoomablePhoto: UIViewRepresentable {
    let image: UIImage
    let veiled: Bool
    let onTouch: (Bool) -> Void

    func makeUIView(context: Context) -> ZoomablePhotoView {
        ZoomablePhotoView()
    }

    func updateUIView(_ view: ZoomablePhotoView, context: Context) {
        view.onTouch = onTouch
        view.show(image, veiled: veiled)
    }

    static func dismantleUIView(_ view: ZoomablePhotoView, coordinator: ()) {
        view.stop()
    }
}

/// The photo's view: an aspect-fit image view moved and scaled by `PhotoZoom` about its centre.
final class ZoomablePhotoView: UIView, UIGestureRecognizerDelegate {
    var onTouch: ((Bool) -> Void)?

    private let imageView = UIImageView()
    private let veil = UIView()
    private var zoom = PhotoZoom()
    private var viewport = ZoomViewport(viewportWidth: 0, viewportHeight: 0, photoWidth: 0, photoHeight: 0)
    private var activeTouches = Set<UITouch>()
    private var animation: ZoomAnimation?

    override init(frame: CGRect) {
        super.init(frame: frame)
        clipsToBounds = true
        isMultipleTouchEnabled = true
        imageView.contentMode = .scaleAspectFit
        imageView.isUserInteractionEnabled = false
        veil.backgroundColor = UIColor(Palette.nightVeil)
        veil.isUserInteractionEnabled = false
        imageView.addSubview(veil)
        addSubview(imageView)
        addGestures()
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) { nil }

    /// A new photo starts whole, at 1x.
    func show(_ image: UIImage, veiled: Bool) {
        if imageView.image !== image {
            imageView.image = image
            zoom = PhotoZoom()
            stopAnimation()
            setNeedsLayout()
        }
        veil.isHidden = !veiled
    }

    /// The view goes away: no animation runs on, and a finger still down counts as lifted.
    func stop() {
        stopAnimation()
        if !activeTouches.isEmpty {
            activeTouches.removeAll()
            onTouch?(false)
        }
    }

    override func layoutSubviews() {
        super.layoutSubviews()
        let imageSize = imageView.image?.size ?? .zero
        viewport = ZoomViewport.fitting(
            viewportWidth: bounds.width,
            viewportHeight: bounds.height,
            imageWidth: imageSize.width,
            imageHeight: imageSize.height
        )
        // Bounds and centre, not frame: the transform scales about the centre.
        imageView.bounds = CGRect(origin: .zero, size: bounds.size)
        imageView.center = CGPoint(x: bounds.midX, y: bounds.midY)
        veil.frame = CGRect(
            x: (bounds.width - viewport.photoWidth) / 2,
            y: (bounds.height - viewport.photoHeight) / 2,
            width: viewport.photoWidth,
            height: viewport.photoHeight
        )
        zoom = zoom.within(viewport)
        applyZoom()
    }

    override func didMoveToWindow() {
        super.didMoveToWindow()
        if window == nil { stopAnimation() }
    }

    // MARK: - Touches (the timeout holds while a finger is down)

    override func touchesBegan(_ touches: Set<UITouch>, with event: UIEvent?) {
        let wasIdle = activeTouches.isEmpty
        activeTouches.formUnion(touches)
        if wasIdle { onTouch?(true) }
        super.touchesBegan(touches, with: event)
    }

    override func touchesEnded(_ touches: Set<UITouch>, with event: UIEvent?) {
        lifted(touches)
        super.touchesEnded(touches, with: event)
    }

    override func touchesCancelled(_ touches: Set<UITouch>, with event: UIEvent?) {
        lifted(touches)
        super.touchesCancelled(touches, with: event)
    }

    private func lifted(_ touches: Set<UITouch>) {
        guard !activeTouches.isEmpty else { return }
        activeTouches.subtract(touches)
        if activeTouches.isEmpty { onTouch?(false) }
    }

    // MARK: - Gestures

    private func addGestures() {
        let pinch = UIPinchGestureRecognizer(target: self, action: #selector(pinched(_:)))
        let pan = UIPanGestureRecognizer(target: self, action: #selector(panned(_:)))
        pan.maximumNumberOfTouches = 2
        let doubleTap = UITapGestureRecognizer(target: self, action: #selector(doubleTapped(_:)))
        doubleTap.numberOfTapsRequired = 2
        for recognizer in [pinch, pan, doubleTap] as [UIGestureRecognizer] {
            // The view keeps every touch (`touchesBegan` ...), so the timeout sees them all.
            recognizer.cancelsTouchesInView = false
            recognizer.delaysTouchesEnded = false
            recognizer.delegate = self
            addGestureRecognizer(recognizer)
        }
    }

    /// Pinch, pan and double tap work together, and alongside the screen's own gestures.
    func gestureRecognizer(_ gestureRecognizer: UIGestureRecognizer, shouldRecognizeSimultaneouslyWith other: UIGestureRecognizer) -> Bool {
        true
    }

    @objc private func pinched(_ pinch: UIPinchGestureRecognizer) {
        guard pinch.state == .began || pinch.state == .changed else { return }
        stopAnimation()
        let centroid = pinch.location(in: self)
        zoom = zoom.transformed(viewport, centroidX: centroid.x, centroidY: centroid.y, panX: 0, panY: 0, zoomChange: pinch.scale)
        pinch.scale = 1
        applyZoom()
    }

    @objc private func panned(_ pan: UIPanGestureRecognizer) {
        guard pan.state == .began || pan.state == .changed else { return }
        stopAnimation()
        let centroid = pan.location(in: self)
        let move = pan.translation(in: self)
        zoom = zoom.transformed(viewport, centroidX: centroid.x, centroidY: centroid.y, panX: move.x, panY: move.y, zoomChange: 1)
        pan.setTranslation(.zero, in: self)
        applyZoom()
    }

    @objc private func doubleTapped(_ tap: UITapGestureRecognizer) {
        guard tap.state == .ended else { return }
        stopAnimation()
        let at = tap.location(in: self)
        let target = zoom.doubleTapped(viewport, x: at.x, y: at.y)
        animation = ZoomAnimation(view: self, from: zoom, to: target)
    }

    // MARK: - Drawing

    /// One frame of the double tap's animation, within the photo's edges at every step.
    fileprivate func animationStep(from: PhotoZoom, to target: PhotoZoom, fraction: Double) {
        zoom = from.towards(target, fraction: doubleTapCurve.value(at: fraction), viewport: viewport)
        applyZoom()
    }

    fileprivate func animationEnded() {
        animation = nil
    }

    private func stopAnimation() {
        animation?.stop()
        animation = nil
    }

    private func applyZoom() {
        imageView.transform = CGAffineTransform(translationX: zoom.offsetX, y: zoom.offsetY).scaledBy(x: zoom.scale, y: zoom.scale)
    }
}

/// The double tap's zoom, one step per screen refresh over `doubleTapZoomSeconds`. The display
/// link holds this, not the view; it stops by itself at the end, or with `stop`.
@MainActor
private final class ZoomAnimation {
    private weak var view: ZoomablePhotoView?
    private let from: PhotoZoom
    private let target: PhotoZoom
    private var link: CADisplayLink?
    private var startTime: CFTimeInterval?

    init(view: ZoomablePhotoView, from: PhotoZoom, to target: PhotoZoom) {
        self.view = view
        self.from = from
        self.target = target
        let link = CADisplayLink(target: self, selector: #selector(step(_:)))
        link.add(to: .main, forMode: .common)
        self.link = link
    }

    func stop() {
        link?.invalidate()
        link = nil
    }

    @objc private func step(_ link: CADisplayLink) {
        guard let view else { return stop() }
        let start = startTime ?? link.timestamp
        startTime = start
        let fraction = min(1, (link.targetTimestamp - start) / doubleTapZoomSeconds)
        view.animationStep(from: from, to: target, fraction: fraction)
        if fraction >= 1 {
            stop()
            view.animationEnded()
        }
    }
}
