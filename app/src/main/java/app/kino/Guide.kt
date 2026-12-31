package app.kino

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.text.TextPaint
import android.text.TextUtils
import android.text.format.DateFormat
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

private const val HALF_HOUR = 30 * MINUTE
private const val SPAN = 5 * HALF_HOUR

private fun clock(t: Long) = DateFormat.format("HH:mm", t).toString()

/** Which stretch of time every row shows, and the moment being looked at. Both follow the clock until you look ahead. */
class Timeline {
    private var ahead = 0L
    private var cursor = 0L
    val from get() = maxOf(ahead, System.currentTimeMillis() / HALF_HOUR * HALF_HOUR)
    val at get() = maxOf(cursor, System.currentTimeMillis())

    /** Looks at [p], sliding along only if too little of it is in view. */
    fun moveTo(p: Programme) {
        val start = p.start / HALF_HOUR * HALF_HOUR
        if (p.start <= System.currentTimeMillis()) { ahead = 0; cursor = 0; return }
        cursor = p.start
        if (p.start < from || minOf(p.end, p.start + 2 * HALF_HOUR) > from + SPAN) ahead = start
    }
}

/** One guide line, or the clock above them when [channel] is null. Drawn as a single view to stay cheap. */
class GuideRow(c: Context, private val time: Timeline) : View(c) {
    var channel: Channel? = null
    var programmes: List<Programme>? = null
        set(p) { field = p; invalidate() }
    var failed = false
    private val label = c.dp(126).toFloat()
    private val gap = c.dp(2).toFloat()
    private val fill = Paint()
    private val text = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = c.resources.displayMetrics.scaledDensity * 13; typeface = CONDENSED }

    /** The programme showing at the moment being looked at. */
    fun picked() = programmes?.let { l -> l.firstOrNull { it.end > time.at } ?: l.lastOrNull() }

    /** The one before or after it, not going back past what is on now. */
    fun beside(step: Int) = programmes?.let { l -> l.getOrNull(l.indexOf(picked()) + step) }?.takeIf { it.end > System.currentTimeMillis() }

    override fun onFocusChanged(on: Boolean, direction: Int, from: Rect?) { super.onFocusChanged(on, direction, from); invalidate() }

    private fun Canvas.write(s: String, x: Float, width: Float, color: Int) {
        if (width <= 0) return
        text.color = context.getColor(color)
        drawText(TextUtils.ellipsize(s, text, width, TextUtils.TruncateAt.END).toString(), x, height / 2f - (text.ascent() + text.descent()) / 2, text)
    }

    private fun Canvas.box(l: Float, r: Float, color: Int) { fill.color = context.getColor(color); drawRect(l, 0f, r, height - gap, fill) }

    override fun onDraw(g: Canvas) {
        val now = System.currentTimeMillis()
        val from = time.from
        fun x(t: Long) = label + (width - label) * (t - from) / SPAN
        val pad = gap * 4
        val ch = channel
        if (ch == null) {
            for (t in from until from + SPAN step HALF_HOUR) g.write(clock(t), x(t) + pad, 1e4f, R.color.dim)
        } else {
            g.box(0f, label - gap, R.color.panel)
            g.write("%02d  %s".format(ch.number, ch.name.uppercase()), pad, label - pad * 2, if (isFocused) R.color.accent else R.color.fore)
            val list = programmes
            val picked = if (isFocused) picked() else null
            if (list == null) {
                g.box(label, width.toFloat(), if (isFocused) R.color.line_strong else R.color.panel)
                g.write(if (failed) "No signal" else "…", label + pad, 1e4f, R.color.dim)
            } else for (p in list) {
                if (p.end <= from || p.start >= from + SPAN) continue
                val on = now >= p.start && now < p.end
                val l = maxOf(x(p.start), label)
                val r = minOf(x(p.end), width.toFloat()) - gap
                g.box(l, r, if (p === picked) R.color.accent else if (on) R.color.line_strong else R.color.panel)
                g.write(p.title, l + pad, r - l - pad * 2, if (p === picked) R.color.ink else if (on) R.color.fore else R.color.dim)
            }
        }
        if (now >= from) {
            fill.color = context.getColor(if (isFocused) R.color.fore else R.color.accent)
            g.drawRect(x(now), 0f, x(now) + gap, height.toFloat(), fill)
        }
        postInvalidateDelayed(30_000)
    }
}

