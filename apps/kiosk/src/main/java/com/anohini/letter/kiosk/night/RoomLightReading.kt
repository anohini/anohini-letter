package com.anohini.letter.kiosk.night

/** For the debug line: the camera's latest mean luma (rounded, 0..255) and the room's light. */
data class RoomLightReading(
    /** Null before the first sample (no camera yet, or none at all). */
    val meanLuma: Int? = null,
    /** Null until the warm-up has decided. */
    val light: RoomLight? = null
)

/** "light 137 (bright)", "light 8 (dark)", "light 30 (warming up)", or "light -" without a sample. */
fun RoomLightReading.debugText(): String {
    val luma = meanLuma ?: return "light -"
    return "light $luma (${light?.label ?: "warming up"})"
}
