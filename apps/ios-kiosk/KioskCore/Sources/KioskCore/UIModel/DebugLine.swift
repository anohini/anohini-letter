/// The debug line as the room menu shows it: the pipeline's line (`debugStatusLine`) and
/// whether Guided Access holds the kiosk app in front (the person turns it on in Settings).
public func debugLine(_ base: String, guidedAccess: Bool) -> String {
    let guided = "guided access \(guidedAccess ? "on" : "off")"
    return base.isEmpty ? "Debug: \(guided)" : "\(base) | \(guided)"
}