/** [above] is what Up reaches from the first row. [onPick] gets the highlighted programme, or null if there is none. */
class GuideAdapter(
    private val activity: Activity, private val channels: List<Channel>, private val time: Timeline, private val clock: View,
    private val above: View, private val onPick: (Programme?) -> Unit,
) : RecyclerView.Adapter<Holder>() {
    private lateinit var list: RecyclerView

    init { setHasStableIds(true) } // so focus survives a layout

    override fun getItemId(i: Int) = i.toLong()
    override fun getItemCount() = channels.size
    override fun onAttachedToRecyclerView(v: RecyclerView) { list = v }

    override fun onCreateViewHolder(p: ViewGroup, t: Int) = Holder(GuideRow(p.context, time).apply {
        isFocusable = true
        layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, context.dp(38))
        setOnFocusChangeListener { _, on -> if (on) onPick(picked()) }
        // Only what is on now can be played; the rest is for looking at.
        setOnClickListener {
            val p = picked()
            if (p == null || p.start <= System.currentTimeMillis()) activity.startActivity(Intent(activity, PlayerActivity::class.java).putExtra("channel", channel!!.number))
        }
    })

    override fun onBindViewHolder(h: Holder, i: Int) {
        val row = h.itemView as GuideRow
        val ch = channels[i]
        row.setOnKeyListener { _, key, e ->
            when (key) {
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT -> {
                    if (e.action == KeyEvent.ACTION_DOWN) row.beside(if (key == KeyEvent.KEYCODE_DPAD_LEFT) -1 else 1)?.let { p ->
                        time.moveTo(p)
                        clock.invalidate()
                        for (n in 0 until list.childCount) list.getChildAt(n).invalidate()
                        onPick(p)
                    }
                    true
                }
                // Rows are wide, so the nearest thing above the first one would be a tab, not the Film/TV switch.
                KeyEvent.KEYCODE_DPAD_UP -> i == 0 && e.action == KeyEvent.ACTION_DOWN && above.requestFocus()
                else -> false
            }
        }
        row.channel = ch
        row.contentDescription = "Channel ${ch.number} ${ch.name}"
        row.failed = false
        row.programmes = null
        activity.load({ Channels.today(activity, ch) }) { r ->
            if (row.channel !== ch) return@load // recycled meanwhile
            row.failed = r.isFailure
            row.programmes = r.getOrNull()
            if (row.isFocused) onPick(row.picked())
        }
    }
}

/** What the highlighted programme is: still, times, length and description. */
class PreviewPane(private val activity: Activity) : LinearLayout(activity) {
    private val image = ImageView(activity).apply { scaleType = ImageView.ScaleType.CENTER_CROP; setBackgroundColor(activity.getColor(R.color.line)) }
    private val title = activity.text(17f)
    private val times = activity.text(12f, dim = true).caps()
    private val about = activity.text(13f, dim = true).apply { ellipsize = TextUtils.TruncateAt.END; setLineSpacing(0f, 1.15f) }
    private val seen = HashMap<String, Pair<Preview, Bitmap?>>()
    private var shown: Programme? = null
    private val settle = Runnable {
        title.text = shown?.title ?: ""
        val known = shown?.let { seen[it.videoId] }
        fill(known)
        if (known == null) fetch()
    }

    init {
        orientation = VERTICAL
        setBackgroundColor(activity.getColor(R.color.panel))
        val pad = activity.dp(12)
        setPadding(pad, pad, pad, pad)
        addView(image, LayoutParams(LayoutParams.MATCH_PARENT, activity.dp(136)))
        addView(title, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { topMargin = activity.dp(10) })
        addView(times, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { topMargin = activity.dp(4); bottomMargin = activity.dp(8) })
        addView(about, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))
        about.addOnLayoutChangeListener { v, _, t, _, b, _, _, _, _ -> // whole lines only
            val fit = ((b - t) / (v as TextView).lineHeight).coerceAtLeast(1)
            if (v.maxLines != fit) v.post { v.maxLines = fit }
        }
    }

    /** Waits for the highlight to rest: changing text here lays out the list too, which drops its focus mid-scroll. */
    fun show(p: Programme?) {
        shown = p
        removeCallbacks(settle)
        postDelayed(settle, 200)
    }

    private fun fill(d: Pair<Preview, Bitmap?>?) {
        val p = shown
        val now = System.currentTimeMillis()
        val minutes = d?.first?.minutes?.takeIf { it > 0 } ?: p?.let { ((it.end - it.start) / MINUTE).toInt() }
        times.text = if (p == null) "" else "$minutes min  ·  " + if (p.start <= now) "${((p.end - now) / MINUTE).coerceAtLeast(0)} min left" else "Starts ${clock(p.start)}"
        about.text = d?.first?.about ?: ""
        image.setImageBitmap(d?.second)
    }

    private fun fetch() {
        val p = shown ?: return
        activity.load({
            val d = Addons.all(activity).first { it.supports("meta", p.item.type, p.item.id) }.preview(p.item.type, p.item.id, p.videoId)
            d to d.still(activity.dp(240))
        }) { r ->
            val d = r.getOrNull() ?: return@load
            if (seen.size > 40) seen.clear()
            seen[p.videoId] = d
            if (shown === p) fill(d)
        }
    }
}
