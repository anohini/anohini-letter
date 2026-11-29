import Testing
@testable import KioskCore

@Suite("RoomSignal and RoomWait")
struct RoomSignalTests {
    @Test("observers hear of changes only, each value once")
    func distinct() {
        let signal = RoomSignal(0)
        var heard: [Int] = []
        let subscription = signal.observe { heard.append($0) }
        signal.set(0)
        signal.set(1)
        signal.set(1)
        signal.update { $0 + 1 }
        #expect(heard == [1, 2])
        subscription.cancel()
        signal.set(3)
        #expect(heard == [1, 2])
    }

    @Test("an initial observer hears the current value at once")
    func initial() {
        let signal = RoomSignal("a")
        var heard: [String] = []
        let subscription = signal.observe(initial: true) { heard.append($0) }
        #expect(heard == ["a"])
        _ = subscription
    }

    @Test("a released subscription stops")
    func released() {
        let signal = RoomSignal(0)
        var heard: [Int] = []
        do {
            let subscription = signal.observe { heard.append($0) }
            signal.set(1)
            _ = subscription
        }
        signal.set(2)
        #expect(heard == [1])
    }

    @Test("an observer that sets the signal makes every observer hear the latest value, never a stale one")
    func reentrant() {
        let signal = RoomSignal(0)
        var first: [Int] = []
        var second: [Int] = []
        let a = signal.observe { value in
            first.append(value)
            if value == 1 { signal.set(2) }
        }
        let b = signal.observe { second.append($0) }
        signal.set(1)
        #expect(first == [1, 2])
        #expect(second == [2])
        _ = (a, b)
    }

    @Test("a wait holds at once, after a change, or times out")
    func waits() {
        let scheduler = FakeRoomScheduler()
        let signal = RoomSignal(0)
        var results: [Bool] = []
        RoomWait.until({ signal.value == 0 }, watching: [signal]) { results.append($0) }
        #expect(results == [true])
        let later = RoomWait.until({ signal.value == 5 }, watching: [signal], timeoutMillis: 1_000, scheduler: scheduler) { results.append($0) }
        signal.set(3)
        #expect(results == [true])
        signal.set(5)
        #expect(results == [true, true])
        #expect(later.isDone)
        RoomWait.until({ signal.value == 9 }, watching: [signal], timeoutMillis: 1_000, scheduler: scheduler) { results.append($0) }
        scheduler.advance(by: 999)
        #expect(results == [true, true])
        scheduler.advance(by: 1)
        #expect(results == [true, true, false])
        signal.set(9)
        #expect(results == [true, true, false], "nothing after it is done")
    }

    @Test("a cancelled wait never calls back")
    func cancelled() {
        let scheduler = FakeRoomScheduler()
        let signal = RoomSignal(0)
        var called = false
        let wait = RoomWait.until({ signal.value == 1 }, watching: [signal], timeoutMillis: 10, scheduler: scheduler) { _ in called = true }
        wait.cancel()
        signal.set(1)
        scheduler.advance(by: 100)
        #expect(!called)
    }

    @Test("fades overlap: the room stays dark until the last is over, and a cancelled one never runs")
    func fades() {
        let scheduler = FakeRoomScheduler()
        let fade = RoomFade(scheduler: scheduler)
        var ran: [String] = []
        fade.through({ ran.append("a") })
        scheduler.advance(by: 100)
        let second = fade.through({ ran.append("b") })
        #expect(fade.dark.value)
        scheduler.advance(by: roomFadeMillis - 100)
        #expect(ran == ["a"])
        second.cancel()
        scheduler.advance(by: roomFadeSettleMillis)
        #expect(!fade.dark.value)
        scheduler.advance(by: 1_000)
        #expect(ran == ["a"])
    }
}
