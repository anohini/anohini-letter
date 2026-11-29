import CoreVideo
import KioskCore
import Metal
import MetalKit
import simd

/// What one draw of the room shows: the video frame (nil before the first), what goes over
/// it, the scenes (nil while loading or unavailable), the wall around the video, and the
/// decoded wall pictures by id.
struct RoomDrawing {
    let frame: CVPixelBuffer?
    let ref: RoomFrameRef?
    let scenes: RoomScenes?
    let wall: RoomWall
    let photos: [String: RoomPicture]
}

private struct CompositeUniforms {
    var homography: simd_float3x3
    var photoCrop: SIMD4<Float>
    var key: SIMD4<Float>
    var videoSize: SIMD2<Float>
    var keyRange: SIMD2<Float>
    var quadSize: SIMD2<Float>
    var texelSize: SIMD2<Float>
    var growPx: Float
    var keyed: Float
    var alpha: Float
    var pad: Float = 0
}

private struct WallUniforms {
    var box: SIMD4<Float>
    var photoQuad: SIMD4<Float>
    var cover: SIMD4<Float>
    var photoCrop: SIMD4<Float>
    var photoTint: SIMD4<Float>
    var videoSize: SIMD2<Float>
    var match: SIMD2<Float>
    var texelSize: SIMD2<Float>
    var growPx: Float
    var on: Float
    var hasPhoto: Float
    var pad0: Float = 0
    var pad1: Float = 0
    var pad2: Float = 0
}

private struct RoomVertex {
    var position: SIMD2<Float>
    var uv: SIMD2<Float>
}

private struct ColorVertex {
    var position: SIMD2<Float>
    var color: SIMD4<Float>
}

/// Key: a colour distance (RGB, 0..1) up to the first value is the picture; beyond the second, not.
private let keyRange = SIMD2<Float>(0.10, 0.24)
/// The print's quad is grown by this much (video pixels), so its soft edge is reached.
private let compositeGrowPx: Float = 2
/// The wall photo reaches this far past its quad (clip pixels), under the frame image.
private let wallPhotoGrowPx: Float = 2
/// Android's AnohiniColors.DeepIndigo, and the photos' night veil.
private let deepIndigo = SIMD3<Float>(0x3E, 0x3C, 0x52) / 255
private let nightDimAlpha: Float = 0.4

/// Draws Ano's room with Metal (the plan's "two Metal passes"): pass 1 composites the photo
/// into the print's grey picture area where the frame moves in the video (port of
/// `PhotoCompositeEffect`) into an offscreen texture; pass 2 draws that, with the hung frame
/// over a clip without it where the bare wall shows (port of `WallFrameEffect`), into the
/// video's place on the screen (width-fitted, bottom-aligned, `roomVideoFrame`), over the
/// wall colour, with the seam gradient (and the night dim when the night has no clips of its
/// own). Non-sRGB formats throughout, premultiplied overlays, as on Android. Main thread.
@MainActor
final class RoomRenderer {
    let device: MTLDevice
    private let queue: MTLCommandQueue
    private let compositePipeline: MTLRenderPipelineState
    private let wallPipeline: MTLRenderPipelineState
    private let colorPipeline: MTLRenderPipelineState
    private let sampler: MTLSamplerState
    private let textureCache: CVMetalTextureCache
    private var offscreen: MTLTexture?
    private var blank: MTLTexture?
    private var sceneTextures: (scenes: RoomScenes, dayFrame: MTLTexture, dayWall: MTLTexture, nightFrame: MTLTexture, nightWall: MTLTexture)?
    private var photoTextures: [ObjectIdentifier: (picture: RoomPicture, texture: MTLTexture)] = [:]

    static let pixelFormat = MTLPixelFormat.bgra8Unorm

