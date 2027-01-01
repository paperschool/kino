package app.kino

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.os.Handler
import android.os.Looper
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.text.style.TypefaceSpan
import android.util.LruCache
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import java.net.URL
import java.util.concurrent.Executors
import kotlin.math.ln
import kotlin.math.roundToInt

val io = Executors.newFixedThreadPool(4)
val main = Handler(Looper.getMainLooper())

/** Runs [work] off the main thread and delivers the result unless the activity is gone. */
fun <T> Activity.load(work: () -> T, done: (Result<T>) -> Unit) {
    io.execute {
        val r = runCatching(work)
        main.post { if (!isDestroyed) done(r) }
    }
}

val CONDENSED: Typeface = Typeface.create("sans-serif-condensed", Typeface.NORMAL)

fun Context.dp(v: Int) = (v * resources.displayMetrics.density).toInt()

fun Context.text(size: Float, s: CharSequence = "", dim: Boolean = false) = TextView(this).apply {
    textSize = size
    text = s
    typeface = CONDENSED
    setTextColor(context.getColorStateList(if (dim) R.color.item_dim else R.color.item_text))
}

/** Small spaced capitals, for labels. */
fun TextView.caps() = apply { isAllCaps = true; letterSpacing = 0.12f }

/** Fixed-width, for numbers. */
fun TextView.mono() = apply { typeface = Typeface.MONOSPACE }

fun Context.button(s: String, click: () -> Unit) = text(13f, s).caps().apply {
    setPadding(dp(12), dp(7), dp(12), dp(7))
    isFocusable = true
    setBackgroundResource(R.drawable.focus)
    setOnClickListener { click() }
}

/** "[ON ]  label", with the tag in fixed width so labels line up. */
fun tagged(tag: String, label: String): CharSequence = SpannableStringBuilder("[${tag.padEnd(3)}]  $label")
    .apply { setSpan(TypefaceSpan("monospace"), 0, 7, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) }

fun SpannableStringBuilder.colored(s: String, color: Int) = append(s, ForegroundColorSpan(color), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)

/** Faint grid behind everything: one small repeated tile, so it costs no more than a flat colour. */
fun Activity.gridBackground() {
    val size = dp(20)
    val tile = Bitmap.createBitmap(size, size, Bitmap.Config.RGB_565)
    Canvas(tile).apply {
        drawColor(getColor(R.color.ink))
        val p = Paint().apply { color = 0xFF14181B.toInt() }
        drawRect(0f, 0f, size.toFloat(), 1f, p)
        drawRect(0f, 0f, 1f, size.toFloat(), p)
    }
    window.setBackgroundDrawable(BitmapDrawable(resources, tile).apply { setTileModeXY(Shader.TileMode.REPEAT, Shader.TileMode.REPEAT) })
}

/** Two tight lines: release name, then quality, seed meter, size and the rest. */
fun Context.strip(s: Stream, kept: String? = null): CharSequence {
    val text = s.label.lines()
    val body = text.drop(1).filter { it.isNotBlank() }
    val stats = body.firstOrNull { "👤" in it || "💾" in it }
    val out = SpannableStringBuilder(body.firstOrNull { it != stats } ?: text[0]).append("\n")
    val small = out.length
    out.append((Regex("\\d{3,4}p").find(s.label)?.value ?: "--").uppercase().padEnd(7))
    if (kept != null && s.infoHash.equals(kept, true)) out.colored("ON DISK  ", getColor(R.color.accent))
    if (s.seeds >= 0) {
        val level = minOf(10, (ln(s.seeds + 1.0) * 2).roundToInt())
        out.colored("|".repeat(level), getColor(if (level > 6) R.color.green else if (level > 3) R.color.amber else R.color.rose)).colored("|".repeat(10 - level), getColor(R.color.line_strong))
        out.append("%5d  ".format(s.seeds))
    }
    if (s.size > 0) out.append(if (s.size >= 1e9) "%6.2f GB  ".format(s.size / 1e9) else "%6.0f MB  ".format(s.size / 1e6))
    out.append((listOf(stats?.substringAfter("⚙️", "")?.trim().orEmpty()) + body.drop(1).filter { it != stats }).filter { it.isNotEmpty() }.joinToString("  "))
    out.setSpan(TypefaceSpan("monospace"), small, out.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    out.setSpan(RelativeSizeSpan(0.82f), small, out.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    return out
}

/** The muted copy is made once at load: recolouring on every frame made scrolling slower on the projector. */
class Poster(val colour: Bitmap) {
    val muted: Bitmap = Bitmap.createBitmap(colour.width, colour.height, Bitmap.Config.RGB_565).also { Canvas(it).drawBitmap(colour, 0f, 0f, MUTE) }

    private companion object { val MUTE = Paint().apply { colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0.45f) }) } }
}

object Images {
    private val pool = Executors.newFixedThreadPool(2)
    private val cache = object : LruCache<String, Poster>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Poster) = value.colour.byteCount + value.muted.byteCount
    }

    fun into(view: ImageView, url: String) = load(view, url) { view.setImageBitmap(it?.colour) }

    /** Calls [show] at once with the cached poster or null, then again when it has loaded. */
    fun load(view: ImageView, url: String, show: (Poster?) -> Unit) {
        view.tag = url
        val hit = if (url.isEmpty()) null else cache.get(url)
        show(hit)
        if (hit != null || url.isEmpty()) return
        pool.execute {
            if (view.tag != url) return@execute // recycled while queued
            val poster = runCatching { decode(url, view.context.dp(106))?.let(::Poster) }.getOrNull() ?: return@execute
            cache.put(url, poster)
            main.post { if (view.tag == url) show(poster) }
        }
    }

    /** Call off the main thread. */
    fun decode(url: String, width: Int): Bitmap? {
        val c = URL(url).openConnection().apply { connectTimeout = 10_000; readTimeout = 10_000 }
        val bytes = c.getInputStream().use { it.readBytes() }
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
        o.inJustDecodeBounds = false
        o.inPreferredConfig = Bitmap.Config.RGB_565
        o.inSampleSize = 1
        while (o.outWidth / (o.inSampleSize * 2) >= width) o.inSampleSize *= 2
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
    }
}

class Holder(v: View) : RecyclerView.ViewHolder(v)

/** Vertical list of focusable strips. */
class LinesAdapter : RecyclerView.Adapter<Holder>() {
    private var lines: List<Pair<CharSequence, () -> Any?>> = emptyList()

    init { setHasStableIds(true) } // by position, so focus survives a refresh

    fun set(l: List<Pair<CharSequence, () -> Any?>>) { lines = l; notifyDataSetChanged() }
    override fun getItemCount() = lines.size
    override fun getItemId(i: Int) = i.toLong()
    override fun onCreateViewHolder(p: ViewGroup, t: Int) = Holder(p.context.text(14f).apply {
        setPadding(dp(12), dp(7), dp(12), dp(8))
        isFocusable = true
        setTextColor(context.getColorStateList(R.color.line_text))
        setBackgroundResource(R.drawable.panel_item)
        layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
    })
    override fun onBindViewHolder(h: Holder, i: Int) {
        (h.itemView as TextView).text = lines[i].first
        h.itemView.setOnClickListener { lines[i].second() }
    }

    private fun View.dp(v: Int) = context.dp(v)
}
