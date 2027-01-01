package app.kino

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class ChannelsTest {
    private val day = Channels.dayStart(1_800_000_000_000L)
    private val pool = (1..60).map { Show(Item("tt$it", "movie", "Film $it", ""), 80 + it % 50, emptyList()) }

    private fun ids(pool: List<Show>, seed: String = "kino", ch: Int = 1) = schedule(pool, seed, ch, day).map { it.videoId }

    @Test fun fillsTheDayWithoutGapsOrRepeats() {
        val s = schedule(pool, "kino", 1, day)
        assertEquals(day, s.first().start)
        assertEquals(day + 24 * 60 * MINUTE, s.last().end)
        s.zipWithNext { a, b -> assertEquals(a.end, b.start) }
        assertEquals(s.size, s.map { it.videoId }.toSet().size)
    }

    @Test fun seedAndChannelDecide() {
        assertEquals(ids(pool), ids(pool.shuffled()))
        assertNotEquals(ids(pool), ids(pool, seed = "other"))
        assertNotEquals(ids(pool), ids(pool, ch = 2))
    }

    @Test fun losingOneTitleKeepsMostOfTheDay() {
        val before = ids(pool)
        val after = ids(pool.filter { it.item.id != before[2] })
        assertTrue(before.zip(after).count { it.first == it.second } >= before.size / 2)
        assertEquals(before.take(2), after.take(2))
    }

    @Test fun smallPoolsRepeat() = assertTrue(ids(pool.take(2)).size > 10)

    @Test fun progressMovesThroughEveryStage() {
        val steps = listOf(startPercent(false, 0, 0f, 0, 4000), startPercent(false, 3, 0f, 0, 4000), startPercent(true, 9, 0f, 0, 4000),
            startPercent(true, 9, .5f, 0, 4000), startPercent(true, 9, 1f, 0, 4000), startPercent(true, 9, 1f, 2000, 4000), startPercent(true, 9, 0f, 9000, 4000))
        assertEquals(listOf(0, 6, 10, 40, 70, 85, 99), steps)
    }

    @Test fun readsLengths() {
        assertEquals(96, minutes("96 min"))
        assertEquals(96, minutes("1h 36min"))
        assertEquals(120, minutes("2h"))
        assertEquals(57, minutes("57S min"))
        assertEquals(0, minutes(""))
    }

    @Test fun skipsUnratedAndUnairedEpisodes() {
        val ch = Channel(1, "Comedy", "series")
        fun series(rating: String) = JSONObject("""{"id":"tt1","name":"S","runtime":"22 min","imdbRating":"$rating","videos":[
            {"id":"tt1:0:1","season":0,"episode":1,"released":"2001-01-01T00:00:00.000Z"},
            {"id":"tt1:1:1","season":1,"episode":1,"released":"2001-01-01T00:00:00.000Z"},
            {"id":"tt1:1:2","season":1,"episode":2,"released":"2099-01-01T00:00:00.000Z"}]}""")
        assertEquals(listOf("tt1:1:1"), show(series("7.0"), ch, "2026-12-31T04:00:00Z")!!.episodes.map { it.id })
        assertNull(show(series(""), ch, "2026-12-31T04:00:00Z"))
    }

    @Test fun titlesTakeTurns() {
        val big = (1..240).map { Show(Item("tt$it", "movie", "Film $it", ""), 100, emptyList()) }
        val week = (0 until 7).flatMap { d -> schedule(big, "kino", 1, day + d * 24 * 60 * MINUTE).map { it.videoId } }
        assertTrue("${week.toSet().size} of ${week.size}", week.toSet().size > week.size * 0.9)
    }

    @Test fun waitsWhileItIsGettingThere() {
        assertEquals(20, secondsLeft((70..80).toList()))
        assertNull(secondsLeft(List(15) { 30 }))
        assertNull("nearly there", giveUp(50, true, 9, 30, 200_000, false))
        assertNull("data flowing", giveUp(50, true, 9, null, 900_000, false))
        assertNull("still early", giveUp(20, true, 1, 300, 1000, false))
        assertNull("nothing better", giveUp(100, true, 1, 300, 1000, true))
        assertNotNull("crawling", giveUp(35, true, 2, 300, 20_000, false))
        assertNotNull("nobody", giveUp(25, false, 0, null, 0, false))
        assertNotNull("endless", giveUp(120, true, 9, 30, 900_000, false))
    }

    @Test fun bigIsFineWithEnoughSeeds() {
        fun s(label: String, seeds: Int, gb: Double) = Stream(label, null, label, -1, emptyList(), emptyMap(), (gb * 1e9).toLong(), seeds)
        val l = listOf(s("small 1080p", 100, 2.0), s("big 1080p", 446, 6.1), s("huge 1080p", 152, 38.6), s("dub 1080p Dual Audio", 141, 2.3), s("ita 1080p \uD83C\uDDEE\uD83C\uDDF9", 900, 2.0))
        assertEquals("big 1080p", forChannel(l)[0].label)
        assertEquals("dub 1080p Dual Audio", forChannel(l, "eng")[0].label)
        assertEquals("ita", forChannel(l, "ita")[0].label.take(3))
        assertEquals("ita", forChannel(l).last().label.take(3))
    }

    @Test fun findsOtherLanguages() {
        fun s(label: String, seeds: Int) = Stream(label, null, label, -1, emptyList(), emptyMap(), 2_000_000_000, seeds)
        val it = "\uD83C\uDDEE\uD83C\uDDF9"; val gb = "\uD83C\uDDEC\uD83C\uDDE7"; val pt = "\uD83C\uDDF5\uD83C\uDDF9"
        val plain = s("Film 1080p", 200)
        val l = listOf(plain, s("Film 1080p $gb / $it", 50), s("Film small 1080p $it", 3), s("Film 1080p Dual Audio", 40), s("Filme 1080p $pt", 9))
        assertEquals(mapOf("ita" to 50, "por" to 9, SEVERAL to 40), otherLanguages(l, plain, setOf("eng")).associate { (k, v) -> k to v.seeds })
        assertEquals(setOf("por", SEVERAL, UNSTATED), otherLanguages(l, l[1], setOf("eng", "ita")).map { o -> o.first }.toSet())
    }

    @Test fun channelNumbersAreUnique() = assertEquals(Channels.ALL.size, Channels.ALL.map { it.number }.toSet().size)

    @Test fun mixNeedsEveryGenre() {
        fun film(vararg genres: String) = JSONObject("""{"id":"tt1","name":"F","runtime":"90 min","imdbRating":"7","genres":["${genres.joinToString("\",\"")}"]}""")
        val ch = Channel(1, "Rom-Com", "movie", listOf("Romance", "Comedy"), mix = true)
        assertNotNull(show(film("Comedy", "Drama", "Romance"), ch, ""))
        assertNull(show(film("Comedy", "Drama"), ch, ""))
    }

    @Test fun picksAWatchableStream() {
        fun s(label: String, seeds: Int, gb: Double) = Stream(label, null, label, -1, emptyList(), emptyMap(), (gb * 1e9).toLong(), seeds)
        val best = forChannel(listOf(s("Film HDCAM 1080p", 900, 1.0), s("Film 1080p \uD83C\uDDEB\uD83C\uDDF7", 500, 2.0), s("Film 1080p big", 80, 9.0),
            s("Film 1080p", 70, 2.0), s("Film 720p", 60, 1.0), s("Film 1080p quiet", 3, 1.0)))
        assertEquals(listOf("Film 1080p", "Film 1080p big", "Film 720p", "Film 1080p quiet"), best.take(4).map { it.label })
        assertTrue("HDCAM" in best.last().label)
    }
}
