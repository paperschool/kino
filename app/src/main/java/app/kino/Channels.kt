package app.kino

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.Instant

/** A made-up TV channel: a pool of titles and a schedule worked out from the seed. */
class Channel(
    val number: Int, val name: String, val type: String, val genres: List<String> = listOf(name),
    val search: List<String> = emptyList(), val minRating: Float = 5f, val without: List<String> = emptyList(),
    /** Only titles with all of [genres], rather than any. */
    val mix: Boolean = false,
    val picks: List<String> = emptyList(),
)
class Show(val item: Item, val minutes: Int, val episodes: List<Video>)
class Programme(val item: Item, val videoId: String, val title: String, val start: Long, val end: Long)

const val MINUTE = 60_000L
private const val DAY = 24 * 60 * MINUTE
private const val DAY_STARTS = 4 * 60 * MINUTE // 04:00 UTC, when a change of line-up is least likely to cut something off

object Channels {
    private val DARK = listOf("Horror", "Thriller", "Crime", "War", "Mystery", "Action")
    private val XMAS = listOf("christmas", "santa", "xmas")

    val ALL: List<Channel> = listOf("Action", "Comedy", "Romance", "Sci-Fi", "Horror", "Thriller", "Crime", "Adventure", "Animation",
        "Family", "Fantasy", "Documentary", "War", "Western").mapIndexed { i, g -> Channel(i + 1, g, "movie") } +
        Channel(15, "Cozy", "movie", listOf("Family", "Comedy", "Romance"), minRating = 7f, without = DARK) +
        Channel(16, "Christmas", "movie", search = XMAS) +
        Channel(41, "Rom-Com", "movie", listOf("Romance", "Comedy"), mix = true) +
        Channel(42, "Whodunnit", "movie", picks = Picks.WHODUNNIT) +
        Channel(43, "Heist", "movie", picks = Picks.HEIST) +
        Channel(44, "Kung Fu", "movie", picks = Picks.KUNG_FU) +
        Channel(45, "Cyberpunk", "movie", picks = Picks.CYBERPUNK) +
        Channel(46, "Period", "movie", picks = Picks.PERIOD) +
        Channel(47, "Bad Movies", "movie", minRating = 1f, picks = Picks.BAD_MOVIES) +
        Channel(48, "Dystopia", "movie", picks = Picks.DYSTOPIA) +
        Channel(49, "Feel Good", "movie", picks = Picks.FEEL_GOOD) +
        Channel(50, "Ghibli", "movie", picks = Picks.GHIBLI) +
        listOf(1970, 1980, 1990, 2000, 2010, 2020).map { y -> // the catalogue lists each year as a genre
            Channel(y - 1900, if (y < 2000) "${y - 1900}s" else "${y}s", "movie", (y..y + 9).map { "$it" }, minRating = 6f)
        } +
        listOf("Action", "Comedy", "Drama", "Crime", "Sci-Fi", "Mystery", "Animation", "Family", "Documentary", "Reality-TV")
            .mapIndexed { i, g -> Channel(i + 21, g.removeSuffix("-TV"), "series", listOf(g)) } +
        Channel(31, "Cozy", "series", listOf("Family", "Comedy", "Romance"), minRating = 7.5f, without = DARK) +
        Channel(32, "Christmas", "series", search = listOf("christmas", "xmas")) + // "santa" finds telenovelas
        Channel(33, "Saturday AM", "series", picks = Picks.CARTOONS)

    private val pools = HashMap<String, List<Show>>()

    fun dayStart(now: Long) = Math.floorDiv(now - DAY_STARTS, DAY) * DAY + DAY_STARTS

    /** Today's programmes. Call off the main thread. */
    fun today(c: Context, ch: Channel, now: Long = System.currentTimeMillis()): List<Programme> {
        val day = dayStart(now)
        return schedule(pool(c, ch, day), Settings(c).channelSeed, ch.number, day)
    }

    /** Fetched once a day and kept on disk, so the guide can't shift halfway through an evening. */
    private fun pool(c: Context, ch: Channel, day: Long): List<Show> {
        val key = "$day/${ch.number}"
        synchronized(pools) { pools[key] }?.let { return it }
        val root = File(c.filesDir, "channels")
        val file = File(root, key)
        val pool = runCatching { JSONArray(file.readText()).objects().map(::fromJson) }.getOrNull() ?: fetch(c, ch, day).also { p ->
            root.listFiles()?.filter { it.name != "$day" }?.forEach { it.deleteRecursively() }
            file.parentFile!!.mkdirs()
            file.writeText(JSONArray(p.map(::toJson)).toString())
        }
        synchronized(pools) { pools[key] = pool }
        return pool
    }

