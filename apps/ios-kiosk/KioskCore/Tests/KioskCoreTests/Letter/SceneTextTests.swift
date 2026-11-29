import Testing
@testable import KioskCore

/// Port of Android's `SceneTextTest`.
@Suite("SceneText")
struct SceneTextTests {
    private let letter = "In the afternoon, Teruko seemed to rest on the sofa with a cup of tea and her cushions. "
        + "Around ten she seemed to come back from the field with a basket. "
        + "The cat came to the veranda again, and she watched TV for a while."

    private func answer(
        place: String = "sofa",
        activity: String = "resting with tea",
        objects: [String] = ["cup", "cushion"],
        timeOfDay: String = "afternoon"
    ) -> String {
        let list = objects.map { "\"\($0)\"" }.joined(separator: ", ")
        return #"{"place": "\#(place)", "activity": "\#(activity)", "objects": [\#(list)], "timeOfDay": "\#(timeOfDay)"}"#
    }

    private let restingOnTheSofa = LetterScene(place: "sofa", activity: "resting with tea", objects: ["cup", "cushion"], timeOfDay: .afternoon)

    private func scene(_ raw: String?, _ text: String? = nil, names: [String] = []) -> LetterScene? {
        sceneFrom(raw, letterText: text ?? letter, names: names)
    }

    private func withObjects(_ base: LetterScene, _ objects: [String]) -> LetterScene {
        LetterScene(place: base.place, activity: base.activity, objects: objects, timeOfDay: base.timeOfDay)
    }

    @Test("a valid answer about a moment the letter mentions is the scene")
    func valid() {
        #expect(scene(answer()) == restingOnTheSofa)
    }

    @Test("a scene may have no objects")
    func noObjects() {
        #expect(scene(answer(objects: [])) == withObjects(restingOnTheSofa, []))
    }

    @Test("every time of day is read")
    func timesOfDay() {
        for time in TimeOfDay.allCases {
            #expect(scene(answer(timeOfDay: time.wire))?.timeOfDay == time)
        }
    }

    @Test("an answer in a code fence is read")
    func fenced() {
        #expect(scene("```json\n\(answer())\n```") == restingOnTheSofa)
        #expect(scene("```\n\(answer())\n```") == restingOnTheSofa)
        #expect(scene("  \(answer())  \n") == restingOnTheSofa)
    }

    @Test("anything but one JSON object is no scene")
    func notOneObject() {
        let raws: [String?] = [
            nil,
            "",
            "   ",
            "{}",
            "[]",
            "null",
            "\"sofa\"",
            "sofa, resting with tea",
            "Here is the scene: \(answer())",
            "\(answer()) I hope this helps.",
            String(answer().dropLast()),
            #"{place: "sofa", activity: "resting with tea", objects: [], timeOfDay: "afternoon"}"#
        ]
        for raw in raws {
            #expect(scene(raw) == nil, "\(raw ?? "nil")")
        }
    }

    @Test("the keys must be exactly the four")
    func exactKeys() {
        #expect(scene(#"{"place": "sofa", "activity": "resting with tea", "objects": []}"#) == nil)
        #expect(scene(#"{"place": "sofa", "activity": "resting with tea", "objects": [], "timeOfDay": "afternoon", "mood": "calm"}"#) == nil)
        #expect(scene(#"{"Place": "sofa", "activity": "resting with tea", "objects": [], "timeOfDay": "afternoon"}"#) == nil)
    }

