import Foundation
import Testing
@testable import KioskCore

/// Port of Android's `LetterPromptTest`, plus the whole prompt word for word.
@Suite("LetterPrompt")
struct LetterPromptTests {
    private func note(_ hour: Int, _ minute: Int, _ text: String, id: String? = nil) -> DayNote {
        DayNote(id: id ?? "\(hour):\(minute)", capturedAtMillis: letterAt(letterDay, hour, minute), text: text, source: .onDevice)
    }

    @Test("note lines carry the local time and are in time order")
    func timeOrder() {
        let lines = noteLines(
            [
                note(10, 5, "Someone seems to be coming back in with a basket."),
                note(7, 40, "Someone seems to be making tea in the kitchen.")
            ],
            timeZone: letterZone
        )
        #expect(lines == [
            "07:40 (morning) Someone seems to be making tea in the kitchen.",
            "10:05 (morning) Someone seems to be coming back in with a basket."
        ])
    }

    @Test("repeated notes in a row are given once, and blank ones not at all")
    func repeats() {
        let lines = noteLines(
            [
                note(9, 0, "Someone seems to be reading on the sofa."),
                note(9, 10, "someone seems to be reading on the sofa"),
                note(9, 20, "   "),
                note(9, 30, "The room seems quiet."),
                note(9, 40, "Someone seems to be reading on the sofa.")
            ],
            timeZone: letterZone
        )
        #expect(lines == [
            "09:00 (morning) Someone seems to be reading on the sofa.",
            "09:30 (morning) The room seems quiet.",
            "09:40 (morning) Someone seems to be reading on the sofa."
        ])
    }

    @Test("each note line carries the part of the day its local time falls in")
    func partsOfDay() {
        let lines = noteLines(
            [
                note(3, 59, "The room seems dark."),
                note(10, 59, "Someone seems to be at the window."),
                note(12, 0, "Someone seems to be eating."),
                note(13, 0, "Someone seems to be reading."),
                note(17, 33, "Someone seems to be cooking."),
                note(21, 0, "The room seems quiet.")
            ],
            timeZone: letterZone
        )
        #expect(lines == [
            "03:59 (night) The room seems dark.",
            "10:59 (morning) Someone seems to be at the window.",
            "12:00 (around noon) Someone seems to be eating.",
            "13:00 (afternoon) Someone seems to be reading.",
            "17:33 (evening) Someone seems to be cooking.",
            "21:00 (night) The room seems quiet."
        ])
    }

    @Test("the prompt gives no clock time of its own, only the part of the day words")
    func noExampleTime() {
        for people in [LetterPeople.asInNotes, .anonymous] {
            let prompt = letterPrompt([], people: people)
            #expect(!LetterRegex("\\d:\\d|o'clock|around ten").contains(in: prompt))
            for words in ["\"in the morning\"", "\"around noon\"", "\"in the afternoon\"", "\"in the evening\"", "\"at night\""] {
                #expect(prompt.contains(words), "missing: \(words)")
            }
            #expect(prompt.contains("Never write a clock time"))
            #expect(prompt.contains("never give a time the notes do not show"))
            #expect(prompt.contains("if unsure, leave the time out"))
        }
    }

    @Test("whitespace inside a note becomes single spaces")
    func whitespace() {
        #expect(noteLines([note(8, 0, "Someone\tseems to be\n at the table.")], timeZone: letterZone) == ["08:00 (morning) Someone seems to be at the table."])
    }

    @Test("a long day is thinned evenly, keeping the first and the last note")
    func thinned() {
        let notes = (0..<50).map { note(5 + $0 / 4, ($0 % 4) * 15, "Note number \($0).", id: "n\($0)") }
        let lines = noteLines(notes, timeZone: letterZone, maxNotes: 5)
        #expect(lines.count == 5)
        #expect(lines.first?.hasSuffix("Note number 0.") == true)
        #expect(lines.last?.hasSuffix("Note number 49.") == true)
    }

    @Test("the notes are cut to a character budget, keeping the first and the last")
    func budget() {
        let notes = (0..<10).map { note(8 + $0, 0, "A note of some length, number \($0).", id: "n\($0)") }
        let lines = noteLines(notes, timeZone: letterZone, maxChars: 130)
        #expect(lines.joined(separator: "\n").count <= 130)
        #expect(lines.first?.hasSuffix("number 0.") == true)
        #expect(lines.last?.hasSuffix("number 9.") == true)
    }

    @Test("the prompt lists the notes, then asks for the letter")
    func listsNotes() {
        let prompt = letterPrompt(["07:40 Someone seems to be making tea.", "10:05 Someone seems to be back."], people: .asInNotes)
        #expect(prompt.contains("Notes:\n07:40 Someone seems to be making tea.\n10:05 Someone seems to be back.\n"))
        #expect(prompt.trimmed.hasSuffix("Letter:"))
    }

    @Test("the prompt carries Ano's voice rules")
    func voiceRules() {
        let prompt = letterPrompt(["07:40 Someone seems to be making tea."], people: .asInNotes)
        for rule in [
            "3 to 5 short sentences",
            "third person",
            "\"seemed to\"",
            "Never make medical, health, safety, mood, or facial-expression judgments",
            "Leave out bathing, dressing, the toilet, the bedroom",
            "End with one small thing",
            "Never ask the family to do anything",
            "No greeting, no title, no list, no signature"
        ] {
            #expect(prompt.contains(rule), "missing: \(rule)")
        }
    }

    @Test("on the device people are named as the notes name them, in the cloud never")
    func people() {
        let onDevice = letterPrompt(["07:40 Teruko seems to be making tea."], people: .asInNotes)
        #expect(onDevice.contains("Refer to people the way the notes do"))
        #expect(onDevice.contains("Never use any other name."))
        let cloud = letterPrompt(["07:40 Someone seems to be making tea."], people: .anonymous)
        #expect(cloud.contains("Refer to people only as \"someone\" or \"a person\""))
        #expect(!cloud.contains("the way the notes do"))
    }

    @Test("registered names are taken out of notes for the cloud")
    func names() {
        let names = ["Teruko", "Mom"]
        #expect(withoutNames("Teruko seems to be making tea.", names) == "Someone seems to be making tea.")
        #expect(withoutNames("teruko seems to be reading Mom's book.", names) == "Someone seems to be reading someone's book.")
        #expect(withoutNames("Terukoo seems to be here.", names) == "Terukoo seems to be here.")
        #expect(withoutNames("Teruko seems to be here.", []) == "Teruko seems to be here.")
    }

    @Test("a day without notes gets the one-line quiet letter")
    func quietDay() {
        #expect(quietDayLetter.filter { $0 == "." }.count == 1)
        #expect(quietDayLetter.contains("quiet day"))
    }

    @Test("the whole prompt is Android's, word for word")
    func wholePrompt() {
        let expected = """
            Write a short letter to a family about one day at home, using only the notes below. \
            The notes were written during the day by a small terminal in the home; each starts with its local time \
            and the part of the day it falls in.

            How to write it:
            - 3 to 5 short sentences in plain English, as one paragraph. No greeting, no title, no list, no signature.
            - Warm and specific: choose a few real moments from the notes. Never add anything the notes do not say.
            - Take when a moment happened only from its own note, and say it in plain words for the part of the day \
            given with that note: "in the morning", "around noon", "in the afternoon", "in the evening", \
            or "at night". Never write a clock time, never give a time the notes do not show, and if unsure, \
            leave the time out.
            - Write in the third person. Refer to people only as "someone" or "a person", and never use a name.
            - Use soft wording such as "seemed to"; never state anything as certain.
            - Never make medical, health, safety, mood, or facial-expression judgments, and never guess anyone's age.
            - Leave out bathing, dressing, the toilet, the bedroom, and anything that could embarrass the person.
            - If the same thing happened many times, mention it once. Do not count people, and do not mention \
            the notes, the terminal, or a camera.
            - If the notes only say the room was empty or quiet, say it seemed to be a quiet day.
            - End with one small thing from the day that would be nice to talk about, written as a plain statement. \
            Never ask the family to do anything: no requests, no advice, no questions.

            Notes:
            17:33 (evening) Someone seems to be making tea.

            Letter:
            """
        #expect(letterPrompt(["17:33 (evening) Someone seems to be making tea."], people: .anonymous) == expected)
        let onDevice = letterPrompt(["17:33 (evening) Someone seems to be making tea."], people: .asInNotes)
        #expect(onDevice == expected.replacingOccurrences(
            of: "Refer to people only as \"someone\" or \"a person\", and never use a name.",
            with: "Refer to people the way the notes do: use a name only where the notes use it, and otherwise "
                + "\"someone\" or \"a person\". Never use any other name."
        ))
    }
}
