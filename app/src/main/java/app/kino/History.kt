package app.kino

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Everything watched, newest first, plus resume positions. */
object History {
    private fun prefs(c: Context) = c.getSharedPreferences("history", Context.MODE_PRIVATE)
    private fun entries(c: Context) = JSONArray(prefs(c).getString("list", "[]")).objects()

    fun position(c: Context, videoId: String): Long = prefs(c).getLong("pos:$videoId", 0)

    fun all(c: Context) = entries(c).map { it.toItem() }

    /** Finished films drop out. A series stays for its next episode. */
    fun unfinished(c: Context) = entries(c).filter { !it.optBoolean("done") || it.getString("type") != "movie" }.take(20).map { it.toItem() }

    private fun JSONObject.toItem() = Item(getString("id"), getString("type"), getString("name"), getString("poster"),
        progress = if (optBoolean("done")) 1f else optDouble("progress", 0.0).toFloat())

    fun save(c: Context, item: Item, videoId: String, pos: Long, duration: Long) {
        val done = duration > 0 && pos > duration * 95 / 100
        val entry = JSONObject().put("id", item.id).put("type", item.type).put("name", item.name).put("poster", item.poster)
            .put("done", done).put("progress", if (duration > 0) pos.toDouble() / duration else 0.0)
        prefs(c).edit()
            .putString("list", JSONArray(listOf(entry) + entries(c).filter { it.getString("id") != item.id }.take(199)).toString())
            .putLong("pos:$videoId", if (done) 0 else pos)
            .apply()
    }

    fun clear(c: Context) = prefs(c).edit().clear().apply()
}