    @Test("each field must have its type")
    func types() {
        for raw in [
            #"{"place": 1, "activity": "resting with tea", "objects": [], "timeOfDay": "afternoon"}"#,
            #"{"place": null, "activity": "resting with tea", "objects": [], "timeOfDay": "afternoon"}"#,
            #"{"place": "sofa", "activity": ["resting"], "objects": [], "timeOfDay": "afternoon"}"#,
            #"{"place": "sofa", "activity": "resting with tea", "objects": "cup", "timeOfDay": "afternoon"}"#,
            #"{"place": "sofa", "activity": "resting with tea", "objects": null, "timeOfDay": "afternoon"}"#,
            #"{"place": "sofa", "activity": "resting with tea", "objects": [1], "timeOfDay": "afternoon"}"#,
            #"{"place": "sofa", "activity": "resting with tea", "objects": [], "timeOfDay": 3}"#
        ] {
            #expect(scene(raw) == nil, "\(raw)")
        }
    }

    @Test("more than three objects is no scene")
    func tooManyObjects() {
        #expect(scene(answer(objects: ["cup", "cushion", "tea", "sofa"])) == nil)
    }

    @Test("fields are made lower-case and single-spaced, without a full stop")
    func normalized() {
        let normalized = scene(answer(place: " Kitchen  Table ", activity: "Resting with Tea.", objects: ["CUP"]), "\(letter) She had lunch at the kitchen table.")
        #expect(normalized == LetterScene(place: "kitchen table", activity: "resting with tea", objects: ["cup"], timeOfDay: .afternoon))
        #expect(scene(answer(timeOfDay: "Evening"))?.timeOfDay == .evening)
    }

    @Test("a field over 40 characters is no scene")
    func tooLong() {
        let long = "resting with tea " + String(repeating: "and more tea ", count: 3)
        #expect(scene(answer(activity: long.trimmed), "\(letter) And more tea and more tea.") == nil)
        #expect(scene(answer(objects: ["cup " + String(repeating: "of tea ", count: 6)])) == nil)
        let exactly40 = "resting with tea" + String(repeating: " and tea", count: 3)
        #expect(exactly40.count == 40)
        #expect(scene(answer(activity: exactly40))?.activity == exactly40)
    }

    @Test("an empty field or one with digits or punctuation is no scene")
    func badCharacters() {
        #expect(scene(answer(place: "")) == nil)
        #expect(scene(answer(activity: "   ")) == nil)
        #expect(scene(answer(objects: [""])) == nil)
        #expect(scene(answer(place: "...")) == nil)
        #expect(scene(answer(objects: ["2 cups"])) == nil)
        #expect(scene(answer(activity: "resting; with tea")) == nil)
        #expect(scene(answer(activity: "resting with tea!")) == nil)
        #expect(scene(answer(place: #"sofa é"#)) == nil)
    }

    @Test("an unknown time of day is no scene")
    func unknownTime() {
        for time in ["noon", "", "dawn", "late afternoon", "morning and evening"] {
            #expect(scene(answer(timeOfDay: time)) == nil, "\(time)")
        }
    }

    @Test("an off-limits word anywhere is no scene")
    func offLimits() {
        let words = [
            "bath", "bathing", "shower", "toilet", "bedroom", "bed", "sleeping", "asleep", "napping",
            "dressing", "undressing", "getting dressed", "clothes", "nightwear", "pajamas", "naked",
            "medicine", "medical", "hospital", "doctor", "crying", "tears", "sad", "sick", "tired", "lonely",
            "lying down", "wheelchair"
        ]
        for word in words {
            let text = "\(letter) Later there was \(word)."
            #expect(scene(answer(activity: "resting with tea \(word)"), text) == nil, "activity \(word)")
            #expect(scene(answer(place: "sofa \(word)"), text) == nil, "place \(word)")
            #expect(scene(answer(objects: ["cup", word]), text) == nil, "object \(word)")
        }
    }

    @Test("an activity whose things the letter does not mention is no scene")
    func unmentionedActivity() {
        #expect(scene(answer(activity: "resting with coffee")) == nil, "coffee is not in the letter")
        #expect(scene(answer(activity: "reading a book")) == nil, "nor is a book")
        #expect(scene(answer(activity: "gardening")) == nil, "nor gardening")
        #expect(scene(answer(activity: "with the")) == nil, "only small words")
    }

