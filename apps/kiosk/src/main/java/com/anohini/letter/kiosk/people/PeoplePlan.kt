package com.anohini.letter.kiosk.people

import com.anohini.letter.kiosk.faces.MAX_FACES
import com.anohini.letter.kiosk.faces.isSameFaceName

/*
 * What a read of the home's list means for this terminal, in pure code (people-spec, "Kiosk
 * behaviour"). The sync ([planSync]) keeps the faces here in step with the list; the backfill
 * ([planBackfill], at start and on pairing) puts this terminal's own people into the list and
 * names everyone still without a portrait.
 */

/** One change on this terminal after a read of the home's list. */
sealed interface SyncStep {
    /** Someone new in the list: their face photo is registered here under their name (when it shows one face). */
    data class Register(val person: RemotePerson) : SyncStep

    /** Their face photo was replaced elsewhere (a newer `addedAt`): registered again. */
    data class Reregister(val person: RemotePerson, val link: PersonLink) : SyncStep

    /** Someone registered only here has the name of a person in the list: they are that person (the crop here is kept). */
    data class Adopt(val localName: String, val person: RemotePerson) : SyncStep

    /** This terminal's own write is in the list now: noted, with the server's time. */
    data class Confirm(val link: PersonLink, val addedAtMillis: Long) : SyncStep

    /** Removed from the list elsewhere: forgotten here too. */
    data class ForgetHere(val link: PersonLink) : SyncStep
}

/**
 * The steps for [snapshot] given the names registered here ([localNames]) and the [links].
 * A person being forgotten here is never taken back from the list; a person whose own write
 * is still on its way (no `addedAt` yet) waits; someone missing from a cache-only read is kept.
 * A person whose name is already someone else's here is left out (logged by the caller).
 */
fun planSync(localNames: List<String>, links: PersonLinks, snapshot: PeopleSnapshot): List<SyncStep> {
    val linkSteps = links.links.mapNotNull { linkStep(it, snapshot) }
    val leaving = linkSteps.filterIsInstance<SyncStep.ForgetHere>().map { it.link }
    val staying = links.links.filter { it.isActive && it !in leaving }.map { it.name }
    val unlinkedHere = localNames.filter { name -> staying.none { isSameFaceName(it, name) } && leaving.none { isSameFaceName(it.name, name) } }
    val newcomers = snapshot.people
        .filter { links.byId(it.id) == null && it.addedAtMillis != null }
        .sortedWith(compareBy<RemotePerson>({ it.addedAtMillis }, { it.id }))
    val start = emptyList<SyncStep>() to staying
    val (newSteps, _) = newcomers.fold(start) { (steps, taken), person ->
        val localName = unlinkedHere.firstOrNull { isSameFaceName(it, person.name) }
        when {
            taken.any { isSameFaceName(it, person.name) } -> steps to taken
            localName != null -> (steps + SyncStep.Adopt(localName, person)) to (taken + person.name)
            else -> (steps + SyncStep.Register(person)) to (taken + person.name)
        }
    }
    return linkSteps + newSteps
}

private fun linkStep(link: PersonLink, snapshot: PeopleSnapshot): SyncStep? {
    val remote = snapshot.byId(link.personId)
    val addedAt = remote?.addedAtMillis
    return when (link.state) {
        LinkState.FORGOTTEN -> null
        LinkState.UPLOADING -> addedAt?.let { SyncStep.Confirm(link, it) }
        LinkState.SYNCED -> when {
            remote == null -> if (snapshot.fromServer) SyncStep.ForgetHere(link) else null
            addedAt == null -> null
            link.faceVersion == null -> SyncStep.Confirm(link, addedAt)
            addedAt > link.faceVersion -> SyncStep.Reregister(remote, link)
            else -> null
        }
    }
}

/** A person registered here, to put into the home's list; [personId] is the id an earlier, unfinished upload began with. */
data class Upload(val name: String, val personId: String?)

/** The backfill: deletes still owed, uploads, then the people of the list with no portrait yet. */
data class BackfillPlan(
    val deletes: List<PersonLink> = emptyList(),
    val uploads: List<Upload> = emptyList(),
    val draws: List<RemotePerson> = emptyList()
)

/**
 * The backfill for a server read of the list ([people]) and of the portraits ([portraitIds]):
 * every forgotten link's delete again; every person registered here who is not in the list
 * (no link, or an upload that never arrived), unless the list already has their name (the
 * sync adopts them) or is full ([MAX_FACES]); and everyone in the list without a portrait.
 * The uploads are drawn after they are uploaded.
 */
fun planBackfill(localNames: List<String>, links: PersonLinks, people: PeopleSnapshot, portraitIds: Set<String>): BackfillPlan {
    val listed = people.people.filter { links.byId(it.id)?.state != LinkState.FORGOTTEN }
    val uploads = localNames.mapNotNull { name ->
        val link = links.active(name)
        when {
            link == null -> Upload(name, null).takeIf { listed.none { isSameFaceName(it.name, name) } }
            link.state == LinkState.UPLOADING && people.byId(link.personId) == null -> Upload(link.name, link.personId)
            else -> null
        }
    }
    return BackfillPlan(
        deletes = links.links.filter { it.state == LinkState.FORGOTTEN },
        uploads = uploads.take((MAX_FACES - listed.size).coerceAtLeast(0)),
        draws = listed.filter { it.id !in portraitIds }
    )
}
