package com.anohini.letter.kiosk.people

import com.anohini.letter.kiosk.faces.RegisteredPeople
import com.anohini.letter.kiosk.faces.isSameFaceName
import java.util.Locale

/** [ImageRef] kinds. */
private const val FACE_KIND = "face"
private const val PORTRAIT_KIND = "portrait"

/**
 * One person of the home as the People screens show them.
 * - [faceKey]: their face crop on this terminal (names them in the notes); null when only the
 *   home's list has them (their photo showed no single face here, or this terminal was full).
 * - [photo]: their stored face photo in the home's list; null until it is there.
 * - [portrait]: Ano's picture of them; null when there is none (yet).
 * - [portraitsLoaded]: the home's portraits have been read, so a null [portrait] means none.
 * - [drawing]: Ano is drawing them now; [drawFailed]: the last drawing did not work.
 */
data class HomePerson(
    val name: String,
    val faceKey: String? = null,
    val photo: ImageRef? = null,
    val portrait: ImageRef? = null,
    val portraitsLoaded: Boolean = false,
    val drawing: Boolean = false,
    val drawFailed: Boolean = false
) {
    /** True when this terminal's notes can name them. */
    val namedInNotes: Boolean
        get() = faceKey != null
}

/** What the portrait tile of a person's card shows. */
sealed interface PortraitTile {
    /** A spinner and "Ano is drawing <Name>...". */
    data object Drawing : PortraitTile

    /** "Couldn't draw the picture now." */
    data object Failed : PortraitTile

    data class Drawn(val image: ImageRef) : PortraitTile

    /** The portraits are still being read: a quiet spinner. */
    data object Loading : PortraitTile

    /** No portrait (yet). */
    data object Empty : PortraitTile
}

/** The tile for [person]: drawing first, then a failure, then the portrait. */
fun portraitTile(person: HomePerson?, paired: Boolean): PortraitTile = when {
    person == null -> PortraitTile.Empty
    person.drawing -> PortraitTile.Drawing
    person.drawFailed -> PortraitTile.Failed
    person.portrait != null -> PortraitTile.Drawn(person.portrait)
    paired && !person.portraitsLoaded -> PortraitTile.Loading
    else -> PortraitTile.Empty
}

/** The lower-case key [PeopleSyncState.drawing] and [PeopleSyncState.failed] use for [name]. */
fun personKey(name: String): String = name.trim().lowercase(Locale.ROOT)

/**
 * Everyone of the home, in order: the people registered here (registration order), then the
 * ones only the home's list has (in its order). A person being forgotten here is not shown.
 * Before pairing (no [remote] read) only the people registered here are shown.
 */
fun homePeople(
    local: RegisteredPeople,
    links: PersonLinks,
    remote: PeopleSnapshot?,
    portraits: PortraitsSnapshot?,
    drawing: Set<String> = emptySet(),
    failed: Set<String> = emptySet()
): List<HomePerson> {
    val listed = remote?.people.orEmpty().filter { links.byId(it.id)?.state != LinkState.FORGOTTEN }
    val here = local.people.map { person ->
        val personId = links.active(person.name)?.personId ?: listed.firstOrNull { isSameFaceName(it.name, person.name) }?.id
        HomePerson(name = person.name, faceKey = person.faceKey).withList(personId, listed, portraits)
    }
    val onlyListed = listed.filter { listedPerson -> here.none { isSameFaceName(it.name, listedPerson.name) } }
        .distinctBy { personKey(it.name) }
        .map { HomePerson(name = it.name).withList(it.id, listed, portraits) }
    return (here + onlyListed).map { person ->
        val key = personKey(person.name)
        person.copy(drawing = key in drawing, drawFailed = key in failed)
    }
}

private fun HomePerson.withList(personId: String?, listed: List<RemotePerson>, portraits: PortraitsSnapshot?): HomePerson {
    if (personId == null) return this
    val face = listed.firstOrNull { it.id == personId }?.face
    val drawn = portraits?.portraits?.get(personId)?.image
    return copy(
        photo = face?.let { ImageRef.of(FACE_KIND, personId, it) },
        portrait = drawn?.let { ImageRef.of(PORTRAIT_KIND, personId, it) },
        portraitsLoaded = portraits != null
    )
}
