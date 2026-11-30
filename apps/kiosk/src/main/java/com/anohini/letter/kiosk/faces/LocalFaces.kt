package com.anohini.letter.kiosk.faces

/**
 * The face crops this terminal names people with in the notes (on-device only), as the
 * home's people list ([com.anohini.letter.kiosk.people.PeopleSync]) keeps them in step:
 * behind an interface so that flow is unit-testable without ML Kit or Android bitmaps.
 */
interface LocalFaces {
    /** The registered people, in registration order. */
    fun people(): RegisteredPeople

    /**
     * Registers [jpeg] (a face photo from the home's list) under [name]: exactly one face must
     * be found in it (ML Kit, as registration does); its crop replaces any face of that name.
     */
    suspend fun registerPhoto(name: String, jpeg: ByteArray): RegistrationOutcome

    /** [name]'s stored face crop (a small JPEG), or null when there is none. */
    fun faceJpeg(name: String): ByteArray?

    /** Forgets [name]'s face here; false when there was none. */
    fun forget(name: String): Boolean
}
