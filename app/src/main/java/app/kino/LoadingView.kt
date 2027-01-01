package app.kino

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.os.SystemClock
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.LinearLayout

/** The wait before a film or episode, and whenever it runs dry: the title, how far along, and what it is doing. */
class LoadingView(c: Context) : LinearLayout(c) {
    private val title = c.text(24f).caps().apply { gravity = Gravity.CENTER; maxLines = 2; ellipsize = TextUtils.TruncateAt.END }
    private val number = c.text(54f).apply { typeface = Typeface.create("sans-serif-condensed-light", Typeface.NORMAL) }
    private val line = Line(c)
    private val step = c.text(12f).caps().apply { setTextColor(c.getColor(R.color.accent)) }
    private val detail = c.text(12f, dim = true).mono().apply { gravity = Gravity.CENTER; setLineSpacing(0f, 1.25f) }

    init {
        orientation = VERTICAL
        gravity = Gravity.CENTER
        visibility = GONE
        setBackgroundColor(0xB3000000.toInt() or (c.getColor(R.color.ink) and 0xFFFFFF))
        addView(title, LayoutParams(c.dp(560), WRAP_CONTENT))
        addView(number, LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
        addView(line, LayoutParams(c.dp(280), c.dp(2)).apply { topMargin = c.dp(6); bottomMargin = c.dp(14) })
        addView(step, LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
        addView(detail, LayoutParams(c.dp(560), WRAP_CONTENT).apply { topMargin = c.dp(6) })
    }

    fun title(s: String?) { title.text = s }

    /** [percent] is null when there is nothing to count: still looking, or [failed]. */
    fun show(percent: Int?, doing: String, more: String, failed: Boolean = false) {
        number.visibility = if (percent == null) GONE else VISIBLE
        number.text = "$percent%"
        line.visibility = if (failed) GONE else VISIBLE
        line.target = (percent ?: 0) / 100f
        step.text = doing
        detail.text = more
        if (visibility == VISIBLE) return
        line.restart()
        visibility = VISIBLE
        alpha = 0f
        animate().alpha(1f).setDuration(200)
    }

    fun hide() { visibility = GONE }

    /** Glides between the once-a-second updates, with a glint running along it so a slow stream still looks alive. */
    private class Line(c: Context) : View(c) {
        private val track = Paint().apply { color = c.getColor(R.color.line_strong) }
        private val fill = Paint().apply { color = c.getColor(R.color.accent) }
        private val glint = Paint().apply { color = c.getColor(R.color.fore) }
        private var shown = 0f
        var target = 0f

        fun restart() { shown = 0f; invalidate() }

        override fun onDraw(g: Canvas) {
            shown += (target - shown) * 0.12f
            val w = width.toFloat()
            val h = height.toFloat()
            g.drawRect(0f, 0f, w, h, track)
            g.drawRect(0f, 0f, w * shown, h, fill)
            val x = SystemClock.uptimeMillis() % 1_600 / 1_600f * w * 1.2f
            g.drawRect((x - w * 0.12f).coerceAtLeast(0f), 0f, x.coerceAtMost(w), h, glint)
            if (isShown) postInvalidateDelayed(33)
        }
    }
}
