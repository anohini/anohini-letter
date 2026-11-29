import Testing
@testable import KioskCore

/// Port of Android's `PhotoZoomTest`.
@Suite("PhotoZoom")
struct PhotoZoomTests {
    /// A landscape photo (4000 x 3000) on the portrait kiosk's photo area (1000 x 1600 px): fitted to 1000 x 750.
    private let viewport = ZoomViewport.fitting(viewportWidth: 1_000, viewportHeight: 1_600, imageWidth: 4_000, imageHeight: 3_000)
    private let centre = PhotoZoom()
    private let delta = 0.001

    private func near(_ a: Double, _ b: Double) -> Bool { abs(a - b) < delta }

    private func same(_ expected: PhotoZoom, _ actual: PhotoZoom) -> Bool {
        near(expected.scale, actual.scale) && near(expected.offsetX, actual.offsetX) && near(expected.offsetY, actual.offsetY)
    }

    @Test("the photo is fitted whole in its area at 1x, as it opens")
    func fitted() {
        #expect(viewport == ZoomViewport(viewportWidth: 1_000, viewportHeight: 1_600, photoWidth: 1_000, photoHeight: 750))
        let portrait = ZoomViewport.fitting(viewportWidth: 1_000, viewportHeight: 1_600, imageWidth: 3_000, imageHeight: 6_000)
        #expect(near(portrait.photoWidth, 800), "portrait: fits the height")
        #expect(near(portrait.photoHeight, 1_600), "portrait: fits the height")
        #expect(
            ZoomViewport.fitting(viewportWidth: 1_000, viewportHeight: 1_600, imageWidth: 0, imageHeight: 0)
                == ZoomViewport(viewportWidth: 1_000, viewportHeight: 1_600, photoWidth: 0, photoHeight: 0),
            "not decoded yet: no photo"
        )
        #expect(same(PhotoZoom(scale: 1, offsetX: 0, offsetY: 0), centre))
        #expect(!centre.isZoomedIn)
    }

    @Test("a pinch zooms from 1x to 4x, no further")
    func pinchLimits() {
        #expect(photoZoomMin == 1)
        #expect(photoZoomMax == 4)
        let wide = centre.transformed(viewport, centroidX: 500, centroidY: 800, panX: 0, panY: 0, zoomChange: 10)
        #expect(near(wide.scale, 4))
        #expect(wide.isZoomedIn)
        let back = wide.transformed(viewport, centroidX: 900, centroidY: 100, panX: 0, panY: 0, zoomChange: 0.01)
        #expect(same(centre, back), "pinched in past 1x: whole and centred again")
    }

    @Test("the point between the fingers stays under them while zooming")
    func aroundFingers() {
        // At 2x around (700, 800): that point of the photo is 200 px right of the centre, so the photo moves 200 px left.
        let zoomed = centre.transformed(viewport, centroidX: 700, centroidY: 800, panX: 0, panY: 0, zoomChange: 2)
        #expect(same(PhotoZoom(scale: 2, offsetX: -200, offsetY: 0), zoomed))
        // On to 3x around the same point: it would be 600 px right of the centre, so the photo moves 400 px left.
        let closer = zoomed.transformed(viewport, centroidX: 700, centroidY: 800, panX: 0, panY: 0, zoomChange: 1.5)
        #expect(same(PhotoZoom(scale: 3, offsetX: -400, offsetY: 0), closer))
    }

    @Test("fingers that move while pinching carry the photo with them")
    func movingFingers() {
        // The point that was under (700, 800) follows the fingers to (750, 800).
        let zoomed = centre.transformed(viewport, centroidX: 750, centroidY: 800, panX: 50, panY: 0, zoomChange: 2)
        #expect(same(PhotoZoom(scale: 2, offsetX: -150, offsetY: 0), zoomed))
    }

    @Test("at 1x a drag does not move the photo")
    func dragAtOne() {
        #expect(same(centre, centre.transformed(viewport, centroidX: 500, centroidY: 800, panX: 300, panY: -200, zoomChange: 1)))
    }

    @Test("zoomed in, a drag pans, but never past the photo's edges")
    func panWithinEdges() {
        let zoomed = PhotoZoom(scale: 2)
        // At 2x the photo is 2000 x 1500 in 1000 x 1600: 500 px each way across, and no room up or down.
        #expect(near(viewport.maxOffsetX(2), 500))
        #expect(near(viewport.maxOffsetY(2), 0))
        #expect(same(PhotoZoom(scale: 2, offsetX: 300, offsetY: 0), zoomed.transformed(viewport, centroidX: 500, centroidY: 800, panX: 300, panY: 400, zoomChange: 1)))
        #expect(same(PhotoZoom(scale: 2, offsetX: 500, offsetY: 0), zoomed.transformed(viewport, centroidX: 500, centroidY: 800, panX: 900, panY: 0, zoomChange: 1)), "left edge")
        #expect(same(PhotoZoom(scale: 2, offsetX: -500, offsetY: 0), zoomed.transformed(viewport, centroidX: 500, centroidY: 800, panX: -900, panY: 0, zoomChange: 1)), "right edge")
        // At 4x it is 4000 x 3000: 1500 px across and 700 px up or down.
        let close = PhotoZoom(scale: 4).transformed(viewport, centroidX: 500, centroidY: 800, panX: 0, panY: -2_000, zoomChange: 1)
        #expect(same(PhotoZoom(scale: 4, offsetX: 0, offsetY: -700), close), "bottom edge")
    }

    @Test("zooming out near an edge pulls the photo back in")
    func zoomOutAtEdge() {
        let atEdge = PhotoZoom(scale: 4, offsetX: 1_500, offsetY: 700)
        let out = atEdge.transformed(viewport, centroidX: 500, centroidY: 800, panX: 0, panY: 0, zoomChange: 0.5)
        #expect(same(PhotoZoom(scale: 2, offsetX: 500, offsetY: 0), out))
    }

    @Test("a double tap at 1x zooms to 2.5x around the tapped point")
    func doubleTapIn() {
        #expect(photoZoomDoubleTap == 2.5)
        // 100 px right of the centre: the photo moves 150 px left, so that point stays under the finger.
        #expect(same(PhotoZoom(scale: 2.5, offsetX: -150, offsetY: 0), centre.doubleTapped(viewport, x: 600, y: 800)))
        // Near a corner it stops at the photo's edges (at 2.5x: 750 px across, 137.5 px up or down).
        #expect(same(PhotoZoom(scale: 2.5, offsetX: 750, offsetY: 137.5), centre.doubleTapped(viewport, x: 0, y: 0)), "top-left")
    }

    @Test("a double tap while zoomed in goes back to 1x, whole and centred")
    func doubleTapOut() {
        #expect(same(centre, PhotoZoom(scale: 2.5, offsetX: -150, offsetY: 0).doubleTapped(viewport, x: 600, y: 800)))
        #expect(same(centre, PhotoZoom(scale: 4, offsetX: 1_000, offsetY: 500).doubleTapped(viewport, x: 10, y: 10)), "from 4x")
        // A pinch that ends a hair above 1x counts as 1x: the double tap zooms in.
        #expect(near(PhotoZoom(scale: 1.005).doubleTapped(viewport, x: 500, y: 800).scale, 2.5))
    }

    @Test("the double tap's animation stays within the photo's edges at every step")
    func animationWithinEdges() {
        let target = centre.doubleTapped(viewport, x: 0, y: 0)
        #expect(same(centre, centre.towards(target, fraction: 0, viewport: viewport)), "start")
        #expect(same(target, centre.towards(target, fraction: 1, viewport: viewport)), "end")
        // Halfway, 1.75x: the photo is 1750 x 1312.5, 375 px across and none up or down.
        let halfway = centre.towards(target, fraction: 0.5, viewport: viewport)
        #expect(same(PhotoZoom(scale: 1.75, offsetX: 375, offsetY: 0), halfway), "halfway")
    }

    @Test("a zoom is kept within the photo's edges when its area changes")
    func areaChanges() {
        let zoomed = PhotoZoom(scale: 2, offsetX: 500, offsetY: 0)
        let narrower = ZoomViewport.fitting(viewportWidth: 1_000, viewportHeight: 1_200, imageWidth: 4_000, imageHeight: 3_000)
        #expect(same(zoomed, zoomed.within(narrower)))
        let smallerPhoto = ZoomViewport(viewportWidth: 1_000, viewportHeight: 1_600, photoWidth: 800, photoHeight: 600)
        #expect(same(PhotoZoom(scale: 2, offsetX: 300, offsetY: 0), zoomed.within(smallerPhoto)))
    }
}
