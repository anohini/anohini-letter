import Testing
@testable import KioskCore

/// Port of Android's `SceneJsonTest`.
@Suite("SceneJson")
struct SceneJsonTests {
    @Test("objects, arrays and strings are read")
    func reads() {
        #expect(
            parseSceneJson(#" { "place" : "sofa", "objects": ["cup","cushion"], "empty": [ ], "nested": {} } "#)
                == .fields([
                    "place": .text("sofa"),
                    "objects": .items([.text("cup"), .text("cushion")]),
                    "empty": .items([]),
                    "nested": .fields([:])
                ])
        )
    }

    @Test("string escapes are read")
    func escapes() {
        #expect(parseSceneJson(#""a\"b\\c\/d\be\ff\ng\rh\tié""#) == .text("a\"b\\c/d\u{08}e\u{0C}f\ng\rh\ti\u{E9}"))
    }

    @Test("anything outside strict JSON of objects, arrays and strings is nothing")
    func strict() {
        for text in [
            "",
            "   ",
            "1",
            "true",
            "null",
            #"{"a": 1}"#,
            #"{"a": null}"#,
            #"{a: "b"}"#,
            "{'a': 'b'}",
            #"{"a": "b",}"#,
            #"["a",]"#,
            #"{"a": "b"} x"#,
            #"{"a": "b"}{}"#,
            #"{"a": "b", "a": "c"}"#,
            #"{"a" "b"}"#,
            #""unterminated"#,
            #""bad \x escape""#,
            #""bad \u12 escape""#,
            #""bad \u-001 escape""#,
            "\"raw\nline break\"",
            "// comment\n{}",
            #"[[[[[["too deep"]]]]]]"#
        ] {
            #expect(parseSceneJson(text) == nil, "\(text)")
        }
    }
}
