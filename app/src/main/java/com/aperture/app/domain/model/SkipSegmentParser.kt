package com.aperture.app.domain.model

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Normalizes skip intro, outro, recap, and credits metadata returned by any user-installed
 * addon ecosystem (Stremio, Nuvio, Zangetsu, Sora, Seanime, CloudStream bridges, REST, Custom JSON)
 * across movies, anime, TV series, and all video formats.
 */
object SkipSegmentParser {

    private val defaultJson = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private val CONTAINER_KEYS = setOf(
        "skiptimings",
        "skip_timings",
        "skipsegments",
        "skip_segments",
        "skiptimes",
        "skip_times",
        "skips",
        "segments",
        "timestamps",
        "intros",
        "introoutro",
        "intro_outro",
        "timings",
        "results",
    )

    private val CHAPTER_KEYS = setOf("chapters", "markers")

    private val WRAPPER_OBJECT_KEYS = setOf(
        "data",
        "result",
        "behaviorhints",
        "metadata",
    )

    private val DIRECT_TYPE_KEYS: Map<String, SkipSegmentType> = mapOf(
        "intro" to SkipSegmentType.INTRO,
        "op" to SkipSegmentType.INTRO,
        "opening" to SkipSegmentType.INTRO,
        "skipintro" to SkipSegmentType.INTRO,
        "skip_intro" to SkipSegmentType.INTRO,
        "introtiming" to SkipSegmentType.INTRO,
        "introtimings" to SkipSegmentType.INTRO,
        "intro_timing" to SkipSegmentType.INTRO,
        "intro_timings" to SkipSegmentType.INTRO,
        "optiming" to SkipSegmentType.INTRO,
        "op_timing" to SkipSegmentType.INTRO,
        "recap" to SkipSegmentType.RECAP,
        "skiprecap" to SkipSegmentType.RECAP,
        "skip_recap" to SkipSegmentType.RECAP,
        "previously" to SkipSegmentType.RECAP,
        "recaptiming" to SkipSegmentType.RECAP,
        "recap_timing" to SkipSegmentType.RECAP,
        "outro" to SkipSegmentType.OUTRO,
        "ed" to SkipSegmentType.OUTRO,
        "ending" to SkipSegmentType.OUTRO,
        "skipoutro" to SkipSegmentType.OUTRO,
        "skip_outro" to SkipSegmentType.OUTRO,
        "outrotiming" to SkipSegmentType.OUTRO,
        "outrotimings" to SkipSegmentType.OUTRO,
        "outro_timing" to SkipSegmentType.OUTRO,
        "outro_timings" to SkipSegmentType.OUTRO,
        "edtiming" to SkipSegmentType.OUTRO,
        "ed_timing" to SkipSegmentType.OUTRO,
        "credits" to SkipSegmentType.CREDITS,
        "endcredits" to SkipSegmentType.CREDITS,
        "end_credits" to SkipSegmentType.CREDITS,
        "postcredits" to SkipSegmentType.CREDITS,
        "post_credits" to SkipSegmentType.CREDITS,
        "post-credits" to SkipSegmentType.CREDITS,
        "skipcredits" to SkipSegmentType.CREDITS,
        "skip_credits" to SkipSegmentType.CREDITS,
        "closing" to SkipSegmentType.CREDITS,
        "creditstiming" to SkipSegmentType.CREDITS,
        "credits_timing" to SkipSegmentType.CREDITS,
    )

    private val FLAT_TYPE_PREFIXES: List<Pair<List<String>, SkipSegmentType>> = listOf(
        listOf("intro", "op", "opening") to SkipSegmentType.INTRO,
        listOf("recap") to SkipSegmentType.RECAP,
        listOf("outro", "ed", "ending") to SkipSegmentType.OUTRO,
        listOf("credits", "endcredits", "end_credits", "closing") to SkipSegmentType.CREDITS,
    )

    fun parseFromJsonString(rawJson: String, json: Json = defaultJson): List<SkipSegment> {
        if (rawJson.isBlank()) return emptyList()
        val elem = runCatching { json.parseToJsonElement(rawJson) }.getOrNull() ?: return emptyList()
        return parseFromJsonElement(elem)
    }

    fun parseFromJsonElement(element: JsonElement?): List<SkipSegment> = when (element) {
        is JsonObject -> parseFromJsonObject(element)
        is JsonArray -> normalize(
            element.flatMap { el ->
                when (el) {
                    is JsonObject -> parseSegmentObject(el, hintedType = null)?.let(::listOf)
                        ?: parseFromJsonObject(el)
                    else -> emptyList()
                }
            },
        )
        else -> emptyList()
    }

