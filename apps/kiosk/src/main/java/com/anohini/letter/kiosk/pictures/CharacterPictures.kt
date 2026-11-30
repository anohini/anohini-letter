package com.anohini.letter.kiosk.pictures

import com.anohini.letter.core.pictures.characterPrompt
import com.anohini.letter.kiosk.faces.RegisteredPeople
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The person's picture character, made on this terminal (owner decision 2026-11-30): taking
 * the "Add a person" shot with drawing switched on is the person's consent. That one shot
 * goes to the cloud once, with the same character prompt as the family app
 * ([characterPrompt]), and is never stored anywhere; only the drawing is written to
 * `character/main`, and this terminal notes who it shows ([PictureMark]). Forgetting that
 * person withdraws the consent: the drawing is deleted. One step at a time ([mutex]), so a
 * forget during a drawing waits for it and then deletes it.
 *
 * [householdId] is the paired household, or null before pairing (then nothing is sent).
 * Never throws, except cancellation; failures are logged with [log].
 */
class CharacterPictures(
    private val painter: CharacterPainter,
    private val repository: CharacterRepository,
    private val marks: PictureMarkStore,
    private val householdId: () -> String?,
    private val log: (String, Throwable?) -> Unit = { _, _ -> }
) {
    private val mutex = Mutex()

    /** The registered name in Ano's pictures, as noted on this terminal; null when nobody. */
    fun shownInPictures(people: RegisteredPeople): String? = shownInPictures(loadMark(), people)

    /**
     * Sends [photo] (the shot, a JPEG held in memory) once to draw [name]'s character, writes
     * the drawing to `character/main` (replacing anyone else's) and moves the mark to [name].
     * Never retries; [photo] is not kept.
     */
    suspend fun draw(name: String, photo: ByteArray): DrawOutcome = mutex.withLock { drawOnce(name, photo) }

    /** [name] was forgotten: when they are the one in the pictures, their drawing is deleted. */
    suspend fun forgotten(name: String, people: RegisteredPeople) {
        mutex.withLock {
            val mark = loadMark()
            val withdrawn = mark.forgetting(name)
            if (withdrawn == null || withdrawn == mark) return@withLock
            // Noted here first, so the withdrawal survives a failed delete (and is retried).
            if (!saveMark(withdrawn)) return@withLock
            settle(withdrawn, people)
        }
    }

    /** Brings the mark up to date with `character/main`: a removed drawing clears it, a withdrawn one is deleted. */
    suspend fun check(people: RegisteredPeople) {
        mutex.withLock { settle(loadMark(), people) }
    }

    private suspend fun drawOnce(name: String, photo: ByteArray): DrawOutcome {
        val household = householdId() ?: return failed(PictureErrorKind.NO_HOUSEHOLD, "Not paired yet; the shot was not sent")
        val drawing = try {
            painter.paint(characterPrompt(), photo)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return failed((e as? PictureFailure)?.kind ?: PictureErrorKind.OTHER, "The character could not be drawn", e)
        } ?: return failed(PictureErrorKind.NO_IMAGE, "The model drew no character")
        try {
            repository.save(household, drawing)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return failed(PictureErrorKind.SAVE, "The character could not be stored", e)
        }
        if (!saveMark(markFor(name))) {
            // Without the mark, forgetting them could not delete it: take the drawing back.
            runRemote("The unmarked character could not be removed") { repository.remove(household) }
            return DrawOutcome.Failed(PictureErrorKind.OTHER)
        }
        return DrawOutcome.Drawn(drawing)
    }

    private suspend fun settle(mark: PictureMark?, people: RegisteredPeople) {
        if (mark == null) return
        val household = householdId() ?: return
        val own = runRemote("The character could not be checked") { repository.isOwn(household) } ?: return
        when (markStep(mark, people, own)) {
            MarkStep.KEEP -> Unit
            MarkStep.CLEAR -> clearMark()
            MarkStep.DELETE ->
                runRemote("The character could not be deleted; trying again at the next check") {
                    repository.remove(household)
                }?.let { clearMark() }
        }
    }

    private fun failed(kind: PictureErrorKind, message: String, error: Throwable? = null): DrawOutcome {
        log(message, error)
        return DrawOutcome.Failed(kind)
    }

    /** [block]'s result, or null (logged) when it fails. */
    private suspend fun <T> runRemote(message: String, block: suspend () -> T): T? =
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            log(message, e)
            null
        }

    private fun loadMark(): PictureMark? =
        try {
            marks.load()
        } catch (e: Exception) {
            log("The picture mark could not be read", e)
            null
        }

    private fun saveMark(mark: PictureMark): Boolean =
        try {
            marks.save(mark)
            true
        } catch (e: Exception) {
            log("The picture mark could not be written", e)
            false
        }

    private fun clearMark() {
        try {
            marks.clear()
        } catch (e: Exception) {
            log("The picture mark could not be cleared", e)
        }
    }
}
