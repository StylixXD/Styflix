package com.aperture.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.aperture.app.data.cloud.ActiveProfileStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

private val Context.hiddenCategoriesStore: DataStore<Preferences> by preferencesDataStore(
    name = "aperture_hidden_categories",
)

data class HiddenCategoriesChangeEvent(
    val profileKey: String,
    val hiddenTitles: List<String>,
)

/**
 * Stores user-hidden Home / catalog categories in an isolated DataStore partitioned
 * by [ActiveProfileStore.activeProfileKey]:
 * - Signed out: `"local"` (stored only on device)
 * - Signed in:  `"$uid:$profileId"` (mirrored to Firestore when signed in)
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class HiddenCategoriesRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val activeProfileStore: ActiveProfileStore,
    private val json: Json,
) {
    private val _changes = MutableSharedFlow<HiddenCategoriesChangeEvent>(extraBufferCapacity = 16)
    val changes: SharedFlow<HiddenCategoriesChangeEvent> = _changes.asSharedFlow()

    val hiddenCategories: Flow<List<String>> = activeProfileStore.activeProfileKey.flatMapLatest { key ->
        val prefKey = keyFor(key)
        context.hiddenCategoriesStore.data.map { prefs ->
            decode(prefs[prefKey])
        }
    }

    val hiddenCategoryKeys: Flow<Set<String>> = hiddenCategories.map { list ->
        list.map { normalize(it) }.toSet()
    }

    suspend fun getCurrentHiddenList(): List<String> {
        val prefKey = keyFor(activeProfileStore.currentKey())
        return decode(context.hiddenCategoriesStore.data.first()[prefKey])
    }

    suspend fun getCurrentHiddenKeys(): Set<String> =
        getCurrentHiddenList().map { normalize(it) }.toSet()

    suspend fun hideCategory(title: String) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        val profileKey = activeProfileStore.currentKey()
        val prefKey = keyFor(profileKey)
        var updated: List<String> = emptyList()
        context.hiddenCategoriesStore.edit { prefs ->
            val current = decode(prefs[prefKey])
            val norm = normalize(clean)
            if (current.none { normalize(it) == norm }) {
                updated = (current + clean).take(MAX_HIDDEN)
                prefs[prefKey] = json.encodeToString(updated)
            } else {
                updated = current
            }
        }
        _changes.tryEmit(HiddenCategoriesChangeEvent(profileKey, updated))
    }

    suspend fun restoreCategory(title: String) {
        val norm = normalize(title)
        val profileKey = activeProfileStore.currentKey()
        val prefKey = keyFor(profileKey)
        var updated: List<String> = emptyList()
        context.hiddenCategoriesStore.edit { prefs ->
            updated = decode(prefs[prefKey]).filterNot { normalize(it) == norm }
            prefs[prefKey] = json.encodeToString(updated)
        }
        _changes.tryEmit(HiddenCategoriesChangeEvent(profileKey, updated))
    }

    suspend fun restoreAll() {
        val profileKey = activeProfileStore.currentKey()
        val prefKey = keyFor(profileKey)
        context.hiddenCategoriesStore.edit { prefs ->
            prefs.remove(prefKey)
        }
        _changes.tryEmit(HiddenCategoriesChangeEvent(profileKey, emptyList()))
    }

    suspend fun replaceForProfile(profileKey: String, titles: List<String>) {
        val cleanList = titles
            .map { it.trim() }
            .filter { it.isNotEmpty() && it.length <= 100 }
            .distinctBy { normalize(it) }
            .take(MAX_HIDDEN)
        val prefKey = keyFor(profileKey)
        context.hiddenCategoriesStore.edit { prefs ->
            prefs[prefKey] = json.encodeToString(cleanList)
        }
    }

    suspend fun clearForProfile(profileKey: String) {
        val prefKey = keyFor(profileKey)
        context.hiddenCategoriesStore.edit { prefs ->
            prefs.remove(prefKey)
        }
    }

    private fun decode(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<String>>(raw) }
            .getOrDefault(emptyList())
            .filter { it.isNotBlank() }
            .distinctBy { normalize(it) }
    }

    private fun keyFor(profileKey: String): Preferences.Key<String> =
        stringPreferencesKey("hidden_${profileKey.ifBlank { ActiveProfileStore.LOCAL_PROFILE_KEY }}")

    companion object {
        const val MAX_HIDDEN = 100

        fun normalize(title: String): String =
            title.trim().lowercase().replace(Regex("\\s+"), " ")
    }
}