    fun parseFromJsonObject(obj: JsonObject?, depth: Int = 0): List<SkipSegment> {
        if (obj == null || depth > 3) return emptyList()
        val found = mutableListOf<SkipSegment>()
        val lowerMap = obj.entries.associate { it.key.lowercase(Locale.ROOT) to it.value }

        // 1. Named skip containers: skipTimings, skipSegments, skips, segments, timestamps, results, etc.
        for (key in CONTAINER_KEYS) {
            val child = lowerMap[key] ?: continue
            when (child) {
                is JsonArray -> child.forEach { el ->
                    parseSegmentElement(el, hintedType = null)?.let(found::add)
                }
                is JsonObject -> found.addAll(parseFromJsonObject(child, depth + 1))
                else -> Unit
            }
        }

        // 2. Chapters / markers (only accept items explicitly labeled as intro/recap/outro/credits)
        for (key in CHAPTER_KEYS) {
            val arr = lowerMap[key] as? JsonArray ?: continue
            arr.forEach { el ->
                if (el is JsonObject) {
                    parseSegmentObject(el, hintedType = null)?.let(found::add)
                }
            }
        }

        // 3. Direct named segment keys: { intro: { start, end }, outro: [1300, 1390], ... }
        for ((key, segType) in DIRECT_TYPE_KEYS) {
            val child = lowerMap[key] ?: continue
            when (child) {
                is JsonObject -> parseSegmentObject(child, hintedType = segType)?.let(found::add)
                is JsonArray -> {
                    val asPair = parseNumberPairArray(child, hintedType = segType, unitHint = null)
                    if (asPair != null) {
                        found.add(asPair)
                    } else {
                        child.forEach { el ->
                            parseSegmentElement(el, hintedType = segType)?.let(found::add)
                        }
                    }
                }
                else -> Unit // Never parse primitive strings (e.g., synopsis fields named "intro")
            }
        }

        // 4. Flat scalar timestamp pairs: introStart/introEnd, intro_start_ms/intro_end_ms, outroStart/outroEnd, etc.
        for ((prefixes, segType) in FLAT_TYPE_PREFIXES) {
            parseFlatPair(lowerMap, prefixes, segType)?.let(found::add)
        }

        // 5. Known safe wrapper sub-objects: data, result, behaviorHints, metadata
        for (wrapperKey in WRAPPER_OBJECT_KEYS) {
            val wrapperObj = lowerMap[wrapperKey] as? JsonObject ?: continue
            found.addAll(parseFromJsonObject(wrapperObj, depth + 1))
        }

        // 6. Fallback if this object itself is a standalone segment entry (has start/end & type)
        if (found.isEmpty()) {
            parseSegmentObject(obj, hintedType = null)?.let(found::add)
        }

        return normalize(found)
    }

    private fun parseSegmentElement(
        el: JsonElement,
        hintedType: SkipSegmentType?,
    ): SkipSegment? = when (el) {
        is JsonObject -> parseSegmentObject(el, hintedType)
        is JsonArray -> parseNumberPairArray(el, hintedType, unitHint = null)
        else -> null
    }

    private fun parseSegmentObject(
        obj: JsonObject,
        hintedType: SkipSegmentType?,
    ): SkipSegment? {
        val lower = obj.entries.associate { it.key.lowercase(Locale.ROOT) to it.value }

        val rawType = listOf("type", "skiptype", "skip_type", "category", "kind", "segmenttype", "segment_type", "label", "name", "title")
            .firstNotNullOfOrNull { k -> (lower[k] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() } }
            .orEmpty()

        val segType = parseSegmentType(rawType) ?: hintedType ?: return null
        val customLabel = listOf("label", "title", "name")
            .firstNotNullOfOrNull { k -> (lower[k] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() } }
            .orEmpty()

        // Support nested interval objects like AniSkip `{ skipType: "op", interval: { startTime: 10.5, endTime: 100.5 } }`
        val timeObjLower = ((lower["interval"] as? JsonObject)
            ?: (lower["time"] as? JsonObject)
            ?: (lower["range"] as? JsonObject)
            ?: (lower["timing"] as? JsonObject))
            ?.entries
            ?.associate { it.key.lowercase(Locale.ROOT) to it.value }
            ?: lower

        val unitHint = (timeObjLower["unit"] as? JsonPrimitive)?.contentOrNull
            ?: (lower["unit"] as? JsonPrimitive)?.contentOrNull

        val range = extractStartEndMs(timeObjLower, unitHint, allowOpenEnd = (segType == SkipSegmentType.OUTRO || segType == SkipSegmentType.CREDITS))
            ?: return null

        val label = if (customLabel.isNotBlank() && parseSegmentType(customLabel) != null) {
            if (customLabel.startsWith("skip", ignoreCase = true)) {
                customLabel
            } else {
                "Skip ${customLabel.replaceFirstChar { it.uppercase(Locale.ROOT) }}"
            }
        } else {
            customLabel.takeIf { it.isNotBlank() && it.length <= 28 } ?: segType.defaultLabel
        }

        return SkipSegment(
            type = segType,
            startMs = range.first,
            endMs = range.second,
            label = label,
        )
    }

