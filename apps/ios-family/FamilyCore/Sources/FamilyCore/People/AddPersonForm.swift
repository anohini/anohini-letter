/// "Add a person to Mom's home" as steps: a name is typed and a photo taken or chosen (resized
/// right away and held in memory only; a later photo replaces it), and only "Send and draw
/// Ken" sends it. Nothing changes while sending. Immutable.
public struct AddPersonForm: Equatable, Sendable {
    /// The name as typed (one line, at most 20 characters).
    public let name: String
    public let photo: ChosenPhoto?
    /// The latest photo is being read and resized.
    public let isPreparing: Bool
    public let isSending: Bool
    /// Why the last photo or send did not work.
    public let message: String?
    /// Counts the photos: a slower earlier one that finishes after a later one is ignored.
    public let pick: Int

    public init() {
        self.init(name: "", photo: nil, isPreparing: false, isSending: false, message: nil, pick: 0)
    }

    private init(name: String, photo: ChosenPhoto?, isPreparing: Bool, isSending: Bool, message: String?, pick: Int) {
        self.name = name
        self.photo = photo
        self.isPreparing = isPreparing
        self.isSending = isSending
        self.message = message
        self.pick = pick
    }

    /// A name that can be a person's, a photo ready, and nothing under way.
    public var canSend: Bool {
        personNameOrNil(name) != nil && photo != nil && !isPreparing && !isSending
    }

    public var sendLabel: String {
        sendAndDrawLabel(name)
    }

    public func withName(_ raw: String) -> AddPersonForm {
        guard !isSending else { return self }
        return copy(name: personNameInput(raw), message: .some(nil))
    }

    /// A photo was taken or chosen: it is read and resized next; the one shown stays until then.
    public func picking() -> AddPersonForm {
        guard !isSending else { return self }
        return copy(isPreparing: true, message: .some(nil), pick: pick + 1)
    }

    /// The photo of pick `pick` is resized (shown as `id`), or cannot be used (the one before
    /// stays). Ignored unless it is the latest pick still being prepared.
    public func prepared(_ preparation: PhotoPreparation, pick: Int, id: String) -> AddPersonForm {
        guard isPreparing, pick == self.pick else { return self }
        switch preparation {
        case let .ready(encoded):
            return copy(photo: .some(ChosenPhoto(id: id, photo: encoded)), isPreparing: false)
        case .failed:
            return copy(isPreparing: false, message: .some(personPhotoUnusableText))
        }
    }

    public func sending() -> AddPersonForm {
        guard canSend else { return self }
        return copy(isSending: true, message: .some(nil))
    }

    /// The send ended without a person: why, and the form as it was to try again.
    public func notAdded(_ outcome: PersonAddOutcome, home: String) -> AddPersonForm {
        copy(isSending: false, message: .some(personAddMessage(outcome, name: trimmedOrNil(name) ?? name, home: home)))
    }

    private func copy(
        name: String? = nil,
        photo: ChosenPhoto?? = nil,
        isPreparing: Bool? = nil,
        isSending: Bool? = nil,
        message: String?? = nil,
        pick: Int? = nil
    ) -> AddPersonForm {
        AddPersonForm(
            name: name ?? self.name,
            photo: photo ?? self.photo,
            isPreparing: isPreparing ?? self.isPreparing,
            isSending: isSending ?? self.isSending,
            message: message ?? self.message,
            pick: pick ?? self.pick
        )
    }
}

/// Why a person was not added, in a line for the form; nil once they are.
public func personAddMessage(_ outcome: PersonAddOutcome, name: String, home: String) -> String? {
    switch outcome {
    case .added: nil
    case .invalidName: personNameInvalidText
    case .nameTaken: personNameTakenText(name, home: home)
    case .full: peopleLimitText
    case .faceUnusable: personPhotoUnusableText
    case .failed(.network): pictureNetworkText
    case .failed: personAddFailedText(name)
    }
}
