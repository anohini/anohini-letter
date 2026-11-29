/// The photo chosen on the sending screen: resized right after it was picked and held in
/// memory only, until it is sent or cleared. Never written to disk, never uploaded before Send.
public struct ChosenPhoto: Equatable, Sendable, Identifiable {
    public let id: String
    public let photo: EncodedPhoto

    public init(id: String, photo: EncodedPhoto) {
        self.id = id
        self.photo = photo
    }
}

/// The sending screen as steps (owner, 2026-11-29: "separate choosing the picture from
/// sending it"): a photo is chosen and shown first, the homes are chosen, and only "Send"
/// sends it. After a send that reached every home (or left it to the offline queue) the
/// form starts over with a short confirmation; a home that was missed keeps the photo, with
/// only that home chosen, to try again. Nothing changes while sending. Immutable.
public struct SendForm: Equatable, Sendable {
    public let photo: ChosenPhoto?
    /// The latest picked photo is being read and resized.
    public let isPreparing: Bool
    public let isSending: Bool
    public let targets: SendTargets
    /// The confirmation, or why a photo cannot be sent.
    public let message: String?
    /// Counts the picks: a slower earlier pick that finishes after a later one is ignored.
    public let pick: Int
    /// The homes chosen when the screen opened, for starting over.
    private let start: SendTargets

    public init(targets: SendTargets) {
        self.init(photo: nil, isPreparing: false, isSending: false, targets: targets, message: nil, pick: 0, start: targets)
    }

    private init(photo: ChosenPhoto?, isPreparing: Bool, isSending: Bool, targets: SendTargets, message: String?, pick: Int, start: SendTargets) {
        self.photo = photo
        self.isPreparing = isPreparing
        self.isSending = isSending
        self.targets = targets
        self.message = message
        self.pick = pick
        self.start = start
    }

    /// A photo is ready, a home is chosen, and nothing is under way.
    public var canSend: Bool {
        photo != nil && !isPreparing && !isSending && targets.canSend
    }

    /// A photo was picked ("Choose a photo" or "Change"): it is read and resized next. The
    /// photo shown so far stays until the new one is ready.
    public func picking() -> SendForm {
        guard !isSending else { return self }
        return SendForm(photo: photo, isPreparing: true, isSending: false, targets: targets, message: nil, pick: pick + 1, start: start)
    }

    /// The photo of pick `pick` is resized (shown as `id`), or cannot be sent (the one before
    /// stays). Ignored unless it is the latest pick still being prepared.
    public func prepared(_ preparation: PhotoPreparation, pick: Int, id: String) -> SendForm {
        guard isPreparing, pick == self.pick else { return self }
        switch preparation {
        case let .ready(encoded):
            return SendForm(photo: ChosenPhoto(id: id, photo: encoded), isPreparing: false, isSending: false, targets: targets, message: nil, pick: pick, start: start)
        case let .failed(error):
            return SendForm(photo: photo, isPreparing: false, isSending: false, targets: targets, message: photoPrepareMessage(error), pick: pick, start: start)
        }
    }

    /// The cross: no photo (a pick still being prepared is dropped too).
    public func clearingPhoto() -> SendForm {
        guard !isSending else { return self }
        return SendForm(photo: nil, isPreparing: false, isSending: false, targets: targets, message: nil, pick: pick + 1, start: start)
    }

    /// A home chip tapped.
    public func toggling(_ householdId: String) -> SendForm {
        guard !isSending else { return self }
        return SendForm(photo: photo, isPreparing: isPreparing, isSending: false, targets: targets.toggling(householdId), message: message, pick: pick, start: start)
    }

    /// The homes still on the phone (one removed meanwhile is dropped).
    public func within(_ list: HomeList) -> SendForm {
        SendForm(photo: photo, isPreparing: isPreparing, isSending: isSending, targets: targets.within(list), message: message, pick: pick, start: start.within(list))
    }

    /// "Send" tapped: ignored unless `canSend`.
    public func sending() -> SendForm {
        guard canSend else { return self }
        return SendForm(photo: photo, isPreparing: false, isSending: true, targets: targets, message: nil, pick: pick, start: start)
    }

    /// The send finished: start over with the confirmation, or (a home was missed) keep the
    /// photo with only the missed homes chosen. Ignored unless sending.
    public func sent(_ result: PhotoSendResult) -> SendForm {
        guard isSending else { return self }
        let message = photoSendMessage(result, homes: targets.homes)
        guard !result.failed.isEmpty else {
            return SendForm(photo: nil, isPreparing: false, isSending: false, targets: start, message: message, pick: pick, start: start)
        }
        let retry = targets.keepingChosen(result.failed)
        return SendForm(photo: photo, isPreparing: false, isSending: false, targets: retry, message: message, pick: pick, start: start)
    }

    /// A message of its own (a sent photo removed from the frame).
    public func withMessage(_ message: String) -> SendForm {
        SendForm(photo: photo, isPreparing: isPreparing, isSending: isSending, targets: targets, message: message, pick: pick, start: start)
    }
}
