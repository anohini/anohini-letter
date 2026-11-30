package com.anohini.letter.kiosk.pictures

/** The one failure line, whatever went wrong: the shot is gone, so a new one is needed. */
fun pictureFailedText(name: String): String = "Couldn't draw the picture now. Add $name again to try."

/** How one drawing ended. */
sealed interface DrawOutcome {
    /** Stored in `character/main`; the person is now the one in Ano's pictures. */
    class Drawn(val jpeg: ByteArray) : DrawOutcome

    data class Failed(val kind: PictureErrorKind) : DrawOutcome
}

/**
 * The drawing part of "Add a person" with drawing switched on: idle, drawing (the shot
 * went to the cloud), drawn (the stored drawing, to show), or failed (the line to show).
 * Pure transitions; a step that does not apply leaves the state as it is.
 */
sealed interface PictureState {
    data object Idle : PictureState

    data class Drawing(val name: String) : PictureState

    class Drawn(val name: String, val jpeg: ByteArray) : PictureState {
        override fun equals(other: Any?): Boolean =
            other is Drawn && other.name == name && other.jpeg.contentEquals(jpeg)

        override fun hashCode(): Int = 31 * name.hashCode() + jpeg.contentHashCode()

        override fun toString(): String = "Drawn(name=$name, jpeg=${jpeg.size} bytes)"
    }

    data class Failed(val name: String, val message: String) : PictureState
}

val PictureState.isDrawing: Boolean
    get() = this is PictureState.Drawing

/** A shot of [name] went to the cloud; ignored while another drawing runs. */
fun PictureState.started(name: String): PictureState = if (isDrawing) this else PictureState.Drawing(name)

/** The drawing of [name] ended with [outcome]; ignored unless that drawing is the one running. */
fun PictureState.finished(name: String, outcome: DrawOutcome): PictureState {
    if (this !is PictureState.Drawing || this.name != name) return this
    return when (outcome) {
        is DrawOutcome.Drawn -> PictureState.Drawn(name, outcome.jpeg)
        is DrawOutcome.Failed -> PictureState.Failed(name, pictureFailedText(name))
    }
}

/** A fresh dialog: the last result goes, a drawing in progress stays. */
fun PictureState.cleared(): PictureState = if (isDrawing) this else PictureState.Idle
