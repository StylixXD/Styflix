package com.aperture.app.data.provider

import com.aperture.app.data.addon.AddonManifest
import com.aperture.app.data.addon.AddonProviderEntry
import com.aperture.app.data.addon.NuvioJsRunner
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import org.json.JSONArray
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Reading counterpart of [PlaybackProvider], modeled after Zangetsu's `ReadingProvider`
 * and AnymeX's `SourceMethods.getPageList` / `getNovelContent`.
 *
 * Aperture stays a pure reader/tracking client: no content APIs or scrapers are hardcoded;
 * only user-installed addons/plugins supply chapters, page image lists, and chapter text.
 */
data class ReadingPage(
    val url: String,
    val headers: Map<String, String> = emptyMap(),
)

data class ChapterItem(
    val id: String,
    val url: String,
    val name: String,
    val number: String = "",
    val scanlator: String = "",
    val dateUpload: String = "",
)

data class NovelChapterContent(
    val title: String,
    val html: String,
    val localBaseDir: String? = null,
)

interface ReadingAddonProvider {
    val id: String
    val name: String

    suspend fun getMangaPages(chapterUrl: String): Result<List<ReadingPage>>
    suspend fun getNovelChapter(chapterTitle: String, chapterUrl: String): Result<NovelChapterContent>
}

/**
 * Executes reading methods on user-installed JS plugins (LNReader CommonJS,
 * Seanime `findChapterPages`, Sora/Zangetsu chapter resolvers).
 * Always fails explicitly when a plugin returns missing/non-string content so
 * reading progress is never falsely marked completed.
 */
@Singleton
class JsReadingBridge @Inject constructor(
    private val jsRunner: NuvioJsRunner,
    private val json: Json,
) {
    suspend fun fetchMangaPages(
        manifest: AddonManifest,
        provider: AddonProviderEntry,
        chapterUrl: String,
    ): Result<List<ReadingPage>> {
        val args = JSONArray().put(chapterUrl).toString()
        val format = provider.scriptFormat.lowercase()
        val method = when (format) {
            "seanime" -> "findChapterPages"
            else -> "getPageList"
        }
        val raw = jsRunner.invokePluginMethod(
            manifest = manifest,
            provider = provider,
            methodName = method,
            argsJsonArray = args,
        ).getOrElse { return Result.failure(it) }

        return parsePages(raw, json)
    }

    suspend fun fetchNovelChapter(
        manifest: AddonManifest,
        provider: AddonProviderEntry,
        chapterTitle: String,
        chapterUrl: String,
    ): Result<NovelChapterContent> {
        val args = JSONArray().put(chapterUrl).toString()
        val raw = jsRunner.invokePluginMethod(
            manifest = manifest,
            provider = provider,
            methodName = "parseChapter",
            argsJsonArray = args,
        ).getOrElse { return Result.failure(it) }

        return parseNovelContent(raw, chapterTitle, json)
    }

    companion object {
        internal fun parsePages(rawJson: String, json: Json): Result<List<ReadingPage>> {
            val root = runCatching { json.parseToJsonElement(rawJson) as? JsonObject }.getOrNull()
                ?: return Result.failure(IllegalStateException("Invalid page list response."))
            val err = (root["error"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
            if (err != null) return Result.failure(IllegalStateException(err))

            val arr = root["data"] as? JsonArray
                ?: return Result.failure(IllegalStateException("Plugin returned no page list."))
            val pages = arr.mapNotNull { elem ->
                when (elem) {
                    is JsonPrimitive -> {
                        val u = elem.contentOrNull?.trim().orEmpty()
                        if (u.isEmpty()) null else ReadingPage(url = u)
                    }
                    is JsonObject -> {
                        val u = ((elem["url"] as? JsonPrimitive)?.contentOrNull
                            ?: (elem["imageUrl"] as? JsonPrimitive)?.contentOrNull
                            ?: (elem["src"] as? JsonPrimitive)?.contentOrNull)
                            ?.trim()
                            .orEmpty()
                        if (u.isEmpty()) return@mapNotNull null
                        val headers = (elem["headers"] as? JsonObject)?.entries?.mapNotNull { (k, v) ->
                            val valStr = (v as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
                            if (k.isBlank() || valStr.isEmpty()) null else k to valStr
                        }?.toMap().orEmpty()
                        ReadingPage(url = u, headers = headers)
                    }
                    else -> null
                }
            }
            return Result.success(pages)
        }

        internal fun parseNovelContent(
            rawJson: String,
            fallbackTitle: String,
            json: Json,
        ): Result<NovelChapterContent> {
            val root = runCatching { json.parseToJsonElement(rawJson) as? JsonObject }.getOrNull()
                ?: return Result.failure(IllegalStateException("Invalid chapter response."))
            val err = (root["error"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
            if (err != null) return Result.failure(IllegalStateException(err))

            val dataElem = root["data"]
            val html = when (dataElem) {
                is JsonPrimitive -> if (dataElem.isString) dataElem.content else return Result.failure(
                    IllegalStateException("Plugin returned non-text chapter content."),
                )
                is JsonObject -> ((dataElem["html"] as? JsonPrimitive)?.contentOrNull
                    ?: (dataElem["content"] as? JsonPrimitive)?.contentOrNull
                    ?: (dataElem["text"] as? JsonPrimitive)?.contentOrNull)
                    ?: return Result.failure(IllegalStateException("Plugin chapter object missing html/text."))
                else -> return Result.failure(IllegalStateException("Could not load chapter text from plugin."))
            }
            return Result.success(NovelChapterContent(title = fallbackTitle, html = html))
        }
    }
}