    init?(device: MTLDevice) {
        let library: MTLLibrary
        do {
            library = try device.makeLibrary(source: roomShaderSource, options: nil)
        } catch {
            RoomLog.room.warning("Room shaders did not compile: \(error)")
            return nil
        }
        guard let queue = device.makeCommandQueue(),
              let composite = Self.pipeline(device, library, vertex: "roomVertex", fragment: "compositeFragment", format: .bgra8Unorm, blended: false),
              let wall = Self.pipeline(device, library, vertex: "roomVertex", fragment: "wallFrameFragment", format: Self.pixelFormat, blended: false),
              let color = Self.pipeline(device, library, vertex: "colorVertex", fragment: "colorFragment", format: Self.pixelFormat, blended: true)
        else { return nil }
        let samplerDescriptor = MTLSamplerDescriptor()
        samplerDescriptor.minFilter = .linear
        samplerDescriptor.magFilter = .linear
        samplerDescriptor.sAddressMode = .clampToEdge
        samplerDescriptor.tAddressMode = .clampToEdge
        var cache: CVMetalTextureCache?
        guard let sampler = device.makeSamplerState(descriptor: samplerDescriptor),
              CVMetalTextureCacheCreate(kCFAllocatorDefault, nil, device, nil, &cache) == kCVReturnSuccess,
              let cache
        else { return nil }
        self.device = device
        self.queue = queue
        self.compositePipeline = composite
        self.wallPipeline = wall
        self.colorPipeline = color
        self.sampler = sampler
        self.textureCache = cache
    }

    /// Draws `drawing` into `view`'s next drawable.
    func draw(_ drawing: RoomDrawing, in view: MTKView) {
        guard let pass = view.currentRenderPassDescriptor, let drawable = view.currentDrawable,
              let commands = queue.makeCommandBuffer()
        else { return }
        let wallColor = Self.rgb(drawing.wall.rgb)
        pass.colorAttachments[0].clearColor = MTLClearColor(red: Double(wallColor.x), green: Double(wallColor.y), blue: Double(wallColor.z), alpha: 1)
        pass.colorAttachments[0].loadAction = .clear
        let size = SIMD2<Float>(Float(view.drawableSize.width), Float(view.drawableSize.height))
        let videoFrame = roomVideoFrame(containerWidth: Double(size.x), containerHeight: Double(size.y))
        var videoTexture: CVMetalTexture?
        if let frame = drawing.frame, let made = makeVideoTexture(frame) {
            videoTexture = made.cv
            let composited = composite(made.texture, drawing: drawing, commands: commands) ?? made.texture
            guard let encoder = commands.makeRenderCommandEncoder(descriptor: pass) else { return }
            drawVideo(composited, drawing: drawing, frame: videoFrame, screen: size, encoder: encoder)
            drawSeam(wallColor, frame: videoFrame, screen: size, encoder: encoder)
            if drawing.wall.dimmed { drawDim(screen: size, encoder: encoder) }
            encoder.endEncoding()
        } else if let encoder = commands.makeRenderCommandEncoder(descriptor: pass) {
            if drawing.wall.dimmed { drawDim(screen: size, encoder: encoder) }
            encoder.endEncoding()
        }
        // The video texture must live until the GPU is done with it.
        let keep = UncheckedBox(videoTexture)
        commands.addCompletedHandler { _ in _ = keep }
        if view.presentsWithTransaction {
            // Shown with the Core Animation transaction this draw is part of, so a cut's first
            // frame and the theme SwiftUI switches for it reach the screen together.
            commands.commit()
            commands.waitUntilScheduled()
            drawable.present()
        } else {
            commands.present(drawable)
            commands.commit()
        }
    }

    // MARK: - Passes

