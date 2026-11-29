import Foundation
import Testing
@testable import KioskCore

/// Port of Android's `LastNoteRouteStoreTest`, plus the UserDefaults store (Android's
/// `PrefsLastNoteRouteStore`) and the start of a run (`KioskViewModelNoteRouteTest`).
@Suite("LastNoteRouteStore")
struct LastNoteRouteStoreTests {

    /// A store in memory that counts its writes (Android's `FakeLastNoteRouteStore`).
    private final class MemoryRouteStore: LastNoteRouteStore {
        private(set) var saved: WrittenNoteRoute?
        private(set) var writes: [WrittenNoteRoute] = []

        init(saved: WrittenNoteRoute? = nil) {
            self.saved = saved
        }

        func load() -> WrittenNoteRoute? { saved }

        func save(_ route: WrittenNoteRoute) {
            saved = route
            writes.append(route)
        }
    }

    @Test("a note's route is its source and capture time, never its text")
    func writtenRoute() {
        let entry = CaptionEntry(id: "c1", capturedAtMillis: 1_700, text: "Quiet room.", source: .onDevice)
        #expect(entry.writtenRoute == WrittenNoteRoute(source: .onDevice, atMillis: 1_700))
    }

    @Test("a stored route reads back")
    func readsBack() {
        #expect(decodeWrittenRoute(sourceName: "ON_DEVICE", atMillis: 5) == WrittenNoteRoute(source: .onDevice, atMillis: 5))
        #expect(decodeWrittenRoute(sourceName: "IN_CLOUD", atMillis: 6) == WrittenNoteRoute(source: .inCloud, atMillis: 6))
    }

    @Test("nothing stored, or a damaged entry, reads as no route")
    func damaged() {
        #expect(decodeWrittenRoute(sourceName: nil, atMillis: nil) == nil, "never written")
        #expect(decodeWrittenRoute(sourceName: "ON_DEVICE", atMillis: nil) == nil, "no time with it")
        #expect(decodeWrittenRoute(sourceName: nil, atMillis: 5) == nil, "no route with the time")
        #expect(decodeWrittenRoute(sourceName: "SOMEWHERE", atMillis: 5) == nil, "not a route")
        #expect(decodeWrittenRoute(sourceName: "", atMillis: 5) == nil, "blank")
    }

    @Test("the memory store keeps the last save for the next start")
    func memoryStore() {
        let store = MemoryRouteStore()
        #expect(store.load() == nil)
        store.save(WrittenNoteRoute(source: .onDevice, atMillis: 1))
        store.save(WrittenNoteRoute(source: .inCloud, atMillis: 2))
        #expect(store.load() == WrittenNoteRoute(source: .inCloud, atMillis: 2))
    }

    @Test("after a restart the last note's route is under the clock before any new note; starting writes nothing")
    func atStart() {
        let store = MemoryRouteStore(saved: WrittenNoteRoute(source: .onDevice, atMillis: 42))
        let earlier = store.load()
        #expect(earlier == WrittenNoteRoute(source: .onDevice, atMillis: 42))
        #expect(lastNoteRoute(nil, earlier: earlier) == .onDevice)
        #expect(store.writes.isEmpty, "starting writes nothing")
        #expect(lastNoteRoute(nil, earlier: MemoryRouteStore().load()) == NoteRoute.none, "no note ever written: no patch")
    }

    @Test("the last note's route and time are remembered in user defaults, never its text")
    func userDefaults() throws {
        let suite = "route-tests-\(UInt32.random(in: 0...UInt32.max))"
        let defaults = try #require(UserDefaults(suiteName: suite))
        defer { defaults.removePersistentDomain(forName: suite) }
        let store = UserDefaultsLastNoteRouteStore(defaults: defaults)
        #expect(store.load() == nil, "no note was ever written")
        store.save(WrittenNoteRoute(source: .inCloud, atMillis: 1_700))
        #expect(UserDefaultsLastNoteRouteStore(defaults: defaults).load() == WrittenNoteRoute(source: .inCloud, atMillis: 1_700))
        store.save(WrittenNoteRoute(source: .onDevice, atMillis: 1_800))
        #expect(UserDefaultsLastNoteRouteStore(defaults: defaults).load() == WrittenNoteRoute(source: .onDevice, atMillis: 1_800))
        let stored = defaults.dictionaryRepresentation().filter { $0.key.hasPrefix("lastNote.") }
        #expect(Set(stored.keys) == [UserDefaultsLastNoteRouteStore.sourceKey, UserDefaultsLastNoteRouteStore.atMillisKey])
        defaults.set("SOMEWHERE", forKey: UserDefaultsLastNoteRouteStore.sourceKey)
        #expect(store.load() == nil, "an unknown route is none")
        defaults.set("IN_CLOUD", forKey: UserDefaultsLastNoteRouteStore.sourceKey)
        defaults.removeObject(forKey: UserDefaultsLastNoteRouteStore.atMillisKey)
        #expect(store.load() == nil, "a route without its time is none")
    }
}
