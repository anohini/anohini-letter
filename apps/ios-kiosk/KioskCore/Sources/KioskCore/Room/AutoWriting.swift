/// Ano writes while the kiosk writes a note (pure; port of Android's `AutoWriting`). When
/// captioning starts and she is idle (target `.idle`), she is asked to write a letter; when
/// the note is finished she is asked to finish: `.letterDone` (she posts the letter into the
/// mailbox and returns to the desk) if the note was sent to the family, a plain return to
/// `.idle` (she puts the pen down) otherwise.
///
/// Only what this started is ended: a pose picked from the menu (including writing itself)
/// is never changed. `active` is true while she writes because of a note.
public struct AutoWriting: Equatable, Sendable {
    public let active: Bool

    public init(active: Bool = false) {
        self.active = active
    }

    /// Captioning started; `state` is the director's. Returns the new state and a request, if any.
    public func onCaptioningStarted(_ state: AnoState) -> (AutoWriting, AnoPose?) {
        if state.target == .idle && !asksToWrite(state) { return (AutoWriting(active: true), .writeLetter) }
        // Already writing (or about to, after the wall frame) because of an earlier note: keep going.
        if active && asksToWrite(state) { return (self, nil) }
        return (AutoWriting(active: false), nil)
    }

    /// The note is finished (`sent` to the family or not, or failed). Returns the new state
    /// and a request, if any. Also when the writing has not started yet (deferred while she
    /// carries the frame): the sending then follows the writing.
    public func onNoteFinished(_ state: AnoState, sent: Bool) -> (AutoWriting, AnoPose?) {
        let request: AnoPose? = active && asksToWrite(state) ? (sent ? .letterDone : .idle) : nil
        return (AutoWriting(active: false), request)
    }

    private func asksToWrite(_ state: AnoState) -> Bool {
        state.target == .writeLetter || state.deferred.contains(.writeLetter)
    }
}