    /// Pass 1 into the offscreen texture; nil when there is nothing to composite (the video
    /// texture is then used as it is).
    private func composite(_ video: MTLTexture, drawing: RoomDrawing, commands: MTLCommandBuffer) -> MTLTexture? {
        guard let ref = drawing.ref, let photoId = ref.compositePhoto, let scenes = drawing.scenes,
              let picture = drawing.photos[photoId], let photo = texture(for: picture),
              let placement = placementAt(scenes.table, ClipFrame(ref.clip.name, ref.index)),
              let target = offscreenTexture(width: video.width, height: video.height)
        else { return nil }
        let pass = MTLRenderPassDescriptor()
        pass.colorAttachments[0].texture = target
        pass.colorAttachments[0].loadAction = .dontCare
        pass.colorAttachments[0].storeAction = .store
        guard let encoder = commands.makeRenderCommandEncoder(descriptor: pass) else { return nil }
        let crop = centreCrop(photoWidth: picture.pixelWidth, photoHeight: picture.pixelHeight, targetAspect: scenes.printAspect)
        let m = placement.videoToPhoto.columnMajor()
        var uniforms = CompositeUniforms(
            homography: simd_float3x3(columns: (SIMD3(m[0], m[1], m[2]), SIMD3(m[3], m[4], m[5]), SIMD3(m[6], m[7], m[8]))),
            photoCrop: SIMD4(crop.left, crop.top, crop.width, crop.height),
            key: SIMD4(Self.rgb(placement.keyRgb), 0),
            videoSize: SIMD2(Float(roomClipWidth), Float(roomClipHeight)),
            keyRange: keyRange,
            quadSize: SIMD2(Float(placement.quadWidth), Float(placement.quadHeight)),
            texelSize: SIMD2(1 / Float(video.width), 1 / Float(video.height)),
            growPx: compositeGrowPx,
            keyed: placement.keyed ? 1 : 0,
            alpha: placement.alpha
        )
        var vertices = Self.quad(left: -1, top: 1, right: 1, bottom: -1)
        encoder.setRenderPipelineState(compositePipeline)
        encoder.setVertexBytes(&vertices, length: MemoryLayout<RoomVertex>.stride * vertices.count, index: 0)
        encoder.setFragmentTexture(video, index: 0)
        encoder.setFragmentTexture(photo, index: 1)
        encoder.setFragmentSamplerState(sampler, index: 0)
        encoder.setFragmentBytes(&uniforms, length: MemoryLayout<CompositeUniforms>.stride, index: 0)
        encoder.drawPrimitives(type: .triangleStrip, vertexStart: 0, vertexCount: 4)
        encoder.endEncoding()
        return target
    }

    /// Pass 2 into the video's place on the screen.
    private func drawVideo(_ video: MTLTexture, drawing: RoomDrawing, frame: RoomVideoFrame, screen: SIMD2<Float>, encoder: MTLRenderCommandEncoder) {
        let statics = drawing.scenes.flatMap { sceneTextures(for: $0) }
        let overlay = drawing.ref?.overlayPhoto.flatMap { drawing.photos[$0] }
        let photo = overlay.flatMap { texture(for: $0) }
        let night = drawing.ref?.night == true
        let on: Float = statics != nil && photo != nil ? 1 : 0
        let g = drawing.scenes?.geometry
        let printAspect = g.map { printAspectOf($0.photoQuad) } ?? Motion2WallFrame.holePrintAspect
        let crop = overlay.map { centreCrop(photoWidth: $0.pixelWidth, photoHeight: $0.pixelHeight, targetAspect: printAspect) } ?? .whole
        let tint = night ? (drawing.scenes?.nightTint ?? [1, 1, 1]) : [1, 1, 1]
        var uniforms = WallUniforms(
            box: Self.rect(g?.box),
            photoQuad: Self.rect(g?.photoQuad),
            cover: Self.rect(g?.cover),
            photoCrop: SIMD4(crop.left, crop.top, crop.width, crop.height),
            photoTint: SIMD4(tint[0], tint[1], tint[2], 1),
            videoSize: SIMD2(Float(roomClipWidth), Float(roomClipHeight)),
            match: SIMD2(WallMatch.standard.low, WallMatch.standard.high),
            texelSize: SIMD2(1 / Float(video.width), 1 / Float(video.height)),
            growPx: wallPhotoGrowPx,
            on: on,
            hasPhoto: on
        )
        let left = Float(frame.left) / screen.x * 2 - 1
        let right = Float(frame.left + frame.width) / screen.x * 2 - 1
        let top = 1 - Float(frame.top) / screen.y * 2
        let bottom = 1 - Float(frame.top + frame.height) / screen.y * 2
        var vertices = Self.quad(left: left, top: top, right: right, bottom: bottom)
        let fallback = blankTexture()
        encoder.setRenderPipelineState(wallPipeline)
        encoder.setVertexBytes(&vertices, length: MemoryLayout<RoomVertex>.stride * vertices.count, index: 0)
        encoder.setFragmentTexture(video, index: 0)
        encoder.setFragmentTexture((night ? statics?.nightFrame : statics?.dayFrame) ?? fallback, index: 1)
        encoder.setFragmentTexture((night ? statics?.nightWall : statics?.dayWall) ?? fallback, index: 2)
        encoder.setFragmentTexture(photo ?? fallback, index: 3)
        encoder.setFragmentSamplerState(sampler, index: 0)
        encoder.setFragmentBytes(&uniforms, length: MemoryLayout<WallUniforms>.stride, index: 0)
        encoder.drawPrimitives(type: .triangleStrip, vertexStart: 0, vertexCount: 4)
    }

