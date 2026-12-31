package app.kino

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Shader
import android.graphics.Typeface
import android.view.View
import kotlin.random.Random

/**
 * Old-tape look drawn over the player while a channel tunes in: static, scan lines, a rolling tracking band and
 * colour-split text. Small bitmaps scaled up rather than a real shader, so it is cheap and works on every version.
 */
class VhsView(c: Context) : View(c) {
    var channel = ""
    var title = ""
    var detail = ""
    private var clearing = 0L
    private val noise = List(6) { n ->
        val r = Random(n)
        Bitmap.createBitmap(IntArray(W * H) { val v = r.nextInt(256); (r.nextInt(150) shl 24) or (v shl 16) or (v shl 8) or v }, W, H, Bitmap.Config.ARGB_8888)
    }
    private val lines = Paint().apply {
        val tile = Bitmap.createBitmap(intArrayOf(0x66000000, 0x66000000, 0, 0), 1, 4, Bitmap.Config.ARGB_8888)
        shader = BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    }
    private val image = Paint()
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD) }
    private val area = Rect()

    fun start() { clearing = 0; visibility = VISIBLE; invalidate() }

    /** The picture has arrived: fade the static away. */
    fun clear() { if (visibility == VISIBLE && clearing == 0L) clearing = System.currentTimeMillis() }

    override fun onDraw(g: Canvas) {
        val now = System.currentTimeMillis()
        val left = if (clearing == 0L) 1f else 1f - (now - clearing) / 1200f
        if (left <= 0) { post { visibility = GONE }; return }
        val w = width
        val h = height
        g.drawColor(((left * left * 255).toInt() shl 24) or 0x0B0D12)
        image.alpha = (left * 150).toInt()
        area.set(0, 0, w, h)
        g.drawBitmap(noise.random(), null, area, image)
        // Tracking band, rolling down every 3 seconds.
        val y = ((now % 3000) / 3000f * (h * 1.3f)).toInt() - h / 6
        image.alpha = (left * 255).toInt()
        area.set(0, y, w, y + h / 9)
        g.drawBitmap(noise.random(), Rect(0, 0, W, H / 9), area, image)
        lines.alpha = (left * 255).toInt()
        g.drawRect(0f, 0f, w.toFloat(), h.toFloat(), lines)
        val m = context.dp(48).toFloat()
        val jump = if (Random.nextInt(12) == 0) context.dp(6).toFloat() else 0f
        g.split(channel, m + jump, m + context.dp(28), 34, left)
        g.split(title, m + jump, h - m - context.dp(26), 22, left)
        g.split(detail, m, h - m, 13, left)
        if (now / 500 % 2 == 0L) g.split("TUNING", w - m - context.dp(96), m + context.dp(22), 22, left)
        postInvalidateDelayed(66)
    }

    private fun Canvas.split(s: String, x: Float, y: Float, size: Int, left: Float) {
        text.textSize = context.dp(size).toFloat()
        val d = context.dp(2).toFloat()
        for ((dx, color) in listOf(-d to 0xE8305A, d to 0x30C8E8, 0f to 0xF2F2EA)) {
            text.color = color or ((left * (if (dx == 0f) 255 else 170)).toInt() shl 24)
            drawText(s, x + dx, y, text)
        }
    }

    private companion object { const val W = 160; const val H = 90 }
}
