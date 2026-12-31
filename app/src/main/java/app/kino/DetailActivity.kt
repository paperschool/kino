package app.kino

import android.app.Activity
import android.content.Intent
import android.media.MediaCodecList
import android.os.Bundle
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.RelativeSizeSpan
import android.text.style.TypefaceSpan
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlin.math.ln
import kotlin.math.roundToInt

/** Left: poster and description. Right: seasons + episodes, or streams. */
class DetailActivity : Activity() {
    private lateinit var item: Item
    private lateinit var addons: List<Addon>
    private lateinit var title: TextView
    private lateinit var info: TextView
    private lateinit var facts: TextView
    private lateinit var status: TextView
    private lateinit var seasons: LinearLayout
    private lateinit var sorts: LinearLayout
    private lateinit var list: RecyclerView
    private val lines = LinesAdapter()
    private var meta: Meta? = null
    private var season = 0
    private var showingStreams = false
    private var chosen: Pair<String, String>? = null // video id and label last played in simple mode
    private var generation = 0

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        item = intent.item()
        gridBackground()
        title = text(24f, item.name).apply { setPadding(0, dp(8), 0, dp(4)) }
        info = text(14f).apply { maxLines = 9; ellipsize = android.text.TextUtils.TruncateAt.END }
        facts = text(12f, dim = true).mono()
        status = text(12f, "Loading…", dim = true).caps().apply { setPadding(dp(12), dp(4), 0, dp(6)) }
        seasons = LinearLayout(this)
        sorts = LinearLayout(this).apply { visibility = LinearLayout.GONE }
        list = RecyclerView(this).apply { layoutManager = LinearLayoutManager(context); adapter = lines; itemAnimator = null }
        val poster = ImageView(this).also { Images.into(it, item.poster) }
        setContentView(LinearLayout(this).apply {
            setPadding(dp(24), dp(16), dp(24), 0)
            addView(LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                addView(button("← Back") { onBackPressed() }, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { bottomMargin = dp(8) })
                addView(poster, LinearLayout.LayoutParams(dp(120), dp(180)))
                addView(title)
                addView(facts)
                addView(View(context).apply { setBackgroundColor(getColor(R.color.line)) }, LinearLayout.LayoutParams(MATCH_PARENT, dp(1)).apply { topMargin = dp(8); bottomMargin = dp(8) })
                addView(info)
            }, LinearLayout.LayoutParams(dp(270), MATCH_PARENT))
            addView(LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(24), 0, 0, 0)
                addView(HorizontalScrollView(context).apply { addView(seasons) }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
                addView(sorts)
                addView(status)
                addView(list, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
            }, LinearLayout.LayoutParams(0, MATCH_PARENT, 1f))
        })
        load({
            addons = Addons.all(this)
            addons.firstOrNull { it.supports("meta", item.type, item.id) }?.meta(item.type, item.id)
        }) { r ->
            val m = r.getOrNull()
            meta = m
            if (m != null) {
                title.text = m.name
                facts.text = m.info
                info.text = m.description
            }
            if (m == null || m.videos.isEmpty()) if (Settings(this).simpleMode) showPlay() else showStreams(item.id, item.name)
            else {
                val all = m.videos.map { it.season }.distinct()
                if (all.size > 1) all.forEach { s -> seasons.addView(button(if (s == 0) "Specials" else "S$s") { showEpisodes(s) }) }
                showEpisodes(all.first())
                list.post { list.requestFocus() }
            }
        }
    }

    private fun showEpisodes(s: Int) {
        generation++
        season = s
        showingStreams = false
        sorts.visibility = LinearLayout.GONE
        seasons.visibility = LinearLayout.VISIBLE
        status.text = if (s == 0) "Specials" else "Season $s"
        fillEpisodes()
        list.scrollToPosition(0)
    }

    private fun fillEpisodes() = lines.set(meta!!.videos.filter { it.season == season }.map { v ->
            val label = "${v.episode}. ${v.title}" + if (History.position(this, v.id) > 0) "  (resume)" else ""
            label as CharSequence to {
                val name = "${item.name} S${v.season}E${v.episode}"
                if (Settings(this).simpleMode) playBest(v.id, name) else showStreams(v.id, name)
            }
        })

    /** A film in simple mode: one button in place of the stream list. */
    private fun showPlay() {
        generation++
        showingStreams = false
        sorts.visibility = LinearLayout.GONE
        status.text = ""
        val at = History.position(this, item.id)
        lines.set(listOf((if (at > 0) "▶  Resume at %d:%02d".format(at / 60_000, at / 1000 % 60) else "▶  Play") to { playBest(item.id, item.name) }))
        list.post { list.requestFocus() }
    }

    private fun playBest(videoId: String, label: String) {
        chosen = videoId to label
        startActivityForResult(Intent(this, PlayerActivity::class.java).putItem(item).putExtra("videoId", videoId).putExtra("label", label).putExtra("auto", true), 0)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(request: Int, result: Int, data: Intent?) {
        val (videoId, label) = chosen ?: return
        if (meta?.videos.isNullOrEmpty()) showPlay() else fillEpisodes()
        when (result) {
            PlayerActivity.NOTHING -> status.text = "$label: ${data?.getStringExtra("why")}"
            PlayerActivity.ALL_FAILED -> menu("None of the best streams would play. Pick one yourself?",
                listOf("Pick a stream" to { showStreams(videoId, label) }, "Not now" to {}))
        }
    }

    private fun showStreams(videoId: String, label: String) {
        val gen = ++generation
        showingStreams = true
        seasons.visibility = LinearLayout.GONE
        lines.set(emptyList())
        val sources = addons.filter { it.supports("stream", item.type, videoId) }
        if (sources.isEmpty()) { status.text = "No stream addon handles this. Add one under Addons."; return }
        status.text = "$label: finding streams…"
        val found = ArrayList<Stream>()
        var failed = ""
        var pending = sources.size
        // Leave 500MB spare so Android doesn't start killing things over low storage.
        val free = filesDir.usableSpace - 500_000_000L
        val settings = Settings(this)
        fun render() {
            val sort = settings.sort
            Sort.entries.forEachIndexed { i, s -> (sorts.getChildAt(i) as TextView).text = (if (s == sort) "■ " else "□ ") + s.label }
            val good = playable(found, free, HEVC_HW, AV1_HW, sort, settings.hideUnseeded)
            status.text = "$label: ${good.size} streams, ${found.size - good.size} hidden" +
                (if (pending > 0) "…" else "") + failed
            lines.set(good.map { s -> strip(s) to { play(s, videoId) } })
            list.scrollToPosition(0)
        }
        sorts.removeAllViews()
        Sort.entries.forEach { s -> sorts.addView(button(s.label) { settings.sort = s; render() }) }
        sorts.visibility = LinearLayout.VISIBLE
        sources.forEach { a ->
            load({ a.streams(item.type, videoId) }) { r ->
                if (gen != generation) return@load
                pending--
                r.onSuccess { found += it }.onFailure { failed += "  ${a.name} failed: ${it.message}" }
                render()
                list.post { list.requestFocus() }
            }
        }
    }

    /** Two tight lines: release name, then quality, seed meter, size and the rest. */
    private fun strip(s: Stream): CharSequence {
        val text = s.label.lines()
        val body = text.drop(1).filter { it.isNotBlank() }
        val stats = body.firstOrNull { "👤" in it || "💾" in it }
        val out = SpannableStringBuilder(body.firstOrNull { it != stats } ?: text[0]).append("\n")
        val small = out.length
        out.append((Regex("\\d{3,4}p").find(s.label)?.value ?: "--").uppercase().padEnd(7))
        if (s.seeds >= 0) {
            val level = minOf(10, (ln(s.seeds + 1.0) * 2).roundToInt())
            out.colored("|".repeat(level), getColor(if (level > 6) R.color.green else if (level > 3) R.color.amber else R.color.rose)).colored("|".repeat(10 - level), getColor(R.color.line_strong))
            out.append("%5d  ".format(s.seeds))
        }
        if (s.size > 0) out.append(if (s.size >= 1e9) "%6.2f GB  ".format(s.size / 1e9) else "%6.0f MB  ".format(s.size / 1e6))
        out.append((listOf(stats?.substringAfter("⚙️", "")?.trim().orEmpty()) + body.drop(1).filter { it != stats }).filter { it.isNotEmpty() }.joinToString("  "))
        out.setSpan(TypefaceSpan("monospace"), small, out.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        out.setSpan(RelativeSizeSpan(0.82f), small, out.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        return out
    }

    private fun play(s: Stream, videoId: String) = open(PlayerActivity::class.java, item) {
        putExtra("videoId", videoId)
        putExtra("release", s.label)
        putExtra("url", s.url)
        putExtra("infoHash", s.infoHash)
        putExtra("fileIdx", s.fileIdx)
        putExtra("trackers", s.trackers.toTypedArray())
        putExtra("headerKeys", s.headers.keys.toTypedArray())
        putExtra("headerValues", s.headers.values.toTypedArray())
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (showingStreams && !meta?.videos.isNullOrEmpty()) { showEpisodes(season); list.requestFocus() }
        else if (showingStreams && Settings(this).simpleMode) showPlay()
        else super.onBackPressed()
    }

    companion object {
        private fun hardware(mime: String) = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.any { c ->
            !c.isEncoder && c.supportedTypes.any { it.equals(mime, true) } &&
                !c.name.startsWith("OMX.google.") && !c.name.startsWith("c2.android.")
        }
        val HEVC_HW by lazy { hardware("video/hevc") }
        val AV1_HW by lazy { hardware("video/av01") }
    }
}
