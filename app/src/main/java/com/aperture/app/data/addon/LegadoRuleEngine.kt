package com.aperture.app.data.addon

import com.aperture.app.data.provider.NovelChapterContent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

data class LegadoRequestSpec(
    val url: String,
    val method: String = "GET",
    val body: String = "",
    val headers: Map<String, String> = emptyMap(),
)

data class LegadoBookItem(
    val title: String,
    val author: String = "",
    val url: String,
    val coverUrl: String = "",
    val intro: String = "",
)

data class LegadoChapterItem(
    val title: String,
    val url: String,
)

data class LegadoBookDetail(
    val title: String,
    val author: String = "",
    val coverUrl: String = "",
    val intro: String = "",
    val chapters: List<LegadoChapterItem> = emptyList(),
)

/**
 * Pure declarative Legado book-source rule engine using Jsoup and kotlinx.serialization.
 *
 * Aperture stays strictly declarative: zero hardcoded book sources, endpoints, or scrapers.
 * Users supply their own Legado book-source JSON descriptors, and this engine executes
 * search, detail/TOC, and chapter content extraction against them.
 */
@Singleton
class LegadoRuleEngine @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val json: Json,
) {
    suspend fun search(
        sourceJson: String,
        query: String,
        page: Int = 1,
    ): Result<List<LegadoBookItem>> = withContext(Dispatchers.IO) {
        val source = parseSourceObject(sourceJson).getOrElse { return@withContext Result.failure(it) }
        val baseUrl = source.string("bookSourceUrl")
        val searchUrlTemplate = source.string("searchUrl")
        if (searchUrlTemplate.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Legado source is missing searchUrl."))
        }

        val ruleSearch = source["ruleSearch"] as? JsonObject
            ?: return@withContext Result.failure(IllegalArgumentException("Legado source is missing ruleSearch."))
        val bookListRule = ruleSearch.string("bookList")
        if (bookListRule.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Legado ruleSearch is missing bookList."))
        }

        val spec = parseRequestSpec(
            buildUrl(
                template = searchUrlTemplate,
                baseUrl = baseUrl,
                query = query,
                page = page,
            ),
        )
        val mergedHeaders = mergeHeaders(source.string("header"), spec.headers, json)
        val finalSpec = spec.copy(
            url = resolveUrl(spec.url, baseUrl),
            body = replacePlaceholders(spec.body, query, page),
            headers = mergedHeaders,
        )

        val html = executeRequest(finalSpec).getOrElse { return@withContext Result.failure(it) }
        val doc = Jsoup.parse(html, finalSpec.url)
        val nameRule = ruleSearch.string("name")
        val authorRule = ruleSearch.string("author")
        val bookUrlRule = ruleSearch.string("bookUrl")
        val coverRule = ruleSearch.string("coverUrl")
        val introRule = ruleSearch.string("intro")

        val items = selectElements(doc, bookListRule).mapNotNull { elem ->
            val title = extractString(elem, nameRule, finalSpec.url)
            val url = extractString(elem, bookUrlRule, finalSpec.url)
            if (title.isBlank() || url.isBlank()) {
                null
            } else {
                LegadoBookItem(
                    title = title,
                    author = extractString(elem, authorRule, finalSpec.url),
                    url = resolveUrl(url, baseUrl.ifBlank { finalSpec.url }),
                    coverUrl = extractString(elem, coverRule, finalSpec.url),
                    intro = extractString(elem, introRule, finalSpec.url),
                )
            }
        }
        Result.success(items)
    }

    suspend fun fetchDetail(
        sourceJson: String,
        bookUrl: String,
    ): Result<LegadoBookDetail> = withContext(Dispatchers.IO) {
        val source = parseSourceObject(sourceJson).getOrElse { return@withContext Result.failure(it) }
        val baseUrl = source.string("bookSourceUrl")
        val resolvedBookUrl = resolveUrl(bookUrl, baseUrl)
        val spec = parseRequestSpec(resolvedBookUrl).let { parsed ->
            parsed.copy(
                url = resolveUrl(parsed.url, baseUrl),
                headers = mergeHeaders(source.string("header"), parsed.headers, json),
            )
        }

        val html = executeRequest(spec).getOrElse { return@withContext Result.failure(it) }
        val detailDoc = Jsoup.parse(html, spec.url)
        val ruleBookInfo = source["ruleBookInfo"] as? JsonObject
        val ruleToc = source["ruleToc"] as? JsonObject

        val title = extractString(detailDoc, ruleBookInfo?.string("name"), spec.url)
        val author = extractString(detailDoc, ruleBookInfo?.string("author"), spec.url)
        val coverUrl = extractString(detailDoc, ruleBookInfo?.string("coverUrl"), spec.url)
        val intro = extractString(detailDoc, ruleBookInfo?.string("intro"), spec.url)
        val tocUrlRaw = extractString(detailDoc, ruleBookInfo?.string("tocUrl"), spec.url)

        val tocDoc = if (tocUrlRaw.isNotBlank() && tocUrlRaw != spec.url) {
            val tocSpec = parseRequestSpec(tocUrlRaw).let { parsed ->
                parsed.copy(
                    url = resolveUrl(parsed.url, baseUrl.ifBlank { spec.url }),
                    headers = mergeHeaders(source.string("header"), parsed.headers, json),
                )
            }
            val tocHtml = executeRequest(tocSpec).getOrElse { return@withContext Result.failure(it) }
            Jsoup.parse(tocHtml, tocSpec.url)
        } else {
            detailDoc
        }

        val tocBaseUrl = tocDoc.baseUri().ifBlank { spec.url }
        val chapterListRule = ruleToc?.string("chapterList").orEmpty()
        val chapterNameRule = ruleToc?.string("chapterName").orEmpty()
        val chapterUrlRule = ruleToc?.string("chapterUrl").orEmpty()

        val chapters = if (chapterListRule.isBlank()) {
            emptyList()
        } else {
            selectElements(tocDoc, chapterListRule).mapNotNull { elem ->
                val chTitle = extractString(elem, chapterNameRule, tocBaseUrl)
                val chUrl = extractString(elem, chapterUrlRule, tocBaseUrl)
                if (chTitle.isBlank() || chUrl.isBlank()) {
                    null
                } else {
                    LegadoChapterItem(
                        title = chTitle,
                        url = resolveUrl(chUrl, tocBaseUrl),
                    )
                }
            }
        }

        Result.success(
            LegadoBookDetail(
                title = title,
                author = author,
                coverUrl = coverUrl,
                intro = intro,
                chapters = chapters,
            ),
        )
    }

    suspend fun fetchChapterContent(
        sourceJson: String,
        chapterTitle: String,
        chapterUrl: String,
    ): Result<NovelChapterContent> = withContext(Dispatchers.IO) {
        val source = parseSourceObject(sourceJson).getOrElse { return@withContext Result.failure(it) }
        val baseUrl = source.string("bookSourceUrl")
        val ruleContent = source["ruleContent"] as? JsonObject
            ?: return@withContext Result.failure(IllegalArgumentException("Legado source is missing ruleContent."))
        val contentRule = ruleContent.string("content")
        if (contentRule.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Legado ruleContent is missing content."))
        }

        val spec = parseRequestSpec(chapterUrl).let { parsed ->
            parsed.copy(
                url = resolveUrl(parsed.url, baseUrl),
                headers = mergeHeaders(source.string("header"), parsed.headers, json),
            )
        }
        val html = executeRequest(spec).getOrElse { return@withContext Result.failure(it) }
        val doc = Jsoup.parse(html, spec.url)
        var extracted = extractString(doc, contentRule, spec.url)

        val replaceRegexRule = ruleContent.string("replaceRegex")
        if (replaceRegexRule.isNotBlank() && extracted.isNotBlank()) {
            extracted = applyRegexReplacements(extracted, replaceRegexRule)
        }

        if (extracted.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException("Legado rule extracted empty chapter content from ${spec.url}."),
            )
        }

        Result.success(
            NovelChapterContent(
                title = chapterTitle.ifBlank { doc.title() },
                html = extracted,
            ),
        )
    }

    private fun parseSourceObject(sourceJson: String): Result<JsonObject> {
        val trimmed = sourceJson.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Legado book source JSON is empty."))
        }
        val parsed = runCatching {
            json.parseToJsonElement(trimmed) as? JsonObject
        }.getOrNull() ?: return Result.failure(
            IllegalArgumentException("Legado book source must be a valid JSON object."),
        )
        return Result.success(parsed)
    }

    private fun executeRequest(spec: LegadoRequestSpec): Result<String> {
        val safeUrl = AddonValidator.validateAddonEndpointUrl(spec.url)
            ?: return Result.failure(IllegalArgumentException("Invalid or blocked Legado URL: ${spec.url}"))
        val builder = Request.Builder().url(safeUrl)
        spec.headers.forEach { (key, value) ->
            if (key.isNotBlank() && value.isNotBlank()) {
                builder.header(key, value)
            }
        }
        val upperMethod = spec.method.uppercase(Locale.ROOT)
        if (upperMethod == "POST") {
            val contentType = spec.headers.entries
                .firstOrNull { it.key.equals("Content-Type", ignoreCase = true) }
                ?.value
                ?: if (spec.body.trimStart().startsWith("{") || spec.body.trimStart().startsWith("[")) {
                    "application/json; charset=utf-8"
                } else {
                    "application/x-www-form-urlencoded; charset=utf-8"
                }
            builder.post(spec.body.toRequestBody(contentType.toMediaType()))
        } else {
            builder.get()
        }

        return runCatching {
            okHttpClient.newCall(builder.build()).execute().use { response ->
                if (!response.isSuccessful) {
                    return@runCatching Result.failure(
                        IllegalStateException("Legado request failed with HTTP ${response.code} for $safeUrl"),
                    )
                }
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) {
                    return@runCatching Result.failure(
                        IllegalStateException("Legado response body was empty for $safeUrl"),
                    )
                }
                Result.success(body)
            }
        }.getOrElse { err ->
            Result.failure(err)
        }
    }

    private fun mergeHeaders(
        sourceHeaderJson: String,
        specHeaders: Map<String, String>,
        jsonParser: Json,
    ): Map<String, String> {
        val merged = linkedMapOf<String, String>()
        if (sourceHeaderJson.isNotBlank()) {
            runCatching {
                val obj = jsonParser.parseToJsonElement(sourceHeaderJson.trim()) as? JsonObject
                obj?.forEach { (k, v) ->
                    val valStr = (v as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
                    if (k.isNotBlank() && valStr.isNotBlank()) {
                        merged[k.trim()] = valStr
                    }
                }
            }
        }
        specHeaders.forEach { (k, v) ->
            if (k.isNotBlank() && v.isNotBlank()) {
                merged[k.trim()] = v.trim()
            }
        }
        return merged
    }

    private fun JsonObject.string(key: String): String =
        (this[key] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()

    companion object {
        private val HEADER_JSON = Json {
            ignoreUnknownKeys = true
            isLenient = true
        }

        private val URL_ATTRIBUTES = setOf("href", "src", "data-src")

        internal fun parseRequestSpec(rawUrl: String): LegadoRequestSpec {
            val trimmed = rawUrl.trim()
            if (trimmed.isEmpty()) return LegadoRequestSpec(url = "")

            val optionStart = findRequestOptionDelimiter(trimmed)
            if (optionStart < 0) {
                return LegadoRequestSpec(url = trimmed, method = "GET")
            }

            val urlPart = trimmed.substring(0, optionStart).trim()
            val optionPart = trimmed.substring(optionStart + 1).trim()
            val obj = runCatching {
                HEADER_JSON.parseToJsonElement(optionPart) as? JsonObject
            }.getOrNull() ?: return LegadoRequestSpec(url = urlPart, method = "GET")

            val method = (obj["method"] as? JsonPrimitive)?.contentOrNull
                ?.trim()
                ?.uppercase(Locale.ROOT)
                ?.takeIf { it.isNotEmpty() }
                ?: "GET"

            val body = when (val bodyElem = obj["body"]) {
                null -> ""
                is JsonPrimitive -> bodyElem.contentOrNull.orEmpty()
                else -> bodyElem.toString()
            }

            val headers = linkedMapOf<String, String>()
            val headersElem = obj["headers"]
            if (headersElem is JsonObject) {
                headersElem.forEach { (k, v) ->
                    val vStr = (v as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
                    if (k.isNotBlank() && vStr.isNotBlank()) {
                        headers[k.trim()] = vStr
                    }
                }
            } else if (headersElem is JsonPrimitive && headersElem.isString) {
                runCatching {
                    val parsedHeaders = HEADER_JSON.parseToJsonElement(headersElem.content) as? JsonObject
                    parsedHeaders?.forEach { (k, v) ->
                        val vStr = (v as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
                        if (k.isNotBlank() && vStr.isNotBlank()) {
                            headers[k.trim()] = vStr
                        }
                    }
                }
            }

            return LegadoRequestSpec(
                url = urlPart,
                method = method,
                body = body,
                headers = headers,
            )
        }

        internal fun buildUrl(
            template: String,
            baseUrl: String,
            query: String = "",
            page: Int = 1,
        ): String {
            val trimmedTemplate = template.trim()
            if (trimmedTemplate.isEmpty()) return resolveUrl("", baseUrl)

            val optionStart = findRequestOptionDelimiter(trimmedTemplate)
            val urlTemplate = if (optionStart >= 0) trimmedTemplate.substring(0, optionStart).trim() else trimmedTemplate
            val optionsSuffix = if (optionStart >= 0) trimmedTemplate.substring(optionStart) else ""

            val replacedUrl = replacePlaceholders(urlTemplate, query, page)
            val resolvedUrl = resolveUrl(replacedUrl, baseUrl)
            if (optionsSuffix.isEmpty()) return resolvedUrl

            val replacedSuffix = replacePlaceholders(optionsSuffix, query, page)
            return "$resolvedUrl$replacedSuffix"
        }

        internal fun resolveUrl(rawUrl: String, baseUrl: String): String {
            val cleanRaw = rawUrl.trim()
            if (cleanRaw.isEmpty()) return baseUrl.trim()
            if (cleanRaw.startsWith("http://", ignoreCase = true) ||
                cleanRaw.startsWith("https://", ignoreCase = true)
            ) {
                return cleanRaw
            }
            if (cleanRaw.startsWith("//")) {
                return "https:$cleanRaw"
            }
            val cleanBase = baseUrl.trim()
            if (cleanBase.isEmpty()) return cleanRaw

            val resolved = cleanBase.toHttpUrlOrNull()?.resolve(cleanRaw)?.toString()
            if (!resolved.isNullOrBlank()) return resolved

            return if (cleanRaw.startsWith("/")) {
                "${cleanBase.trimEnd('/')}$cleanRaw"
            } else {
                "${cleanBase.trimEnd('/')}/$cleanRaw"
            }
        }

        internal fun selectElements(doc: Element, rule: String?): List<Element> {
            val rawRule = rule?.trim().orEmpty()
            if (rawRule.isEmpty()) return emptyList()

            val alternatives = splitTopLevel(rawRule, "||")
            for (alt in alternatives) {
                val selected = selectElementsSingle(doc, alt)
                if (selected.isNotEmpty()) return selected
            }
            return emptyList()
        }

        internal fun extractString(
            element: Element,
            rule: String?,
            baseUrl: String = "",
        ): String {
            val rawRule = rule?.trim().orEmpty()
            if (rawRule.isEmpty()) return ""

            val alternatives = splitTopLevel(rawRule, "||")
            for (alt in alternatives) {
                val extracted = extractStringSingle(element, alt, baseUrl)
                if (extracted.isNotBlank()) return extracted
            }
            return ""
        }

        private fun selectElementsSingle(root: Element, rawRule: String): List<Element> {
            val cleaned = rawRule.trim()
            if (cleaned.isEmpty()) return emptyList()

            if (cleaned.startsWith("@css:", ignoreCase = true)) {
                val selector = cleaned.substring(5).trim()
                return if (selector.isEmpty()) emptyList() else runCatching { root.select(selector).toList() }.getOrDefault(emptyList())
            }

            val segments = splitOutsideBracketsAndQuotes(cleaned, '@')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            if (segments.isEmpty()) return emptyList()

            var current = listOf(root)
            for (segment in segments) {
                val next = mutableListOf<Element>()
                for (el in current) {
                    val matches = runCatching { el.select(segment).toList() }.getOrDefault(emptyList())
                    next.addAll(matches)
                }
                current = next
                if (current.isEmpty()) return emptyList()
            }
            return current
        }

        private fun extractStringSingle(
            root: Element,
            rawRule: String,
            baseUrl: String,
        ): String {
            val hashIdx = rawRule.indexOf("##")
            val ruleBody = (if (hashIdx >= 0) rawRule.substring(0, hashIdx) else rawRule).trim()
            val regexPart = if (hashIdx >= 0) rawRule.substring(hashIdx) else ""

            val value = evaluateExtraction(root, ruleBody, baseUrl)
            val result = if (regexPart.isNotEmpty()) {
                applyRegexReplacements(value, regexPart)
            } else {
                value
            }
            return result.trim()
        }

        private fun evaluateExtraction(
            root: Element,
            ruleBody: String,
            baseUrl: String,
        ): String {
            if (ruleBody.isEmpty()) return ""

            if (ruleBody.startsWith("@css:", ignoreCase = true)) {
                val afterPrefix = ruleBody.substring(5).trim()
                val segments = splitOutsideBracketsAndQuotes(afterPrefix, '@')
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                if (segments.isEmpty()) return ""
                val last = segments.last()
                val hasAttrSuffix = segments.size >= 2 && isAttributeToken(last)
                val selector = if (hasAttrSuffix) {
                    segments.dropLast(1).joinToString(" ")
                } else {
                    afterPrefix
                }
                val targets = runCatching { root.select(selector).toList() }.getOrDefault(emptyList())
                if (targets.isEmpty()) return ""
                val attr = if (hasAttrSuffix) last else "text"
                return readAttribute(targets, attr, baseUrl)
            }

            // Bare attribute extraction on the current element, e.g. "@text", "@href", "@html"
            if (ruleBody.startsWith("@")) {
                val token = ruleBody.removePrefix("@").trim()
                return readAttribute(listOf(root), token, baseUrl)
            }

            val segments = splitOutsideBracketsAndQuotes(ruleBody, '@')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            if (segments.isEmpty()) return ""

            val hasTrailingAttr = segments.size >= 2 && isAttributeToken(segments.last())
            val selectorSegments = if (hasTrailingAttr) segments.dropLast(1) else segments
            val attrToken = if (hasTrailingAttr) segments.last() else "text"

            val targets = selectElementsSingle(root, selectorSegments.joinToString("@"))
            if (targets.isEmpty()) return ""
            return readAttribute(targets, attrToken, baseUrl)
        }

        private fun isAttributeToken(token: String): Boolean {
            if (token.isEmpty()) return false
            val lower = token.lowercase(Locale.ROOT)
            if (lower in setOf("text", "html", "textnodes", "owntext", "href", "src", "data-src")) {
                return true
            }
            return Regex("^[a-zA-Z][a-zA-Z0-9_-]*$").matches(token) &&
                !token.contains('.') && !token.contains('#') && !token.contains('[') && !token.contains(':') &&
                lower !in setOf(
                    "div", "span", "p", "a", "img", "li", "ul", "ol", "h1", "h2", "h3", "h4", "h5", "h6",
                    "article", "section", "header", "footer", "main", "nav", "table", "tr", "td", "th",
                    "tbody", "thead", "dd", "dt", "dl", "em", "strong", "b", "i", "br", "pre", "code",
                )
        }

        private fun readAttribute(
            elements: List<Element>,
            attrToken: String,
            baseUrl: String,
        ): String {
            val lower = attrToken.lowercase(Locale.ROOT)
            return when (lower) {
                "text" -> elements.map { it.text().trim() }.filter { it.isNotEmpty() }.joinToString("\n")
                "html" -> elements.map { it.html().trim() }.filter { it.isNotEmpty() }.joinToString("\n")
                "owntext" -> elements.map { it.ownText().trim() }.filter { it.isNotEmpty() }.joinToString("\n")
                "textnodes" -> elements
                    .flatMap { el -> el.textNodes().map { node -> node.text().trim() } }
                    .filter { it.isNotEmpty() }
                    .joinToString("\n")
                else -> {
                    val rawAttr = elements
                        .map { it.attr(attrToken).trim() }
                        .firstOrNull { it.isNotEmpty() }
                        .orEmpty()
                    if (rawAttr.isNotEmpty() && lower in URL_ATTRIBUTES && baseUrl.isNotBlank()) {
                        resolveUrl(rawAttr, baseUrl)
                    } else {
                        rawAttr
                    }
                }
            }
        }

        private fun applyRegexReplacements(input: String, regexSpec: String): String {
            var current = input
            val parts = regexSpec.split("##")
            // Expected shapes: "##pattern##replacement" -> ["", "pattern", "replacement"]
            // Optional trailing "###" / single replacement flag handled gracefully
            if (parts.size < 2) return current
            val pattern = parts.getOrNull(1).orEmpty()
            if (pattern.isEmpty()) return current
            val replacement = parts.getOrNull(2).orEmpty()
            val replaceFirstOnly = parts.size >= 4 && parts[3].equals("first", ignoreCase = true)
            current = runCatching {
                val regex = Regex(pattern)
                if (replaceFirstOnly) regex.replaceFirst(current, replacement) else regex.replace(current, replacement)
            }.getOrDefault(current)
            return current
        }

        private fun replacePlaceholders(input: String, query: String, page: Int): String {
            val encodedQuery = URLEncoder.encode(query, StandardCharsets.UTF_8.name())
            return input
                .replace("{{key}}", encodedQuery)
                .replace("{{page}}", page.toString())
        }

        private fun findRequestOptionDelimiter(raw: String): Int {
            var inSingle = false
            var inDouble = false
            var i = 0
            while (i < raw.length) {
                val c = raw[i]
                if (c == '\'' && !inDouble) {
                    inSingle = !inSingle
                } else if (c == '"' && !inSingle) {
                    inDouble = !inDouble
                } else if (c == ',' && !inSingle && !inDouble) {
                    var j = i + 1
                    while (j < raw.length && raw[j].isWhitespace()) {
                        j++
                    }
                    if (j < raw.length && raw[j] == '{') {
                        return i
                    }
                }
                i++
            }
            return -1
        }

        private fun splitTopLevel(input: String, delimiter: String): List<String> {
            val results = mutableListOf<String>()
            var bracketDepth = 0
            var parenDepth = 0
            var inSingle = false
            var inDouble = false
            var start = 0
            var i = 0
            while (i <= input.length - delimiter.length) {
                val c = input[i]
                when {
                    c == '\'' && !inDouble -> inSingle = !inSingle
                    c == '"' && !inSingle -> inDouble = !inDouble
                    !inSingle && !inDouble && c == '[' -> bracketDepth++
                    !inSingle && !inDouble && c == ']' && bracketDepth > 0 -> bracketDepth--
                    !inSingle && !inDouble && c == '(' -> parenDepth++
                    !inSingle && !inDouble && c == ')' && parenDepth > 0 -> parenDepth--
                    !inSingle && !inDouble && bracketDepth == 0 && parenDepth == 0 &&
                        input.startsWith(delimiter, startIndex = i) -> {
                        results.add(input.substring(start, i))
                        i += delimiter.length
                        start = i
                        continue
                    }
                }
                i++
            }
            results.add(input.substring(start))
            return results
        }

        private fun splitOutsideBracketsAndQuotes(input: String, delimiter: Char): List<String> {
            val results = mutableListOf<String>()
            var bracketDepth = 0
            var parenDepth = 0
            var inSingle = false
            var inDouble = false
            var start = 0
            for (i in input.indices) {
                val c = input[i]
                when {
                    c == '\'' && !inDouble -> inSingle = !inSingle
                    c == '"' && !inSingle -> inDouble = !inDouble
                    !inSingle && !inDouble && c == '[' -> bracketDepth++
                    !inSingle && !inDouble && c == ']' && bracketDepth > 0 -> bracketDepth--
                    !inSingle && !inDouble && c == '(' -> parenDepth++
                    !inSingle && !inDouble && c == ')' && parenDepth > 0 -> parenDepth--
                    !inSingle && !inDouble && bracketDepth == 0 && parenDepth == 0 && c == delimiter -> {
                        results.add(input.substring(start, i))
                        start = i + 1
                    }
                }
            }
            results.add(input.substring(start))
            return results
        }
    }
}
