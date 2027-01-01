package app.kino

import android.content.Context
import android.text.TextUtils
import android.text.format.DateFormat
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.LinearLayout
import android.widget.TextView

/** What a TV box shows along the bottom: what's on, plus the channel and what's next if there is one. The player's own controls sit on its lower part. */
class Banner(c: Context) : LinearLayout(c) {
    private val number = c.text(34f).apply { setTextColor(c.getColor(R.color.accent)) }
    private val name = c.text(12f, dim = true).caps()
    private val now = Block(c, 20f)
    private val next = Block(c, 16f)
    private val station = LinearLayout(c).apply { orientation = VERTICAL; addView(number); addView(name) }

    init {
        orientation = VERTICAL
        visibility = GONE
        setBackgroundColor(0xF7000000.toInt() or (c.getColor(R.color.panel) and 0xFFFFFF))
        addView(View(c).apply { setBackgroundColor(c.getColor(R.color.accent)) }, LayoutParams(MATCH_PARENT, c.dp(2)))
        addView(LinearLayout(c).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(c.dp(24), c.dp(12), c.dp(24), 0)
            addView(station, LayoutParams(c.dp(130), WRAP_CONTENT))
            addView(now, LayoutParams(0, WRAP_CONTENT, 3f))
            addView(next, LayoutParams(0, WRAP_CONTENT, 2f).apply { leftMargin = c.dp(24) })
        }, LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { bottomMargin = c.dp(88) }) // the time bar and buttons
    }

    fun show(ch: Channel, p: Programme, after: Programme?) {
        number.text = "%02d".format(ch.number)
        name.text = ch.name
        val left = ((p.end - System.currentTimeMillis()) / MINUTE).coerceAtLeast(0)
        now.set("Now", p.title, "${clock(p.start)} - ${clock(p.end)}  ·  ${(p.end - p.start) / MINUTE} min  ·  $left min left")
        next.visibility = if (after == null) INVISIBLE else VISIBLE
        if (after != null) next.set("Up next", after.title, "${clock(after.start)}  ·  ${(after.end - after.start) / MINUTE} min")
    }

    /** A film or episode picked by hand. [left] and [total] are 0 until it has loaded. */
    fun show(kind: String, title: String, left: Long, total: Long) {
        station.visibility = GONE
        now.set(kind, title, if (total > 0) "${total / MINUTE} min  ·  ${left / MINUTE} min left" else "")
        next.visibility = if (total > 0) VISIBLE else INVISIBLE
        next.set("Ends at", clock(System.currentTimeMillis() + left).toString(), "")
    }

    private fun clock(t: Long) = DateFormat.format("HH:mm", t)

    private class Block(c: Context, size: Float) : LinearLayout(c) {
        private val label = c.text(11f).caps().apply { setTextColor(c.getColor(R.color.accent)) }
        private val title = c.text(size).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END }
        private val times: TextView = c.text(12f, dim = true).mono()
        init { orientation = VERTICAL; addView(label); addView(title); addView(times) }
        fun set(l: String, t: String, s: String) { label.text = l; title.text = t; times.text = s }
    }
}
