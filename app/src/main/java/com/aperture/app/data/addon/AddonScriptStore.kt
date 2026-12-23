package com.aperture.app.data.addon

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Persists user-installed JavaScript plugin and extractor scripts on disk under
 * `filesDir/addon_scripts/` so `aperture_addons` DataStore stays small and fast.
 *
 * No bundled scripts are shipped; only user-installed addons write here.
 */
@Singleton
class AddonScriptStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val scriptsDir: File
        get() = File(context.filesDir, DIR_NAME).apply {
            if (!exists()) mkdirs()
        }

    fun saveScript(addonId: String, providerId: String, script: String): String {
        val clean = script
        require(clean.isNotBlank()) { "Script cannot be empty." }
        require(clean.length <= AddonValidator.MAX_INLINE_SCRIPT_CHARS) {
            "Script exceeds ${AddonValidator.MAX_INLINE_SCRIPT_CHARS / 1024} KB limit."
        }
        val key = buildKey(addonId, providerId)
        val target = File(scriptsDir, "$key.js")
        val tmp = File(scriptsDir, "$key.js.tmp")
        tmp.writeText(clean, Charsets.UTF_8)
        if (!tmp.renameTo(target)) {
            target.writeText(clean, Charsets.UTF_8)
            tmp.delete()
        }
        return key
    }

    fun readScript(addonId: String, providerId: String): String? {
        val target = File(scriptsDir, "${buildKey(addonId, providerId)}.js")
        if (!target.exists() || !target.isFile) return null
        return runCatching { target.readText(Charsets.UTF_8) }.getOrNull()
    }

    fun deleteScript(addonId: String, providerId: String) {
        runCatching { File(scriptsDir, "${buildKey(addonId, providerId)}.js").delete() }
    }

    fun deleteScriptsForAddon(addonId: String) {
        val prefix = sanitizeSegment(addonId) + "__"
        runCatching {
            scriptsDir.listFiles()?.forEach { file ->
                if (file.name.startsWith(prefix)) {
                    file.delete()
                }
            }
        }
    }

    fun saveExtractorScript(addonId: String, extractorId: String, script: String): String =
        saveScript(addonId, "ext_$extractorId", script)

    fun readExtractorScript(addonId: String, extractorId: String): String? =
        readScript(addonId, "ext_$extractorId")

    companion object {
        private const val DIR_NAME = "addon_scripts"

        internal fun sanitizeSegment(raw: String): String =
            raw.trim().replace(Regex("[^a-zA-Z0-9._-]"), "_").take(48).ifBlank { "addon" }

        internal fun buildKey(addonId: String, providerId: String): String {
            val safeAddon = sanitizeSegment(addonId)
            val safeProv = sanitizeSegment(providerId)
            val digest = MessageDigest.getInstance("SHA-256")
                .digest("$addonId::$providerId".toByteArray(Charsets.UTF_8))
                .take(6)
                .joinToString("") { "%02x".format(it) }
            return "${safeAddon}__${safeProv}_$digest"
        }
    }
}
