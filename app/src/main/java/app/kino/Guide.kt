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

private const val CELLS = 4 // what is on now and the next three

private fun clock(t: Long) = DateFormat.format("HH:mm", t).toString()

/** One channel: what is on now and what follows. Drawn as a single view to stay cheap. */
class GuideRow(c: Context) : View(c) {
    var channel: Channel? = null
    var programmes: List<Programme>? = null
        set(p) { field = p; invalidate() }
    var failed = false
    /** The highlighted cell; 0 is on now. */
    var cell = 0
        set(v) { field = v; invalidate() }
    private val label = c.dp(118).toFloat()
    private val gap = c.dp(2).toFloat()
    private val fill = Paint()
    private val text = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = CONDENSED }

    fun upcoming(): List<Programme> {
        val now = System.currentTimeMillis()
        return programmes.orEmpty().filter { it.end > now }.take(CELLS)
    }

    override fun onFocusChanged(on: Boolean, direction: Int, from: Rect?) { super.onFocusChanged(on, direction, from); invalidate() }

    private fun Canvas.write(s: String, x: Float, y: Float, width: Float, size: Int, color: Int) {
        text.textSize = resources.displayMetrics.scaledDensity * size
        text.color = context.getColor(color)
        drawText(TextUtils.ellipsize(s, text, width, TextUtils.TruncateAt.END).toString(), x, height * y, text)
    }

    private fun Canvas.box(l: Float, r: Float, color: Int) { fill.color = context.getColor(color); drawRect(l, 0f, r, height - gap, fill) }

    override fun onDraw(g: Canvas) {
        val ch = channel ?: return
        val pad = gap * 4
        g.box(0f, label - gap, R.color.panel)
        g.write("%02d  %s".format(ch.number, ch.name.uppercase()), pad, 0.6f, label - pad * 2, 13, if (isFocused) R.color.accent else R.color.fore)
        val list = upcoming()
        if (list.isEmpty()) {
            g.box(label, width.toFloat(), if (isFocused) R.color.line_strong else R.color.panel)
            g.write(if (failed) "No signal" else "…", label + pad, 0.6f, width - label, 13, R.color.dim)
        }
        val wide = (width - label) / CELLS
        list.forEachIndexed { i, p ->
            val l = label + wide * i
            val r = l + wide - gap
            val picked = isFocused && i == cell.coerceAtMost(list.lastIndex)
            g.box(l, r, if (picked) R.color.accent else if (i == 0) R.color.line_strong else R.color.panel)
            g.write(if (i == 0) "NOW" else clock(p.start), l + pad, 0.38f, wide - pad * 2, 10, if (picked) R.color.ink else R.color.dim)
            g.write(p.title, l + pad, 0.78f, wide - pad * 2, 13, if (picked) R.color.ink else if (i == 0) R.color.fore else R.color.dim)
            if (i == 0) { // how far in
                fill.color = context.getColor(if (picked) R.color.ink else R.color.accent)
                g.drawRect(l, height - gap * 2, l + (r - l) * (System.currentTimeMillis() - p.start) / (p.end - p.start), height - gap, fill)
            }
        }
        postInvalidateDelayed(30_000)
    }
}

/** [above] is what Up reaches from the first row. [onPick] gets the highlighted programme, or null if there is none. */
class GuideAdapter(private val activity: Activity, private val channels: List<Channel>, private val above: View, private val onPick: (Programme?) -> Unit) : RecyclerView.Adapter<Holder>() {
    private var cell = 0 // kept when moving between channels

    init { setHasStableIds(true) } // so focus survives a layout

    override fun getItemId(i: Int) = i.toLong()

    override fun getItemCount() = channels.size

    private fun pick(row: GuideRow) {
        row.cell = cell
        val list = row.upcoming()
        onPick(list.getOrNull(cell.coerceAtMost(list.lastIndex)))
    }

    override fun onCreateViewHolder(p: ViewGroup, t: Int) = Holder(GuideRow(p.context).apply {
        isFocusable = true
        layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, context.dp(42))
        setOnFocusChangeListener { _, on -> if (on) pick(this) }
        // Only what is on now can be played; the rest is for looking at.
        setOnClickListener { if (cell == 0) activity.startActivity(Intent(activity, PlayerActivity::class.java).putExtra("channel", channel!!.number)) }
    })

    override fun onBindViewHolder(h: Holder, i: Int) {
        val row = h.itemView as GuideRow
        val ch = channels[i]
        row.setOnKeyListener { _, key, e ->
            when (key) {
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT -> {
                    if (e.action == KeyEvent.ACTION_DOWN) {
                        val last = (row.upcoming().size - 1).coerceAtLeast(0)
                        cell = (cell.coerceAtMost(last) + if (key == KeyEvent.KEYCODE_DPAD_LEFT) -1 else 1).coerceIn(0, last)
                        pick(row)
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
            if (row.isFocused) pick(row)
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
