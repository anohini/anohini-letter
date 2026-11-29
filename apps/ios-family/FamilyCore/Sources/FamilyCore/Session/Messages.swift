/// User-facing copy for failures: calm, one short line, and never technical (Android `Messages.kt`).
public func pairingMessage(_ failure: PairingFailure) -> String {
    switch failure {
    case .invalidCode: "That code didn't work. Check it on the home terminal."
    case .network: "Check your connection and try again."
    case .unknown: "Something went wrong. Try again in a moment."
    }
}

public func timelineErrorMessage(_ kind: RemoteErrorKind) -> String {
    switch kind {
    case .denied, .notFound: "This phone can't open the notes now."
    case .network, .other: "Can't reach home right now."
    }
}

public func startupErrorMessage(_ kind: RemoteErrorKind) -> String {
    switch kind {
    case .network: "Couldn't connect. Check your connection."
    default: "Something went wrong. Try again."
    }
}