    private fun parseNumberPairArray(
        arr: JsonArray,
        hintedType: SkipSegmentType?,
        unitHint: String?,
    ): SkipSegment? {
        if (arr.size != 2) return null
        val segType = hintedType ?: return null
        val firstPrim = arr[0] as? JsonPrimitive ?: return null
        val secondPrim = arr[1] as? JsonPrimitive ?: return null
        val range = resolvePairToMs(firstPrim, secondPrim, isDurationEnd = false, unitHint = unitHint)
            ?: return null
        return SkipSegment(
            type = segType,
            startMs = range.first,
            endMs = range.second,
            label = segType.defaultLabel,
        )
    }

    private fun parseFlatPair(
        lowerMap: Map<String, JsonElement>,
        prefixes: List<String>,
        segType: SkipSegmentType,
    ): SkipSegment? {
        for (prefix in prefixes) {
            // Check explicit ms flat keys
            val msStart = firstPrimitive(
                lowerMap,
                "${prefix}startms", "${prefix}_start_ms", "${prefix}beginms", "${prefix}_begin_ms", "${prefix}fromms", "${prefix}_from_ms",
            )
            val msEnd = firstPrimitive(
                lowerMap,
                "${prefix}endms", "${prefix}_end_ms", "${prefix}stopms", "${prefix}_stop_ms", "${prefix}toms", "${prefix}_to_ms",
            )
            if (msStart != null && msEnd != null) {
                resolvePairToMs(msStart, msEnd, isDurationEnd = false, unitHint = "ms")?.let { (s, e) ->
                    return SkipSegment(segType, s, e, segType.defaultLabel)
                }
            }

            // Check explicit seconds flat keys
            val secStart = firstPrimitive(
                lowerMap,
                "${prefix}startsec", "${prefix}_start_sec", "${prefix}startseconds", "${prefix}_start_seconds",
                "${prefix}beginsec", "${prefix}_begin_sec", "${prefix}fromsec", "${prefix}_from_sec",
            )
            val secEnd = firstPrimitive(
                lowerMap,
                "${prefix}endsec", "${prefix}_end_sec", "${prefix}endseconds", "${prefix}_end_seconds",
                "${prefix}stopsec", "${prefix}_stop_sec", "${prefix}tosec", "${prefix}_to_sec",
            )
            if (secStart != null && secEnd != null) {
                resolvePairToMs(secStart, secEnd, isDurationEnd = false, unitHint = "sec")?.let { (s, e) ->
                    return SkipSegment(segType, s, e, segType.defaultLabel)
                }
            }

            // Check unit-agnostic flat keys
            val rawStart = firstPrimitive(
                lowerMap,
                "${prefix}start", "${prefix}_start", "${prefix}starttime", "${prefix}_start_time",
                "${prefix}begin", "${prefix}_begin", "${prefix}from", "${prefix}_from",
            )
            val rawEnd = firstPrimitive(
                lowerMap,
                "${prefix}end", "${prefix}_end", "${prefix}endtime", "${prefix}_end_time",
                "${prefix}stop", "${prefix}_stop", "${prefix}to", "${prefix}_to",
            )
            if (rawStart != null && rawEnd != null) {
                resolvePairToMs(rawStart, rawEnd, isDurationEnd = false, unitHint = null)?.let { (s, e) ->
                    return SkipSegment(segType, s, e, segType.defaultLabel)
                }
            }
        }
        return null
    }

