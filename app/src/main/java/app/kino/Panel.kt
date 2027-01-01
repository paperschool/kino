package app.kino

import android.app.Activity
import android.app.Dialog
import android.text.SpannableStringBuilder
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.LinearLayout
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

/** A drawer down the right-hand side, so whatever is behind it stays in view. */
fun Activity.panel(title: String, body: View, hint: String = ""): Dialog = Dialog(this, R.style.Panel).apply {
    val drawer = LinearLayout(context).apply {
        setBackgroundColor(getColor(R.color.ink))
        addView(View(context).apply { setBackgroundColor(getColor(R.color.accent)) }, LinearLayout.LayoutParams(dp(2), MATCH_PARENT))
        addView(LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(28), dp(24), 0)
            addView(text(20f, title).apply { setPadding(dp(12), 0, 0, dp(if (hint.isEmpty()) 14 else 2)) })
            if (hint.isNotEmpty()) addView(text(11f, hint, dim = true).caps().apply { setPadding(dp(12), 0, 0, dp(12)) })
            addView(body, LinearLayout.LayoutParams(MATCH_PARENT, if (body is RecyclerView) 0 else WRAP_CONTENT, if (body is RecyclerView) 1f else 0f))
        }, LinearLayout.LayoutParams(0, MATCH_PARENT, 1f))
    }
    setContentView(drawer)
    window!!.setLayout(dp(440), MATCH_PARENT)
    window!!.setGravity(Gravity.END)
    drawer.translationX = dp(60).toFloat()
    drawer.alpha = 0f
    drawer.animate().translationX(0f).alpha(1f).setDuration(140)
    show()
}

fun Activity.rows(lines: LinesAdapter) = RecyclerView(this).apply {
    layoutManager = LinearLayoutManager(context)
    adapter = lines
    itemAnimator = null
    clipToPadding = false
    setPadding(0, 0, 0, dp(28))
}

/** Pick one. Entries starting with ■ or □ show what is chosen now, and the chosen one starts highlighted. */
fun Activity.menu(title: String, entries: List<Pair<CharSequence, () -> Any?>>): Dialog {
    val lines = LinesAdapter()
    val list = rows(lines)
    val dialog = panel(title, list)
    lines.set(entries.map { (label, act) -> ticked(label) to { dialog.dismiss(); act() } })
    val chosen = entries.indexOfFirst { it.first.startsWith("■") }.coerceAtLeast(0)
    (list.layoutManager as LinearLayoutManager).scrollToPositionWithOffset(chosen, if (chosen > 3) dp(120) else 0)
    list.post { list.layoutManager?.findViewByPosition(chosen)?.requestFocus() }
    return dialog
}

/** Turn any number on or off; [change] is told straight away and [done] once it is closed. */
fun Activity.ticks(title: String, labels: List<String>, on: BooleanArray, change: (Int, Boolean) -> Unit, done: () -> Unit) {
    val lines = LinesAdapter()
    fun render(): Unit = lines.set(labels.mapIndexed { i, l -> ticked((if (on[i]) "■ " else "□ ") + l) to { on[i] = !on[i]; change(i, on[i]); render() } })
    render()
    val list = rows(lines)
    panel(title, list, "Back when you're done").setOnDismissListener { if (!isDestroyed) done() }
    list.post { list.layoutManager?.findViewByPosition(0)?.requestFocus() }
}

fun Activity.ticked(label: CharSequence): CharSequence = when {
    label.startsWith("■ ") -> SpannableStringBuilder().colored("■", getColor(R.color.accent)).append("  ").append(label.drop(2))
    label.startsWith("□ ") -> SpannableStringBuilder().colored("□", getColor(R.color.line_strong)).append("  ").append(label.drop(2))
    else -> label
}
