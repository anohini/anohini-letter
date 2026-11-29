/// For the debug line: the camera's latest mean luma (rounded, 0..255) and the room's light.
public struct RoomLightReading: Equatable, Sendable {
    /// Nil before the first sample (no camera yet, or none at all).
    public let meanLuma: Int?
    /// Nil until the warm-up has decided.
    public let light: RoomLight?

    public init(meanLuma: Int? = nil, light: RoomLight? = nil) {
        self.meanLuma = meanLuma
        self.light = light
    }

    /// "light 137 (bright)", "light 8 (dark)", "light 30 (warming up)", or "light -".
    public var debugText: String {
        guard let meanLuma else { return "light -" }
        return "light \(meanLuma) (\(light?.label ?? "warming up"))"
    }
}
