/*
 * A small, strict JSON reader for the scene answer (port of Android's `letter/SceneJson.kt`):
 * objects, arrays and strings only, which is all a scene holds. Anything else (numbers,
 * true/false/null, comments, unquoted keys, a trailing comma, a repeated key, text after the
 * value) is not a scene answer. It reads UTF-16 units, as Kotlin's `Char`s.
 */

/// A scene answer is never nested deeper than an object holding a list.
private let maxDepth = 4

/// A JSON value a scene answer can hold.
indirect enum SceneJson: Equatable, Sendable {
    case text(String)
    case items([SceneJson])
    case fields([String: SceneJson])
}

private struct NotSceneJson: Error {}

/// `text` as one JSON value of objects, arrays and strings, with only whitespace around it; nil otherwise.
func parseSceneJson(_ text: String) -> SceneJson? {
    let reader = SceneJsonReader(Array(text.utf16))
    guard let (value, end) = try? reader.readValue(0, depth: 0), reader.skipSpace(end) == reader.units.count else { return nil }
    return value
}

private struct SceneJsonReader {
    let units: [UInt16]

    init(_ units: [UInt16]) {
        self.units = units
    }

    func readValue(_ start: Int, depth: Int) throws -> (SceneJson, Int) {
        if depth > maxDepth { throw NotSceneJson() }
        let at = skipSpace(start)
        switch unit(at) {
        case ascii("{"): return try readObject(at + 1, depth: depth)
        case ascii("["): return try readArray(at + 1, depth: depth)
        case ascii("\""):
            let (string, end) = try readString(at + 1)
            return (.text(string), end)
        default: throw NotSceneJson()
        }
    }

    private func readObject(_ start: Int, depth: Int) throws -> (SceneJson, Int) {
        var at = skipSpace(start)
        if unit(at) == ascii("}") { return (.fields([:]), at + 1) }
        var fields: [String: SceneJson] = [:]
        while true {
            at = skipSpace(at)
            guard unit(at) == ascii("\"") else { throw NotSceneJson() }
            let (key, keyEnd) = try readString(at + 1)
            if fields[key] != nil { throw NotSceneJson() }
            at = skipSpace(keyEnd)
            guard unit(at) == ascii(":") else { throw NotSceneJson() }
            let (value, valueEnd) = try readValue(at + 1, depth: depth + 1)
            fields = fields.merging([key: value]) { _, new in new }
            at = skipSpace(valueEnd)
            switch unit(at) {
            case ascii(","): at += 1
            case ascii("}"): return (.fields(fields), at + 1)
            default: throw NotSceneJson()
            }
        }
    }

    private func readArray(_ start: Int, depth: Int) throws -> (SceneJson, Int) {
        var at = skipSpace(start)
        if unit(at) == ascii("]") { return (.items([]), at + 1) }
        var items: [SceneJson] = []
        while true {
            let (item, end) = try readValue(at, depth: depth + 1)
            items = items + [item]
            at = skipSpace(end)
            switch unit(at) {
            case ascii(","): at += 1
            case ascii("]"): return (.items(items), at + 1)
            default: throw NotSceneJson()
            }
        }
    }

    /// The string starting after its opening quote at `start`.
    private func readString(_ start: Int) throws -> (String, Int) {
        var out: [UInt16] = []
        var at = start
        while true {
            guard let c = unit(at) else { throw NotSceneJson() }
            if c == ascii("\"") { return (String(decoding: out, as: UTF16.self), at + 1) }
            if c == ascii("\\") {
                let (escaped, end) = try readEscape(at + 1)
                out.append(escaped)
                at = end
            } else if c < ascii(" ") {
                throw NotSceneJson()
            } else {
                out.append(c)
                at += 1
            }
        }
    }

    private func readEscape(_ at: Int) throws -> (UInt16, Int) {
        guard let c = unit(at) else { throw NotSceneJson() }
        switch c {
        case ascii("\""), ascii("\\"), ascii("/"): return (c, at + 1)
        case ascii("b"): return (0x08, at + 1)
        case ascii("f"): return (0x0C, at + 1)
        case ascii("n"): return (0x0A, at + 1)
        case ascii("r"): return (0x0D, at + 1)
        case ascii("t"): return (0x09, at + 1)
        case ascii("u"):
            let hex = units[min(at + 1, units.count)..<min(at + 5, units.count)]
            guard hex.count == 4, hex.allSatisfy(isHexDigit),
                  let code = UInt16(String(decoding: hex, as: UTF16.self), radix: 16)
            else { throw NotSceneJson() }
            return (code, at + 5)
        default: throw NotSceneJson()
        }
    }

    func skipSpace(_ start: Int) -> Int {
        var at = start
        while at < units.count, [ascii(" "), ascii("\t"), ascii("\n"), ascii("\r")].contains(units[at]) { at += 1 }
        return at
    }

    private func unit(_ at: Int) -> UInt16? {
        at >= 0 && at < units.count ? units[at] : nil
    }
}

private func ascii(_ character: Unicode.Scalar) -> UInt16 {
    UInt16(character.value)
}

private func isHexDigit(_ unit: UInt16) -> Bool {
    (ascii("0")...ascii("9")).contains(unit) || (ascii("a")...ascii("f")).contains(unit) || (ascii("A")...ascii("F")).contains(unit)
}
