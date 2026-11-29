/*
 * Zooming a photo shown large (port of Android's `room/frame/PhotoZoom.kt`; owner,
 * 2026-11-29): two fingers zoom 1x to 4x around the fingers and pan while zoomed in, never
 * past the photo's edges; a double tap toggles 2.5x around the tapped point.
 */

/// A photo shown large zooms from 1x (fitted whole, as it opens) up to 4x (owner, 2026-11-29).
public let photoZoomMin = 1.0
public let photoZoomMax = 4.0

/// A double tap at 1x zooms to this, around the tapped point; zoomed in, it goes back to 1x.
public let photoZoomDoubleTap = 2.5

/// A pinch that ends this close to 1x counts as 1x (a double tap then zooms in).
private let zoomedInMargin = 0.01

/// Where a photo shown large zooms: its area on screen (`viewportWidth` x `viewportHeight`)
/// and the photo's size fitted whole in it at 1x (`photoWidth` x `photoHeight`, centred).
public struct ZoomViewport: Equatable, Sendable {
    public let viewportWidth: Double
    public let viewportHeight: Double
    public let photoWidth: Double
    public let photoHeight: Double

    public init(viewportWidth: Double, viewportHeight: Double, photoWidth: Double, photoHeight: Double) {
        self.viewportWidth = viewportWidth
        self.viewportHeight = viewportHeight
        self.photoWidth = photoWidth
        self.photoHeight = photoHeight
    }

    /// How far the photo's centre may move from the area's centre across, at `scale`, with no empty space past its edges.
    public func maxOffsetX(_ scale: Double) -> Double { max(0, (photoWidth * scale - viewportWidth) / 2) }

    /// The same, up or down.
    public func maxOffsetY(_ scale: Double) -> Double { max(0, (photoHeight * scale - viewportHeight) / 2) }

    /// An image of `imageWidth` x `imageHeight` fitted whole in the area (aspect fit); no photo while it has no size.
    public static func fitting(viewportWidth: Double, viewportHeight: Double, imageWidth: Double, imageHeight: Double) -> ZoomViewport {
        guard imageWidth > 0, imageHeight > 0 else {
            return ZoomViewport(viewportWidth: viewportWidth, viewportHeight: viewportHeight, photoWidth: 0, photoHeight: 0)
        }
        let fit = min(viewportWidth / imageWidth, viewportHeight / imageHeight)
        return ZoomViewport(viewportWidth: viewportWidth, viewportHeight: viewportHeight, photoWidth: imageWidth * fit, photoHeight: imageHeight * fit)
    }
}

/// How a photo shown large is zoomed: `scale` times its fitted size (`photoZoomMin` to
/// `photoZoomMax`), its centre moved (`offsetX`, `offsetY`) from the centre of its area
/// (`ZoomViewport`). Every change keeps it within the photo's edges (`within`): where the
/// zoomed photo is wider (or taller) than its area, its edges never come inside the area;
/// where it is not, it stays centred. At 1x it is whole and centred, as it opens.
public struct PhotoZoom: Equatable, Sendable {
    public let scale: Double
    public let offsetX: Double
    public let offsetY: Double

    public init(scale: Double = photoZoomMin, offsetX: Double = 0, offsetY: Double = 0) {
        self.scale = scale
        self.offsetX = offsetX
        self.offsetY = offsetY
    }

    public var isZoomedIn: Bool { scale > photoZoomMin + zoomedInMargin }

    /// A pinch or a drag (one step of it): the fingers' centre is now at (`centroidX`,
    /// `centroidY`) in the area, having moved by (`panX`, `panY`), and their spread changed
    /// by `zoomChange`. The point of the photo that was under the fingers stays under them.
    public func transformed(
        _ viewport: ZoomViewport,
        centroidX: Double,
        centroidY: Double,
        panX: Double,
        panY: Double,
        zoomChange: Double
    ) -> PhotoZoom {
        let newScale = clamped(scale * zoomChange, photoZoomMin, photoZoomMax)
        return zoomedAround(viewport, x: centroidX - panX, y: centroidY - panY, newScale: newScale)
            .moved(panX: panX, panY: panY)
            .within(viewport)
    }

    /// A double tap at (`x`, `y`) in the area: zoomed in, back to 1x; else `photoZoomDoubleTap` around that point.
    public func doubleTapped(_ viewport: ZoomViewport, x: Double, y: Double) -> PhotoZoom {
        isZoomedIn ? PhotoZoom() : zoomedAround(viewport, x: x, y: y, newScale: photoZoomDoubleTap).within(viewport)
    }

    /// `fraction` (0 to 1) of the way to `target`, within the photo's edges at every step (the double tap's animation).
    public func towards(_ target: PhotoZoom, fraction: Double, viewport: ZoomViewport) -> PhotoZoom {
        PhotoZoom(
            scale: lerp(scale, target.scale, fraction),
            offsetX: lerp(offsetX, target.offsetX, fraction),
            offsetY: lerp(offsetY, target.offsetY, fraction)
        ).within(viewport)
    }

    /// Within 1x to 4x and the photo's edges in `viewport` (also once the area or the photo changes size).
    public func within(_ viewport: ZoomViewport) -> PhotoZoom {
        let shownScale = clamped(scale, photoZoomMin, photoZoomMax)
        let maxX = viewport.maxOffsetX(shownScale)
        let maxY = viewport.maxOffsetY(shownScale)
        return PhotoZoom(scale: shownScale, offsetX: clamped(offsetX, -maxX, maxX), offsetY: clamped(offsetY, -maxY, maxY))
    }

    /// Zoomed to `newScale` with the photo's point under (`x`, `y`) in the area kept there.
    private func zoomedAround(_ viewport: ZoomViewport, x: Double, y: Double, newScale: Double) -> PhotoZoom {
        let fromCentreX = x - viewport.viewportWidth / 2
        let fromCentreY = y - viewport.viewportHeight / 2
        let ratio = newScale / scale
        return PhotoZoom(
            scale: newScale,
            offsetX: fromCentreX - ratio * (fromCentreX - offsetX),
            offsetY: fromCentreY - ratio * (fromCentreY - offsetY)
        )
    }

    private func moved(panX: Double, panY: Double) -> PhotoZoom {
        PhotoZoom(scale: scale, offsetX: offsetX + panX, offsetY: offsetY + panY)
    }
}

private func lerp(_ from: Double, _ to: Double, _ fraction: Double) -> Double { from + (to - from) * fraction }

/// `value` within `low...high` (Kotlin's `coerceIn`; `low` wins if the range is empty).
private func clamped(_ value: Double, _ low: Double, _ high: Double) -> Double { max(low, min(value, high)) }
