/// Why a frame was captioned. Shown in logs and the debug line only; never uploaded.
public enum CaptureReason: String, Sendable {
    /// Non-AI motion detection passed the send policy and the inference throttle.
    case motion = "MOTION"

    /// Nothing was sent for a heartbeat interval: a frame is captioned without motion.
    case heartbeat = "HEARTBEAT"

    /// A tap on "Caption now".
    case manual = "MANUAL"
}
