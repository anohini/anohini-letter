package com.anohini.letter.family

import com.anohini.letter.family.session.PairingForm
import com.anohini.letter.family.session.PairingOutcome
import com.anohini.letter.family.session.keepPairedNumber
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Pairing a home (the first run, or "+" on Home): the code, who lives there and, optionally,
 * the home's phone number (kept on this phone only once paired). Paired: [onPaired] with the
 * home's label and the number kept. Every change goes through [state].
 */
internal class PairingActions(
    private val services: FamilyServices,
    private val scope: CoroutineScope,
    private val state: ReadyState,
    private val onPaired: (householdId: String, label: String, phone: String?) -> Unit
) {
    /** "+": the pairing screen over Home, with a way back. */
    fun begin() = state.update { it.copy(pairingForm = PairingForm(), screens = it.screens.addingHome(true)) }

    fun cancel() {
        if (state.current?.pairingForm?.isWorking == true) return
        state.update { it.copy(pairingForm = PairingForm(), screens = it.screens.addingHome(false)) }
    }

    fun changeCode(raw: String) = updateForm { it.withCode(raw) }

    fun changeLabel(raw: String) = updateForm { it.withLabel(raw) }

    /** The home's number typed with its name (optional). */
    fun changePhone(raw: String) = updateForm { it.withPhone(raw) }

    fun pair() {
        val form = state.current?.pairingForm ?: return
        if (!form.canSubmit) return
        updateForm { it.submitting() }
        scope.launch {
            when (val outcome = services.pairing.pair(form.codeInput)) {
                is PairingOutcome.Paired -> {
                    keepPairedNumber(form, outcome.householdId, services.phones)
                    state.update { it.copy(pairingForm = PairingForm()) }
                    onPaired(outcome.householdId, form.labelInput, form.phoneToKeep)
                }
                is PairingOutcome.Failed -> updateForm { it.failed(outcome.reason) }
            }
        }
    }

    private fun updateForm(transform: (PairingForm) -> PairingForm) {
        state.update { it.copy(pairingForm = transform(it.pairingForm)) }
    }
}
