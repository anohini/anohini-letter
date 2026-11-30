import Foundation
import Observation

/// Wait before re-attaching a people or portraits listener after an error.
public let peopleRetryDelayMillis: Int64 = 30_000

/// The home's people on this terminal (owner decisions 2026-11-30): one list shared with the
/// family phones, live from Firestore while paired (`run(householdId:)`); "Add a person"
/// stores the shot the person agreed to and draws their portrait; "Draw again" redraws it
/// from the stored photo; "Forget" deletes the person and their portrait everywhere. At the
/// start of each household run, everyone without a portrait gets one, quietly. Portraits are
/// drawn one at a time (`PortraitJobs`). Nothing is read or written before pairing.
///
/// The iOS terminal has no face naming: the photo is never used on this device, and no name
/// ever goes to the image model (only the style reference, the photo and `characterPrompt()`).
/// Logs carry no names. Main actor only; actions in `PeopleController+Actions.swift`.
@MainActor
@Observable
public final class PeopleController {
    /// In the order they were added.
    public internal(set) var people: [Person] = []
    public internal(set) var portraits: [String: Portrait] = [:]
    public internal(set) var jobs = PortraitJobs()
    public internal(set) var adding = AddPersonState.idle
    /// The paired household this runs on; nil before pairing.
    public internal(set) var householdId: String?

    @ObservationIgnored let repository: any PeopleRepository
    @ObservationIgnored let painter: any PortraitPainter
    /// The drawing every portrait copies (`bundledPortraitStyleReference` in the app); without
    /// it no portrait is drawn, as the prompt speaks of it.
    @ObservationIgnored let styleReference: Data?
    @ObservationIgnored let clock: @MainActor () -> Int64
    @ObservationIgnored let sleep: @MainActor (Int64) async throws -> Void
    @ObservationIgnored let log: @MainActor (String, (any Error)?) -> Void
    /// The first people and portraits snapshots of this run have come; then the backfill runs once.
    @ObservationIgnored var peopleLoaded = false
    @ObservationIgnored var portraitsLoaded = false
    @ObservationIgnored var backfilled = false

    public init(
        repository: any PeopleRepository,
        painter: any PortraitPainter,
        styleReference: Data?,
        clock: @escaping @MainActor () -> Int64 = { currentTimeMillis() },
        sleep: @escaping @MainActor (Int64) async throws -> Void = { millis in
            try await Task.sleep(for: .milliseconds(max(0, millis)))
        },
        log: @escaping @MainActor (String, (any Error)?) -> Void = { _, _ in }
    ) {
        self.repository = repository
        self.painter = painter
        self.styleReference = styleReference
        self.clock = clock
        self.sleep = sleep
        self.log = log
    }

    /// The People screens' list: each person with their photo, portrait and its status.
    public var entries: [PersonEntry] {
        personEntries(people: people, portraits: portraits, jobs: jobs)
    }

    public var personIds: Set<String> { Set(people.map(\.id)) }

    /// Listens to the household's people and portraits until cancelled (re-attaching after an
    /// error); once both have loaded, draws everyone without a portrait.
    public func run(householdId: String) async {
        begin(householdId)
        await withTaskGroup(of: Void.self) { group in
            group.addTask { await self.listenToPeople(householdId) }
            group.addTask { await self.listenToPortraits(householdId) }
        }
    }

    /// A fresh run: what the last household showed goes; drawings still running for it finish unsaved.
    private func begin(_ householdId: String) {
        self.householdId = householdId
        people = []
        portraits = [:]
        jobs = PortraitJobs()
        adding = .idle
        peopleLoaded = false
        portraitsLoaded = false
        backfilled = false
    }

    private func listenToPeople(_ householdId: String) async {
        while !Task.isCancelled {
            do {
                for try await list in repository.people(householdId: householdId) {
                    guard self.householdId == householdId else { return }
                    setPeople(list)
                }
            } catch {
                log("People listener failed; retrying", error)
            }
            guard !Task.isCancelled else { return }
            try? await sleep(peopleRetryDelayMillis)
        }
    }

    private func listenToPortraits(_ householdId: String) async {
        while !Task.isCancelled {
            do {
                for try await map in repository.portraits(householdId: householdId) {
                    guard self.householdId == householdId else { return }
                    portraits = map
                    portraitsLoaded = true
                    backfillOnce()
                }
            } catch {
                log("Portraits listener failed; retrying", error)
            }
            guard !Task.isCancelled else { return }
            try? await sleep(peopleRetryDelayMillis)
        }
    }

    /// The people now (from Firestore): a person no longer there loses their waiting drawing.
    private func setPeople(_ list: [Person]) {
        people = sortedPeople(list)
        jobs = jobs.keeping(personIds)
        peopleLoaded = true
        backfillOnce()
    }

    /// Once per run, after both lists loaded: everyone without a portrait gets one, quietly,
    /// after anything asked for on screen.
    private func backfillOnce() {
        guard peopleLoaded, portraitsLoaded, !backfilled else { return }
        backfilled = true
        let missing = people.filter { portraits[$0.id] == nil && !jobs.isDrawing($0.id) }
        guard !missing.isEmpty else { return }
        log("Drawing \(missing.count) missing portrait(s)", nil)
        jobs = missing.reduce(jobs) { $0.enqueued($1.id, first: false) }
        startNextDrawing()
    }
}

/// The first characters of an ID, for logs (never a name).
func shortId(_ id: String) -> String { String(id.prefix(6)) }
