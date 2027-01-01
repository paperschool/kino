package app.kino

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.LinearLayout
import androidx.annotation.OptIn
import androidx.media3.common.text.Cue
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.SubtitleView
import android.util.TypedValue

enum class TextSize(val label: String, val times: Float) { SMALL("Small", .75f), MEDIUM("Medium", 1f), LARGE("Large", 1.3f), HUGE("Extra large", 1.7f) }

@OptIn(UnstableApi::class)
enum class TextStyle(val label: String, val behind: Int, val edge: Int) {
    PLAIN("No background", Color.TRANSPARENT, CaptionStyleCompat.EDGE_TYPE_NONE),
    SHADOW("Drop shadow", Color.TRANSPARENT, CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW),
    HIGHLIGHT("Highlight", 0xCC000000.toInt(), CaptionStyleCompat.EDGE_TYPE_NONE),
}

/** Picture subtitles, as on discs, can't be restyled and ignore this. */
@OptIn(UnstableApi::class)
fun SubtitleView.look(s: Settings) {
    setStyle(CaptionStyleCompat(Color.WHITE, s.subtitleStyle.behind, Color.TRANSPARENT, s.subtitleStyle.edge, Color.BLACK, null))
    // By the screen, not the picture, or a widescreen film would get smaller text.
    setFixedTextSize(TypedValue.COMPLEX_UNIT_PX, resources.displayMetrics.heightPixels * SubtitleView.DEFAULT_TEXT_SIZE_FRACTION * s.subtitleSize.times)
    setApplyEmbeddedFontSizes(false)
}

/** Size and style together, with a sample that follows along. */
@OptIn(UnstableApi::class)
fun Activity.subtitleLook(s: Settings, changed: () -> Unit) {
    val sample = SubtitleView(this).apply {
        background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(0xFF2F4A57.toInt(), 0xFFD9C9A8.toInt()))
        setCues(listOf(Cue.Builder().setText("We'll always have Paris.").build()))
        look(s)
    }
    val lines = LinesAdapter()
    fun row(on: Boolean, label: String, set: () -> Unit): Pair<CharSequence, () -> Any?> = ticked((if (on) "■ " else "□ ") + label) to set
    fun render(): Unit = lines.set(
        TextSize.entries.map { row(it == s.subtitleSize, "Size  ·  ${it.label}") { s.subtitleSize = it; sample.look(s); changed(); render() } } +
            TextStyle.entries.map { row(it == s.subtitleStyle, "Style  ·  ${it.label}") { s.subtitleStyle = it; sample.look(s); changed(); render() } })
    render()
    val list = rows(lines)
    panel("Subtitle look", LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        addView(sample, LinearLayout.LayoutParams(MATCH_PARENT, dp(110)).apply { bottomMargin = dp(14) })
        addView(list, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
    }, "Back when you're done")
    list.post { list.layoutManager?.findViewByPosition(s.subtitleSize.ordinal)?.requestFocus() }
}
