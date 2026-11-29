import FamilyCore
import Foundation
import SwiftUI

/*
 * A line drawing in the house style of Ano's pictures (thin ink line, soft colours, plenty
 * of white paper), written as the mockups' SVG: rectangles, circles, ellipses, lines and
 * paths (M L H V C Q Z, absolute and relative). The character screen shows one as its
 * example; the debug demo renders its made-up pictures with it.
 */

/// One shape of a sketch, in the sketch's own units.
struct SketchShape: Sendable {
    enum Kind: Sendable {
        case rect(x: CGFloat, y: CGFloat, width: CGFloat, height: CGFloat, radius: CGFloat = 0)
        case circle(x: CGFloat, y: CGFloat, radius: CGFloat)
        case ellipse(x: CGFloat, y: CGFloat, rx: CGFloat, ry: CGFloat)
        case path(String)
    }

    let kind: Kind
    var fill: Color?
    var stroke: Color?
    var lineWidth: CGFloat = 1.5

    var path: Path {
        switch kind {
        case let .rect(x, y, width, height, radius):
            Path(roundedRect: CGRect(x: x, y: y, width: width, height: height), cornerRadius: radius)
        case let .circle(x, y, radius):
            Path(ellipseIn: CGRect(x: x - radius, y: y - radius, width: 2 * radius, height: 2 * radius))
        case let .ellipse(x, y, rx, ry):
            Path(ellipseIn: CGRect(x: x - rx, y: y - ry, width: 2 * rx, height: 2 * ry))
        case let .path(data):
            svgPath(data)
        }
    }
}

/// A drawing `width` x `height` units, painted in order.
struct Sketch: Sendable {
    let width: CGFloat
    let height: CGFloat
    let shapes: [SketchShape]

    /// The shapes of SVG markup (`rect`, `circle`, `ellipse`, `line`, `path` with `fill`,
    /// `stroke` and `stroke-width`), as the mockups write them.
    init(width: CGFloat, height: CGFloat, svg: String) {
        self.width = width
        self.height = height
        self.shapes = svgShapes(svg)
    }
}

private let elementPattern = try? NSRegularExpression(pattern: "<(rect|circle|ellipse|line|path)\\s([^>]*)>")
private let attributePattern = try? NSRegularExpression(pattern: "([a-z][a-z0-9-]*)=\"([^\"]*)\"")

/// The shapes of SVG markup, in order.
private func svgShapes(_ svg: String) -> [SketchShape] {
    let whole = NSRange(svg.startIndex..., in: svg)
    return (elementPattern?.matches(in: svg, range: whole) ?? []).compactMap { match in
        guard let name = Range(match.range(at: 1), in: svg), let body = Range(match.range(at: 2), in: svg) else { return nil }
        return svgShape(String(svg[name]), attributes: svgAttributes(String(svg[body])))
    }
}

private func svgAttributes(_ text: String) -> [String: String] {
    let whole = NSRange(text.startIndex..., in: text)
    let pairs = (attributePattern?.matches(in: text, range: whole) ?? []).compactMap { match -> (String, String)? in
        guard let key = Range(match.range(at: 1), in: text), let value = Range(match.range(at: 2), in: text) else { return nil }
        return (String(text[key]), String(text[value]))
    }
    return Dictionary(pairs, uniquingKeysWith: { _, last in last })
}

private func svgShape(_ name: String, attributes: [String: String]) -> SketchShape? {
    func number(_ key: String) -> CGFloat { CGFloat(Double(attributes[key] ?? "") ?? 0) }
    let kind: SketchShape.Kind
    switch name {
    case "rect":
        kind = .rect(x: number("x"), y: number("y"), width: number("width"), height: number("height"), radius: number("rx"))
    case "circle":
        kind = .circle(x: number("cx"), y: number("cy"), radius: number("r"))
    case "ellipse":
        kind = .ellipse(x: number("cx"), y: number("cy"), rx: number("rx"), ry: number("ry"))
    case "line":
        kind = .path("M\(number("x1")) \(number("y1")) L\(number("x2")) \(number("y2"))")
    case "path":
        kind = .path(attributes["d"] ?? "")
    default:
        return nil
    }
    let stroke = attributes["stroke"].flatMap(svgColor)
    // SVG fills black when nothing is said; here only shapes without a stroke fill in ink.
    let fill = attributes["fill"].map(svgColor) ?? (stroke == nil ? Palette.deepIndigo : nil)
    let width = attributes["stroke-width"].flatMap(Double.init).map { CGFloat($0) } ?? 1
    return SketchShape(kind: kind, fill: fill, stroke: stroke, lineWidth: width)
}

