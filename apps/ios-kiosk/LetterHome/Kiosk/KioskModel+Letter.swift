import Foundation
import KioskCore

/// Ano's daily letter in the kiosk (Android's `KioskViewModel.runLetters`, `writeLetterNow`,
/// `sendLetterNow` and `letters?.keep`): every caption written is kept as a note on the
/// kiosk only, sent to the family or not; the letter follows the room's night and morning
/// (the room reports its phase); its files are read and written off the main thread (the
/// `DailyLetters` actor). The debug line shows its state (counts and days, never its text),
/// and `lettersSent` tells the room to post each letter delivered.
extension KioskModel {

    /// Starts the letter once, for the life of the app.
    func startLetters() {
        guard letterTasks.isEmpty, let letters = dependencies.letters else { return }
        let phases = roomPhases
        letterTasks = [
            Task { await letters.run(phases: phases) },
            Task { [weak self] in
                for await progress in letters.progress {
                    self?.apply(progress)
                }
            }
        ]
    }

    /// The room's phase (its night and morning): the letter is written once the night has
    /// settled and sent in the morning.
    func roomPhaseChanged(_ phase: RoomPhase) {
        roomPhaseFeed.yield(phase)
    }

    /// Every note goes into the day's letter, sent to the family or not (kept on the kiosk
    /// only); its route (and time, never its text) is remembered for the route patch after a
    /// restart, until the next note.
    func keepNote(_ entry: CaptionEntry) {
        dependencies.routeStore.save(entry.writtenRoute)
        guard let letters = dependencies.letters else { return }
        Task { await letters.keep(entry) }
    }

    /// Debug only: Ano writes the daily letter now, from today's notes so far (they are then deleted).
    func writeLetterNow() {
        guard let letters = dependencies.letters else { return }
        KioskLog.letter.info("Debug: write the letter now")
        Task { await letters.writeNow() }
    }

    /// Debug only: the waiting letter goes out now, as if the morning were now.
    func sendLetterNow() {
        guard let letters = dependencies.letters else { return }
        KioskLog.letter.info("Debug: send the letter now")
        Task { await letters.sendNow() }
    }
}
