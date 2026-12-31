package app.kino

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class AddonsTest {
    private fun stream(name: String, title: String, hash: String? = "a") =
        """{"name":"$name","title":"$title",""" + (if (hash == null) """"url":"https://x/v.mp4"}""" else """"infoHash":"$hash"}""")

    private fun parse(vararg s: String) = parseStreams(JSONObject("""{"streams":[${s.joinToString(",")}]}"""))

    @Test fun parsesSizeAndSeeds() {
        val s = parse(stream("T\\n1080p", "Film\\n👤 17 💾 2.5 GB ⚙️ X")).single()
        assertEquals(2_500_000_000L, s.size)
        assertEquals(17, s.seeds)
        assertEquals(-1, s.fileIdx)
        assertEquals(-1, parse(stream("T", "no seed info")).single().seeds)
    }

    @Test fun oddTitlesDontBreakSizes() {
        assertEquals(2_500_000_000L, parse(stream("T", "Film.DDP5.1.10 GB pack (500MB)\\n👤 1 💾 2.5 GB")).single().size)
        assertEquals(0L, parse(stream("T", "Film ... GB")).single().size)
    }

    @Test fun skipsStreamsWithNothingToPlay() =
        assertTrue(parse("""{"name":"yt","ytId":"abc"}""").isEmpty())

    @Test fun filtersAndSorts() {
        val all = parse(
            stream("T 4k", "Film 👤 99 💾 1 GB", "uhd"),
            stream("T 720p", "Film 👤 50 💾 1 GB", "720"),
            stream("T 1080p", "Film 👤 5 💾 2 GB", "few"),
            stream("T 1080p", "Film 👤 40 💾 2 GB", "many"),
            stream("T 1080p", "Film 👤 80 💾 40 GB", "huge"),
            stream("T 1080p", "Film x265 👤 90 💾 1 GB", "hevc"),
        )
        assertEquals(listOf("many", "few", "720"), playable(all, 5_000_000_000L, hevc = false, av1 = false).map { it.infoHash })
        assertEquals("hevc", playable(all, 5_000_000_000L, hevc = true, av1 = false).first().infoHash)
    }

    @Test fun sortsBySeedsOrSize() {
        val all = parse(
            stream("T 1080p", "Film 👤 5 💾 2 GB", "a"),
            stream("T 720p", "Film 👤 50 💾 900 MB", "b"),
            stream("T 720p", "Film 👤 9", "unknown"),
        )
        fun order(s: Sort) = playable(all, 5_000_000_000L, true, true, s).map { it.infoHash }
        assertEquals(listOf("b", "unknown", "a"), order(Sort.SEEDS))
        assertEquals(listOf("b", "a", "unknown"), order(Sort.SIZE))
    }

    @Test fun subtitlesMatchingTheReleaseComeFirst() {
        val subs = listOf("Title_02.srt", "Film.1968.720p.WEB-hv.srt", "Film.1968.1080p.BluRay.x264-YTS.srt").map { Subtitle("u/$it", "eng", it) }
        assertEquals("Film.1968.1080p.BluRay.x264-YTS.srt", bestSubtitles(subs, "Torrentio 1080p\nFilm 1968 1080p BluRay YTS").first().name)
    }

    @Test fun canHideUnseeded() {
        val all = parse(stream("T", "Film 👤 0 💾 1 GB", "dead"), stream("T", "Film 👤 3 💾 1 GB", "live"), stream("T", "Film", "unknown"), stream("T", "Film 👤 0", null))
        assertEquals(setOf("live", "unknown", null), playable(all, 5_000_000_000L, true, true, hideUnseeded = true).map { it.infoHash }.toSet())
        assertEquals(4, playable(all, 5_000_000_000L, true, true).size)
    }

    @Test fun comparesVersions() {
        assertTrue(isNewer("1.1.0", "1.0.9"))
        assertTrue(isNewer("1.10.0", "1.9.0"))
        assertFalse(isNewer("1.0.0", "1.0.0"))
        assertFalse(isNewer("1.0", "1.0.1"))
    }

    @Test fun topRatedSortsAndDropsUnrated() {
        fun item(id: String, r: String) = Item(id, "movie", id, "", rating = r)
        assertEquals(listOf("c", "a"), topRated(listOf(item("a", "7.1"), item("b", ""), item("c", "9.0"), item("a", "7.1"))).map { it.id })
    }

    @Test fun tabsGetGenreRows() {
        val a = Addon("https://x/manifest.json", JSONObject("""{"catalogs":[
            {"type":"movie","id":"top","name":"Popular","extra":[{"name":"genre","options":["Action","War"]},{"name":"skip"}]},
            {"type":"movie","id":"year","name":"New","extra":[{"name":"genre","options":["2026","2025"],"isRequired":true}]},
            {"type":"series","id":"top","name":"Popular","extra":[]}]}"""))
        assertEquals(listOf("Popular", "New 2026", "Action", "War"), typeRows(listOf(a), "movie").map { it.title })
        assertEquals(listOf("Popular"), typeRows(listOf(a), "series").map { it.title })
        assertEquals(listOf("Wildcard", "Popular film", "Popular tv", "Top rated film", "Top rated tv"), homeRows(listOf(a), emptyList()).map { it.title })
        val picked = a.catalogs.first { it.browse && it.type == "movie" }
        assertEquals(listOf("Wildcard", picked.name, "Popular film"), homeRows(listOf(a), emptyList(), setOf(picked.key)).map { it.title }.take(3))
    }

    @Test fun directLinksIgnoreStorageLimit() =
        assertEquals(1, playable(parse(stream("D 1080p", "Film 40 GB", null)), 1L, true, true).size)

    @Test fun supportsMatchesTypeAndPrefix() {
        val a = Addon("https://x/manifest.json", JSONObject("""{"types":["movie"],"idPrefixes":["tt"],"resources":["meta",{"name":"stream","types":["series"],"idPrefixes":["kitsu"]}]}"""))
        assertTrue(a.supports("meta", "movie", "tt1"))
        assertFalse(a.supports("meta", "movie", "kitsu1"))
        assertTrue(a.supports("stream", "series", "kitsu1"))
        assertFalse(a.supports("stream", "movie", "kitsu1"))
    }

    @Test fun catalogsNeedingInputAreNotBrowsable() {
        val a = Addon("https://x/manifest.json", JSONObject("""{"catalogs":[
            {"type":"movie","id":"a","extra":[{"name":"search"}]},
            {"type":"movie","id":"b","extra":[{"name":"search","isRequired":true}]},
            {"type":"movie","id":"c","extra":[{"name":"genre","isRequired":true}]}]}"""))
        assertEquals(listOf(true, false, false), a.catalogs.map { it.browse })
        assertEquals(listOf(true, true, false), a.catalogs.map { it.search })
    }
}
