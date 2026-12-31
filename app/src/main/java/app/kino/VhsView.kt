package app.kino

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.view.View
import kotlin.random.Random

/**
 * Old-tape look drawn over the player while a channel tunes in: static, scan lines, a rolling tracking band and
 * colour-split text. One repeated noise tile rather than a real shader, so it is cheap and works on every version.
 */
class VhsView(c: Context) : View(c) {
    var channel = ""
    var title = ""
    var detail = ""
    var note = ""
    var waiting = true // false once there is nothing left to wait for
    /** A still of what is coming, framed above the title. */
    var picture: Bitmap? = null
    private var clearing = 0L
    private val grain = Matrix()
    private val noise = Paint().apply {
        val r = Random(1)
        val tile = Bitmap.createBitmap(IntArray(TILE * TILE) { val v = r.nextInt(256); (r.nextInt(120) shl 24) or (v shl 16) or (v shl 8) or v }, TILE, TILE, Bitmap.Config.ARGB_8888)
        shader = BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    }
    private val still = Paint(Paint.FILTER_BITMAP_FLAG)
    private val lines = Paint().apply {
        val tile = Bitmap.createBitmap(intArrayOf(0x66000000, 0x66000000, 0, 0), 1, 4, Bitmap.Config.ARGB_8888)
        shader = BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD) }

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
        val m = context.dp(48).toFloat()
        picture?.let { g.still(it, m, h - m - context.dp(58), left) }
        // The same tile at a new offset each frame reads as fresh static.
        grain.setTranslate(Random.nextInt(TILE).toFloat(), Random.nextInt(TILE).toFloat())
        noise.shader.setLocalMatrix(grain)
        noise.alpha = (left * 110).toInt()
        g.drawRect(0f, 0f, w.toFloat(), h.toFloat(), noise)
        // Tracking band, rolling down every 6 seconds.
        val y = (now % 6000) / 6000f * (h * 1.2f) - h / 10f
        noise.alpha = (left * 210).toInt()
        g.drawRect(0f, y, w.toFloat(), y + h / 14f, noise)
        lines.alpha = (left * 255).toInt()
        g.drawRect(0f, 0f, w.toFloat(), h.toFloat(), lines)
        g.split(channel, m, m + context.dp(28), 34, left)
        g.split(title, m, h - m - context.dp(26), 22, left)
        g.split(detail, m, h - m, 13, left)
        g.split(note, m, h - m + context.dp(20), 13, left)
        if (waiting) g.split("Up to a minute is normal", m, m + context.dp(50), 13, left)
        if (waiting && now / 900 % 2 == 0L) g.split("TUNING", w - m - context.dp(96), m + context.dp(22), 22, left)
        postInvalidateDelayed(80)
    }

    /** Drawn under the static so it looks like part of the tape. */
    private fun Canvas.still(b: Bitmap, x: Float, bottom: Float, left: Float) {
        val high = context.dp(95).toFloat()
        val wide = high * b.width / b.height
        val pad = context.dp(5).toFloat()
        still.color = 0xF2F2EA or ((left * 60).toInt() shl 24)
        drawRect(x, bottom - high - pad * 2, x + wide + pad * 2, bottom, still)
        still.alpha = (left * 255).toInt()
        drawBitmap(b, null, RectF(x + pad, bottom - high - pad, x + pad + wide, bottom - pad), still)
    }

    private fun Canvas.split(s: String, x: Float, y: Float, size: Int, left: Float) {
        text.textSize = context.dp(size).toFloat()
        val d = context.dp(2).toFloat()
        for ((dx, color) in listOf(-d to 0xE8305A, d to 0x30C8E8, 0f to 0xF2F2EA)) {
            text.color = color or ((left * (if (dx == 0f) 255 else 170)).toInt() shl 24)
            drawText(s, x + dx, y, text)
        }
    }

    private companion object { const val TILE = 256 }
}
