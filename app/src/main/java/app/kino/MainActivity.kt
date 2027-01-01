package app.kino

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.text.SpannableStringBuilder
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextClock
import android.widget.TextView
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

enum class Tab(val label: String, val icon: Int) {
    HOME("Home", R.drawable.ic_home), SEARCH("Search", R.drawable.ic_search), FILM("Film", R.drawable.ic_film), TV("TV", R.drawable.ic_tv),
    CHANNELS("Channels", R.drawable.ic_channels), HISTORY("History", R.drawable.ic_history), SETTINGS("Settings", R.drawable.ic_settings),
}

class MainActivity : Activity() {
    private lateinit var tabs: Map<Tab, TextView>
    private lateinit var list: RecyclerView
    private lateinit var search: EditText
    private lateinit var status: TextView
    private val settings by lazy { Settings(this) }
    private var tab = Tab.HOME
    private var addons: List<Addon> = emptyList()
    private var update: Update? = null
    private lateinit var guide: LinearLayout // the Film/TV switch above the channels
    private lateinit var guideBar: FrameLayout // the switch, with the clock behind it
    private lateinit var preview: PreviewPane
    private var guideType = "movie"
    /** Loaded rows per tab, so switching back is instant. */
    private val cache = HashMap<Tab, List<Row>>()

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        gridBackground()
        io.execute { Torrent.dropOld(this) }
        tabs = Tab.entries.associateWith { t ->
            button(t.label) { if (t == Tab.HOME && tab == t) cache.remove(t); show(t) }.apply {
                gravity = Gravity.CENTER_VERTICAL
                setBackgroundResource(R.drawable.tab)
                setTextColor(getColorStateList(R.color.tab_text))
                setCompoundDrawablesRelativeWithIntrinsicBounds(t.icon, 0, 0, 0)
                compoundDrawableTintList = getColorStateList(R.color.tab_icon)
                compoundDrawablePadding = dp(7)
                if (t == Tab.SEARCH) { text = ""; contentDescription = t.label; compoundDrawablePadding = 0 }
                setPadding(dp(14), 0, dp(14), 0)
            }
        }
        status = text(12f, dim = true).caps().apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END; setPadding(dp(12), 0, 0, 0) }
        val bar = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(getColor(R.color.panel))
            setPadding(dp(24), 0, dp(24), 0)
            tabs.values.forEach { addView(it, LinearLayout.LayoutParams(WRAP_CONTENT, MATCH_PARENT)) }
            // The box is right-aligned, not the text: right-aligned text loses its start when it is cut short.
            addView(FrameLayout(context).apply { addView(status, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.END)) }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            addView(TextClock(context).apply {
                mono()
                format12Hour = "HH:mm"; format24Hour = "HH:mm"
                textSize = 13f
                setTextColor(getColor(R.color.fore))
                setPadding(dp(16), 0, 0, 0)
            })
        }
        search = EditText(this).apply {
            hint = "Title"
            textSize = 16f
            setTextColor(getColor(R.color.fore))
            setHintTextColor(getColor(R.color.dim))
            inputType = InputType.TYPE_CLASS_TEXT
            imeOptions = EditorInfo.IME_ACTION_SEARCH
            visibility = View.GONE
            setOnEditorActionListener { v, _, _ ->
                getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(v.windowToken, 0)
                val q = text.toString().trim()
                if (q.isNotEmpty()) { cache[Tab.SEARCH] = searchRows(addons, q); showRows(cache[Tab.SEARCH]!!) }
                true
            }
        }
        guide = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            listOf("movie" to "Film", "series" to "TV").forEach { (type, label) -> addView(button(label) { guideType = type; showChannels() }) }
        }
        guideBar = FrameLayout(this).apply { addView(View(context)); addView(guide) }
        preview = PreviewPane(this)
        list = RecyclerView(this).apply {
            itemAnimator = null
            clipToPadding = false
            setPadding(0, dp(4), 0, dp(24))
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(bar, LinearLayout.LayoutParams(MATCH_PARENT, dp(40)))
            addView(View(context).apply { setBackgroundColor(getColor(R.color.line)) }, LinearLayout.LayoutParams(MATCH_PARENT, 1))
            addView(search, LinearLayout.LayoutParams(dp(360), WRAP_CONTENT).apply { marginStart = dp(24); topMargin = dp(8) })
            // As wide as the channel rows, so the clock lines up with them.
            addView(guideBar, LinearLayout.LayoutParams(MATCH_PARENT, dp(34)).apply { marginStart = dp(24); marginEnd = dp(24 + 266 + 12); topMargin = dp(8) })
            addView(LinearLayout(context).apply {
                addView(list, LinearLayout.LayoutParams(0, MATCH_PARENT, 1f))
                addView(preview, LinearLayout.LayoutParams(dp(266), MATCH_PARENT).apply { marginEnd = dp(24); bottomMargin = dp(24) })
            }, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        })
        if (!greeted) { greeted = true; addContentView(SplashView(this), ViewGroup.LayoutParams(MATCH_PARENT, MATCH_PARENT)) }
        checkForUpdate { if (update != null && tab == Tab.HOME) status.text = "Update available" }
    }

    override fun onResume() {
        super.onResume()
        load({ Addons.all(this) }) { r ->
            val now = r.getOrNull()
            if (now == null) status.text = "No connection"
            else if (now !== addons) { addons = now; cache.clear(); show(tab) }
            else if (tab == Tab.HISTORY || tab == Tab.HOME && historyChanged()) show(tab)
        }
    }

    private fun signature() = History.unfinished(this).map { it.id to it.progress }
    private fun historyChanged() = signature() != cache[Tab.HOME]?.firstOrNull { it.title == CONTINUE }?.items.orEmpty().map { it.id to it.progress }

    private fun show(t: Tab) {
        tab = t
        tabs.forEach { (k, v) -> v.isActivated = k == t }
        search.visibility = if (t == Tab.SEARCH) View.VISIBLE else View.GONE
        preview.visibility = if (t == Tab.CHANNELS) View.VISIBLE else View.GONE
        guideBar.visibility = preview.visibility
        status.text = if (update != null && t == Tab.HOME) "Update available" else ""
        when (t) {
            Tab.HOME -> {
                // Rebuild only the history row; keep whatever is already loaded.
                val old = cache[t]
                val fresh = homeRows(addons, History.unfinished(this), settings.homeLists)
                cache[t] = if (old == null) fresh else fresh.filter { it.title == CONTINUE } + old.filter { it.title != CONTINUE }
                showRows(cache[t]!!)
            }
            Tab.FILM -> showRows(cache.getOrPut(t) { typeRows(addons, "movie") })
            Tab.TV -> showRows(cache.getOrPut(t) { typeRows(addons, "series") })
            Tab.SEARCH -> { showRows(cache[t].orEmpty()); if (cache[t] == null) search.requestFocus() }
            Tab.CHANNELS -> showChannels()
            Tab.HISTORY -> showHistory()
            Tab.SETTINGS -> showSettings()
        }
    }

    private fun showRows(rows: List<Row>) {
        list.layoutManager = object : LinearLayoutManager(this) {
            // Lay out one row beyond the screen so it starts loading before it is reached.
            override fun calculateExtraLayoutSpace(state: RecyclerView.State, extra: IntArray) { extra[0] = 0; extra[1] = dp(230) }
        }
        list.adapter = RowsAdapter(this, rows) { failed -> status.text = if (failed) "Connection problem" else "No match" }
        focusFirst()
    }

    private fun showChannels() {
        listOf("movie", "series").forEachIndexed { i, type -> (guide.getChildAt(i) as TextView).text = (if (type == guideType) "■ " else "□ ") + if (i == 0) "Film" else "TV" }
        list.layoutManager = LinearLayoutManager(this)
        val time = Timeline()
        val clock = GuideRow(this, time)
        guideBar.removeViewAt(0)
        guideBar.addView(clock, 0)
        list.adapter = GuideAdapter(this, Channels.ALL.filter { it.type == guideType }, time, clock, guide.getChildAt(if (guideType == "movie") 0 else 1), preview::show)
        list.setPadding(dp(24), 0, dp(12), dp(24))
        focusFirst()
    }

    private fun editSeed() {
        val input = EditText(this).apply { hint = settings.channelSeed; setHintTextColor(getColor(R.color.dim)); inputType = InputType.TYPE_CLASS_TEXT; imeOptions = EditorInfo.IME_ACTION_DONE; setSingleLine() }
        val dialog = panel("Channel seed", input, "The same seed gives the same channels")
        input.setOnEditorActionListener { _, _, _ -> if (input.text.isNotBlank()) settings.channelSeed = input.text.toString(); dialog.dismiss(); showSettings(); true }
    }

    private fun showHistory() {
        val items = History.all(this)
        list.layoutManager = GridLayoutManager(this, (resources.displayMetrics.widthPixels - dp(48)) / dp(CARD))
        list.adapter = CardsAdapter().apply { set(items) }
        list.setPadding(dp(24), dp(12), dp(24), dp(24))
        status.text = if (items.isEmpty()) "Nothing watched yet" else "${items.size} watched"
        focusFirst()
    }

    private fun showSettings() {
        val lines = LinesAdapter()
        fun onOff(b: Boolean) = if (b) "ON" else "OFF"
        fun render() {
            val s = settings
            lines.set(listOf(
                tagged(onOff(s.simpleMode), "Simple mode: Kino picks the stream") to { s.simpleMode = !s.simpleMode; render() },
                tagged(onOff(s.subtitlesOn), "Turn subtitles on automatically") to { s.subtitlesOn = !s.subtitlesOn; render() },
                tagged("Aa", "Subtitle look: ${s.subtitleSize.label.lowercase()}, ${s.subtitleStyle.label.lowercase()}") to { subtitleLook(s) { render() } },
                tagged(s.subtitleLanguage.uppercase(), "Subtitle language: ${languageName(s.subtitleLanguage)}") to {
                    menu("Subtitle language", Settings.LANGUAGES.sortedBy(::languageName).map { l -> (if (l == s.subtitleLanguage) "■ " else "□ ") + languageName(l) to { s.subtitleLanguage = l; render() } })
                },
                tagged(s.audioLanguage.uppercase().ifEmpty { "ANY" }, "Audio language: " + if (s.audioLanguage.isEmpty()) "whatever the video starts with" else languageName(s.audioLanguage)) to {
                    menu("Audio language, where a video has it", listOf((if (s.audioLanguage.isEmpty()) "■ " else "□ ") + "Whatever the video starts with" to { s.audioLanguage = ""; render() }) +
                        Settings.LANGUAGES.sortedBy(::languageName).map { l -> (if (l == s.audioLanguage) "■ " else "□ ") + languageName(l) to { s.audioLanguage = l; render() } })
                },
                tagged(onOff(s.hideUnseeded), "Hide torrents with no seeds") to { s.hideUnseeded = !s.hideUnseeded; render() },
                tagged("${addons.flatMap { it.catalogs }.count { it.key in s.homeLists }}", "Lists on Home: IMDb, Letterboxd, streaming") to { pickHomeLists() },
                tagged("CH", "Channel seed: ${s.channelSeed}") to {
                    menu("The same seed gives the same channels", listOf("Type a seed" to { editSeed() },
                        "Surprise me" to { s.channelSeed = (1000..999_999).random().toString(); render() }, "Default (kino)" to { s.channelSeed = "kino"; render() }))
                },
                tagged("${s.effects.size}", "Channel postprocessing: old TV effects") to { pickEffects { render() } },
                tagged("${addons.size}", "Addons and lists") to { startActivity(Intent(this, AddonsActivity::class.java)) },
                tagged("${History.all(this).size}", "Clear history") to {
                    menu("Clear history and resume points?", listOf("Cancel" to {}, "Clear" to { History.clear(this); render() }))
                },
                tagged(if (update == null) "OK" else "NEW", update?.let { "Update to ${it.version}" } ?: "Kino ${BuildConfig.VERSION_NAME} (${BuildConfig.GIT_HASH}): check for updates") to { updateOrCheck() },
            ))
        }
        list.layoutManager = LinearLayoutManager(this)
        list.adapter = lines
        list.setPadding(dp(24), dp(12), dp(24), dp(24))
        status.text = "%.1f GB free".format(filesDir.usableSpace / 1e9)
        render()
        focusFirst()
    }

    private fun pickEffects(done: () -> Unit) {
        val all = Effect.entries
        ticks("Channel postprocessing", all.map { it.label }, BooleanArray(all.size) { all[it] in settings.effects },
            { i, v -> settings.effects = if (v) settings.effects + all[i] else settings.effects - all[i] }, done)
    }

    private fun checkForUpdate(done: (Result<Update?>) -> Unit) = load({ Updates.check() }) { r ->
        r.getOrNull()?.let { update = it }
        done(r)
    }

    private fun updateOrCheck() {
        val u = update
        if (u == null) {
            status.text = "Checking…"
            checkForUpdate { r ->
                if (tab != Tab.SETTINGS) return@checkForUpdate
                showSettings()
                status.text = if (r.isFailure) "Couldn't check for updates" else if (update == null) "Up to date" else "Update available"
            }
        } else {
            status.text = "Downloading ${u.version}…"
            load({ Updates.install(this, u) { status.text = "Not updated: $it" } }) { r -> status.text = if (r.isFailure) "Download failed" else "" }
        }
    }

    private fun pickHomeLists() {
        status.text = "Finding lists…"
        load({ Addons.lists(this) }) { r ->
            val lists = r.getOrNull().orEmpty()
            status.text = if (lists.isEmpty()) "No lists found" else ""
            if (lists.isEmpty() || tab != Tab.SETTINGS) return@load
            val on = BooleanArray(lists.size) { lists[it].key in settings.homeLists }
            ticks("Lists on Home", lists.map { if (it.type == "series") "${it.name} (TV)" else it.name }, on, { _, _ -> }) { saveHomeLists(lists.filterIndexed { i, _ -> on[i] }) }
        }
    }

    /** A list only loads through its addon, so add the ones that are missing. */
    private fun saveHomeLists(picked: List<Catalog>) {
        settings.homeLists = picked.map { it.key }.toSet()
        status.text = "Saving…"
        load({
            picked.map { it.addon.url }.distinct().filter { u -> Addons.all(this).none { it.url == u } }.forEach { Addons.add(this, it) }
            Addons.all(this)
        }) { r ->
            r.getOrNull()?.let { addons = it }
            cache.clear()
            if (tab == Tab.SETTINGS) showSettings()
            if (r.isFailure) status.text = "Couldn't add every list"
        }
    }

    private fun focusFirst() {
        if (list.adapter is RowsAdapter) list.setPadding(0, dp(4), 0, dp(24))
        list.post { list.layoutManager?.findViewByPosition(0)?.requestFocus() }
    }

    /** Up one level at a time: the page, its tab, Home, out. */
    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (tabs.values.none { it.isFocused }) tabs[tab]!!.requestFocus()
        else if (tab != Tab.HOME) { show(Tab.HOME); list.post { tabs[Tab.HOME]!!.requestFocus() } }
        else super.onBackPressed()
    }

    private companion object {
        const val CONTINUE = "Continue watching"
        var greeted = false // once per launch
    }
}

