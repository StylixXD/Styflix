package com.aperture.app.data.addon

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AddonValidatorTest {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private fun validPartnerManifest(): AddonManifest = AddonManifest(
        id = "com.example.anime.partner",
        name = "Example Anime Partner",
        version = "1.0.0",
        description = "Declarative JSON partner API + Embed SDK",
        ecosystem = "aperture",
        type = AddonManifest.TYPE_REST_EMBED,
        baseUrl = "https://partner.example.com/api/v1/",
        capabilities = listOf("search", "detail", "lookup", "embed_playback"),
        safetyParam = AddonSafetyParam(query = "adult", safeValue = "0"),
        endpoints = AddonEndpoints(
            searchPath = "/titles?q={query}&limit={limit}",
            detailPath = "/series/{id}",
            lookupPath = "/lookup?mal={mal}",
            embedSdkUrl = "https://partner.example.com/embed/sdk/v1.js",
            embedPageTemplate = "",
        ),
        allowedEmbedHosts = listOf("partner.example.com", "cdn.example.net"),
        supportsDirectDownload = false,
    )

    @Test
    fun `validateManifest accepts valid REST_EMBED manifest and normalizes baseUrl`() {
        val result = AddonValidator.validateManifest(validPartnerManifest())
        assertTrue(result.isSuccess)
        val manifest = result.getOrThrow()
        assertEquals("https://partner.example.com/api/v1", manifest.baseUrl)
        assertEquals("REST_EMBED", manifest.type)
        assertEquals(AddonEcosystem.APERTURE, manifest.resolvedEcosystem)
        assertTrue(manifest.allowedEmbedHosts.contains("partner.example.com"))
        assertTrue(manifest.allowedEmbedHosts.contains("cdn.example.net"))
        assertTrue(manifest.isEmbedOnly)
    }

    @Test
    fun `validateManifest rejects invalid id and unsupported type`() {
        assertTrue(AddonValidator.validateManifest(validPartnerManifest().copy(id = "x")).isFailure)
        assertTrue(AddonValidator.validateManifest(validPartnerManifest().copy(id = "bad id!")).isFailure)
        assertTrue(AddonValidator.validateManifest(validPartnerManifest().copy(type = "UNKNOWN_TYPE")).isFailure)
    }

    @Test
    fun `validateHttpsPublicUrl rejects http, localhost, private IPs, and trackers`() {
        assertNull(AddonValidator.validateHttpsPublicUrl("http://partner.example.com/api/v1"))
        assertNull(AddonValidator.validateHttpsPublicUrl("https://localhost:8443/api"))
        assertNull(AddonValidator.validateHttpsPublicUrl("https://127.0.0.1/api"))
        assertNull(AddonValidator.validateHttpsPublicUrl("https://10.0.0.5/api"))
        assertNull(AddonValidator.validateHttpsPublicUrl("https://192.168.1.10/api"))
        assertNull(AddonValidator.validateHttpsPublicUrl("https://169.254.169.254/latest/meta-data"))
        assertNull(AddonValidator.validateHttpsPublicUrl("https://172.16.0.1/api"))
        assertNull(AddonValidator.validateHttpsPublicUrl("https://100.64.0.1/api"))
        assertNull(AddonValidator.validateHttpsPublicUrl("https://doubleclick.net/api"))
        assertNull(AddonValidator.validateHttpsPublicUrl("https://google-analytics.com/collect"))
        assertNotNull(AddonValidator.validateHttpsPublicUrl("https://partner.example.com/api/v1"))
    }

    @Test
    fun `applySafetyParam appends adult=0 only when nsfw disallowed and absent`() {
        val sp = AddonSafetyParam(query = "adult", safeValue = "0")
        val added = AddonValidator.applySafetyParam(
            url = "https://partner.example.com/api/v1/titles?q=naruto&limit=20",
            safetyParam = sp,
            allowNsfwContent = false,
        )
        assertTrue(added.contains("adult=0"))

        val alreadyPresent = AddonValidator.applySafetyParam(
            url = "https://partner.example.com/api/v1/titles?q=naruto&adult=0",
            safetyParam = sp,
            allowNsfwContent = false,
        )
        assertEquals(1, Regex("adult=").findAll(alreadyPresent).count())

        val nsfwAllowed = AddonValidator.applySafetyParam(
            url = "https://partner.example.com/api/v1/titles?q=naruto",
            safetyParam = sp,
            allowNsfwContent = true,
        )
        assertFalse(nsfwAllowed.contains("adult="))
    }

    @Test
    fun `isHostAllowedForEmbed allows exact and subdomain matches and blocks external or tracker hosts`() {
        val hosts = listOf("partner.example.com", "cdn.example.net")
        assertTrue(AddonValidator.isHostAllowedForEmbed("https://partner.example.com/embed/sdk/v1.js", hosts))
        assertTrue(AddonValidator.isHostAllowedForEmbed("https://stream.cdn.example.net/player", hosts))
        assertFalse(AddonValidator.isHostAllowedForEmbed("http://partner.example.com/embed", hosts))
        assertFalse(AddonValidator.isHostAllowedForEmbed("https://evil.example.org/embed", hosts))
        assertFalse(AddonValidator.isHostAllowedForEmbed("https://popads.net/pop", hosts))
        assertFalse(AddonValidator.isHostAllowedForEmbed("https://ads.partner.example.com/banner", hosts))
    }

    @Test
    fun `parseSearchResults parses defensive shapes and filters adult titles when safe mode enabled`() {
        val manifest = AddonValidator.validateManifest(validPartnerManifest()).getOrThrow()
        val payload = """
            {
              "titles": [
                {
                  "id": "101",
                  "title": { "english": "Frieren", "romaji": "Sousou no Frieren" },
                  "poster": "https://cdn.example.net/frieren.jpg",
                  "year": "2023",
                  "adult": false
                },
                {
                  "id": "102",
                  "title": "Adult Sample",
                  "poster": "https://cdn.example.net/adult.jpg",
                  "isAdult": true
                }
              ]
            }
        """.trimIndent()

        val safeList = RestEmbedAddonClient.parseSearchResults(payload, manifest, allowNsfwContent = false, json = json)
        assertEquals(1, safeList.size)
        assertEquals("Frieren", safeList.first().title)
        assertEquals("com.example.anime.partner:101", safeList.first().detailPath)

        val fullList = RestEmbedAddonClient.parseSearchResults(payload, manifest, allowNsfwContent = true, json = json)
        assertEquals(2, fullList.size)
    }

    @Test
    fun `parseSeriesDetail maps episodes and malId safely`() {
        val manifest = AddonValidator.validateManifest(validPartnerManifest()).getOrThrow()
        val payload = """
            {
              "data": {
                "id": "52991",
                "title": { "english": "Frieren: Beyond Journey's End" },
                "synopsis": "An elf mage reflects on mortality.",
                "coverImage": { "large": "https://cdn.example.net/frieren-lg.jpg" },
                "totalEpisodes": 28,
                "malId": 52991,
                "adult": false
              }
            }
        """.trimIndent()

        val detail = RestEmbedAddonClient.parseSeriesDetail(payload, fallbackId = "fallback", manifest = manifest, json = json)
        assertNotNull(detail)
        assertEquals("52991", detail!!.animeId)
        assertEquals(28, detail.totalEpisodes)
        assertEquals(52991, detail.malId)
        assertFalse(detail.isAdult)
    }

    @Test
    fun `validateManifest handles websiteUrl permissively while rejecting invalid schemes and trackers`() {
        val withSite = validPartnerManifest().copy(websiteUrl = "https://cdn.example.net/")
        val validated = AddonValidator.validateManifest(withSite).getOrThrow()
        assertEquals("https://cdn.example.net/", validated.websiteUrl)
        assertTrue(AddonValidator.isHostAllowedForEmbed("https://cdn.example.net/", validated.allowedEmbedHosts))

        val httpSite = validPartnerManifest().copy(websiteUrl = "http://cdn.example.net/")
        assertTrue(AddonValidator.validateManifest(httpSite).isSuccess)

        val invalidScheme = validPartnerManifest().copy(websiteUrl = "ftp://cdn.example.net/")
        assertTrue(AddonValidator.validateManifest(invalidScheme).isFailure)

        val trackerSite = validPartnerManifest().copy(websiteUrl = "https://doubleclick.net/")
        assertTrue(AddonValidator.validateManifest(trackerSite).isFailure)
    }

    @Test
    fun `normalizeManifestInputUrl converts stremio scheme to https`() {
        assertEquals(
            "https://v3-cinemeta.strem.io/manifest.json",
            AddonValidator.normalizeManifestInputUrl("stremio://v3-cinemeta.strem.io/manifest.json"),
        )
        assertEquals(
            "https://example.com/addon/manifest.json",
            AddonValidator.normalizeManifestInputUrl("  https://example.com/addon/manifest.json  "),
        )
    }

    @Test
    fun `AddonManifestParser parses Stremio HTTP manifest from URL and detects search catalogs`() {
        val stremioJson = """
            {
              "id": "com.linvo.cinemeta",
              "version": "3.0.14",
              "name": "Cinemeta",
              "description": "The official addon for movie and series catalogs",
              "logo": "https://v3-cinemeta.strem.io/logo.png",
              "resources": [
                "catalog",
                { "name": "meta", "types": ["movie", "series"], "idPrefixes": ["tt"] },
                "stream"
              ],
              "types": ["movie", "series"],
              "idPrefixes": ["tt"],
              "catalogs": [
                {
                  "type": "movie",
                  "id": "top",
                  "name": "Popular Movies",
                  "extra": [{ "name": "search", "isRequired": false }]
                },
                {
                  "type": "series",
                  "id": "top",
                  "name": "Popular Series",
                  "extraSupported": ["search", "genre"]
                }
              ]
            }
        """.trimIndent()

        val result = AddonManifestParser.parse(
            rawJson = stremioJson,
            sourceUrl = "https://v3-cinemeta.strem.io/manifest.json",
            json = json,
        )
        assertTrue(result.isSuccess)
        val manifest = result.getOrThrow()
        assertEquals(AddonManifest.TYPE_STREMIO_HTTP, manifest.type)
        assertEquals(AddonEcosystem.STREMIO, manifest.resolvedEcosystem)
        assertEquals("https://v3-cinemeta.strem.io", manifest.baseUrl)
        assertEquals("https://v3-cinemeta.strem.io/logo.png", manifest.logoUrl)
        assertTrue(manifest.isStremioHttp)
        assertTrue(manifest.supportsStremioStream)
        assertTrue(manifest.supportsStremioMeta)
        assertFalse(manifest.isEmbedOnly)
        assertEquals(2, manifest.stremioCatalogs.size)
        assertTrue(manifest.stremioCatalogs.all { it.supportsSearch })
    }

    @Test
    fun `AddonManifestParser detects Nuvio, CloudStream, and Zangetsu ecosystems with declared providers`() {
        val nuvioManifestJson = """
            {
              "id": "org.nuvio.providers",
              "name": "Nuvio Providers Hub",
              "version": "1.2.0",
              "ecosystem": "nuvio",
              "baseUrl": "https://nuvio-bridge.example.com/api",
              "endpoints": {
                "streamPath": "/streams/{id}?season={season}&episode={episode}"
              },
              "providers": [
                { "id": "hd_mirror", "name": "HD Mirror", "type": "hls", "language": "EN" },
                { "id": "sub_mirror", "name": "Sub Mirror", "type": "mp4", "language": "JP" }
              ]
            }
        """.trimIndent()

        val nuvioManifest = AddonManifestParser.parse(nuvioManifestJson, json = json).getOrThrow()
        assertEquals(AddonEcosystem.NUVIO, nuvioManifest.resolvedEcosystem)
        assertTrue(nuvioManifest.supportsRestStreamBridge)
        assertTrue(nuvioManifest.supportsStreamResolution)
        assertEquals(2, nuvioManifest.resolvedProviders.size)
        assertEquals("HD Mirror", nuvioManifest.resolvedProviders.first().name)

        val cloudStreamJson = """
            {
              "id": "com.cloudstream.bridge",
              "name": "CloudStream JSON Bridge",
              "version": "2.0.0",
              "resources": ["stream"],
              "types": ["movie", "series"],
              "catalogs": []
            }
        """.trimIndent()
        val csManifest = AddonManifestParser.parse(
            rawJson = cloudStreamJson,
            sourceUrl = "https://cs-bridge.example.org/manifest.json",
            ecosystemHint = "cloudstream",
            json = json,
        ).getOrThrow()
        assertEquals(AddonEcosystem.CLOUDSTREAM, csManifest.resolvedEcosystem)
        assertTrue(csManifest.supportsStremioStream)

        val zangetsuJson = """
            {
              "id": "org.zangetsu.anime",
              "name": "Zangetsu Anime Bridge",
              "version": "1.0.0",
              "baseUrl": "https://zangetsu.example.org/v1",
              "endpoints": {
                "streamPath": "/watch?id={id}&ep={episode}"
              }
            }
        """.trimIndent()
        val zangetsuManifest = AddonManifestParser.parse(zangetsuJson, json = json).getOrThrow()
        assertEquals(AddonEcosystem.ZANGETSU, zangetsuManifest.resolvedEcosystem)
        assertTrue(zangetsuManifest.supportsRestStreamBridge)
    }

    @Test
    fun `AddonManifestParser supports CloudStream repos, Nuvio JS scrapers, standalone JS plugins, and local Stremio baseUrl check`() {
        val cs3Repo = """{"name":"CS3 Repo","pluginLists":["https://example.com/plugins.json"]}"""
        val cs3RepoParsed = AddonManifestParser.parse(cs3Repo, sourceUrl = "https://example.com/repo.json", json = json)
        assertTrue(cs3RepoParsed.isSuccess)
        val cs3Manifest = cs3RepoParsed.getOrThrow()
        assertEquals(AddonManifest.TYPE_PROVIDER_REPO, cs3Manifest.type)
        assertEquals(AddonEcosystem.CLOUDSTREAM, cs3Manifest.resolvedEcosystem)
        assertEquals(listOf("https://example.com/plugins.json"), cs3Manifest.pluginLists)

        val cs3PluginArray = """
            [
              {
                "name": "StreamSample",
                "internalName": "StreamSample",
                "url": "https://example.com/StreamSample.cs3",
                "tvTypes": ["Movie", "TvSeries"],
                "language": "en",
                "version": 3
              }
            ]
        """.trimIndent()
        val parsedArray = AddonManifestParser.parse(
            rawJson = cs3PluginArray,
            sourceUrl = "https://example.com/plugins.json",
            json = json,
        ).getOrThrow()
        assertEquals(AddonEcosystem.CLOUDSTREAM, parsedArray.resolvedEcosystem)
        assertEquals(1, parsedArray.providers.size)
        assertEquals("cs3", parsedArray.providers.first().format)
        assertEquals("https://example.com/StreamSample.cs3", parsedArray.providers.first().sourceUrl)

        val nuvioObject = """
            {
              "name": "Nuvio Providers Pack",
              "scrapers": [
                { "id": "vidsrc", "name": "VidSrc", "filename": "providers/vidsrc.js", "formats": ["movie", "tv"] },
                { "id": "anilist_bridge", "name": "Anime Bridge", "url": "https://cdn.example.net/js/anime.js", "supportedTypes": ["anime"] }
              ]
            }
        """.trimIndent()
        val nuvioManifest = AddonManifestParser.parse(
            rawJson = nuvioObject,
            sourceUrl = "https://nuvio.example.com/manifest.json",
            json = json,
        ).getOrThrow()
        assertEquals(AddonManifest.TYPE_PROVIDER_REPO, nuvioManifest.type)
        assertEquals(AddonEcosystem.NUVIO, nuvioManifest.resolvedEcosystem)
        assertEquals(2, nuvioManifest.providers.size)
        assertEquals("https://nuvio.example.com/providers/vidsrc.js", nuvioManifest.providers[0].sourceUrl)
        assertEquals("js", nuvioManifest.providers[0].format)
        assertEquals("https://cdn.example.net/js/anime.js", nuvioManifest.providers[1].sourceUrl)
        assertTrue(nuvioManifest.supportsStreamResolution)

        val standaloneJs = """
            // @name My Nuvio JS Provider
            // @version 1.2.0
            // @description Fast HLS scraper
            async function getStreams(tmdbId, mediaType, season, episode) {
              return [{ url: "https://cdn.example.net/stream.m3u8", quality: "1080p" }];
            }
            module.exports = { getStreams };
        """.trimIndent()
        val jsParsed = AddonManifestParser.parse(
            rawJson = standaloneJs,
            sourceUrl = "https://nuvio.example.com/myprovider.js",
            json = json,
        ).getOrThrow()
        assertEquals(AddonEcosystem.NUVIO, jsParsed.resolvedEcosystem)
        assertEquals(1, jsParsed.providers.size)
        assertEquals("js", jsParsed.providers.first().format)
        assertTrue(jsParsed.providers.first().inlineScript.contains("getStreams"))

        val localStremioMissingBase = """
            {
              "id": "org.example.stremio",
              "name": "Stream Provider",
              "version": "1.0.0",
              "resources": ["stream"],
              "types": ["movie"],
              "catalogs": []
            }
        """.trimIndent()
        assertTrue(AddonManifestParser.parse(localStremioMissingBase, sourceUrl = "", json = json).isFailure)

        val localStremioWithBase = """
            {
              "id": "org.example.stremio",
              "name": "Stream Provider",
              "version": "1.0.0",
              "baseUrl": "https://example.com/addon",
              "resources": ["stream"],
              "types": ["movie"],
              "catalogs": []
            }
        """.trimIndent()
        val parsedLocal = AddonManifestParser.parse(localStremioWithBase, sourceUrl = "", json = json)
        assertTrue(parsedLocal.isSuccess)
        assertEquals("https://example.com/addon", parsedLocal.getOrThrow().baseUrl)
        assertTrue(parsedLocal.getOrThrow().supportsStremioStream)
    }

    @Test
    fun `extractCs3MetadataJson reads manifest from cs3 zip safely without loading dex`() {
        val baos = java.io.ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(baos).use { zos ->
            zos.putNextEntry(java.util.zip.ZipEntry("classes.dex"))
            zos.write(byteArrayOf(0x64, 0x65, 0x78))
            zos.closeEntry()
            zos.putNextEntry(java.util.zip.ZipEntry("manifest.json"))
            zos.write("""{"name":"SampleCS3","version":2,"pluginClassName":"com.example.Sample"}""".toByteArray(Charsets.UTF_8))
            zos.closeEntry()
        }
        val extracted = AddonRepository.extractCs3MetadataJson(baos.toByteArray())
        assertNotNull(extracted)
        assertTrue(extracted!!.contains("SampleCS3"))
        assertFalse(extracted.contains("dex"))
    }

    @Test
    fun `NuvioJsRunner parseJsResult accepts http https and filters trackers or invalid urls`() {
        val raw = """
            {
              "streams": [
                { "url": "https://cdn.example.net/master.m3u8", "quality": "1080p", "name": "FastHLS", "headers": { "Referer": "https://cdn.example.net/" } },
                { "url": "http://direct.example.com/video.mp4", "quality": "720p" },
                { "url": "https://doubleclick.net/tracker.mp4", "quality": "480p" },
                { "url": "not-a-valid-url", "quality": "360p" }
              ]
            }
        """.trimIndent()
        val (streams, err) = NuvioJsRunner.parseJsResult(
            rawResultJson = raw,
            providerId = "nuvio:fast",
            providerName = "Nuvio • FastHLS",
            json = json,
        )
        assertNull(err)
        assertEquals(2, streams.size)
        assertEquals(1080, streams.first().resolution)
        assertEquals("HLS", streams.first().format)
        assertEquals("https://cdn.example.net/", streams.first().headers["Referer"])
        assertEquals(720, streams[1].resolution)
        assertEquals("MP4", streams[1].format)
    }

    @Test
    fun `RestEmbedAddonClient parseBridgeStreams parses streams, quality, format, and subtitles`() {
        val manifest = AddonManifest(
            id = "org.nuvio.bridge",
            name = "Nuvio Bridge",
            ecosystem = "nuvio",
            type = AddonManifest.TYPE_REST_DIRECT,
            baseUrl = "https://nuvio-bridge.example.com",
            endpoints = AddonEndpoints(streamPath = "/streams/{id}"),
        )
        val payload = """
            {
              "streams": [
                { "url": "https://cdn.example.net/v1/720.mp4", "quality": "720p", "provider": "MirrorA" },
                { "url": "https://cdn.example.net/v1/1080/master.m3u8", "quality": "1080p", "provider": "MirrorB" }
              ],
              "subtitles": [
                { "url": "https://cdn.example.net/subs/en.vtt", "lang": "en", "label": "English" }
              ]
            }
        """.trimIndent()

        val result = RestEmbedAddonClient.parseBridgeStreams(
            rawJson = payload,
            manifest = manifest,
            providerLabel = "Nuvio • Nuvio Bridge",
            json = json,
        )
        assertEquals("Nuvio • Nuvio Bridge", result.providerName)
        assertEquals(2, result.streams.size)
        assertEquals(1080, result.streams.first().resolution)
        assertEquals("HLS", result.streams.first().format)
        assertEquals(1, result.subtitles.size)
        assertEquals("English", result.subtitles.first().languageName)
    }

    @Test
    fun `StremioHttpClient parseMetaDetail extracts episode released date, duration, and rating`() {
        val payload = """
            {
              "meta": {
                "id": "tt0944947",
                "type": "series",
                "name": "Example Series",
                "runtime": "55 min",
                "imdbRating": "9.1",
                "videos": [
                  {
                    "id": "tt0944947:1:1",
                    "season": 1,
                    "episode": 1,
                    "title": "Pilot Episode",
                    "thumbnail": "https://cdn.example.net/ep1.jpg",
                    "overview": "First episode overview.",
                    "released": "2024-02-01T00:00:00.000Z",
                    "runtime": "1h 05m",
                    "rating": "9.3"
                  }
                ]
              }
            }
        """.trimIndent()

        val detail = StremioHttpClient.parseMetaDetail(
            body = payload,
            fallbackType = "series",
            fallbackId = "tt0944947",
            allowNsfwContent = false,
            json = json,
        )
        assertNotNull(detail)
        val ep = detail!!.seasons[1]?.firstOrNull()
        assertNotNull(ep)
        assertEquals("Pilot Episode", ep!!.title)
        assertEquals("2024-02-01", ep.released)
        assertEquals(65, ep.durationMinutes)
        assertEquals("9.3", ep.rating)
        assertEquals("https://cdn.example.net/ep1.jpg", ep.thumbnail)
    }

    @Test
    fun `AniListMetadataClient candidate scoring prefers exact TV show over music PV and decodes entities`() {
        val tvMatch = AniListMediaMeta(
            anilistId = 154587,
            title = "Frieren: Beyond Journey's End",
            romajiTitle = "Sousou no Frieren",
            seasonYear = 2023,
            format = "TV",
        )
        val musicPv = AniListMediaMeta(
            anilistId = 999999,
            title = "Frieren: Beyond Journey's End PV",
            seasonYear = 2023,
            format = "MUSIC",
        )
        val tvScore = AniListMetadataClient.scoreAniListCandidate("Frieren [Dub]", tvMatch, targetYear = 2023)
        val pvScore = AniListMetadataClient.scoreAniListCandidate("Frieren [Dub]", musicPv, targetYear = 2023)
        assertTrue(tvScore > pvScore)
        assertEquals("It's — fine...", AniListMetadataClient.stripHtml("<p>It&rsquo;s &mdash; fine&hellip;</p>"))
    }

    @Test
    fun `AddonManifestParser parses Keiyoushi manga index min json as ANIYOMI MANGA repository`() {
        val keiyoushiJson = """
            [
              {
                "name": "Tachiyomi: MangaDex",
                "pkg": "eu.kanade.tachiyomi.extension.en.mangadex",
                "apk": "tachiyomi-en.mangadex-v1.4.55.apk",
                "lang": "en",
                "version": "1.4.55",
                "nsfw": 0,
                "sources": [
                  { "name": "MangaDex", "lang": "en", "id": "2499283573021220255", "baseUrl": "https://mangadex.org" }
                ]
              },
              {
                "name": "Tachiyomi: MangaFire",
                "pkg": "eu.kanade.tachiyomi.extension.en.mangafire",
                "apk": "tachiyomi-en.mangafire-v1.4.12.apk",
                "lang": "en",
                "version": "1.4.12",
                "nsfw": 1,
                "sources": [
                  { "name": "MangaFire", "lang": "en", "id": "66112233", "baseUrl": "https://mangafire.to" }
                ]
              }
            ]
        """.trimIndent()

        val parsed = AddonManifestParser.parse(
            rawJson = keiyoushiJson,
            sourceUrl = "https://raw.githubusercontent.com/keiyoushi/extensions/repo/index.min.json",
            json = json,
        )
        assertTrue(parsed.isSuccess)
        val manifest = parsed.getOrThrow()
        assertEquals(AddonEcosystem.OTHERS, manifest.resolvedEcosystem)
        assertTrue(AddonContentCategory.MANGA in manifest.supportedCategories())
        assertEquals(2, manifest.resolvedProviders.size)
        assertEquals("MangaDex", manifest.resolvedProviders.first().name)
        assertTrue(manifest.resolvedProviders[1].isNsfw)
    }

    @Test
    fun `AniListMetadataClient parsePageResponse maps Manga chapters volumes and corner badge`() {
        val raw = """
            {
              "data": {
                "Page": {
                  "pageInfo": { "currentPage": 1, "hasNextPage": true },
                  "media": [
                    {
                      "id": 30002,
                      "type": "MANGA",
                      "title": { "english": "Berserk", "romaji": "Berserk" },
                      "coverImage": { "extraLarge": "https://s4.anilist.co/file/anilistcdn/media/manga/cover/large/berserk.jpg" },
                      "chapters": 376,
                      "volumes": 42,
                      "averageScore": 93,
                      "format": "MANGA",
                      "status": "RELEASING",
                      "genres": ["Action", "Dark Fantasy"]
                    }
                  ]
                }
              }
            }
        """.trimIndent()

        val page = AniListMetadataClient.parsePageResponse(
            rawJson = raw,
            allowNsfwContent = true,
            json = json,
            defaultMediaType = AniListMediaType.MANGA,
        )
        assertNull(page.error)
        assertEquals(1, page.items.size)
        val item = page.items.first()
        assertEquals(com.aperture.app.domain.model.MediaCategory.MANGA, item.category)
        assertEquals("376CH", item.cornerBadge)
        val meta = page.metaById["30002"]
        assertNotNull(meta)
        assertEquals(AniListMediaType.MANGA, meta!!.mediaType)
        assertEquals(376, meta.chapters)
        assertEquals(42, meta.volumes)
    }
}
