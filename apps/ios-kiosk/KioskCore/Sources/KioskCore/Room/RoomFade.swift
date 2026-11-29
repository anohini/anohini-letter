/// The room fades to dark over this long (and back), so a cut is never seen.
public let roomFadeMillis: Int64 = 500

/// Dark this long after the change, so the player shows the new frame before the fade back.
public let roomFadeSettleMillis: Int64 = 300

/// A fade through dark over Ano's room (port of Android's `RoomFade`): `dark` is what the
/// room should fade to; the view animates towards it over `roomFadeMillis`. Used for the
/// wall photo restored or taken down; night and morning cut without it.
public final class RoomFade {
    public let dark = RoomSignal(false)
    private let scheduler: RoomScheduler
    private var active: [ObjectIdentifier: Fade] = [:]

    public init(scheduler: RoomScheduler) {
        self.scheduler = scheduler
    }

    /// Fades to dark, runs `whileDark`, and fades back; `done` once this fade is over. Fades
    /// may overlap (the room stays dark until the last is over). Cancelling the returned
    /// fade ends it: its `whileDark` does not run if it has not yet, and it counts as over.
    @discardableResult
    public func through(_ whileDark: @escaping () -> Void, done: @escaping () -> Void = {}) -> RoomCancellable {
        let fade = Fade(owner: self)
        active[ObjectIdentifier(fade)] = fade
        dark.set(true)
        fade.timers.add(scheduler.after(roomFadeMillis) { [weak self, weak fade] in
            guard let self, let fade, !fade.over else { return }
            whileDark()
            fade.timers.add(self.scheduler.after(roomFadeSettleMillis) { [weak fade] in
                guard let fade, !fade.over else { return }
                fade.end()
                done()
            })
        })
        return fade
    }

    fileprivate func fadeEnded(_ fade: Fade) {
        active[ObjectIdentifier(fade)] = nil
        if active.isEmpty { dark.set(false) }
    }

    fileprivate final class Fade: RoomCancellable {
        weak var owner: RoomFade?
        let timers = RoomCancelBag()
        private(set) var over = false

        init(owner: RoomFade) {
            self.owner = owner
        }

        func end() {
            guard !over else { return }
            over = true
            timers.cancel()
            owner?.fadeEnded(self)
        }

        func cancel() {
            end()
        }
    }
}