private const val CARD = 114

/** Muted clip colours, one per row. */
private val CLIPS = intArrayOf(R.color.accent, R.color.amber, R.color.sage, R.color.green, R.color.rose, R.color.dim)

class RowsAdapter(private val activity: Activity, rows: List<Row>, private val onEmpty: (failed: Boolean) -> Unit) : RecyclerView.Adapter<RowsAdapter.RowHolder>() {
    private val rows = ArrayList(rows)
    private val pool = RecyclerView.RecycledViewPool().apply { setMaxRecycledViews(0, 20) }
    private lateinit var parent: RecyclerView
    private var failed = false

    class RowHolder(v: LinearLayout, val title: TextView, val cards: CardsAdapter, val list: RecyclerView) : RecyclerView.ViewHolder(v)

    override fun onAttachedToRecyclerView(rv: RecyclerView) { parent = rv }
    override fun getItemCount() = rows.size

    override fun onCreateViewHolder(p: ViewGroup, t: Int): RowHolder {
        val c = p.context
        val title = c.text(13f).caps().apply { setPadding(c.dp(28), c.dp(8), 0, c.dp(3)) }
        val cards = CardsAdapter()
        val list = RecyclerView(c).apply {
            layoutManager = LinearLayoutManager(c, RecyclerView.HORIZONTAL, false).apply { initialPrefetchItemCount = 9 }
            adapter = cards
            itemAnimator = null
            clipToPadding = false
            setPadding(c.dp(24), 0, c.dp(24), 0)
            setHasFixedSize(true)
            setRecycledViewPool(pool)
        }
        val v = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
            addView(title)
            addView(list, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        }
        return RowHolder(v, title, cards, list)
    }

