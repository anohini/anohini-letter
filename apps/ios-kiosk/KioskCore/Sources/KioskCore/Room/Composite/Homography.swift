import Foundation

/// A point in video pixels (origin top-left, y down) or in a unit square.
public struct ClipPoint: Equatable, Sendable {
    public let x: Double
    public let y: Double

    public init(_ x: Double, _ y: Double) {
        self.x = x
        self.y = y
    }
}

/// A picture area: four corners, clockwise from the picture's top-left (in image space, y down).
public struct ClipQuad: Equatable, Sendable {
    public let topLeft: ClipPoint
    public let topRight: ClipPoint
    public let bottomRight: ClipPoint
    public let bottomLeft: ClipPoint

    public init(topLeft: ClipPoint, topRight: ClipPoint, bottomRight: ClipPoint, bottomLeft: ClipPoint) {
        self.topLeft = topLeft
        self.topRight = topRight
        self.bottomRight = bottomRight
        self.bottomLeft = bottomLeft
    }

    /// Mean of the top and bottom edge lengths.
    public var width: Double { (distance(topLeft, topRight) + distance(bottomLeft, bottomRight)) / 2 }

    /// Mean of the left and right edge lengths.
    public var height: Double { (distance(topLeft, bottomLeft) + distance(topRight, bottomRight)) / 2 }

    public var aspect: Double { height > 0 ? width / height : 0 }

    public var corners: [ClipPoint] { [topLeft, topRight, bottomRight, bottomLeft] }
}

private func distance(_ a: ClipPoint, _ b: ClipPoint) -> Double { hypot(b.x - a.x, b.y - a.y) }

private let singularEpsilon = 1e-12

/// A plane projective transform, as a row-major 3 x 3 matrix `m` (port of Android's
/// `Homography`): (x, y) maps to ((m0 x + m1 y + m2) / w, (m3 x + m4 y + m5) / w) with
/// w = m6 x + m7 y + m8.
public struct Homography: Equatable, Sendable {
    public let m: [Double]

    /// Nil unless `m` has 9 values.
    public init?(_ m: [Double]) {
        guard m.count == 9 else { return nil }
        self.m = m
    }

    /// The mapped point; nil where the transform is at infinity.
    public func map(_ p: ClipPoint) -> ClipPoint? {
        let w = m[6] * p.x + m[7] * p.y + m[8]
        if abs(w) < singularEpsilon { return nil }
        return ClipPoint((m[0] * p.x + m[1] * p.y + m[2]) / w, (m[3] * p.x + m[4] * p.y + m[5]) / w)
    }

    /// The inverse transform; nil when this one is singular.
    public func inverse() -> Homography? {
        let (a, b, c, d, e, f, g, h, i) = (m[0], m[1], m[2], m[3], m[4], m[5], m[6], m[7], m[8])
        let co00 = e * i - f * h
        let co01 = -(d * i - f * g)
        let co02 = d * h - e * g
        let det = a * co00 + b * co01 + c * co02
        if abs(det) < singularEpsilon { return nil }
        let adjugate = [
            co00, -(b * i - c * h), b * f - c * e,
            co01, a * i - c * g, -(a * f - c * d),
            co02, -(a * h - b * g), a * e - b * d,
        ]
        return Homography(adjugate.map { $0 / det })
    }

    /// For a shader `float3x3` (Metal, like GLSL, is column-major): the columns' floats in order.
    public func columnMajor() -> [Float] {
        (0..<9).map { index in
            let column = index / 3
            let row = index % 3
            return Float(m[row * 3 + column])
        }
    }

    /// Maps the unit square onto `quad`: (0,0) to its top-left, (1,0) top-right, (1,1)
    /// bottom-right, (0,1) bottom-left (Heckbert's square-to-quad). Nil when the quad is degenerate.
    public static func unitSquareToQuad(_ quad: ClipQuad) -> Homography? {
        let (x0, y0) = (quad.topLeft.x, quad.topLeft.y)
        let (x1, y1) = (quad.topRight.x, quad.topRight.y)
        let (x2, y2) = (quad.bottomRight.x, quad.bottomRight.y)
        let (x3, y3) = (quad.bottomLeft.x, quad.bottomLeft.y)
        let dx3 = x0 - x1 + x2 - x3
        let dy3 = y0 - y1 + y2 - y3
        let matrix: [Double]
        if abs(dx3) < singularEpsilon && abs(dy3) < singularEpsilon {
            matrix = [x1 - x0, x3 - x0, x0, y1 - y0, y3 - y0, y0, 0, 0, 1]
        } else {
            let dx1 = x1 - x2
            let dx2 = x3 - x2
            let dy1 = y1 - y2
            let dy2 = y3 - y2
            let det = dx1 * dy2 - dx2 * dy1
            if abs(det) < singularEpsilon { return nil }
            let g = (dx3 * dy2 - dx2 * dy3) / det
            let h = (dx1 * dy3 - dx3 * dy1) / det
            matrix = [x1 - x0 + g * x1, x3 - x0 + h * x3, x0, y1 - y0 + g * y1, y3 - y0 + h * y3, y0, g, h, 1]
        }
        guard let homography = Homography(matrix), homography.inverse() != nil else { return nil }
        return homography
    }

    /// Maps `quad` onto the unit square (the inverse of `unitSquareToQuad`).
    public static func quadToUnitSquare(_ quad: ClipQuad) -> Homography? {
        unitSquareToQuad(quad)?.inverse()
    }
}
