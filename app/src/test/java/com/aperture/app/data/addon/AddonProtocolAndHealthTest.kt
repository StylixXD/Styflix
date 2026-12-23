package com.aperture.app.data.addon

import com.aperture.app.data.provider.JsReadingBridge
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AddonProtocolAndHealthTest {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    @Test
    fun `StremioResourceSpec enforces per-resource types and idPrefixes`() {
        val manifestJson = """
            {
              "id": "org.example.scoped",
              "name": "Scoped Stremio Addon",
              "version": "1.0.0",
              "baseUrl": "https://addon.example.com",
              "resources": [
                { "name": "meta", "types": ["movie"], "idPrefixes": ["tt"] },
                { "name": "stream", "types": ["series"], "idPrefixes": ["kitsu:"] },
                "subtitles"
              ],
              "types": ["movie", "series"],
              "catalogs": [
                {
                  "type": "movie",
                  "id": "discover",
                  "name": "Discover",
                  "extra": [
                    { "name": "search", "isRequired": true },
                    { "name": "genre", "options": ["Action", "Drama"] },
                    { "name": "skip" }
                  ]
                }
              ]
            }
        """.trimIndent()

        val manifest = AddonManifestParser.parse(manifestJson, json = json).getOrThrow()
        assertTrue(manifest.supportsStremioResource("meta", "movie", "tt1234567"))
        assertFalse(manifest.supportsStremioResource("meta", "series", "tt1234567"))
        assertFalse(manifest.supportsStremioResource("meta", "movie", "kitsu:123"))

        assertTrue(manifest.supportsStremioResource("stream", "series", "kitsu:42"))
        assertFalse(manifest.supportsStremioResource("stream", "series", "tt1234567"))
        assertTrue(manifest.supportsStremioSubtitles)

        val cat = manifest.stremioCatalogs.single()
        assertTrue(cat.supportsSearch)
        assertTrue(cat.requiresSearch)
        assertTrue(cat.supportsGenre)
        assertTrue(cat.supportsSkip)
        assertEquals(listOf("Action", "Drama"), cat.genres)
    }

    @Test
    fun `StremioHttpClient buildCatalogUrl encodes search genre and skip extras`() {
        val catalog = StremioCatalogEntry(
            type = "series",
            id = "top",
            name = "Top",
            supportsSearch = true,
            supportsGenre = true,
            supportsSkip = true,
        )
        val plain = StremioHttpClient.buildCatalogUrl("https://addon.example.com/", catalog)
        assertEquals("https://addon.example.com/catalog/series/top.json", plain)

        val filtered = StremioHttpClient.buildCatalogUrl(
            baseUrl = "https://addon.example.com",
            catalog = catalog,
            searchQuery = "Solo Leveling",
            genre = "Action",
            skip = 40,
        )
        assertEquals(
            "https://addon.example.com/catalog/series/top/search=Solo%20Leveling&genre=Action&skip=40.json",
            filtered,
        )
    }

    @Test
    fun `AddonManifestParser detects Zangetsu Sora Seanime LNReader and Legado formats`() {
        val zangetsuScript = """
            function getInfo() { return { name: "DemoZ", type: "anime" }; }
            function getVideoSources(epUrl) { return extractVideo(epUrl, {}); }
        """.trimIndent()
        val zManifest = AddonManifestParser.parse(zangetsuScript, "https://example.com/demoz.js", json).getOrThrow()
        assertEquals(AddonEcosystem.ZANGETSU, zManifest.resolvedEcosystem)
        assertEquals("zangetsu", zManifest.providers.single().scriptFormat)

        val soraScript = """
            async function extractEpisodes(url) { return []; }
            async function extractStreamUrl(url) { return "https://cdn.example.com/v.m3u8"; }
        """.trimIndent()
        val sManifest = AddonManifestParser.parse(soraScript, "https://example.com/sora_mod.js", json).getOrThrow()
        assertEquals(AddonEcosystem.OTHERS, sManifest.resolvedEcosystem)
        assertEquals("sora", sManifest.providers.single().scriptFormat)

        val lnScript = """
            exports.default = {
              id: "demo-novel",
              name: "Demo Novel",
              popularNovels: async function(page) { return []; },
              parseNovel: async function(path) { return {}; },
              parseChapter: async function(path) { return "<p>Hi</p>"; }
            };
        """.trimIndent()
        val lnManifest = AddonManifestParser.parse(lnScript, "https://example.com/novel.js", json).getOrThrow()
        assertEquals("lnreader", lnManifest.providers.single().scriptFormat)
        assertTrue(AddonContentCategory.NOVELS in lnManifest.supportedCategories())

        val legadoArray = """
            [
              {
                "bookSourceName": "Sample Novel Book",
                "bookSourceUrl": "https://books.example.com",
                "bookSourceGroup": "Light Novel",
                "ruleSearch": { "bookList": ".item" },
                "ruleContent": { "content": "#chapter" }
              }
            ]
        """.trimIndent()
        val legadoManifest = AddonManifestParser.parse(legadoArray, "https://example.com/books.json", json).getOrThrow()
        assertEquals("legado", legadoManifest.providers.single().format)
        assertEquals("legado", legadoManifest.providers.single().scriptFormat)
        assertTrue("novel" in legadoManifest.capabilities)
    }

    @Test
    fun `SourceHealthStore ranks fastest recent providers first and cools repeated timeouts`() {
        val store = SourceHealthStore()
        val now = 1_000_000L
        store.recordSuccess("slow", latencyMs = 1800L, nowMs = now)
        store.recordSuccess("fast", latencyMs = 120L, nowMs = now)
        store.recordFailure("dead", ProviderFailureReason.TIMED_OUT, nowMs = now)
        store.recordFailure("dead", ProviderFailureReason.TIMED_OUT, nowMs = now + 1000L)

        assertTrue(store.isCoolingDown("dead", nowMs = now + 5000L))
        assertFalse(store.isCoolingDown("fast", nowMs = now + 5000L))

        val ranked = store.rank(
            listOf("dead", "unknown", "slow", "fast"),
            keyOf = { it },
            nowMs = now + 5000L,
        )
        assertEquals(listOf("fast", "slow", "unknown", "dead"), ranked)
    }

    @Test
    fun `NuvioJsRunner parseJsSubtitles extracts top-level and per-stream subtitles`() {
        val raw = """
            {
              "streams": [
                {
                  "url": "https://cdn.example.net/master.m3u8",
                  "quality": "1080p",
                  "subtitles": [
                    { "url": "https://cdn.example.net/s1.vtt", "lang": "es", "label": "Spanish" }
                  ]
                }
              ],
              "subtitles": [
                { "url": "https://cdn.example.net/en.vtt", "lang": "en", "label": "English" }
              ]
            }
        """.trimIndent()
        val subs = NuvioJsRunner.parseJsSubtitles(raw, "nuvio:test", json)
        assertEquals(2, subs.size)
        assertEquals("English", subs[0].languageName)
        assertEquals("Spanish", subs[1].languageName)
    }

    @Test
    fun `JsReadingBridge parses manga pages with headers and rejects invalid novel chapter`() {
        val pagesJson = """
            {
              "data": [
                { "url": "https://img.example.com/1.webp", "headers": { "Referer": "https://manga.example.com/" } },
                "https://img.example.com/2.webp"
              ]
            }
        """.trimIndent()
        val pages = JsReadingBridge.parsePages(pagesJson, json).getOrThrow()
        assertEquals(2, pages.size)
        assertEquals("https://manga.example.com/", pages[0].headers["Referer"])

        val validChapter = JsReadingBridge.parseNovelContent(
            """{"data":"<p>Chapter text</p>"}""",
            fallbackTitle = "Ch 1",
            json = json,
        )
        assertTrue(validChapter.isSuccess)
        assertEquals("<p>Chapter text</p>", validChapter.getOrThrow().html)

        val brokenChapter = JsReadingBridge.parseNovelContent(
            """{"data":null}""",
            fallbackTitle = "Ch 1",
            json = json,
        )
        assertTrue(brokenChapter.isFailure)
        assertNotNull(brokenChapter.exceptionOrNull())
    }

    @Test
    fun `AddonManifestParser parses Zangetsu-style index json with sources file singular type and relative logo`() {
        val indexJson = """
            {
              "name": "Sample JS Providers",
              "description": "Demo repo using sources + file + singular type",
              "sources": [
                {
                  "id": "demo_anime",
                  "name": "Demo Anime",
                  "version": "1.0.2",
                  "type": "anime",
                  "lang": "en",
                  "file": "providers/demo_anime.js",
                  "logo": "icons/demo_anime.png",
                  "nsfw": false
                },
                {
                  "id": "demo_movie",
                  "name": "Demo Movie",
                  "version": "1.0.4",
                  "type": "movie",
                  "lang": "hi",
                  "file": "providers/demo_movie.js",
                  "nsfw": false
                }
              ]
            }
        """.trimIndent()

        val manifest = AddonManifestParser.parse(
            rawJson = indexJson,
            sourceUrl = "https://raw.example.com/owner/repo/main/index.json",
            json = json,
        ).getOrThrow()

        assertEquals(AddonManifest.TYPE_PROVIDER_REPO, manifest.type)
        assertEquals(2, manifest.providers.size)

        val anime = manifest.providers[0]
        assertEquals("https://raw.example.com/owner/repo/main/providers/demo_anime.js", anime.sourceUrl)
        assertEquals("https://raw.example.com/owner/repo/main/icons/demo_anime.png", anime.logoUrl)
        assertEquals(listOf("anime"), anime.types)
        assertEquals("js", anime.format)
        assertEquals("zangetsu", anime.scriptFormat)

        val movie = manifest.providers[1]
        assertEquals("https://raw.example.com/owner/repo/main/providers/demo_movie.js", movie.sourceUrl)
        assertEquals(listOf("movie"), movie.types)
        assertEquals(listOf("hi"), movie.languages)
    }

    @Test
    fun `AddonManifestParser resolves extractor file field and keeps REST_EMBED intact`() {
        val repoJson = """
            {
              "name": "Repo With Extractors",
              "sources": [{ "id": "s1", "name": "Src", "file": "providers/s1.js", "type": "anime" }],
              "extractors": [{ "id": "mp4up", "name": "Mp4upload", "hosts": ["mp4upload.com"], "file": "extractors/mp4upload.js" }]
            }
        """.trimIndent()
        val repo = AddonManifestParser.parse(
            rawJson = repoJson,
            sourceUrl = "https://raw.example.com/o/r/main/index.json",
            json = json,
        ).getOrThrow()
        assertEquals(1, repo.extractors.size)
        assertEquals("https://raw.example.com/o/r/main/extractors/mp4upload.js", repo.extractors[0].sourceUrl)

        val embedJson = """
            {
              "id": "pm.ani.official",
              "name": "Ani.pm",
              "version": "1.0.0",
              "type": "REST_EMBED",
              "baseUrl": "https://api.example.org",
              "sources": ["sub", "dub"],
              "endpoints": {
                "searchPath": "/search?q={query}",
                "detailPath": "/anime/{id}"
              }
            }
        """.trimIndent()
        val embed = AddonManifestParser.parse(rawJson = embedJson, json = json).getOrThrow()
        assertEquals(AddonManifest.TYPE_REST_EMBED, embed.type)
        assertTrue(!embed.isProviderRepo)
    }

    @Test
    fun `NuvioJsRunner parses Zangetsu home rows and detail episodes or chapters`() {
        val homeJson = """
            {
              "sections": [
                {
                  "title": "Trending Now",
                  "items": [
                    { "id": "abc", "title": "Show One", "url": "abc", "cover": "https://img.example.com/1.jpg", "type": "anime" }
                  ]
                }
              ]
            }
        """.trimIndent()
        val sections = NuvioJsRunner.parseJsHomeSections(homeJson, "Fallback", json).getOrThrow()
        assertEquals(1, sections.size)
        assertEquals("Trending Now", sections[0].title)
        assertEquals("Show One", sections[0].items[0].title)

        val detailJson = """
            {
              "detail": {
                "id": "abc",
                "title": "Show One",
                "url": "abc",
                "cover": "https://img.example.com/1.jpg",
                "description": "Synopsis",
                "genres": ["Action", "Fantasy"],
                "episodes": [
                  { "id": "ep1", "title": "Episode 1", "number": 1, "url": "proto://abc/sub/1" },
                  { "id": "ep2", "title": "Episode 2", "number": 2, "url": "proto://abc/sub/2" }
                ]
              }
            }
        """.trimIndent()
        val detail = NuvioJsRunner.parseJsDetail(detailJson, "abc", "Fallback", json).getOrThrow()
        assertEquals("Show One", detail.title)
        assertEquals(2, detail.episodes.size)
        assertEquals("proto://abc/sub/2", detail.episodes[1].url)

        val novelJson = """
            {
              "detail": {
                "name": "Sample Novel",
                "path": "novels/sample",
                "chapters": [
                  { "name": "Chapter 1", "path": "novels/sample/ch1", "chapterNumber": 1 }
                ]
              }
            }
        """.trimIndent()
        val novel = NuvioJsRunner.parseJsDetail(novelJson, "novels/sample", "Fallback", json).getOrThrow()
        assertEquals("Sample Novel", novel.title)
        assertEquals(1, novel.episodes.size)
        assertEquals("novels/sample/ch1", novel.episodes[0].url)
    }
}
