package com.anohini.letter.family

import com.anohini.letter.family.home.Screens
import com.anohini.letter.family.photos.SendForm
import com.anohini.letter.family.photos.SendTargets
import com.anohini.letter.family.photos.withMessage
import com.anohini.letter.family.pictures.CharacterMaker
import com.anohini.letter.family.session.PairingForm

/**
 * The debug demo only (release builds never make one): screens to open once the homes are
 * read, a pairing form filled in, Send with a photo ready, words for the frame, and a home
 * whose character screen opens with the consent ticked.
 */
data class StartPreset(
    val screens: Screens = Screens(),
    val pairingForm: PairingForm? = null,
    val send: SendForm? = null,
    val words: String? = null,
    val agreedCharacter: String? = null
) {
    fun applyTo(state: FamilyUiState.Ready): FamilyUiState.Ready {
        val opened = state.copy(
            screens = screens,
            pairingForm = pairingForm ?: state.pairingForm,
            send = send ?: SendForm(SendTargets.start(state.homes)).takeIf { screens.isSending },
            photoNote = words?.let { state.photoNote.withMessage(it) } ?: state.photoNote
        )
        val agreed = agreedCharacter ?: return opened
        return opened.updatingFeed(agreed) { it.copy(pictures = it.pictures.copy(maker = CharacterMaker.Asking(agreed = true))) }
    }
}
