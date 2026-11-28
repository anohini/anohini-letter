import Foundation

/// One line for the debug status line and logs.
///
/// Objective-C errors (Firebase, Foundation) keep their domain and code, which is what
/// tells PERMISSION_DENIED from UNAVAILABLE; Swift errors show their type and message.
public func describeError(_ error: any Error) -> String {
    if type(of: error) is NSError.Type {
        let nsError = error as NSError
        return "\(nsError.domain) \(nsError.code): \(nsError.localizedDescription)"
    }
    let message = (error as? any LocalizedError)?.errorDescription ?? String(describing: error)
    return "\(type(of: error)): \(message)"
}
