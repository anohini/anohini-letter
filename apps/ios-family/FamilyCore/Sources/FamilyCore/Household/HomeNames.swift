/*
 * The words around a home's name, as the family set it on this phone ("Mom").
 */

/// The chips under "Who lives there?" when pairing.
public let quickHomeNames = ["Mom", "Dad", "Grandma", "Grandpa"]

/// The pairing screen's line above the code boxes.
public let pairingPrompt = "Type the code from\nthe home screen."

/// Above the name field when pairing.
public let whoLivesThereLabel = "Who lives there?"

/// "Mom's", "Grandparents'".
public func possessive(_ name: String) -> String {
    name.hasSuffix("s") ? "\(name)'" : "\(name)'s"
}

/// The pairing button: "Pair with Mom's home", or "Pair with this home" without a name.
public func pairButtonLabel(_ labelInput: String) -> String {
    trimmedOrNil(labelInput).map { "Pair with \(possessive($0)) home" } ?? "Pair with this home"
}

/// VoiceOver for the "..." on a detail and the settings sheet: "Mom's settings".
public func homeSettingsLabel(_ label: String) -> String {
    "\(possessive(label)) settings"
}
