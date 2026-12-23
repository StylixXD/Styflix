package com.aperture.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

private val Context.readingProgressDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "aperture_reading_progress",
)

@Serializable
data class ReadingProgressRecord(
    val key: String,
    val profileId: String,
    val addonId: String,
    val itemId: String,
    val title: String,
    val chapterId: String,
    val chapterTitle: String,
    val isNovel: Boolean,
    val pageIndex: Int = 0,
    val totalPages: Int = 0,
    val scrollOffset: Int = 0,
    val updatedAtMs: Long = 0L,
)

/**
 * Persists manga and novel reading progress per profile in an isolated DataStore
 * so Room database schemas require no migration.
 */
@Singleton
class ReadingProgressRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val json: Json,
) {
    fun observeAll(profileId: String): Flow<List<ReadingProgressRecord>> {
        val prefKey = keyFor(profileId)
        return context.readingProgressDataStore.data.map { prefs ->
            decode(prefs[prefKey])
                .values
                .sortedByDescending { it.updatedAtMs }
        }
    }

    fun observeItem(profileId: String, itemKey: String): Flow<ReadingProgressRecord?> {
        val prefKey = keyFor(profileId)
        return context.readingProgressDataStore.data.map { prefs ->
            decode(prefs[prefKey])[itemKey]
        }
    }

    suspend fun saveProgress(record: ReadingProgressRecord) {
        val cleanKey = record.key.trim()
        if (cleanKey.isEmpty()) return
        val prefKey = keyFor(record.profileId)
        val stamped = if (record.updatedAtMs > 0L) record.copy(key = cleanKey) else {
            record.copy(key = cleanKey, updatedAtMs = System.currentTimeMillis())
        }
        context.readingProgressDataStore.edit { prefs ->
            val current = decode(prefs[prefKey]).toMutableMap()
            current[cleanKey] = stamped
            val trimmed = if (current.size > MAX_RECORDS_PER_PROFILE) {
                current.entries
                    .sortedByDescending { it.value.updatedAtMs }
                    .take(MAX_RECORDS_PER_PROFILE)
                    .associate { it.key to it.value }
            } else {
                current
            }
            prefs[prefKey] = json.encodeToString(trimmed)
        }
    }

    suspend fun remove(profileId: String, key: String) {
        val cleanKey = key.trim()
        if (cleanKey.isEmpty()) return
        val prefKey = keyFor(profileId)
        context.readingProgressDataStore.edit { prefs ->
            val current = decode(prefs[prefKey]).toMutableMap()
            if (current.remove(cleanKey) != null) {
                prefs[prefKey] = json.encodeToString(current)
            }
        }
    }

    suspend fun clearForProfile(profileId: String) {
        val prefKey = keyFor(profileId)
        context.readingProgressDataStore.edit { prefs ->
            prefs.remove(prefKey)
        }
    }

    private fun decode(raw: String?): Map<String, ReadingProgressRecord> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching { json.decodeFromString<Map<String, ReadingProgressRecord>>(raw) }
            .getOrDefault(emptyMap())
    }

    private fun keyFor(profileId: String): Preferences.Key<String> {
        val sanitized = profileId.trim().ifBlank { DEFAULT_PROFILE_ID }
            .replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return stringPreferencesKey("reading_progress_$sanitized")
    }

    companion object {
        private const val DEFAULT_PROFILE_ID = "local"
        private const val MAX_RECORDS_PER_PROFILE = 500
    }
}
