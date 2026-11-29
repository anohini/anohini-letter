import Foundation

/// What kind of remote failure happened, independent of the Firebase SDK.
public enum RemoteErrorKind: Equatable, Sendable {
    /// The security rules refused the request (or the user is not signed in).
    case denied
    case notFound
    /// Offline, timed out, or the service was unreachable.
    case network
    case other
}

/// The only error the Firebase adapters throw.
public struct RemoteFailure: Error, Equatable, Sendable, CustomStringConvertible {
    public let kind: RemoteErrorKind
    /// One line about the cause, for logs only (never shown).
    public let detail: String

    public init(_ kind: RemoteErrorKind, detail: String = "") {
        self.kind = kind
        self.detail = detail
    }

    public var description: String { "Remote failure: \(kind) \(detail)" }
}

/// Classifies a Firestore (gRPC canonical) status code, as Android's `remoteErrorKindOfCodeName`.
public func remoteErrorKind(firestoreCode code: Int) -> RemoteErrorKind {
    switch code {
    case 7, 16: .denied // PERMISSION_DENIED, UNAUTHENTICATED
    case 5: .notFound // NOT_FOUND
    case 14, 4: .network // UNAVAILABLE, DEADLINE_EXCEEDED
    default: .other
    }
}

extension Error {
    /// A `RemoteFailure` passes through; anything else is `.other` (the adapters classify
    /// Firebase errors before they get here).
    public var remoteFailure: RemoteFailure {
        if let failure = self as? RemoteFailure { return failure }
        if (self as NSError).domain == NSURLErrorDomain { return RemoteFailure(.network, detail: "\(self)") }
        return RemoteFailure(.other, detail: "\(self)")
    }
}
