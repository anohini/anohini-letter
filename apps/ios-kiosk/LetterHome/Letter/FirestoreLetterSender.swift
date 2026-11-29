import FirebaseFirestore
import KioskCore

/// Writes `households/{id}/letters/{letter.day}` (port of Android's `FirestoreLetterSender`)
/// with exactly the fields of the rules (`LetterDocument`); set, so sending a day again
/// overwrites it (the rules let the household's kiosk create and update its letters). Text
/// only: no note, no image, ever.
///
/// Firestore offline persistence keeps the write locally and syncs it when the network
/// returns; until the server acknowledges it, this call stays suspended. A rule denial
/// throws, and the letter is tried again later.
struct FirestoreLetterSender: LetterSender {
    func send(householdId: String, letter: DailyLetter) async throws {
        let document = LetterDocument(letter)
        let data: [String: Any] = [
            LetterFields.text: document.text,
            LetterFields.day: document.day,
            LetterFields.writtenAt: timestamp(document.writtenAt),
            LetterFields.sentAt: FieldValue.serverTimestamp(),
            LetterFields.upAt: document.upAt.map(timestamp) ?? NSNull(),
            LetterFields.source: document.source,
            LetterFields.scene: document.sceneMap ?? NSNull()
        ]
        try await Firestore.firestore()
            .collection(FirestorePaths.households).document(householdId)
            .collection(FirestorePaths.letters).document(document.documentId)
            .setData(data)
    }

    private func timestamp(_ parts: TimestampParts) -> Timestamp {
        Timestamp(seconds: parts.seconds, nanoseconds: parts.nanoseconds)
    }
}

/// The letter goes out once the household is ready (it waits for it), through `sender`.
struct HouseholdLetterOutbox: LetterOutbox {
    let household: HouseholdSession
    let sender: any LetterSender

    func send(_ letter: DailyLetter) async throws {
        try await sender.send(householdId: await householdId(), letter: letter)
    }

    @MainActor
    private func householdId() async throws -> String {
        for await id in household.householdIds() { return id }
        throw CancellationError()
    }
}