    private fun extractStartEndMs(
        lower: Map<String, JsonElement>,
        unitHint: String?,
        allowOpenEnd: Boolean,
    ): Pair<Long, Long>? {
        val msStart = firstPrimitive(lower, "startms", "start_ms", "beginms", "begin_ms", "fromms", "from_ms", "inms", "in_ms")
        val msEnd = firstPrimitive(lower, "endms", "end_ms", "stopms", "stop_ms", "toms", "to_ms", "outms", "out_ms")
        val msDur = firstPrimitive(lower, "durationms", "duration_ms")
        if (msStart != null && (msEnd != null || msDur != null)) {
            resolvePairToMs(msStart, msEnd ?: msDur!!, isDurationEnd = (msEnd == null), unitHint = "ms")?.let {
                return it
            }
        }

        val secStart = firstPrimitive(
            lower,
            "startsec", "start_sec", "startseconds", "start_seconds",
            "beginsec", "begin_sec", "fromsec", "from_sec",
        )
        val secEnd = firstPrimitive(
            lower,
            "endsec", "end_sec", "endseconds", "end_seconds",
            "stopsec", "stop_sec", "tosec", "to_sec",
        )
        val secDur = firstPrimitive(lower, "durationsec", "duration_sec", "durationseconds", "duration_seconds")
        if (secStart != null && (secEnd != null || secDur != null)) {
            resolvePairToMs(secStart, secEnd ?: secDur!!, isDurationEnd = (secEnd == null), unitHint = "sec")?.let {
                return it
            }
        }

        val rawStart = firstPrimitive(
            lower,
            "start", "starttime", "start_time", "begin", "from", "in", "offset",
        ) ?: return null
        val rawEnd = firstPrimitive(
            lower,
            "end", "endtime", "end_time", "stop", "to", "out",
        )
        val rawDur = firstPrimitive(lower, "duration", "length")

        if (rawEnd != null || rawDur != null) {
            return resolvePairToMs(
                rawStart = rawStart,
                rawEndOrDur = rawEnd ?: rawDur!!,
                isDurationEnd = (rawEnd == null),
                unitHint = unitHint,
            )
        }

        // Handle open-ended outro/credits (e.g., { type: "outro", start: 1320 } with no explicit end)
        if (allowOpenEnd) {
            val startMs = parseSingleTimeToMs(rawStart, unitHint)
            if (startMs != null && startMs > 0L) {
                return startMs to Long.MAX_VALUE
            }
        }
        return null
    }

    private fun resolvePairToMs(
        rawStart: JsonPrimitive,
        rawEndOrDur: JsonPrimitive,
        isDurationEnd: Boolean,
        unitHint: String?,
    ): Pair<Long, Long>? {
        val startClockMs = rawStart.contentOrNull?.let(::parseClockTimestampToMs)
        val endClockMs = rawEndOrDur.contentOrNull?.let(::parseClockTimestampToMs)
        if (startClockMs != null && endClockMs != null) {
            val resolvedEnd = if (isDurationEnd) startClockMs + endClockMs else endClockMs
            return if (resolvedEnd > startClockMs && resolvedEnd > 0L) {
                startClockMs.coerceAtLeast(0L) to resolvedEnd
            } else null
        }

        val startNum = rawStart.doubleOrNull ?: rawStart.contentOrNull?.trim()?.toDoubleOrNull() ?: return null
        val endNum = rawEndOrDur.doubleOrNull ?: rawEndOrDur.contentOrNull?.trim()?.toDoubleOrNull() ?: return null
        if (startNum < 0.0 || endNum <= 0.0) return null

        val normalizedHint = unitHint?.trim()?.lowercase(Locale.ROOT).orEmpty()
        val isMilliseconds = when {
            normalizedHint in setOf("ms", "millisecond", "milliseconds") -> true
            normalizedHint in setOf("s", "sec", "secs", "second", "seconds") -> false
            (startNum % 1.0 != 0.0) || (endNum % 1.0 != 0.0) -> false
            isDurationEnd -> endNum >= 1_800.0
            startNum >= 30_000.0 || endNum >= 30_000.0 || (endNum - startNum) >= 1_800.0 -> true
            else -> false
        }

        val factor = if (isMilliseconds) 1.0 else 1000.0
        val startMs = (startNum * factor).roundToLong().coerceAtLeast(0L)
        val deltaOrEndMs = (endNum * factor).roundToLong()
        val endMs = if (isDurationEnd) startMs + deltaOrEndMs else deltaOrEndMs
        return if (endMs > startMs && endMs > 0L) startMs to endMs else null
    }

