package app.kino

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import android.view.View
import kotlin.random.Random

enum class Effect(val label: String) { ROLL("Rolling tape noise, now and then"), PIXELS("RGB pixels"), GRAIN("Noise") }

/**
 * Old-TV looks laid over a playing channel. These only cover the picture and never change it: running the video itself
 * through a shader would take it off the projector's fast path.
 */
class EffectsView(c: Context, on: Set<Effect>) : View(c) {
    var on = on
        set(v) { field = v; invalidate() }
    private val noise = noisePaint()
    private val offset = Matrix()
    private val pixels = Paint()
    private val streak = Paint()
    private val again = Runnable { invalidate() }
    private var rollAt = 0L
    private var rollFor = 0L
    private var rollFrom = 0f

    init { visibility = GONE }

    fun start() { visibility = VISIBLE; planRoll() }

    private fun planRoll() {
        rollAt = System.currentTimeMillis() + Random.nextLong(8_000, 45_000)
        rollFor = Random.nextLong(500, 1_600)
        rollFrom = Random.nextFloat() * 0.8f
    }

    /** Red, green and blue stripes with a dark line under each row, two real pixels to a stripe at 1080p. */
    override fun onSizeChanged(w: Int, h: Int, oldW: Int, oldH: Int) {
        val n = (h / 540).coerceAtLeast(1)
        val colours = intArrayOf(0x38FF0000, 0x3800FF00, 0x380000FF)
        val side = n * 3
        val tile = Bitmap.createBitmap(IntArray(side * side) { i -> if (i / side >= n * 2) 0x60000000 else colours[i % side / n] }, side, side, Bitmap.Config.ARGB_8888)
        pixels.shader = BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    }

    override fun onDraw(g: Canvas) {
        val now = System.currentTimeMillis()
        val w = width.toFloat()
        val h = height.toFloat()
        offset.setTranslate(Random.nextInt(256).toFloat(), Random.nextInt(256).toFloat())
        offset.preScale(2f, 2f) // coarse enough to see from the sofa
        noise.shader.setLocalMatrix(offset)
        if (Effect.GRAIN in on) { noise.alpha = 150; g.drawRect(0f, 0f, w, h, noise) }
        if (Effect.ROLL in on && now >= rollAt) {
            val done = (now - rollAt) / rollFor.toFloat()
            if (done >= 1) planRoll() else {
                val y = (rollFrom + done * 0.35f) * h
                noise.alpha = 255
                streak.color = 0x48F2F2EA
                g.drawRect(0f, y, w, y + h / 16, streak)
                repeat(2) { g.drawRect(0f, y, w, y + h / 16, noise) }
                // Torn lines around the band.
                streak.color = 0xB0F2F2EA.toInt()
                repeat(10) {
                    val x = Random.nextFloat() * w
                    val t = y + (Random.nextFloat() - 0.3f) * h / 7
                    g.drawRect(x, t, x + Random.nextFloat() * w / 3, t + h / 360, streak)
                }
            }
        }
        if (Effect.PIXELS in on) g.drawRect(0f, 0f, w, h, pixels)
        val wait = when {
            Effect.ROLL in on && now >= rollAt -> 40
            Effect.GRAIN in on -> 80
            Effect.ROLL in on -> rollAt - now
            else -> return // the pixels don't move
        }
        removeCallbacks(again)
        postDelayed(again, wait)
    }
}

/** One repeated tile of static. Moving it to a new offset each frame reads as fresh noise. */
fun noisePaint() = Paint().apply {
    val r = Random(1)
    val tile = Bitmap.createBitmap(IntArray(256 * 256) { val v = r.nextInt(256); (r.nextInt(120) shl 24) or (v shl 16) or (v shl 8) or v }, 256, 256, Bitmap.Config.ARGB_8888)
    shader = BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
}
