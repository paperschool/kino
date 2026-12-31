package app.kino

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class Catalog(
    val addon: Addon, val type: String, val id: String, val name: String,
    val search: Boolean, val browse: Boolean, val skip: Boolean, val genres: List<String>, val needsGenre: Boolean,
) {
    /** Identifies a list across restarts. */
    val key get() = "${addon.url} $type/$id"
}
class Item(
    val id: String, val type: String, val name: String, val poster: String,
    val year: String = "", val rating: String = "", val progress: Float = 0f,
)
class Video(val id: String, val title: String, val season: Int, val episode: Int)
class Meta(val name: String, val info: String, val description: String, val poster: String, val videos: List<Video>)
/** [stills] are addresses to try, best first: the episode's still, the backdrop, the poster. */
class Preview(private val stills: List<String>, val about: String, val minutes: Int) {
    /** Call off the main thread. */
    fun still(width: Int) = stills.firstNotNullOfOrNull { runCatching { Images.decode(it, width) }.getOrNull() }
}
class Subtitle(val url: String, val lang: String, val name: String)
class Stream(
    val label: String, val url: String?, val infoHash: String?, val fileIdx: Int,
    val trackers: List<String>, val headers: Map<String, String>, val size: Long,
    val seeds: Int, // -1 when the addon doesn't say
)

fun JSONArray?.objects(): List<JSONObject> = if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }
fun JSONArray?.strings(): List<String> = if (this == null) emptyList() else (0 until length()).map { optString(it) }
private fun enc(s: String) = URLEncoder.encode(s, "UTF-8").replace("+", "%20")

fun httpGet(url: String): String {
    val c = URL(url).openConnection() as HttpURLConnection
    c.connectTimeout = 10_000
    c.readTimeout = 20_000
    c.setRequestProperty("User-Agent", "Kino")
    try {
        if (c.responseCode != 200) throw java.io.IOException("HTTP ${c.responseCode}")
        return c.inputStream.bufferedReader().use { it.readText() }
    } finally {
        c.disconnect()
    }
}

class Addon(val url: String, val manifest: JSONObject) {
    val name: String = manifest.optString("name", url)
    private val base = url.removeSuffix("/manifest.json")

    val catalogs: List<Catalog> = manifest.optJSONArray("catalogs").objects().map { c ->
        val extra = c.optJSONArray("extra").objects()
        val required = extra.filter { it.optBoolean("isRequired") }.map { it.optString("name") } + c.optJSONArray("extraRequired").strings()
        val supported = extra.map { it.optString("name") } + c.optJSONArray("extraSupported").strings()
        val type = c.optString("type")
        Catalog(this, type, c.optString("id"), c.optString("name", name),
            search = "search" in supported && required.all { it == "search" }, browse = required.isEmpty(), skip = "skip" in supported,
            genres = extra.firstOrNull { it.optString("name") == "genre" }?.optJSONArray("options").strings().ifEmpty { c.optJSONArray("genres").strings() },
            needsGenre = required.isNotEmpty() && required.all { it == "genre" })
    }

    /** A resource is a plain string (uses manifest-wide types/idPrefixes) or an object with its own. */
    fun supports(resource: String, type: String, id: String): Boolean {
        val list = manifest.optJSONArray("resources") ?: return false
        for (i in 0 until list.length()) {
            val r = list.opt(i)
            val scope = if (r is JSONObject) r else manifest
            if ((if (r is JSONObject) r.optString("name") else r) != resource) continue
            val types = (scope.optJSONArray("types") ?: manifest.optJSONArray("types")).strings()
            val prefixes = (scope.optJSONArray("idPrefixes") ?: manifest.optJSONArray("idPrefixes")).strings()
            if (type in types && (prefixes.isEmpty() || prefixes.any { id.startsWith(it) })) return true
        }
        return false
    }

    private fun get(resource: String, type: String, id: String, extra: String = "") =
        JSONObject(httpGet("$base/$resource/${enc(type)}/${enc(id)}$extra.json"))

    fun catalog(c: Catalog, search: String? = null, genre: String? = null, skip: Int = 0) = metas(c, search, genre, skip)
        .map { Item(it.optString("id"), it.optString("type", c.type), it.optString("name"), it.optString("poster"),
            it.optString("releaseInfo"), it.optString("imdbRating")) }

    fun metas(c: Catalog, search: String? = null, genre: String? = null, skip: Int = 0): List<JSONObject> {
        val extra = listOfNotNull(search?.let { "search=${enc(it)}" }, genre?.let { "genre=${enc(it)}" }, if (skip > 0) "skip=$skip" else null)
        return get("catalog", c.type, c.id, if (extra.isEmpty()) "" else "/" + extra.joinToString("&"))
            .optJSONArray("metas").objects()
    }

