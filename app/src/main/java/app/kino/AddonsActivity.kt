package app.kino

import android.app.Activity
import android.os.Bundle
import android.text.InputType
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

class AddonsActivity : Activity() {
    private val lines = LinesAdapter()
    private lateinit var status: TextView

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        gridBackground()
        val url = EditText(this).apply {
            hint = "Addon URL (…/manifest.json)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            textSize = 15f
            setTextColor(getColor(R.color.fore))
            setHintTextColor(getColor(R.color.dim))
            setText(intent.getStringExtra("url") ?: "")
        }
        status = text(12f, "Select to add or remove", dim = true).caps().apply { setPadding(0, dp(8), 0, dp(8)) }
        val add = button("Add") {
            add(url.text.toString()) { url.setText("") }
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(16), dp(24), 0)
            addView(LinearLayout(context).apply {
                addView(url, LinearLayout.LayoutParams(0, dp(48), 1f))
                addView(add)
            })
            addView(status)
            addView(RecyclerView(context).apply { layoutManager = LinearLayoutManager(context); adapter = lines },
                LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        })
        if (intent.hasExtra("url")) add.requestFocus()
        refresh()
    }

    private fun add(url: String, done: () -> Unit = {}) {
        status.text = "Adding…"
        load({ Addons.add(this, url) }) { r ->
            status.text = r.exceptionOrNull()?.let { "Failed: ${it.message}" } ?: "Added"
            if (r.isSuccess) { done(); refresh() }
        }
    }

    private fun refresh(): Unit = load({ Addons.all(this) }) { r ->
        val installed = r.getOrDefault(emptyList())
        lines.set(installed.map { a ->
            val name = Addons.SUGGESTED.firstOrNull { it.second == a.url }?.first ?: a.name
            tagged("ON", name) to {
                menu("Remove $name?", listOf("Cancel" to {}, "Remove" to {
                    load({ Addons.remove(this, a.url) }) { status.text = "Removed $name"; refresh() }
                }))
            }
        } + Addons.SUGGESTED.filter { s -> installed.none { it.url == s.second } }.map { (name, url) -> tagged("ADD", name) to { add(url) } })
    }
}