    /// The wall colour fading into the top of the video, over the slight shadow under the cropped trim.
    private func drawSeam(_ wall: SIMD3<Float>, frame: RoomVideoFrame, screen: SIMD2<Float>, encoder: MTLRenderCommandEncoder) {
        let left = Float(frame.left) / screen.x * 2 - 1
        let right = Float(frame.left + frame.width) / screen.x * 2 - 1
        let top = 1 - Float(frame.top) / screen.y * 2
        let bottom = 1 - Float(frame.top + frame.seamHeight) / screen.y * 2
        let opaque = SIMD4(wall, 1)
        let clear = SIMD4<Float>(0, 0, 0, 0)
        var vertices = [
            ColorVertex(position: SIMD2(left, top), color: opaque),
            ColorVertex(position: SIMD2(right, top), color: opaque),
            ColorVertex(position: SIMD2(left, bottom), color: clear),
            ColorVertex(position: SIMD2(right, bottom), color: clear),
        ]
        encoder.setRenderPipelineState(colorPipeline)
        encoder.setVertexBytes(&vertices, length: MemoryLayout<ColorVertex>.stride * vertices.count, index: 0)
        encoder.drawPrimitives(type: .triangleStrip, vertexStart: 0, vertexCount: 4)
    }

    /// The day room veiled at night (only without night clips of its own).
    private func drawDim(screen: SIMD2<Float>, encoder: MTLRenderCommandEncoder) {
        let veil = SIMD4(deepIndigo * nightDimAlpha, nightDimAlpha)
        var vertices = [SIMD2<Float>(-1, 1), SIMD2(1, 1), SIMD2(-1, -1), SIMD2(1, -1)].map { ColorVertex(position: $0, color: veil) }
        encoder.setRenderPipelineState(colorPipeline)
        encoder.setVertexBytes(&vertices, length: MemoryLayout<ColorVertex>.stride * vertices.count, index: 0)
        encoder.drawPrimitives(type: .triangleStrip, vertexStart: 0, vertexCount: 4)
    }

    // MARK: - Textures

    private func makeVideoTexture(_ buffer: CVPixelBuffer) -> (cv: CVMetalTexture, texture: MTLTexture)? {
        var cvTexture: CVMetalTexture?
        let status = CVMetalTextureCacheCreateTextureFromImage(
            kCFAllocatorDefault, textureCache, buffer, nil, .bgra8Unorm,
            CVPixelBufferGetWidth(buffer), CVPixelBufferGetHeight(buffer), 0, &cvTexture
        )
        guard status == kCVReturnSuccess, let cvTexture, let texture = CVMetalTextureGetTexture(cvTexture) else { return nil }
        return (cvTexture, texture)
    }

    private func offscreenTexture(width: Int, height: Int) -> MTLTexture? {
        if let offscreen, offscreen.width == width, offscreen.height == height { return offscreen }
        let descriptor = MTLTextureDescriptor.texture2DDescriptor(pixelFormat: .bgra8Unorm, width: width, height: height, mipmapped: false)
        descriptor.usage = [.renderTarget, .shaderRead]
        descriptor.storageMode = .private
        offscreen = device.makeTexture(descriptor: descriptor)
        return offscreen
    }

    private func blankTexture() -> MTLTexture? {
        if let blank { return blank }
        blank = makeTexture(bytes: [0, 0, 0, 0], width: 1, height: 1)
        return blank
    }