    override fun onBindViewHolder(h: RowHolder, i: Int) {
        val row = rows[i]
        h.title.text = SpannableStringBuilder().colored("■  ", activity.getColor(CLIPS[(row.title.hashCode() and 0xFFFF) % CLIPS.size])).append(row.title)
        h.cards.set(row.items)
        h.list.scrollToPosition(0)
        if (row.items == null && !row.loading) fetch(row)
    }

    private fun fetch(row: Row) {
        row.loading = true
        activity.load(row.loader) { r ->
            row.loading = false
            if (r.isFailure) failed = true
            row.items = r.getOrNull() // stays null after a failure, so it is retried next time
            val i = rows.indexOf(row)
            if (row.items.isNullOrEmpty()) {
                rows.removeAt(i)
                notifyItemRemoved(i)
                if (rows.isEmpty()) onEmpty(failed)
            } else {
                // Fill the visible holder in place: a full rebind would lose focus.
                val h = parent.findViewHolderForAdapterPosition(i) as? RowHolder
                if (h != null && parent.adapter === this) h.cards.set(row.items) else notifyItemChanged(i)
            }
        }
    }
}

/** Posters. A null list shows blank, focusable placeholders. */
class CardsAdapter : RecyclerView.Adapter<CardsAdapter.Card>() {
    private var items: List<Item>? = emptyList()

