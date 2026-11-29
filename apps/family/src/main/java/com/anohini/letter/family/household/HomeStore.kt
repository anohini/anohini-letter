package com.anohini.letter.family.household

import com.anohini.letter.family.photos.trimmedOrNull
import java.net.URLDecoder
import java.net.URLEncoder

/** A few strings by key, kept on this phone only (DataStore in the app). */
interface KeyValueStorage {
    suspend fun string(key: String): String?

    /** Returns false when the value could not be stored. */
    suspend fun set(key: String, value: String): Boolean

    suspend fun remove(key: String)
}

/** The homes this phone joined, remembered per uid across restarts. */
interface HomeStore {
    /** The homes stored for [uid]; none when nothing (or another uid's homes) is stored. */
    suspend fun load(uid: String): HomeList

    /** Returns false when the homes could not be stored. */
    suspend fun save(uid: String, homes: HomeList): Boolean
}

/**
 * [HomeStore] over a [KeyValueStorage]: one record under [RECORD_KEY] (the version, the uid,
 * then each home's ID and label, one per line, URL-encoded). The single household the app
 * kept before several homes ([legacy]'s `familyUid` + `householdId`) moves into the list on
 * first load, labelled "Home". Another uid's record reads as no homes (that uid's homes
 * cannot be read by this one anyway) and is replaced by the next save. iOS: `HomeStore.swift`.
 */
class KeyValueHomeStore(
    private val storage: KeyValueStorage,
    private val legacy: KeyValueStorage
) : HomeStore {

    override suspend fun load(uid: String): HomeList {
        val record = storage.string(RECORD_KEY) ?: return migrateLegacy(uid)
        val stored = decodeHomes(record) ?: return HomeList()
        return if (stored.uid == uid) stored.homes else HomeList()
    }

    override suspend fun save(uid: String, homes: HomeList): Boolean =
        storage.set(RECORD_KEY, encodeHomes(StoredHomes(uid, homes)))

    private suspend fun migrateLegacy(uid: String): HomeList {
        val legacyUid = legacy.string(LEGACY_UID_KEY)
        val householdId = trimmedOrNull(legacy.string(LEGACY_HOUSEHOLD_KEY))
        if (legacyUid != uid || householdId == null) return HomeList()
        val homes = HomeList().adding(householdId, "")
        if (save(uid, homes)) {
            legacy.remove(LEGACY_UID_KEY)
            legacy.remove(LEGACY_HOUSEHOLD_KEY)
        }
        return homes
    }

    companion object {
        const val RECORD_KEY = "homes"
        const val LEGACY_UID_KEY = "familyUid"
        const val LEGACY_HOUSEHOLD_KEY = "householdId"
    }
}

/** The stored record: which uid joined the homes, and the homes in order. */
internal data class StoredHomes(val uid: String, val homes: HomeList)

private const val RECORD_VERSION = "1"
private const val RECORD_HEADER_LINES = 2
private const val UTF_8 = "UTF-8"

internal fun encodeHomes(record: StoredHomes): String =
    (listOf(RECORD_VERSION, record.uid) + record.homes.homes.flatMap { listOf(it.householdId, it.label) })
        .joinToString("\n") { URLEncoder.encode(it, UTF_8) }

/** Only a record of a version this app knows, with whole homes; anything else is null. */
internal fun decodeHomes(record: String): StoredHomes? {
    val lines = try {
        record.split("\n").map { URLDecoder.decode(it, UTF_8) }
    } catch (e: IllegalArgumentException) {
        return null
    }
    if (lines.size < RECORD_HEADER_LINES || lines[0] != RECORD_VERSION) return null
    val fields = lines.drop(RECORD_HEADER_LINES)
    if (fields.size % 2 != 0) return null
    val homes = fields.chunked(2)
        .map { (id, label) -> Home(id, label) }
        .filter { it.householdId.isNotEmpty() && it.label.isNotBlank() }
    return StoredHomes(lines[1], HomeList(homes))
}