    private func sceneTextures(for scenes: RoomScenes) -> (scenes: RoomScenes, dayFrame: MTLTexture, dayWall: MTLTexture, nightFrame: MTLTexture, nightWall: MTLTexture)? {
        if let sceneTextures, sceneTextures.scenes.dayFrame === scenes.dayFrame { return sceneTextures }
        guard let dayFrame = makeTexture(scenes.dayFrame), let dayWall = makeTexture(scenes.dayWall),
              let nightFrame = makeTexture(scenes.nightFrame), let nightWall = makeTexture(scenes.nightWall)
        else { return nil }
        sceneTextures = (scenes, dayFrame, dayWall, nightFrame, nightWall)
        return sceneTextures
    }

    /// The texture of a wall picture, uploaded once while it is in use (the last few are kept).
    private func texture(for picture: RoomPicture) -> MTLTexture? {
        let key = ObjectIdentifier(picture)
        if let cached = photoTextures[key] { return cached.texture }
        guard let image = (picture as? WallPicture)?.image, let texture = makeTexture(image) else { return nil }
        if photoTextures.count >= 3 { photoTextures = [:] }
        photoTextures[key] = (picture, texture)
        return texture
    }

    private func makeTexture(_ image: CGImage) -> MTLTexture? {
        makeTexture(bytes: rgbaBytes(image), width: image.width, height: image.height)
    }

    private func makeTexture(bytes: [UInt8], width: Int, height: Int) -> MTLTexture? {
        let descriptor = MTLTextureDescriptor.texture2DDescriptor(pixelFormat: .rgba8Unorm, width: width, height: height, mipmapped: false)
        descriptor.usage = .shaderRead
        guard let texture = device.makeTexture(descriptor: descriptor) else { return nil }
        bytes.withUnsafeBytes { buffer in
            guard let base = buffer.baseAddress else { return }
            texture.replace(region: MTLRegionMake2D(0, 0, width, height), mipmapLevel: 0, withBytes: base, bytesPerRow: width * 4)
        }
        return texture
    }

    // MARK: - Helpers

    private static func pipeline(_ device: MTLDevice, _ library: MTLLibrary, vertex: String, fragment: String, format: MTLPixelFormat, blended: Bool) -> MTLRenderPipelineState? {
        let descriptor = MTLRenderPipelineDescriptor()
        descriptor.vertexFunction = library.makeFunction(name: vertex)
        descriptor.fragmentFunction = library.makeFunction(name: fragment)
        descriptor.colorAttachments[0].pixelFormat = format
        if blended {
            // Premultiplied colours over what is there.
            let attachment = descriptor.colorAttachments[0]!
            attachment.isBlendingEnabled = true
            attachment.sourceRGBBlendFactor = .one
            attachment.sourceAlphaBlendFactor = .one
            attachment.destinationRGBBlendFactor = .oneMinusSourceAlpha
            attachment.destinationAlphaBlendFactor = .oneMinusSourceAlpha
        }
        do {
            return try device.makeRenderPipelineState(descriptor: descriptor)
        } catch {
            RoomLog.room.warning("Room pipeline \(fragment) failed: \(error)")
            return nil
        }
    }

    /// A quad as a triangle strip: top-left, top-right, bottom-left, bottom-right (uv y down).
    private static func quad(left: Float, top: Float, right: Float, bottom: Float) -> [RoomVertex] {
        [
            RoomVertex(position: SIMD2(left, top), uv: SIMD2(0, 0)),
            RoomVertex(position: SIMD2(right, top), uv: SIMD2(1, 0)),
            RoomVertex(position: SIMD2(left, bottom), uv: SIMD2(0, 1)),
            RoomVertex(position: SIMD2(right, bottom), uv: SIMD2(1, 1)),
        ]
    }

    private static func rgb(_ rgb: UInt32) -> SIMD3<Float> {
        SIMD3(Float((rgb >> 16) & 0xFF), Float((rgb >> 8) & 0xFF), Float(rgb & 0xFF)) / 255
    }

    private static func rect(_ rect: PixelRect?) -> SIMD4<Float> {
        guard let rect else { return .zero }
        return SIMD4(rect.left, rect.top, rect.right, rect.bottom)
    }
}

/// Carries a value the compiler cannot see is safe across (a texture kept for the GPU).
private final class UncheckedBox<Value>: @unchecked Sendable {
    let value: Value

    init(_ value: Value) {
        self.value = value
    }
}