/// "#RRGGBB" as a colour; "none" (or anything else) as none.
private func svgColor(_ value: String) -> Color? {
    guard value.hasPrefix("#"), value.count == 7, let hex = UInt32(value.dropFirst(), radix: 16) else { return nil }
    return Color(BrandColor(hex: hex))
}

/// A sketch filling its frame (cropped, centred), like `preserveAspectRatio="xMidYMid slice"`.
struct SketchView: View {
    let sketch: Sketch

    var body: some View {
        Canvas { context, size in
            draw(sketch, in: &context, size: size)
        }
    }
}

/// Paints `sketch` scaled to cover `size`, centred.
func draw(_ sketch: Sketch, in context: inout GraphicsContext, size: CGSize) {
    let scale = max(size.width / sketch.width, size.height / sketch.height)
    context.translateBy(x: (size.width - sketch.width * scale) / 2, y: (size.height - sketch.height * scale) / 2)
    context.scaleBy(x: scale, y: scale)
    for shape in sketch.shapes {
        let path = shape.path
        if let fill = shape.fill { context.fill(path, with: .color(fill)) }
        if let stroke = shape.stroke {
            context.stroke(path, with: .color(stroke), style: StrokeStyle(lineWidth: shape.lineWidth, lineCap: .round, lineJoin: .round))
        }
    }
}

/// A sketch as a JPEG `pixelWidth` wide (the demo's made-up pictures go through the same
/// decoding as real ones).
@MainActor
func sketchJPEG(_ sketch: Sketch, pixelWidth: CGFloat) -> Data {
    let size = CGSize(width: pixelWidth, height: pixelWidth * sketch.height / sketch.width)
    let renderer = ImageRenderer(content: SketchView(sketch: sketch).frame(width: size.width, height: size.height))
    renderer.scale = 1
    return renderer.uiImage?.jpegData(compressionQuality: 0.85) ?? Data()
}

/// The path of SVG path data (M L H V C Q Z, upper case absolute, lower case relative).
func svgPath(_ data: String) -> Path {
    var tokens = SVGTokens(data)
    var path = Path()
    var current = CGPoint.zero
    var start = CGPoint.zero
    var command: Character = "M"
    while let next = tokens.peekCommand() ?? (tokens.hasNumber ? command : nil) {
        if tokens.peekCommand() != nil { tokens.skip() }
        command = next
        let relative = command.isLowercase
        func point() -> CGPoint {
            let x = tokens.number(), y = tokens.number()
            return relative ? CGPoint(x: current.x + x, y: current.y + y) : CGPoint(x: x, y: y)
        }
        switch command.uppercased() {
        case "M":
            current = point()
            start = current
            path.move(to: current)
            // Further pairs after a move are lines.
            command = relative ? "l" : "L"
        case "L":
            current = point()
            path.addLine(to: current)
        case "H":
            let x = tokens.number()
            current = CGPoint(x: relative ? current.x + x : x, y: current.y)
            path.addLine(to: current)
        case "V":
            let y = tokens.number()
            current = CGPoint(x: current.x, y: relative ? current.y + y : y)
            path.addLine(to: current)
        case "C":
            let control1 = point(), control2 = point(), end = point()
            path.addCurve(to: end, control1: control1, control2: control2)
            current = end
        case "Q":
            let control = point(), end = point()
            path.addQuadCurve(to: end, control: control)
            current = end
        case "Z":
            path.closeSubpath()
            current = start
        default:
            return path
        }
    }
    return path
}

/// Reads SVG path data: command letters and numbers.
private struct SVGTokens {
    private let characters: [Character]
    private var index = 0

    init(_ data: String) {
        characters = Array(data)
    }

    private mutating func skipSeparators() {
        while index < characters.count, characters[index] == " " || characters[index] == "," || characters[index] == "\n" {
            index += 1
        }
    }

    mutating func peekCommand() -> Character? {
        skipSeparators()
        guard index < characters.count, characters[index].isLetter else { return nil }
        return characters[index]
    }

    mutating func skip() {
        index += 1
    }

    var hasNumber: Bool {
        var probe = self
        probe.skipSeparators()
        guard probe.index < characters.count else { return false }
        let character = probe.characters[probe.index]
        return character.isNumber || character == "-" || character == "."
    }

    mutating func number() -> CGFloat {
        skipSeparators()
        var text = ""
        while index < characters.count {
            let character = characters[index]
            let isSign = character == "-" && text.isEmpty
            guard character.isNumber || character == "." || isSign else { break }
            text.append(character)
            index += 1
        }
        return CGFloat(Double(text) ?? 0)
    }
}
