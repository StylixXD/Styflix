package com.aperture.app.data.addon

import com.aperture.app.data.debrid.DebridResolver
import kotlinx.serialization.json.Json
import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LegadoAndDebridTest {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    @Test
    fun `LegadoRuleEngine parseRequestSpec handles plain GET and POST options JSON`() {
        val getSpec = LegadoRuleEngine.parseRequestSpec("https://books.example.com/search?q=test")
        assertEquals("https://books.example.com/search?q=test", getSpec.url)
        assertEquals("GET", getSpec.method)
        assertTrue(getSpec.body.isEmpty())
        assertTrue(getSpec.headers.isEmpty())

        val postRaw = """https://books.example.com/api/search,{"method":"POST","body":"key=hello&page=2","headers":{"X-Client":"reader","Content-Type":"application/x-www-form-urlencoded"}}"""
        val postSpec = LegadoRuleEngine.parseRequestSpec(postRaw)
        assertEquals("https://books.example.com/api/search", postSpec.url)
        assertEquals("POST", postSpec.method)
        assertEquals("key=hello&page=2", postSpec.body)
        assertEquals("reader", postSpec.headers["X-Client"])

        val malformed = LegadoRuleEngine.parseRequestSpec("https://books.example.com/list,{not-json}")
        assertEquals("https://books.example.com/list", malformed.url)
        assertEquals("GET", malformed.method)
    }

    @Test
    fun `LegadoRuleEngine buildUrl replaces placeholders and resolves relative URLs`() {
        val built = LegadoRuleEngine.buildUrl(
            template = "/search?q={{key}}&p={{page}}",
            baseUrl = "https://books.example.com",
            query = "dark tower",
            page = 3,
        )
        assertEquals("https://books.example.com/search?q=dark+tower&p=3", built)

        val postBuilt = LegadoRuleEngine.buildUrl(
            template = """/api/find,{"method":"POST","body":"q={{key}}&page={{page}}"}""",
            baseUrl = "https://books.example.com",
            query = "dune",
            page = 2,
        )
        assertEquals(
            """https://books.example.com/api/find,{"method":"POST","body":"q=dune&page=2"}""",
            postBuilt,
        )
    }

    @Test
    fun `LegadoRuleEngine selectElements supports css prefix standard selectors and chaining`() {
        val doc = Jsoup.parse(
            """
            <div class="results">
              <article class="book"><a href="/b/1">One</a></article>
              <article class="book"><a href="/b/2">Two</a></article>
            </div>
            """.trimIndent(),
            "https://books.example.com",
        )

        val std = LegadoRuleEngine.selectElements(doc, "div.results article.book")
        assertEquals(2, std.size)

        val prefixed = LegadoRuleEngine.selectElements(doc, "@css:.book > a")
        assertEquals(2, prefixed.size)
        assertEquals("One", prefixed[0].text())

        val chained = LegadoRuleEngine.selectElements(doc, "div.results@article.book@a")
        assertEquals(2, chained.size)
        assertEquals("Two", chained[1].text())
    }

    @Test
    fun `LegadoRuleEngine extractString handles attributes textNodes and regex replacements`() {
        val doc = Jsoup.parse(
            """
            <div class="card">
              <h2>  Title: Sample Novel  </h2>
              <p class="author">By <span>Author One</span></p>
              <a class="link" href="/novel/42">Read</a>
              <img class="cover" src="/img/cover.jpg" data-src="/img/hd.jpg" />
              <div class="body">Line A<br/>Line B</div>
            </div>
            """.trimIndent(),
            "https://books.example.com",
        )

        assertEquals(
            "Sample Novel",
            LegadoRuleEngine.extractString(doc, "h2@text##^Title:\\s*##"),
        )
        assertEquals(
            "By Author One",
            LegadoRuleEngine.extractString(doc, "p.author@text"),
        )
        assertEquals(
            "By",
            LegadoRuleEngine.extractString(doc, "p.author@ownText"),
        )
        assertEquals(
            "https://books.example.com/novel/42",
            LegadoRuleEngine.extractString(doc, "a.link@href", "https://books.example.com"),
        )
        assertEquals(
            "https://books.example.com/img/cover.jpg",
            LegadoRuleEngine.extractString(doc, "img.cover@src", "https://books.example.com"),
        )
        assertEquals(
            "https://books.example.com/img/hd.jpg",
            LegadoRuleEngine.extractString(doc, "img.cover@data-src", "https://books.example.com"),
        )
        assertEquals(
            "Line A\nLine B",
            LegadoRuleEngine.extractString(doc, "div.body@textNodes"),
        )
        assertTrue(LegadoRuleEngine.extractString(doc, "div.body@html").contains("<br>"))
        assertEquals(
            "Novel 42",
            LegadoRuleEngine.extractString(doc, "a.link@href##.*/novel/(\\d+)##Novel $1", "https://books.example.com"),
        )
    }

    @Test
    fun `DebridResolver extractInfoHash and toMagnetUri parse hex base32 and magnets`() {
        val hexHash = "0123456789abcdef0123456789abcdef01234567"
        assertEquals(hexHash, DebridResolver.extractInfoHash(hexHash.uppercase()))
        assertEquals("magnet:?xt=urn:btih:$hexHash", DebridResolver.toMagnetUri(hexHash))

        val magnet = "magnet:?xt=urn:btih:$hexHash&dn=Example+File&tr=udp://tracker.example.com:80"
        assertEquals(hexHash, DebridResolver.extractInfoHash(magnet))
        assertEquals(magnet, DebridResolver.toMagnetUri(magnet))

        // Base32 of 20 zero bytes is 32 'A' characters
        val base32Zeros = "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA"
        assertEquals("0000000000000000000000000000000000000000", DebridResolver.extractInfoHash(base32Zeros))
        assertEquals(
            "magnet:?xt=urn:btih:0000000000000000000000000000000000000000",
            DebridResolver.toMagnetUri(base32Zeros),
        )

        assertNull(DebridResolver.extractInfoHash("not-a-hash"))
        assertNull(DebridResolver.toMagnetUri("https://example.com/file.mp4"))
    }

    @Test
    fun `AddonManifestParser parses Mangayomi index array with manga anime movie and novel types`() {
        val mangayomiIndex = """
            [
              {
                "id": 1001,
                "name": "Sample Manga",
                "baseUrl": "https://manga.example.com",
                "apiUrl": "",
                "lang": "en",
                "typeCode": 0,
                "version": "1.0.2",
                "iconUrl": "https://manga.example.com/icon.png",
                "sourceCodeUrl": "https://raw.githubusercontent.com/example/repo/main/dart/manga.dart",
                "isNsfw": false
              },
              {
                "id": 1002,
                "name": "Sample Anime",
                "baseUrl": "https://anime.example.com",
                "lang": "en",
                "itemType": 1,
                "version": "0.9.0",
                "sourceCodeUrl": "https://raw.githubusercontent.com/example/repo/main/dart/anime.dart",
                "isNsfw": false
              },
              {
                "id": 1003,
                "name": "Sample Movies",
                "baseUrl": "https://movies.example.com",
                "lang": "en",
                "itemType": "movie",
                "version": "1.1.0",
                "sourceCodeUrl": "https://raw.githubusercontent.com/example/repo/main/dart/movies.dart",
                "isNsfw": false
              },
              {
                "id": 1004,
                "name": "Sample Novel",
                "baseUrl": "https://novels.example.com",
                "lang": "en",
                "typeCode": 2,
                "version": "0.4.1",
                "sourceCodeUrl": "https://raw.githubusercontent.com/example/repo/main/dart/novel.dart",
                "isNsfw": true
              }
            ]
        """.trimIndent()

        val manifest = AddonManifestParser.parse(
            rawJson = mangayomiIndex,
            sourceUrl = "https://raw.githubusercontent.com/example/repo/main/index.json",
            json = json,
        ).getOrThrow()

        assertEquals(4, manifest.providers.size)
        val byName = manifest.providers.associateBy { it.name }

        assertEquals(listOf("manga"), byName.getValue("Sample Manga").types)
        assertEquals("mangayomi", byName.getValue("Sample Manga").format)
        assertEquals("mangayomi", byName.getValue("Sample Manga").scriptFormat)

        assertEquals(listOf("anime"), byName.getValue("Sample Anime").types)
        assertEquals(listOf("movie", "series"), byName.getValue("Sample Movies").types)

        assertEquals(listOf("novel"), byName.getValue("Sample Novel").types)
        assertTrue(byName.getValue("Sample Novel").isNsfw)
        assertTrue("manga" in manifest.capabilities)
        assertTrue("novel" in manifest.capabilities)
        assertTrue(manifest.isNsfw)
    }
}
