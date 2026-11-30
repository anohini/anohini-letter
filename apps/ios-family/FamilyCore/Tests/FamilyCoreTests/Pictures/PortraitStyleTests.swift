import Foundation
import ImageIO
import Testing
@testable import FamilyCore

/// The portraits' style reference: bundled, a 1024 x 512 JPEG (two square portraits side by
/// side), and sent first.
@Suite("Portrait style reference")
struct PortraitStyleTests {

    @Test("the style reference is bundled as a 1024 x 512 JPEG sheet")
    func bundled() throws {
        let jpeg = try #require(bundledPortraitStyleReference)
        #expect(jpeg.prefix(2) == Data([0xFF, 0xD8]))
        let source = try #require(CGImageSourceCreateWithData(jpeg as CFData, nil))
        let properties = try #require(CGImageSourceCopyPropertiesAtIndex(source, 0, nil) as? [CFString: Any])
        #expect(properties[kCGImagePropertyPixelWidth] as? Int == 1024)
        #expect(properties[kCGImagePropertyPixelHeight] as? Int == 512)
    }

    @Test("a portrait request is [face, style reference], then the character prompt, 1:1")
    func order() {
        let reference = fakeJpeg(0x5A)
        let face = fakeJpeg(7)
        let request = portraitPaintRequest(styleReference: reference, face: face)
        #expect(request.kind == .portrait)
        #expect(request.references == [face, reference])
        #expect(request.prompt == characterPrompt())
    }
}