    private fun fetch(c: Context, ch: Channel, day: Long): List<Show> {
        val catalogs = Addons.all(c).flatMap { it.catalogs }.filter { it.type == ch.type }
        val before = Instant.ofEpochMilli(day).toString()
        val shows = if (ch.search.isNotEmpty() || ch.picks.isNotEmpty()) {
            val cat = catalogs.first { it.search }
            // Search results carry no length or rating, so each needs its own lookup.
            ch.picks.ifEmpty { ch.search.flatMap { cat.addon.metas(cat, search = it) }.map { it.optString("id") }.distinct().take(45) }
                .mapNotNull { id -> runCatching { show(cat.addon.rawMeta(ch.type, id), ch, before) }.getOrNull() }
        } else {
            val cat = catalogs.first { (it.browse || it.needsGenre) && ch.genres.first() in it.genres }
            val pages = if (ch.type == "movie") listOf(0, 50, 100) else listOf(0, 50)
            val decade = ch.genres.size == 10
            val settled = Instant.ofEpochMilli(day - 120 * DAY).toString() // newer films may only exist as cinema recordings
            // Trimmed page by page: a decade is 1500 titles. Years come in no useful order, so the best known are kept.
            ch.genres.filter { it in cat.genres }.flatMap { g -> pages.flatMap { p -> cat.addon.metas(cat, genre = g, skip = p).filter { !decade || it.optString("released") < settled }.mapNotNull { m -> show(m, ch, before)?.let { it to m.optDouble("popularity", 0.0) } } } }
                .distinctBy { it.first.item.id }.let { all -> if (!decade) all else all.sortedByDescending { it.second }.take(150) }.map { it.first }
        }
        return shows.ifEmpty { throw java.io.IOException("Nothing to show") }
    }

    private fun toJson(s: Show) = JSONObject().put("id", s.item.id).put("type", s.item.type).put("name", s.item.name).put("poster", s.item.poster)
        .put("minutes", s.minutes).put("episodes", JSONArray(s.episodes.map { JSONObject().put("id", it.id).put("title", it.title).put("s", it.season).put("e", it.episode) }))

    private fun fromJson(j: JSONObject) = Show(Item(j.getString("id"), j.getString("type"), j.getString("name"), j.getString("poster")), j.getInt("minutes"),
        j.getJSONArray("episodes").objects().map { Video(it.getString("id"), it.getString("title"), it.getInt("s"), it.getInt("e")) })
}

/** Null when it doesn't suit the channel. Unrated usually means unreleased, so there would be nothing to play. */
fun show(m: JSONObject, ch: Channel, before: String): Show? {
    val minutes = minutes(m.optString("runtime"))
    val genres = (m.optJSONArray("genres") ?: m.optJSONArray("genre")).strings()
    if ((m.optString("imdbRating").toFloatOrNull() ?: 0f) < ch.minRating || genres.any { it in ch.without } || ch.mix && !genres.containsAll(ch.genres)) return null
    if (minutes !in (if (ch.type == "movie") 40..240 else 5..120)) return null
    val episodes = if (ch.type == "movie") emptyList() else m.optJSONArray("videos").objects()
        .filter { it.optInt("season") > 0 && it.optString("released", "9") < before }
        .map { Video(it.optString("id"), it.optString("title").ifEmpty { it.optString("name") }, it.optInt("season"), it.optInt("episode", it.optInt("number"))) }
        .ifEmpty { return null }
    return Show(Item(m.optString("id"), ch.type, m.optString("name"), m.optString("poster")), minutes, episodes)
}

/** "96 min", "1h 36min" and Cinemeta's occasional "57S min". */
fun minutes(s: String): Int {
    val h = Regex("""(\d+)\s*h""").find(s)
    return (h?.groupValues?.get(1)?.toInt() ?: 0) * 60 + (Regex("""\d+""").find(s, h?.range?.last?.plus(1) ?: 0)?.value?.toIntOrNull() ?: 0)
}

/**
 * Fills a day back to back. Each slot goes to the title with the lowest hash of seed, channel, day and slot, so a title
 * joining or leaving the pool changes only the slots it wins, not the whole day.
 */
fun schedule(pool: List<Show>, seed: String, channel: Int, day: Long): List<Programme> {
    val out = ArrayList<Programme>()
    if (pool.isEmpty()) return out
    val used = HashSet<String>()
    var t = day
    while (t < day + DAY) {
        val key = mix("$seed|$channel|${day / DAY}|${out.size}".hashCode().toLong())
        if (used.size == pool.size) used.clear()
        val s = pool.filter { it.item.id !in used }.minBy { rank(key, it.item.id) }
        used += s.item.id
        val e = s.episodes.minByOrNull { rank(key, it.id) }
        val end = minOf(t + s.minutes * MINUTE, day + DAY)
        out += Programme(s.item, e?.id ?: s.item.id, if (e == null) s.item.name else "${s.item.name} S${e.season}E${e.episode}", t, end)
        t = end
    }
    return out
}

private fun rank(key: Long, id: String) = mix(key xor id.hashCode().toLong())

/** SplitMix64: spreads similar inputs evenly, and gives the same answer on every device. */
private fun mix(v: Long): Long {
    var x = v - 7046029254386353131L
    x = (x xor (x ushr 30)) * -4658895280553007687L
    x = (x xor (x ushr 27)) * -7723592293110705685L
    return x xor (x ushr 31)
}

private val CAM = Regex("""\b(cam|hdcam|camrip|ts|hdts|telesync)\b""", RegexOption.IGNORE_CASE)
private val FLAG = Regex("""[\x{1F1E6}-\x{1F1FF}]""") // Torrentio marks other languages with flags

/** Channels pick for you, so: no camera copies or dubs if avoidable, then well seeded, then 1080p, then small enough to start fast. */
fun forChannel(streams: List<Stream>) = streams.sortedWith(compareBy(
    { CAM.containsMatchIn(it.label) }, { FLAG.containsMatchIn(it.label) },
    { if (it.url != null) -5 else -(it.seeds.coerceIn(0, 50) / 10) }, { "1080p" !in it.label }, { it.size == 0L }, { it.size }))