    fun rawMeta(type: String, id: String): JSONObject = get("meta", type, id).getJSONObject("meta")

    /** [videoId] is the episode, or the same as [id] for a film. */
    fun preview(type: String, id: String, videoId: String): Preview {
        val m = rawMeta(type, id)
        val episode = m.optJSONArray("videos").objects().firstOrNull { it.optString("id") == videoId }
        // Cinemeta's medium backdrops are near 1MB, which is a lot for a thumbnail.
        val stills = listOf(episode?.optString("thumbnail").orEmpty(), m.optString("background").replace("/background/medium/", "/background/small/"), m.optString("poster"))
        val about = episode?.let { e -> e.optString("overview").ifEmpty { e.optString("description") } }.orEmpty().ifEmpty { m.optString("description") }
        return Preview(stills.filter { it.isNotEmpty() }, about, minutes(m.optString("runtime")))
    }

    fun meta(type: String, id: String): Meta {
        val m = rawMeta(type, id)
        val videos = m.optJSONArray("videos").objects().map {
            val s = it.optInt("season")
            val e = it.optInt("episode", it.optInt("number"))
            Video(it.optString("id"), it.optString("title").ifEmpty { it.optString("name") }, s, e)
        }.sortedWith(compareBy({ it.season == 0 }, { it.season }, { it.episode })) // specials last
        val info = listOf(m.optString("releaseInfo"), m.optString("runtime"),
            m.optString("imdbRating").let { if (it.isEmpty()) "" else "IMDb $it" }).filter { it.isNotEmpty() }
        return Meta(m.optString("name"), info.joinToString("  ·  "), m.optString("description"), m.optString("poster"), videos)
    }

    fun streams(type: String, id: String) = parseStreams(get("stream", type, id))

    fun subtitles(type: String, id: String) =
        get("subtitles", type, id).optJSONArray("subtitles").objects().map {
            Subtitle(it.optString("url"), it.optString("lang"), it.optString("subtitleFileName"))
        }
}

private const val SIZE_PATTERN = """(\d+(?:\.\d+)?)\s*(GB|MB)"""
private val TAGGED_SIZE = Regex("💾\\s*$SIZE_PATTERN") // the title itself can contain sizes too
private val SIZE = Regex(SIZE_PATTERN)
private val SEEDS = Regex("""👤\s*(\d+)""")

fun parseStreams(json: JSONObject): List<Stream> = json.optJSONArray("streams").objects().mapNotNull { s ->
    val url = s.optString("url").ifEmpty { null }
    val hash = s.optString("infoHash").ifEmpty { null }
    if (url == null && hash == null) return@mapNotNull null // YouTube/external links
    val hints = s.optJSONObject("behaviorHints") ?: JSONObject()
    val text = s.optString("title").ifEmpty { s.optString("description") }
    val size = hints.optLong("videoSize").takeIf { it > 0 } ?: (TAGGED_SIZE.find(text) ?: SIZE.find(text))?.let {
        (it.groupValues[1].toDouble() * if (it.groupValues[2] == "GB") 1e9 else 1e6).toLong()
    } ?: 0L
    val headers = hints.optJSONObject("proxyHeaders")?.optJSONObject("request")
    Stream(
        label = s.optString("name").replace("\n", " ") + "\n" + text,
        url = url, infoHash = hash, fileIdx = s.optInt("fileIdx", -1),
        trackers = s.optJSONArray("sources").strings().filter { it.startsWith("tracker:") }.map { it.removePrefix("tracker:") },
        headers = headers?.keys()?.asSequence()?.associateWith { headers.optString(it) } ?: emptyMap(),
        size = size, seeds = SEEDS.find(text)?.groupValues?.get(1)?.toInt() ?: -1,
    )
}

private val UHD = Regex("""\b(2160p|4k|uhd)\b""", RegexOption.IGNORE_CASE)
private val HEVC = Regex("""\b(x265|h\.?265|hevc)\b""", RegexOption.IGNORE_CASE)
private val AV1 = Regex("""\bav1\b""", RegexOption.IGNORE_CASE)

private fun words(s: String) = s.lowercase().split(Regex("[^\\p{L}\\d]+")).filter { it.isNotEmpty() }.toSet()

/** Subtitles whose file name shares the most words with the release come first: likeliest to be in sync. */
fun bestSubtitles(subs: List<Subtitle>, release: String): List<Subtitle> {
    val want = words(release)
    return subs.sortedByDescending { s -> words(s.name).count { it in want } }.distinctBy { it.name.ifEmpty { it.url } }
}