    @Test("an activity matches the letter's words in any form")
    func anyForm() {
        #expect(scene(answer(place: "veranda", activity: "coming back from the field"))?.activity == "coming back from the field")
        #expect(scene(answer(activity: "resting"))?.activity == "resting")
        #expect(scene(answer(activity: "watching tv"))?.activity == "watching tv")
        #expect(scene(answer(activity: "having tea"))?.activity == "having tea")
        #expect(scene(answer(place: "veranda", activity: "watching the cat"))?.activity == "watching the cat")
    }

    @Test("a place the letter does not mention becomes home, the scene stays")
    func genericPlace() {
        let atHome = LetterScene(place: sceneGenericPlace, activity: "resting with tea", objects: ["cup", "cushion"], timeOfDay: .afternoon)
        #expect(scene(answer(place: "kitchen table")) == atHome)
        #expect(scene(answer(place: "garden sofa"))?.place == "home", "both words must be there")
        #expect(scene(answer(place: "veranda"))?.place == "veranda")
        #expect(scene(answer(place: "Living Room"), "\(letter) Later she was in the living room.")?.place == "living room")
    }

    @Test("an off-limits or named place is still no scene, not home")
    func badPlace() {
        #expect(scene(answer(place: "bedroom")) == nil)
        #expect(scene(answer(place: "haruto's room"), "\(letter) She looked at the photo from Haruto.") == nil)
        #expect(scene(answer(place: "2nd floor")) == nil)
    }

    @Test("objects the letter does not mention are dropped, the scene stays")
    func unmentionedObjects() {
        #expect(scene(answer(objects: ["cup", "newspaper", "cushions"]))?.objects == ["cup", "cushions"])
    }

    @Test("a repeated object is kept once")
    func repeatedObject() {
        #expect(scene(answer(objects: ["cup", "Cup"]))?.objects == ["cup"])
    }

    @Test("a registered name anywhere is no scene, in any case")
    func registeredName() {
        let names = ["Teruko", "Aunt May"]
        #expect(scene(answer(activity: "teruko resting with tea"), names: names) == nil)
        #expect(scene(answer(objects: ["teruko"]), names: names) == nil)
        #expect(scene(answer(place: "aunt may sofa"), "\(letter) Aunt May's sofa.", names: names) == nil)
        #expect(scene(answer(), names: names) == restingOnTheSofa)
    }

    @Test("a word the letter only writes as a name is no scene, even when not registered")
    func unregisteredName() {
        let text = "Someone seemed to rest on the sofa with a photo from Haruto. She looked at Haruto's photo again."
        #expect(scene(answer(activity: "looking at haruto photo", objects: []), text) == nil)
        #expect(scene(answer(activity: "resting", objects: ["haruto"]), text) == nil)
        #expect(
            scene(answer(activity: "looking at the photo", objects: ["photo"]), text)
                == LetterScene(place: "sofa", activity: "looking at the photo", objects: ["photo"], timeOfDay: .afternoon)
        )
    }

    @Test("the quiet day has no scene")
    func quietDay() {
        #expect(sceneFrom("{}", letterText: quietDayLetter) == nil)
        #expect(scene(answer(place: "home", activity: "watching tv", objects: []), "It seems to have been a quiet day.") == nil)
    }

    @Test("words are compared by their stem")
    func stems() {
        #expect(stem("rest") == stem("resting"))
        #expect(stem("rest") == stem("rested"))
        #expect(stem("sit") == stem("sitting"))
        #expect(stem("make") == stem("making"))
        #expect(stem("cup") == stem("cups"))
        #expect(stem("dish") == stem("dishes"))
        #expect(stem("glass") == stem("glasses"))
        #expect(stem("story") == stem("stories"))
        #expect(stem("water") == stem("watering"))
        #expect(stem("photo") == stem("photo's"))
        #expect(stem("fall") == stem("falling"))
    }
}
