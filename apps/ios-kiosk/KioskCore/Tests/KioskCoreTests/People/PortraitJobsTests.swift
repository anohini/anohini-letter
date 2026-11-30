import Testing
@testable import KioskCore

@Suite("Portrait jobs")
struct PortraitJobsTests {

    @Test("drawings wait in order; one asked for on screen goes first")
    func order() {
        let jobs = PortraitJobs().enqueued("a", first: false).enqueued("b", first: false).enqueued("c", first: true)
        #expect(jobs.queue == ["c", "a", "b"])
        #expect(jobs.running == nil)
    }

    @Test("a person already drawing or waiting is not asked twice")
    func noDuplicates() {
        let jobs = PortraitJobs(running: "a", queue: ["b"])
        #expect(jobs.enqueued("a", first: true) == jobs)
        #expect(jobs.enqueued("b", first: true) == jobs)
        #expect(jobs.isDrawing("a"))
        #expect(jobs.isDrawing("b"))
        #expect(!jobs.isDrawing("c"))
    }

    @Test("one at a time: the next starts only when nothing runs")
    func oneAtATime() throws {
        let waiting = PortraitJobs(queue: ["a", "b"])
        let step = try #require(waiting.next())
        #expect(step.personId == "a")
        #expect(step.jobs == PortraitJobs(running: "a", queue: ["b"]))
        #expect(step.jobs.next() == nil)
        #expect(PortraitJobs().next() == nil)
    }

    @Test("a finished drawing frees the slot; a failure is remembered with its time")
    func finished() {
        let running = PortraitJobs(running: "a", queue: ["b"])
        #expect(running.finished("a", failedAtMillis: nil) == PortraitJobs(queue: ["b"]))
        #expect(running.finished("a", failedAtMillis: 50) == PortraitJobs(queue: ["b"], failures: ["a": 50]))
        #expect(running.finished("b", failedAtMillis: 50) == running)
    }

    @Test("a new drawing clears the person's last failure")
    func retryClearsFailure() {
        let failed = PortraitJobs(failures: ["a": 50, "b": 60])
        #expect(failed.enqueued("a", first: true) == PortraitJobs(queue: ["a"], failures: ["b": 60]))
    }

    @Test("people no longer in the home lose their waiting drawings and failures; a running one stays to finish")
    func keeping() {
        let jobs = PortraitJobs(running: "x", queue: ["a", "b"], failures: ["b": 1, "c": 2])
        #expect(jobs.keeping(["a", "c"]) == PortraitJobs(running: "x", queue: ["a"], failures: ["c": 2]))
    }
}

@Suite("Portrait status")
struct PortraitStatusTests {

    @Test("drawing first, whatever is stored")
    func drawing() {
        #expect(portraitStatus(personId: "a", portrait: fakePortrait("a"), jobs: PortraitJobs(queue: ["a"])) == .drawing)
        #expect(portraitStatus(personId: "a", portrait: nil, jobs: PortraitJobs(running: "a", failures: ["a": 9])) == .drawing)
    }

    @Test("a failure newer than the stored portrait shows; a portrait drawn later wins")
    func failure() {
        let failedAt5 = PortraitJobs(failures: ["a": 5_000])
        #expect(portraitStatus(personId: "a", portrait: nil, jobs: failedAt5) == .failed)
        #expect(portraitStatus(personId: "a", portrait: fakePortrait("a", createdAt: 2_000), jobs: failedAt5) == .failed)
        #expect(portraitStatus(personId: "a", portrait: fakePortrait("a", createdAt: 9_000), jobs: failedAt5) == .drawn)
    }

    @Test("otherwise the portrait, or nothing")
    func drawnOrMissing() {
        #expect(portraitStatus(personId: "a", portrait: fakePortrait("a"), jobs: PortraitJobs()) == .drawn)
        #expect(portraitStatus(personId: "a", portrait: nil, jobs: PortraitJobs()) == .missing)
    }

    @Test("the entries keep the people's order, with their photo, portrait and status")
    func entries() {
        let people = [fakePerson("a", "Hana", face: 1), fakePerson("b", "Ken", face: 2)]
        let entries = personEntries(people: people, portraits: ["b": fakePortrait("b", image: 7)], jobs: PortraitJobs(running: "a"))
        #expect(entries.map(\.name) == ["Hana", "Ken"])
        #expect(entries[0] == PersonEntry(id: "a", name: "Hana", face: fakeJpeg(1), portrait: nil, status: .drawing))
        #expect(entries[1] == PersonEntry(id: "b", name: "Ken", face: fakeJpeg(2), portrait: fakeJpeg(7), status: .drawn))
        #expect(!entries[0].canDrawAgain)
        #expect(entries[1].canDrawAgain)
    }
}