    init { setHasStableIds(true) } // by position, so focus survives loading

    class Card(v: LinearLayout, val image: ImageView, val name: TextView, val meta: TextView, val progress: View) : RecyclerView.ViewHolder(v) {
        var poster: Poster? = null
            set(p) { field = p; draw() }

        init { v.setOnFocusChangeListener { _, _ -> draw() } }

        /** Muted until selected. */
        private fun draw() = image.setImageBitmap(if (itemView.isFocused) poster?.colour else poster?.muted)
    }

    fun set(l: List<Item>?) { items = l; notifyDataSetChanged() }
    override fun getItemCount() = items?.size ?: 9
    override fun getItemId(i: Int) = i.toLong()

    override fun onCreateViewHolder(p: ViewGroup, t: Int): Card {
        val c = p.context
        val image = ImageView(c).apply { scaleType = ImageView.ScaleType.CENTER_CROP; setBackgroundColor(c.getColor(R.color.panel)) }
        val progress = View(c).apply { setBackgroundColor(c.getColor(R.color.accent)); pivotX = 0f }
        val name = c.text(12f).apply { isSingleLine = true; ellipsize = TextUtils.TruncateAt.END; isDuplicateParentStateEnabled = true }
        val meta = c.text(10f, dim = true).mono().apply { isSingleLine = true; isDuplicateParentStateEnabled = true }
        val v = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            isFocusable = true
            setBackgroundResource(R.drawable.focus)
            setPadding(c.dp(4), c.dp(4), c.dp(4), c.dp(3))
            layoutParams = ViewGroup.LayoutParams(c.dp(CARD), WRAP_CONTENT)
            addView(FrameLayout(c).apply {
                addView(image)
                addView(progress, FrameLayout.LayoutParams(MATCH_PARENT, c.dp(3), Gravity.BOTTOM))
            }, LinearLayout.LayoutParams(MATCH_PARENT, c.dp(159)))
            addView(name)
            addView(meta)
        }
        return Card(v, image, name, meta, progress)
    }

    override fun onBindViewHolder(h: Card, i: Int) {
        val item = items?.get(i)
        h.name.text = item?.name ?: ""
        h.meta.text = when {
            item == null -> ""
            item.progress >= 1f -> "DONE"
            item.progress > 0f -> "${(item.progress * 100).toInt()}%"
            else -> listOf(item.year, item.rating).filter { it.isNotEmpty() }.joinToString("  ")
        }
        h.progress.scaleX = item?.progress ?: 0f
        Images.load(h.image, item?.poster ?: "") { h.poster = it }
        h.itemView.setOnClickListener { v -> item?.let { v.context.open(DetailActivity::class.java, it) } }
    }
}

fun Context.open(target: Class<*>, item: Item, more: Intent.() -> Unit = {}) = startActivity(Intent(this, target).putItem(item).apply(more))

fun Intent.putItem(item: Item): Intent = putExtra("id", item.id).putExtra("type", item.type).putExtra("name", item.name).putExtra("poster", item.poster)

fun Intent.item() = Item(getStringExtra("id")!!, getStringExtra("type")!!, getStringExtra("name")!!, getStringExtra("poster")!!)
