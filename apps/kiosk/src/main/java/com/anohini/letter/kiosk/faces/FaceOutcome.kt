package com.anohini.letter.kiosk.faces

enum class FaceCount { NONE, ONE, MANY }

fun faceCountOf(detected: Int): FaceCount = when {
    detected <= 0 -> FaceCount.NONE
    detected == 1 -> FaceCount.ONE
    else -> FaceCount.MANY
}

/** Result of "Add a person" (registering a face), with the calm sentence shown on the kiosk. */
sealed class RegistrationOutcome(val message: String) {
    /**
     * [name] as stored (trimmed), for the person's card and portrait that follow. [face] is
     * the one face's box in the shot (for the head-and-shoulders face photo); null when the
     * face did not come from a detection.
     */
    class Saved(val name: String, replaced: Boolean, val face: FaceBox? = null) :
        RegistrationOutcome(if (replaced) "Updated the face for $name." else "Remembered $name.")

    data object InvalidName :
        RegistrationOutcome("Please use 1 to $MAX_FACE_NAME_LENGTH letters. Spaces, hyphens and apostrophes are fine.")

    data object NoFace :
        RegistrationOutcome("No face was found. Please face the camera in good light and try again.")

    data object ManyFaces :
        RegistrationOutcome("More than one face was found. Please make sure only one person is in view.")

    data object Full :
        RegistrationOutcome("Up to $MAX_FACES faces can be remembered. Please forget one first.")

    data object NoFrame :
        RegistrationOutcome("The camera is not ready yet. Please try again in a moment.")

    data object Failed :
        RegistrationOutcome("The face could not be saved. Please try again.")
}

/** Debug sample import: how many image files were found and how many became faces. */
data class ImportSummary(val found: Int, val imported: Int) {
    fun message(directory: String): String {
        if (found == 0) return "No sample faces (*.jpg) found in $directory."
        val noun = if (imported == 1) "face" else "faces"
        val skipped = found - imported
        val skippedText = if (skipped > 0) " $skipped skipped." else ""
        return "Imported $imported sample $noun.$skippedText"
    }
}
