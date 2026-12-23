package com.aperture.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.aperture.app.data.cloud.ActiveProfileStore
import com.aperture.app.data.local.WatchProgressEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

private val Context.addonWatchHistoryStore: DataStore<Preferences> by preferencesDataStore(
    name = "aperture_addon_history",
)

@Serializable
data class AddonWatchAttribution(
    val addonId: String,
    val sourceItemId: String = "",
    val sourceDetailPath: String = "",
    val updatedAtMs: Long = 0L,
)

/**
 * Tracks which installed addon each watched [WatchProgressEntity.subjectId] originated from,
 * partitioned by [ActiveProfileStore.activeProfileKey].
 *
 * Stored in an isolated DataStore so Room v4 tables and Firestore rules require no migration.
 * Works for Ani.pm, MovieBox Aperture, and any future addons automatically.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class AddonWatchHistoryRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val activeProfileStore: ActiveProfileStore,
    private val json: Json,
) {
    val attributions: Flow<Map<String, AddonWatchAttribution>> =
        activeProfileStore.activeProfileKey.flatMapLatest { profileKey ->
            val prefKey = keyFor(profileKey)
            context.addonWatchHistoryStore.data.map { prefs ->
                decode(prefs[prefKey])
            }
        }

    suspend fun recordAttribution(
        subjectId: String,
        addonId: String,
        sourceItemId: String = "",
        sourceDetailPath: String = "",
    ) {
        val cleanSubjectId = subjectId.trim()
        val cleanAddonId = addonId.trim()
        if (cleanSubjectId.isEmpty() || cleanAddonId.isEmpty()) return

        val profileKey = activeProfileStore.currentKey()
        val prefKey = keyFor(profileKey)
        context.addonWatchHistoryStore.edit { prefs ->
            val current = decode(prefs[prefKey]).toMutableMap()
            val previous = current[cleanSubjectId]
            current[cleanSubjectId] = AddonWatchAttribution(
                addonId = cleanAddonId,
                sourceItemId = sourceItemId.trim().ifBlank { previous?.sourceItemId.orEmpty() },
                sourceDetailPath = sourceDetailPath.trim().ifBlank { previous?.sourceDetailPath.orEmpty() },
                updatedAtMs = System.currentTimeMillis(),
            )
            // Bound map size so DataStore stays tiny and fast on TV devices
            val trimmed = if (current.size > MAX_ENTRIES) {
                current.entries
                    .sortedByDescending { it.value.updatedAtMs }
                    .take(MAX_ENTRIES)
                    .associate { it.key to it.value }
            } else {
                current
            }
            prefs[prefKey] = json.encodeToString(trimmed)
        }
    }

    private fun decode(raw: String?): Map<String, AddonWatchAttribution> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching { json.decodeFromString<Map<String, AddonWatchAttribution>>(raw) }
            .getOrDefault(emptyMap())
    }

    private fun keyFor(profileKey: String): Preferences.Key<String> =
        stringPreferencesKey("addon_history_${profileKey.ifBlank { ActiveProfileStore.LOCAL_PROFILE_KEY }}")

    companion object {
        private const val MAX_ENTRIES = 600
        const val EMBED_SUBJECT_PREFIX = "addon:"

        fun embedSubjectId(addonId: String, itemId: String): String =
            if (addonId.isBlank()) itemId else "$EMBED_SUBJECT_PREFIX$addonId:$itemId"

        fun extractEmbedAddonId(subjectId: String): String? {
            if (!subjectId.startsWith(EMBED_SUBJECT_PREFIX)) return null
            val rest = subjectId.removePrefix(EMBED_SUBJECT_PREFIX)
            val sep = rest.indexOf(':')
            return if (sep > 0) rest.substring(0, sep) else null
        }

        fun extractEmbedItemId(subjectId: String): String? {
            if (!subjectId.startsWith(EMBED_SUBJECT_PREFIX)) return null
            val rest = subjectId.removePrefix(EMBED_SUBJECT_PREFIX)
            val sep = rest.indexOf(':')
            return if (sep > 0 && sep + 1 < rest.length) rest.substring(sep + 1) else null
        }

        /**
         * Returns true when [entry] belongs to [targetAddonId].
         *
         * - Entries with an explicit recorded attribution belong strictly to that addon.
         * - Embed-player entries encoded as `"addon:<addonId>:<itemId>"` belong strictly to `<addonId>`.
         * - Pre-update legacy entries with no attribution fall back to direct REST catalog addons
         *   (e.g., MovieBox Aperture) so existing history stays visible without leaking into Ani.pm
         *   or future addons.
         */
        fun belongsToAddon(
            entry: WatchProgressEntity,
            targetAddonId: String,
            isDirectRestCatalog: Boolean,
            attributions: Map<String, AddonWatchAttribution>,
        ): Boolean {
            if (targetAddonId.isBlank()) return isDirectRestCatalog
            val explicit = attributions[entry.subjectId]?.addonId
            if (!explicit.isNullOrBlank()) {
                return explicit == targetAddonId
            }
            val embeddedAddonId = extractEmbedAddonId(entry.subjectId)
            if (!embeddedAddonId.isNullOrBlank()) {
                return embeddedAddonId == targetAddonId
            }
            return isDirectRestCatalog
        }

        fun resolveSourceItemId(
            subjectId: String,
            attributions: Map<String, AddonWatchAttribution>,
        ): String {
            val fromAttr = attributions[subjectId]?.sourceItemId
            if (!fromAttr.isNullOrBlank()) return fromAttr
            return extractEmbedItemId(subjectId) ?: subjectId
        }
    }
}