/** Addons send ISO codes plus a few OpenSubtitles inventions. */
fun languageName(code: String): String = when (code) {
    "pob" -> "Portuguese (Brazil)"
    "zht" -> "Chinese (Traditional)"
    "zhe" -> "Chinese (Bilingual)"
    "spl" -> "Spanish (Latin America)"
    else -> java.util.Locale.forLanguageTag(code).displayLanguage.ifEmpty { code }
}

enum class Sort(val label: String, val order: Comparator<Stream>) {
    BEST("1080p first", compareBy({ it.url == null }, { "1080p" !in it.label }, { -it.seeds })),
    SEEDS("Most seeds", compareBy { -it.seeds }),
    SIZE("Smallest", compareBy({ it.size == 0L }, { it.size })), // unknown sizes last
}

/** Drops what the projector can't usefully play. */
fun playable(streams: List<Stream>, freeBytes: Long, hevc: Boolean, av1: Boolean, sort: Sort = Sort.BEST, hideUnseeded: Boolean = false): List<Stream> = streams.filter {
    !UHD.containsMatchIn(it.label) &&
        (hevc || !HEVC.containsMatchIn(it.label)) &&
        (av1 || !AV1.containsMatchIn(it.label)) &&
        (it.infoHash == null || it.size < freeBytes) &&
        !(hideUnseeded && it.infoHash != null && it.seeds == 0)
}.sortedWith(sort.order)

object Addons {
    private val DEFAULTS = listOf(
        "https://v3-cinemeta.strem.io/manifest.json",
        "https://opensubtitles-v3.strem.io/manifest.json",
    )
    /** List addons run by volunteers; offered on the Addons screen, never added silently. */
    val SUGGESTED: List<Pair<String, String>> by lazy {
        listOf(
            "IMDb Top 250" to "https://puts-hirosie.github.io/stremio_addon_wishlist/manifest.json",
            "Letterboxd: top 500, most fans, horror, documentary" to letterboxd(
                "letterboxds-top-500-films" to "Letterboxd Top 500",
                "top-250-films-with-the-most-fans" to "Letterboxd Most Fans",
                "top-250-horror-films" to "Letterboxd Horror",
                "top-250-documentary-films" to "Letterboxd Documentary",
            ),
            "Netflix, HBO Max, Disney+, Prime, Apple TV+" to "https://7a82163c306e-stremio-netflix-catalog-addon.baby-beamup.club/manifest.json",
        )
    }

    /** This addon keeps its settings in the URL. */
    private fun letterboxd(vararg lists: Pair<String, String>): String {
        val arr = JSONArray()
        lists.forEach { (slug, name) -> arr.put(JSONObject().put("u", "official").put("s", slug).put("n", name)) }
        val cfg = JSONObject().put("users", JSONArray()).put("lists", arr).put("lang", "en").toString()
        return "https://letterboxd-stremio.netlify.app/${java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(cfg.toByteArray())}/manifest.json"
    }

    @Volatile private var loaded: List<Addon>? = null

    private fun prefs(c: Context) = c.getSharedPreferences("addons", Context.MODE_PRIVATE)

    /** Manifests are stored, so startup needs no network after the first run. Call off the main thread. */
    @Synchronized fun all(c: Context): List<Addon> {
        loaded?.let { return it }
        val saved = prefs(c).getString("list", null)
        val list = if (saved == null) DEFAULTS.map { Addon(it, JSONObject(httpGet(it))) }.also { save(c, it) }
        else JSONArray(saved).objects().map { Addon(it.getString("url"), it.getJSONObject("manifest")) }
        loaded = list
        return list
    }

    @Synchronized fun add(c: Context, input: String) {
        var url = input.trim().replace("stremio://", "https://")
        if (!url.endsWith("/manifest.json")) url = url.trimEnd('/') + "/manifest.json"
        val addon = Addon(url, JSONObject(httpGet(url)))
        save(c, all(c).filter { it.url != url } + addon)
    }

    /** Every list that could be a row on Home: from installed addons, then from suggested ones that respond. */
    fun lists(c: Context): List<Catalog> {
        val installed = all(c)
        val suggested = SUGGESTED.map { it.second }.filter { u -> installed.none { it.url == u } }
            .mapNotNull { u -> runCatching { Addon(u, JSONObject(httpGet(u))) }.getOrNull() }
        // Cinemeta's own lists are already on Home.
        return (installed.filter { it.url != DEFAULTS[0] } + suggested).flatMap { it.catalogs }.filter { it.browse }
    }

    @Synchronized fun remove(c: Context, url: String) = save(c, all(c).filter { it.url != url })

    private fun save(c: Context, list: List<Addon>) {
        val arr = JSONArray()
        list.forEach { arr.put(JSONObject().put("url", it.url).put("manifest", it.manifest)) }
        prefs(c).edit().putString("list", arr.toString()).apply()
        loaded = list
    }
}
