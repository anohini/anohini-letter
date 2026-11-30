package com.anohini.letter.family

import com.anohini.letter.family.home.HomeCard
import com.anohini.letter.family.home.HomeFeedState
import com.anohini.letter.family.home.Screens
import com.anohini.letter.family.home.homeCards
import com.anohini.letter.family.household.HomeList
import com.anohini.letter.family.people.AddPersonForm
import com.anohini.letter.family.photos.PhotoChoosing
import com.anohini.letter.family.photos.PhotoNoteDraft
import com.anohini.letter.family.photos.SendForm
import com.anohini.letter.family.session.PairingForm
import java.time.ZoneId

/** What the family app shows: starting, a failed start, or Home with what is open over it. */
sealed interface FamilyUiState {

    /** Signing in and checking the stored homes. */
    data object Starting : FamilyUiState

    data class StartupFailed(val message: String) : FamilyUiState

    /**
     * Home (owner, 2026-11-29: every home at a glance) and what is open over it. Holds the
     * homes on this phone, one live feed per home, each home's phone number (kept on this
     * phone only) and the forms of the screens over Home. iOS: `FamilyModel`.
     */
    data class Ready(
        /** The homes on this phone, in the family's order. */
        val homes: HomeList = HomeList(),
        /** One live feed per home, by household ID. */
        val feeds: Map<String, HomeFeedState> = emptyMap(),
        /** Each home's number for "Call", by household ID (on this phone only). */
        val phoneNumbers: Map<String, String> = emptyMap(),
        val screens: Screens = Screens(),
        val pairingForm: PairingForm = PairingForm(),
        /** The few words and the name typed for the next photo. */
        val photoNote: PhotoNoteDraft = PhotoNoteDraft(),
        /** The sending screen's form, while it is open: the chosen photo is held here in memory only. */
        val send: SendForm? = null,
        /** Choosing photos on a home's photos screen. */
        val choosing: PhotoChoosing = PhotoChoosing(),
        /** A short line on Home after a send ("Sent to Mom."), for a few seconds. */
        val toast: String? = null,
        /** Ano's pictures and a home's people are offered (without picture services: no People section, no drawing). */
        val offersPictures: Boolean = true,
        /** This phone's anonymous uid ("Added by you"). */
        val uid: String? = null,
        /** Add a person, while it is open over a home's settings: the photo is held here in memory only. */
        val addPerson: AddPersonForm? = null
    ) : FamilyUiState {

        /** The pairing screen: before the first home, and while adding one. */
        val showsPairing: Boolean
            get() = homes.isEmpty || screens.isAddingHome

        fun feed(householdId: String): HomeFeedState = feeds[householdId] ?: HomeFeedState()

        /** One card per home, a home with a notice first. */
        fun cards(nowMillis: Long, zone: ZoneId): List<HomeCard> =
            homeCards(homes, feeds, feeds.mapValues { it.value.pictures.illustrations.keys }, nowMillis, zone)

        /** Only the homes in [list] keep their feeds; new ones get an empty feed. */
        fun withHomes(list: HomeList): Ready =
            copy(
                homes = list,
                feeds = list.homes.associate { it.householdId to feed(it.householdId) },
                phoneNumbers = phoneNumbers.filterKeys { it in list },
                screens = homes.homes.filterNot { it.householdId in list }.fold(screens) { open, gone -> open.forgetting(gone.householdId) },
                send = send?.within(list),
                addPerson = addPerson?.takeIf { it.householdId in list }
            )

        fun updatingFeed(householdId: String, transform: (HomeFeedState) -> HomeFeedState): Ready {
            val current = feeds[householdId] ?: return this
            return copy(feeds = feeds + (householdId to transform(current)))
        }
    }
}
