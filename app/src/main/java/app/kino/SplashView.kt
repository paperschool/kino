package app.kino

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup

/**
 * The mark, with the name snapping together out of a colour split. It covers Home while that loads, and the mark is the
 * size Android draws it on its own launch screen, so one runs into the other.
 */
class SplashView(c: Context) : View(c) {
    private val mark = c.getDrawable(R.drawable.icon_mark)!!
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = CONDENSED; textSize = c.dp(30).toFloat(); letterSpacing = 0.5f; textAlign = Paint.Align.CENTER }
    private val line = Paint().apply { color = c.getColor(R.color.accent) }
    private val rose = c.getColor(R.color.rose) and 0xFFFFFF
    private val sage = c.getColor(R.color.sage) and 0xFFFFFF
    private val fore = c.getColor(R.color.fore) and 0xFFFFFF
    private var started = 0L // counts from the first frame, or a slow launch would eat it

    override fun onDraw(g: Canvas) {
        val now = SystemClock.uptimeMillis()
        if (started == 0L) started = now
        val t = now - started
        if (t > TOTAL) { post { (parent as? ViewGroup)?.removeView(this) }; return }
        alpha = ((TOTAL - t) / 250f).coerceAtMost(1f)
        g.drawColor(context.getColor(R.color.ink))
        val x = width / 2
        val y = height / 2
        val half = context.dp(120)
        mark.setBounds(x - half, y - half, x + half, y + half)
        mark.draw(g)
        val open = 1 - (t / 550f).coerceAtMost(1f)
        val apart = open * open * open * context.dp(40)
        val seen = ((1 - open) * 255).toInt()
        val base = y + context.dp(100).toFloat()
        for ((dx, colour) in listOf(-apart to rose, apart to sage, 0f to fore)) {
            text.color = colour or (seen shl 24)
            g.drawText("KINO", x + dx, base, text)
        }
        val reach = (1 - open) * context.dp(56)
        g.drawRect(x - reach, base + context.dp(14), x + reach, base + context.dp(16), line)
        postInvalidateOnAnimation()
    }

    private companion object { const val TOTAL = 1_300L }
}
