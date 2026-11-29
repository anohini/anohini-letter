package com.anohini.letter.family.household

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import java.io.IOException

/** The homes and their phone numbers: app-private, excluded from backups (the manifest), never in Firestore. */
private val Context.familyLocal: DataStore<Preferences> by preferencesDataStore(name = "family_local")

/** [KeyValueStorage] in this phone's DataStore. A file that cannot be read reads as empty. */
class DataStoreStorage(context: Context) : KeyValueStorage {

    private val store = context.applicationContext.familyLocal

    override suspend fun string(key: String): String? =
        store.data
            .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
            .first()[stringPreferencesKey(key)]

    override suspend fun set(key: String, value: String): Boolean =
        try {
            store.edit { it[stringPreferencesKey(key)] = value }
            true
        } catch (e: IOException) {
            false
        }

    override suspend fun remove(key: String) {
        try {
            store.edit { it.remove(stringPreferencesKey(key)) }
        } catch (e: IOException) {
            // Nothing to forget in a file that cannot be written.
        }
    }
}

/** The SharedPreferences the app kept its single household in before several homes (read once, then cleared). */
class LegacyHouseholdStorage(context: Context) : KeyValueStorage {

    private val prefs = context.applicationContext.getSharedPreferences(LEGACY_PREFS_NAME, Context.MODE_PRIVATE)

    override suspend fun string(key: String): String? = prefs.getString(key, null)

    override suspend fun set(key: String, value: String): Boolean = prefs.edit().putString(key, value).commit()

    override suspend fun remove(key: String) {
        prefs.edit().remove(key).apply()
    }

    private companion object {
        const val LEGACY_PREFS_NAME = "household"
    }
}
