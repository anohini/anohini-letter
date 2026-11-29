import Foundation

/*
 * Debug builds only (the app calls this under `#if DEBUG`): a sample letter for the demo,
 * shown by a long-press on the "first letter" placeholder while Firestore has no letter.
 * It is never written anywhere. Same text and times as Android's debug `SampleLetter.kt`.
 */

public let sampleLetterId = "debug-sample"

/// Built from the synthetic personas in docs/experience.md (the demo video's story).
public let sampleLetterText =
    "Teruko came back from the field around ten and looked at the photo Haruto sent for a while. " +
    "After lunch she rested on the sofa with a cup of tea. " +
    "The cat came to the veranda again."

/// Yesterday's letter, written on the device at 21:30, sent at 6:41 when she was up at 6:40 this morning.
public func sampleLetter(nowMillis: Int64, timeZone: TimeZone) -> DailyLetter {
    let today = LocalDay(millis: nowMillis, timeZone: timeZone)
    let yesterday = today.adding(days: -1)
    return DailyLetter(
        id: sampleLetterId,
        day: yesterday,
        text: sampleLetterText,
        source: .onDevice,
        writtenAtMillis: yesterday.millis(hour: 21, minute: 30, timeZone: timeZone),
        sentAtMillis: today.millis(hour: 6, minute: 41, timeZone: timeZone),
        upAtMillis: today.millis(hour: 6, minute: 40, timeZone: timeZone)
    )
}
