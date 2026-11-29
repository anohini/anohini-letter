/// Choosing photos on a home's photos screen to take them off her frame: "Choose" (or a
/// long-press on a photo, which is chosen at once) starts it, a tap chooses a photo or lets
/// it go, "Choose all" / "Choose none", "Cancel" ends it. Taking them off shows progress and
/// changes nothing meanwhile; afterwards choosing ends, or (some could not be taken off) the
/// photos still there stay chosen with a calm line. Immutable.
public struct PhotoChoosing: Equatable, Sendable {
    public let isChoosing: Bool
    public let chosen: Set<String>
    /// The photos being taken off, in the screen's order; empty when nothing is under way.
    public let removingIds: [String]
    /// After taking photos off: what could not be done, or what waits for the connection.
    public let message: String?

    public init() {
        self.init(isChoosing: false, chosen: [], removingIds: [], message: nil)
    }

    private init(isChoosing: Bool, chosen: Set<String>, removingIds: [String], message: String?) {
        self.isChoosing = isChoosing
        self.chosen = chosen
        self.removingIds = removingIds
        self.message = message
    }

    public var isRemoving: Bool { !removingIds.isEmpty }
    public var count: Int { chosen.count }

    /// The red button is on: choosing, at least one chosen, nothing under way.
    public var canTakeOff: Bool { isChoosing && !chosen.isEmpty && !isRemoving }

    public func isChosen(_ photoId: String) -> Bool {
        chosen.contains(photoId)
    }

    /// The chosen photos in the order of `ids` (the screen's, newest first).
    public func chosenIds(in ids: [String]) -> [String] {
        ids.filter(chosen.contains)
    }

    /// "Choose": choosing, none chosen yet.
    public func choosing() -> PhotoChoosing {
        guard !isRemoving else { return self }
        return PhotoChoosing(isChoosing: true, chosen: isChoosing ? chosen : [], removingIds: [], message: nil)
    }

    /// A long-press on a photo: choosing, with that photo chosen (never let go by it).
    public func choosing(with photoId: String) -> PhotoChoosing {
        guard !isRemoving else { return self }
        return PhotoChoosing(isChoosing: true, chosen: (isChoosing ? chosen : []).union([photoId]), removingIds: [], message: nil)
    }

    /// "Cancel": no longer choosing, none chosen.
    public func cancelled() -> PhotoChoosing {
        isRemoving ? self : PhotoChoosing()
    }

    /// A tap on a photo while choosing: chosen, or let go.
    public func toggling(_ photoId: String) -> PhotoChoosing {
        guard isChoosing, !isRemoving else { return self }
        let next = chosen.contains(photoId) ? chosen.subtracting([photoId]) : chosen.union([photoId])
        return PhotoChoosing(isChoosing: true, chosen: next, removingIds: [], message: nil)
    }

    /// "Choose all": every photo of `ids`.
    public func choosingAll(_ ids: [String]) -> PhotoChoosing {
        guard isChoosing, !isRemoving else { return self }
        return PhotoChoosing(isChoosing: true, chosen: Set(ids), removingIds: [], message: nil)
    }

    /// "Choose none".
    public func choosingNone() -> PhotoChoosing {
        guard isChoosing, !isRemoving else { return self }
        return PhotoChoosing(isChoosing: true, chosen: [], removingIds: [], message: nil)
    }

    /// Only the photos still on the screen stay chosen (one taken off meanwhile drops out).
    public func within(_ ids: [String]) -> PhotoChoosing {
        PhotoChoosing(isChoosing: isChoosing, chosen: chosen.intersection(ids), removingIds: removingIds, message: message)
    }

    /// Asked and agreed: the chosen photos (in the order of `ids`) are being taken off.
    /// Ignored unless `canTakeOff`.
    public func removing(in ids: [String]) -> PhotoChoosing {
        let removing = chosenIds(in: ids)
        guard canTakeOff, !removing.isEmpty else { return self }
        return PhotoChoosing(isChoosing: true, chosen: chosen, removingIds: removing, message: nil)
    }

    /// They were taken off (or wait for the connection): choosing ends, with a line for those
    /// waiting. Some could not be: those stay chosen to try again. Ignored unless removing.
    public func removed(_ result: PhotoRemoveResult) -> PhotoChoosing {
        guard isRemoving else { return self }
        let message = photoRemoveMessage(result)
        guard !result.failed.isEmpty else {
            return PhotoChoosing(isChoosing: false, chosen: [], removingIds: [], message: message)
        }
        return PhotoChoosing(isChoosing: true, chosen: Set(result.failed), removingIds: [], message: message)
    }
}

/// "3 chosen".
public func chosenCountLabel(_ count: Int) -> String {
    "\(count) chosen"
}

/// "Choose none" once every photo is chosen, else "Choose all".
public func chooseAllOrNoneLabel(chosen: Int, total: Int) -> String {
    total > 0 && chosen >= total ? "Choose none" : "Choose all"
}

private func photosWord(_ count: Int) -> String {
    count == 1 ? "1 photo" : "\(count) photos"
}

/// The red button: "Take 3 photos off Mom's frame" ("Take photos off Mom's frame" with none chosen).
public func takeOffLabel(count: Int, homeLabel: String) -> String {
    let what = count > 0 ? photosWord(count) : "photos"
    return "Take \(what) off \(possessive(homeLabel)) frame"
}

/// The red button while they are being taken off: "Taking 3 photos off...".
public func takingOffLabel(count: Int) -> String {
    "Taking \(photosWord(count)) off..."
}

/// The dialog's question before taking them off.
public func takeOffQuestion(count: Int, homeLabel: String) -> String {
    "Take \(photosWord(count)) off \(possessive(homeLabel)) frame?"
}

/// The dialog's main button.
public func takeOffConfirmLabel(count: Int) -> String {
    count == 1 ? "Take it off" : "Take them off"
}

/// Under the red button.
public let takeOffNote = "They are deleted for everyone in the family."

/// VoiceOver after all were taken off: "3 photos taken off."
public func takenOffSpoken(count: Int) -> String {
    "\(photosWord(count)) taken off."
}
