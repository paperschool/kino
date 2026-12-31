package app.kino

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.text.TextPaint
import android.text.TextUtils
import android.text.format.DateFormat
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView

private const val HALF_HOUR = 30 * MINUTE
private const val SPAN = 5 * HALF_HOUR

/** One guide line, or the clock line above them when [channel] is null. Drawn as a single view to stay cheap. */
class GuideRow(c: Context) : View(c) {
    var channel: Channel? = null
    var programmes: List<Programme>? = null
        set(p) { field = p; invalidate() }
    var failed = false
    private val label = c.dp(136).toFloat()
    private val gap = c.dp(2).toFloat()
    private val fill = Paint()
    private val text = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = c.resources.displayMetrics.scaledDensity * 13; typeface = CONDENSED }

    fun current(now: Long = System.currentTimeMillis()) = programmes?.firstOrNull { now < it.end }

    override fun onFocusChanged(on: Boolean, direction: Int, from: Rect?) { super.onFocusChanged(on, direction, from); invalidate() }

    private fun Canvas.label(s: String, x: Float, width: Float, color: Int) {
        if (width <= 0) return
        text.color = context.getColor(color)
        drawText(TextUtils.ellipsize(s, text, width, TextUtils.TruncateAt.END).toString(), x, height / 2f - (text.ascent() + text.descent()) / 2, text)
    }

    private fun Canvas.box(l: Float, r: Float, color: Int) { fill.color = context.getColor(color); drawRect(l, 0f, r, height - gap, fill) }

    override fun onDraw(g: Canvas) {
        val now = System.currentTimeMillis()
        val from = now / HALF_HOUR * HALF_HOUR
        fun x(t: Long) = label + (width - label) * (t - from) / SPAN
        val pad = gap * 4
        val ch = channel
        if (ch == null) {
            for (t in from until from + SPAN step HALF_HOUR) g.label(DateFormat.format("HH:mm", t).toString(), x(t) + pad, 1e4f, R.color.dim)
        } else {
            g.box(0f, label - gap, if (isFocused) R.color.accent else R.color.panel)
            g.label("%02d  %s".format(ch.number, ch.name.uppercase()), pad, label - pad * 2, if (isFocused) R.color.ink else R.color.fore)
            val list = programmes
            if (list == null) { g.box(label, width.toFloat(), R.color.panel); g.label(if (failed) "No signal" else "…", label + pad, 1e4f, R.color.dim) }
            else for (p in list) {
                if (p.end <= from || p.start >= from + SPAN) continue
                val on = now >= p.start && now < p.end
                val l = maxOf(x(p.start), label)
                val r = minOf(x(p.end), width.toFloat()) - gap
                g.box(l, r, if (on) R.color.line_strong else R.color.panel)
                g.label(p.title, l + pad, r - l - pad * 2, if (on && isFocused) R.color.accent else if (on) R.color.fore else R.color.dim)
            }
        }
        fill.color = context.getColor(R.color.accent)
        g.drawRect(x(now), 0f, x(now) + gap, height.toFloat(), fill)
        postInvalidateDelayed(30_000)
    }
}

class GuideAdapter(private val activity: Activity, private val channels: List<Channel>, private val above: View, private val onFocus: (Programme?) -> Unit) : RecyclerView.Adapter<Holder>() {
    override fun getItemCount() = channels.size

    override fun onCreateViewHolder(p: ViewGroup, t: Int) = Holder(GuideRow(p.context).apply {
        isFocusable = true
        layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, context.dp(38))
        setOnFocusChangeListener { _, on -> if (on) onFocus(current()) }
        setOnClickListener { activity.startActivity(Intent(activity, PlayerActivity::class.java).putExtra("channel", channel!!.number)) }
    })

    override fun onBindViewHolder(h: Holder, i: Int) {
        val row = h.itemView as GuideRow
        val ch = channels[i]
        // Rows are as wide as the screen, so the nearest thing above the first one would be a tab, not the Film/TV switch.
        row.setOnKeyListener { _, key, e -> i == 0 && key == KeyEvent.KEYCODE_DPAD_UP && e.action == KeyEvent.ACTION_DOWN && above.requestFocus() }
        row.channel = ch
        row.contentDescription = "Channel ${ch.number} ${ch.name}"
        row.failed = false
        row.programmes = null
        activity.load({ Channels.today(activity, ch) }) { r ->
            if (row.channel !== ch) return@load // recycled meanwhile
            row.failed = r.isFailure
            row.programmes = r.getOrNull()
            if (row.isFocused) onFocus(row.current())
        }
    }
}
