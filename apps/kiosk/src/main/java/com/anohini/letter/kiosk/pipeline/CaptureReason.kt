package com.anohini.letter.kiosk.pipeline

/** Why a frame was captioned. Shown in logs and the debug line only; never uploaded. */
enum class CaptureReason {
    /** Non-AI motion detection passed the send policy and the inference throttle. */
    MOTION,

    /** Nothing was sent for a heartbeat interval: a frame is captioned without motion. */
    HEARTBEAT,

    /** Debug builds only: a tap or the "Caption now" menu item. */
    MANUAL
}