    private fun parseSingleTimeToMs(raw: JsonPrimitive, unitHint: String?): Long? {
        raw.contentOrNull?.let(::parseClockTimestampToMs)?.let { return it }
        val num = raw.doubleOrNull ?: raw.contentOrNull?.trim()?.toDoubleOrNull() ?: return null
        if (num < 0.0) return null
        val normalizedHint = unitHint?.trim()?.lowercase(Locale.ROOT).orEmpty()
        val isMs = when {
            normalizedHint in setOf("ms", "millisecond", "milliseconds") -> true
            normalizedHint in setOf("s", "sec", "secs", "second", "seconds") -> false
            num % 1.0 != 0.0 -> false
            num >= 30_000.0 -> true
            else -> false
        }
        return (num * if (isMs) 1.0 else 1000.0).roundToLong()
    }

    private fun parseClockTimestampToMs(raw: String): Long? {
        val clean = raw.trim()
        if (!clean.contains(':')) return null
        val parts = clean.split(':')
        if (parts.size !in 2..3) return null
        return runCatching {
            val sec = parts.last().toDouble()
            val min = parts[parts.size - 2].toLong()
            val hrs = if (parts.size == 3) parts[0].toLong() else 0L
            if (sec < 0.0 || min < 0L || hrs < 0L) return null
            ((hrs * 3600L + min * 60L) * 1000L + (sec * 1000.0).roundToLong())
        }.getOrNull()
    }

    private fun parseSegmentType(rawType: String): SkipSegmentType? {
        val norm = rawType.trim().lowercase(Locale.ROOT)
            .replace('-', ' ')
            .replace('_', ' ')
            .replace(Regex("\\s+"), " ")
        if (norm.isEmpty()) return null
        return when {
            norm in setOf(
                "intro", "op", "opening", "mixed op", "opening credits",
                "title sequence", "skip intro", "skipintro", "opening theme",
            ) -> SkipSegmentType.INTRO
            norm in setOf(
                "recap", "previously", "previously on", "skip recap", "skiprecap",
            ) -> SkipSegmentType.RECAP
            norm in setOf(
                "outro", "ed", "ending", "mixed ed", "preview",
                "next episode", "skip outro", "skipoutro", "ending theme",
            ) -> SkipSegmentType.OUTRO
            norm in setOf(
                "credits", "credit", "end credits", "endcredits", "post credits",
                "postcredits", "closing", "closing credits", "skip credits", "skipcredits",
            ) -> SkipSegmentType.CREDITS
            else -> null
        }
    }

    private fun firstPrimitive(lowerMap: Map<String, JsonElement>, vararg keys: String): JsonPrimitive? {
        for (k in keys) {
            val p = lowerMap[k] as? JsonPrimitive ?: continue
            val content = p.contentOrNull
            if (content != null && !content.equals("null", ignoreCase = true) && content.isNotBlank()) {
                return p
            }
        }
        return null
    }

    fun normalize(segments: List<SkipSegment>): List<SkipSegment> {
        if (segments.isEmpty()) return emptyList()
        val sorted = segments
            .filter { it.startMs >= 0L && it.endMs > it.startMs && it.endMs > 0L }
            .sortedWith(compareBy<SkipSegment> { it.startMs }.thenBy { it.endMs })
        val deduped = mutableListOf<SkipSegment>()
        for (seg in sorted) {
            val duplicate = deduped.any { existing ->
                existing.type == seg.type &&
                    abs(existing.startMs - seg.startMs) <= 1_000L &&
                    (existing.endMs == seg.endMs || abs(existing.endMs - seg.endMs) <= 1_000L)
            }
            if (!duplicate) {
                deduped.add(seg)
            }
        }
        return deduped
    }

    fun merge(vararg lists: List<SkipSegment>): List<SkipSegment> =
        normalize(lists.flatMap { it })

    /**
     * Prefers stream-specific skip segments in [primary], and supplements with non-conflicting
     * segment types from cross-provider [fallback] (for example, an outro provided by another addon).
     */
    fun mergePreferringPrimary(
        primary: List<SkipSegment>,
        fallback: List<SkipSegment>,
    ): List<SkipSegment> {
        val cleanPrimary = normalize(primary)
        if (cleanPrimary.isEmpty()) return normalize(fallback)
        val cleanFallback = normalize(fallback)
        if (cleanFallback.isEmpty()) return cleanPrimary

        val primaryTypes = cleanPrimary.map { it.type }.toSet()
        val extras = cleanFallback.filter { fb ->
            fb.type !in primaryTypes && cleanPrimary.none { p -> overlaps(p, fb) }
        }
        return normalize(cleanPrimary + extras)
    }

    private fun overlaps(a: SkipSegment, b: SkipSegment): Boolean =
        a.startMs < b.endMs && b.startMs < a.endMs
}
