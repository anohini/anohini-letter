package com.anohini.letter.kiosk.people

import org.junit.Assert.assertEquals
import org.junit.Test

/** The sync's decisions: the home's list -> this terminal's faces and links. */
class PeoplePlanTest {

    private fun person(id: String, name: String, addedAt: Long? = 100L, face: String = "FACE-$id") =
        RemotePerson(id = id, name = name, face = face, addedAtMillis = addedAt)

    private fun read(vararg people: RemotePerson, fromServer: Boolean = true) = PeopleSnapshot(people.toList(), fromServer)

    private fun links(vararg links: PersonLink) = PersonLinks(links.toList())

    @Test
    fun `someone new in the list is registered here`() {
        val hana = person("idHana", "Hana")
        assertEquals(listOf(SyncStep.Register(hana)), planSync(emptyList(), links(), read(hana)))
    }

    @Test
    fun `newcomers are registered in the order they were added`() {
        val ken = person("idKen", "Ken", addedAt = 200L)
        val hana = person("idHana", "Hana", addedAt = 100L)
        assertEquals(
            listOf(SyncStep.Register(hana), SyncStep.Register(ken)),
            planSync(emptyList(), links(), read(ken, hana))
        )
    }

    @Test
    fun `a newcomer whose write is still pending waits`() {
        assertEquals(emptyList<SyncStep>(), planSync(emptyList(), links(), read(person("idHana", "Hana", addedAt = null))))
    }

    @Test
    fun `someone registered only here with the same name is that person`() {
        val hana = person("idHana", "hana")
        assertEquals(listOf(SyncStep.Adopt("Hana", hana)), planSync(listOf("Hana"), links(), read(hana)))
    }

    @Test
    fun `a newcomer with the name of someone already linked here is left out`() {
        val linked = PersonLink("idHana", "Hana", LinkState.SYNCED, 100L)
        val twin = person("idTwin", "HANA")
        val steps = planSync(listOf("Hana"), links(linked), read(person("idHana", "Hana"), twin))
        assertEquals(emptyList<SyncStep>(), steps)
    }

    @Test
    fun `two newcomers with one name, only the first is registered`() {
        val first = person("idA", "Hana", addedAt = 1L)
        val second = person("idB", "hana", addedAt = 2L)
        assertEquals(listOf(SyncStep.Register(first)), planSync(emptyList(), links(), read(second, first)))
    }

    @Test
    fun `a newer face photo in the list is registered again`() {
        val link = PersonLink("idHana", "Hana", LinkState.SYNCED, faceVersion = 100L)
        val newer = person("idHana", "Hana", addedAt = 200L)
        assertEquals(listOf(SyncStep.Reregister(newer, link)), planSync(listOf("Hana"), links(link), read(newer)))
    }

    @Test
    fun `the same or an older face photo changes nothing`() {
        val link = PersonLink("idHana", "Hana", LinkState.SYNCED, faceVersion = 200L)
        assertEquals(emptyList<SyncStep>(), planSync(listOf("Hana"), links(link), read(person("idHana", "Hana", addedAt = 200L))))
        assertEquals(emptyList<SyncStep>(), planSync(listOf("Hana"), links(link), read(person("idHana", "Hana", addedAt = 150L))))
    }

    @Test
    fun `this terminal's own face photo is noted with the server's time, never registered again`() {
        val own = PersonLink("idHana", "Hana", LinkState.SYNCED, faceVersion = null)
        assertEquals(listOf(SyncStep.Confirm(own, 300L)), planSync(listOf("Hana"), links(own), read(person("idHana", "Hana", addedAt = 300L))))
    }

    @Test
    fun `an upload in the list is confirmed once it has the server's time`() {
        val uploading = PersonLink("idHana", "Hana", LinkState.UPLOADING)
        assertEquals(listOf(SyncStep.Confirm(uploading, 300L)), planSync(listOf("Hana"), links(uploading), read(person("idHana", "Hana", addedAt = 300L))))
        assertEquals(emptyList<SyncStep>(), planSync(listOf("Hana"), links(uploading), read(person("idHana", "Hana", addedAt = null))))
        assertEquals(emptyList<SyncStep>(), planSync(listOf("Hana"), links(uploading), read()))
    }

    @Test
    fun `someone removed from the list elsewhere is forgotten here`() {
        val link = PersonLink("idHana", "Hana", LinkState.SYNCED, 100L)
        assertEquals(listOf(SyncStep.ForgetHere(link)), planSync(listOf("Hana"), links(link), read()))
    }

    @Test
    fun `a read from the cache alone never forgets anyone`() {
        val link = PersonLink("idHana", "Hana", LinkState.SYNCED, 100L)
        assertEquals(emptyList<SyncStep>(), planSync(listOf("Hana"), links(link), read(fromServer = false)))
    }

    @Test
    fun `a person being forgotten here is never taken back from the list`() {
        val leaving = PersonLink("idHana", "Hana", LinkState.FORGOTTEN, 100L)
        assertEquals(emptyList<SyncStep>(), planSync(emptyList(), links(leaving), read(person("idHana", "Hana", addedAt = 500L))))
    }

    @Test
    fun `a new person of a removed one's name is registered, not adopted`() {
        val old = PersonLink("idOld", "Hana", LinkState.SYNCED, 100L)
        val new = person("idNew", "Hana", addedAt = 900L)
        assertEquals(
            listOf(SyncStep.ForgetHere(old), SyncStep.Register(new)),
            planSync(listOf("Hana"), links(old), read(new))
        )
    }

    @Test
    fun `the backfill uploads people registered only here`() {
        val plan = planBackfill(listOf("Hana", "Ken"), links(), read(), emptySet())
        assertEquals(listOf(Upload("Hana", null), Upload("Ken", null)), plan.uploads)
        assertEquals(emptyList<RemotePerson>(), plan.draws)
    }

    @Test
    fun `the backfill uploads an unfinished upload again under its id`() {
        val uploading = PersonLink("idHana", "Hana", LinkState.UPLOADING)
        assertEquals(listOf(Upload("Hana", "idHana")), planBackfill(listOf("Hana"), links(uploading), read(), emptySet()).uploads)
        assertEquals(emptyList<Upload>(), planBackfill(listOf("Hana"), links(uploading), read(person("idHana", "Hana")), setOf("idHana")).uploads)
    }

    @Test
    fun `the backfill leaves a name the list already has to the sync`() {
        val plan = planBackfill(listOf("Hana"), links(), read(person("idHana", "HANA")), setOf("idHana"))
        assertEquals(BackfillPlan(), plan)
    }

    @Test
    fun `the backfill never uploads past four people`() {
        val listed = read(person("a", "Ann"), person("b", "Ben"), person("c", "Cy"))
        val plan = planBackfill(listOf("Hana", "Ken"), links(), listed, setOf("a", "b", "c"))
        assertEquals(listOf(Upload("Hana", null)), plan.uploads)
    }

    @Test
    fun `the backfill draws everyone in the list without a portrait`() {
        val hana = person("idHana", "Hana")
        val ken = person("idKen", "Ken")
        val plan = planBackfill(emptyList(), links(), read(hana, ken), setOf("idKen"))
        assertEquals(listOf(hana), plan.draws)
    }

    @Test
    fun `the backfill deletes the forgotten again and never draws them`() {
        val leaving = PersonLink("idHana", "Hana", LinkState.FORGOTTEN)
        val plan = planBackfill(emptyList(), links(leaving), read(person("idHana", "Hana")), emptySet())
        assertEquals(listOf(leaving), plan.deletes)
        assertEquals(emptyList<RemotePerson>(), plan.draws)
    }
}
