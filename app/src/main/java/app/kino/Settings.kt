package app.kino

import android.content.Context
import java.util.Locale

/** Everything the user can switch. */
class Settings(c: Context) {
    private val prefs = c.getSharedPreferences("ui", Context.MODE_PRIVATE)

    var subtitlesOn: Boolean
        get() = prefs.getBoolean("subtitlesOn", false)
        set(v) = prefs.edit().putBoolean("subtitlesOn", v).apply()

    /** Also follows whatever was last picked in the player. */
    var subtitleLanguage: String
        get() = prefs.getString("subtitles", null) ?: Locale.getDefault().isO3Language
        set(v) = prefs.edit().putString("subtitles", v).apply()

    var subtitleSize: TextSize
        get() = TextSize.valueOf(prefs.getString("subtitleSize", null) ?: TextSize.MEDIUM.name)
        set(v) = prefs.edit().putString("subtitleSize", v.name).apply()

    var subtitleStyle: TextStyle
        get() = TextStyle.valueOf(prefs.getString("subtitleStyle", null) ?: TextStyle.SHADOW.name)
        set(v) = prefs.edit().putString("subtitleStyle", v.name).apply()

    /** Empty for whatever each video starts with. Also follows the last pick in the player. */
    var audioLanguage: String
        get() = prefs.getString("audio", null).orEmpty()
        set(v) = prefs.edit().putString("audio", v).apply()

    var hideUnseeded: Boolean
        get() = prefs.getBoolean("hideUnseeded", true)
        set(v) = prefs.edit().putBoolean("hideUnseeded", v).apply()

    /** Hides the stream list: Kino picks, and falls back to the next best if one fails. */
    var simpleMode: Boolean
        get() = prefs.getBoolean("simpleMode", false)
        set(v) = prefs.edit().putBoolean("simpleMode", v).apply()

    /** [Catalog.key] of each list shown on Home. */
    var homeLists: Set<String>
        get() = prefs.getStringSet("homeLists", null).orEmpty()
        set(v) = prefs.edit().putStringSet("homeLists", v).apply()

    /** Decides what every channel shows. The same seed gives the same guide on another device. */
    var channelSeed: String
        get() = prefs.getString("channelSeed", null) ?: "kino"
        set(v) = prefs.edit().putString("channelSeed", v.trim().lowercase(Locale.ROOT).ifEmpty { "kino" }).apply()

    /** Drawn over channels while they play. */
    var effects: Set<Effect>
        get() = prefs.getStringSet("effects", null)?.let { on -> Effect.entries.filter { it.name in on }.toSet() } ?: Effect.entries.toSet()
        set(v) = prefs.edit().putStringSet("effects", v.map { it.name }.toSet()).apply()

    /** Everything off, or back to what was on before. */
    fun toggleEffects() {
        val now = effects
        if (now.isNotEmpty()) prefs.edit().putStringSet("effectsBefore", now.map { it.name }.toSet()).apply()
        effects = if (now.isNotEmpty()) emptySet() else prefs.getStringSet("effectsBefore", null)?.let { b -> Effect.entries.filter { it.name in b }.toSet() } ?: Effect.entries.toSet()
    }

    var sort: Sort
        get() = Sort.valueOf(prefs.getString("sort", null) ?: Sort.BEST.name)
        set(v) = prefs.edit().putString("sort", v.name).apply()

    companion object {
        val LANGUAGES = listOf("ara", "ben", "bul", "ces", "dan", "deu", "ell", "eng", "fas", "fin", "fra", "heb", "hrv", "hun", "ind",
            "ita", "jpn", "kor", "nld", "nor", "pob", "pol", "por", "ron", "rus", "spa", "srp", "swe", "tur", "ukr", "vie", "zht")
    }
}
