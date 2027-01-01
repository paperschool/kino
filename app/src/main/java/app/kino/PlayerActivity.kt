package app.kino

import android.app.Activity
import android.app.Dialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.DefaultTimeBar
import androidx.media3.ui.PlayerView
import androidx.media3.ui.SubtitleView
import androidx.media3.ui.R as UiR
import java.io.File
import java.util.Locale

@OptIn(UnstableApi::class)
class PlayerActivity : Activity() {
    private lateinit var view: PlayerView
    private lateinit var loading: LoadingView
    private lateinit var item: Item
    private lateinit var videoId: String
    private var player: ExoPlayer? = null
    private var torrent: Torrent? = null
    private var error: String? = null
    private var ticks = 0
    private var subtitles: List<Subtitle>? = null // null while searching
    private var selectAddonTrack = false
    private val settings by lazy { Settings(this) }
    private var autoPending = false
    private var release = ""
    private lateinit var banner: Banner

    // Simple mode: Kino picks the stream, using the same candidates and fallback as channels.
    private var auto = false
    private var note = ""

    private var streams: List<Stream> = emptyList() // everything found, for picking by hand
    private var stream: Stream? = null // the one playing
    private var before: Stream? = null // the one left for another language
    private var wanted: String? = null // the language it was left for, until that is known to be there
    private var searched = false
    private var picked = false // by hand, so don't switch away from it
    private var picker: Dialog? = null
    private val percents = ArrayDeque<Int>() // the last 15 seconds of loading

    // Channel mode only, apart from candidates, offered, tuning and generation.
    private var channel: Channel? = null
    private lateinit var vhs: VhsView
    private lateinit var effects: EffectsView
    private var programmes: List<Programme> = emptyList()
    private var on: Programme? = null
    private var candidates = ArrayDeque<Stream>()
    private var tuning = false
    private var joining = false // tuned in part-way, rather than rolling on from the last programme
    private var misses = 0
    private var generation = 0
    private var offered = 0

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        channel = Channels.ALL.firstOrNull { it.number == intent.getIntExtra("channel", -1) }
        if (channel == null) {
            item = intent.item()
            videoId = intent.getStringExtra("videoId")!!
        }
        view = PlayerView(this).apply {
            setBackgroundColor(0xFF000000.toInt())
            setShowNextButton(false)
            setShowPreviousButton(false)
            controllerAutoShow = false
            // Its speed and audio menus are buttons of their own here, in line with the rest.
            findViewById<View>(UiR.id.exo_settings).visibility = View.GONE
            // The stock CC button can't list subtitles that aren't loaded yet.
            findViewById<DefaultTimeBar>(UiR.id.exo_progress).apply {
                setPlayedColor(getColor(R.color.accent))
                setScrubberColor(getColor(R.color.fore))
                setBufferedColor(getColor(R.color.sage))
                setUnplayedColor(getColor(R.color.line_strong))
            }
            val bar = findViewById<LinearLayout>(UiR.id.exo_basic_controls)
            bar.gravity = Gravity.CENTER_VERTICAL
            bar.setPadding(0, 0, dp(18), 0)
            findViewById<LinearLayout>(UiR.id.exo_time).apply {
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(12), 0, 0, 0)
                addView(button("← Back") { finish() }, 0, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { marginEnd = dp(12) })
            }
            // Names the highlighted icon.
            val label = text(12f, dim = true).caps().apply { setPadding(0, 0, dp(8), 0) }
            bar.addView(label, 0)
            var at = 1
            fun icon(image: Int, name: () -> String, click: () -> Unit) = ImageView(context).apply {
                setImageResource(image)
                imageTintList = getColorStateList(R.color.item_text)
                scaleType = ImageView.ScaleType.CENTER
                setBackgroundResource(R.drawable.focus)
                isFocusable = true
                contentDescription = name()
                setOnClickListener { click(); contentDescription = name(); label.text = name() }
                setOnFocusChangeListener { _, on -> label.text = if (on) name() else "" }
                bar.addView(this, at++, LinearLayout.LayoutParams(dp(38), dp(34)))
            }
            icon(R.drawable.ic_restart, { "Start over" }) { startOver() }
            icon(R.drawable.ic_subtitles, { "Subtitles" }) { subtitleMenu() }
            icon(R.drawable.ic_audio, { "Audio" }) { audioMenu() }
            icon(R.drawable.ic_speed, { "Speed" }) { speedMenu() }
            if (channel != null) {
                lateinit var toggle: ImageView
                fun off() = settings.effects.isEmpty()
                toggle = icon(R.drawable.ic_effects, { if (off()) "Effects off" else "Effects on" }) {
                    settings.toggleEffects()
                    effects.on = settings.effects
                    toggle.imageAlpha = if (off()) 110 else 255
                }
                toggle.imageAlpha = if (off()) 110 else 255
            }
            // Everything along the bottom, like a TV box, so nothing sits over the picture.
            setShowRewindButton(false)
            setShowFastForwardButton(false)
            val play = findViewById<View>(UiR.id.exo_play_pause)
            (play.parent as ViewGroup).removeView(play)
            play.setBackgroundResource(R.drawable.focus)
            findViewById<FrameLayout>(UiR.id.exo_bottom_bar).apply {
                setBackgroundColor(0)
                addView(LinearLayout(context).apply {
                    gravity = Gravity.CENTER
                    addView(button("-10") { player?.seekBack() })
                    addView(play, LinearLayout.LayoutParams(dp(50), dp(50)).apply { marginStart = dp(10); marginEnd = dp(10) })
                    addView(button("+30") { player?.seekForward() })
                }, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.CENTER))
            }
            findViewById<View>(UiR.id.exo_controls_background).setBackgroundColor(0)
        }
        loading = LoadingView(this)
        effects = EffectsView(this, settings.effects)
        view.overlayFrameLayout!!.addView(effects) // over the picture, under the controls
        view.overlayFrameLayout!!.addView(loading)
        banner = Banner(this)
        view.overlayFrameLayout!!.addView(banner, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, WRAP_CONTENT, Gravity.BOTTOM))
        view.setControllerVisibilityListener(PlayerView.ControllerVisibilityListener { shown -> banner.visibility = shown; fillBanner(); banner.post { liftSubtitles() } })
        view.subtitleView?.look(settings)
        setContentView(FrameLayout(this).apply {
            addView(view)
            vhs = VhsView(context).apply { visibility = View.GONE }
            addView(vhs)
        })
        val ch = channel
        if (ch != null) { tune(ch); return }
        auto = intent.getBooleanExtra("auto", false)
        loading.title(if (auto) intent.getStringExtra("label") else item.name)
        if (auto) { pickBest(); return }
        val keys = intent.getStringArrayExtra("headerKeys")!!
        start(Stream(intent.getStringExtra("release")!!, intent.getStringExtra("url"), intent.getStringExtra("infoHash"), intent.getIntExtra("fileIdx", -1),
            intent.getStringArrayExtra("trackers")!!.toList(), keys.zip(intent.getStringArrayExtra("headerValues")!!).toMap(), 0, -1), History.position(this, videoId))
        searchSubtitles()
    }

    /** Keeps them above the bar while it is up. They sit inside the picture, which may have black bars of its own. */
    private fun liftSubtitles() {
        val v = view.subtitleView ?: return
        if (v.height == 0) return
        val covered = if (banner.visibility == View.VISIBLE) banner.height - (view.height - v.height) / 2f else 0f
        v.setBottomPaddingFraction(maxOf(SubtitleView.DEFAULT_BOTTOM_PADDING_FRACTION, covered / v.height + 0.03f))
    }

    private fun fillBanner() {
        if (banner.visibility != View.VISIBLE) return
        val ch = channel
        if (ch != null) { on?.let { p -> banner.show(ch, p, programmes.firstOrNull { it.start >= p.end }) }; return }
        val p = player
        val total = p?.duration?.takeIf { it > 0 } ?: 0
        val left = if (p == null) 0 else ((total - p.currentPosition) / p.playbackParameters.speed).toLong().coerceAtLeast(0)
        val episode = intent.getStringExtra("episode")
        val (season, number) = videoId.split(":").takeIf { it.size >= 3 }?.takeLast(2) ?: listOf("", "")
        banner.show(if (item.type == "movie") "Film" else if (season.isEmpty()) "Episode" else "Season $season  ·  Episode $number",
            listOfNotNull(item.name, episode).joinToString(": "), left, total)
    }

    private fun searchSubtitles() {
        autoPending = settings.subtitlesOn
        subtitles = null
        val id = videoId
        load({ findSubtitles() }) { r -> if (id == videoId) { subtitles = r.getOrDefault(emptyList()); autoSubtitle() } }
    }

    private fun pickBest() {
        loading.show(null, "Finding a stream", "")
        load({ bestStreams() }) { r ->
            val found = r.getOrNull()
            if (r.isFailure) leave(NOTHING, "couldn't reach the stream addon")
            else if (found == null) leave(NOTHING, "no addon provides streams. Add one in Settings.")
            else if (found.isEmpty()) leave(NOTHING, "no streams")
            else { offer(found); tryNext() }
        }
    }

    private fun leave(result: Int, why: String = "") { setResult(result, Intent().putExtra("why", why)); finish() }

    /** Everything playable, likeliest to play well first, or null if no addon provides streams. Fails if none could be reached. */
    private fun bestStreams(): List<Stream>? {
        val answers = Addons.all(this).filter { it.supports("stream", item.type, videoId) }.ifEmpty { return null }.map { a -> runCatching { a.streams(item.type, videoId) } }
        if (answers.all { it.isFailure }) answers.first().getOrThrow()
        val good = playable(answers.flatMap { it.getOrDefault(emptyList()) }, Torrent.room(this), DetailActivity.HEVC_HW, DetailActivity.AV1_HW, hideUnseeded = true)
        val kept = Torrent.kept(this)
        return forChannel(good, settings.audioLanguage).sortedBy { kept == null || !it.infoHash.equals(kept, true) }
    }

    private fun offer(found: List<Stream>) {
        streams = found
        candidates = ArrayDeque(found.take(4))
        offered = candidates.size
    }

    /** The same list as on a film's page, over whatever is loading. */
    private fun pickStream() {
        val kept = Torrent.kept(this)
        picker = menu("Pick a stream", streams.sortedWith(settings.sort.order).map { s -> strip(s, kept) to {
            candidates.remove(s)
            if (auto) { if (!tuning) save(); stopPlayback() } else static("Tuning in", on!!.title)
            attempt(s, "Your pick")
            picked = true
        } })
    }

    private fun tune(ch: Channel) {
        channel = ch
        misses = 0
        joining = true
        val gen = static("Finding the signal", "")
        load({ Channels.today(this, ch) }) { r ->
            if (gen != generation) return@load
            programmes = r.getOrDefault(emptyList())
            val now = System.currentTimeMillis()
            programmes.firstOrNull { now < it.end }?.let(::air) ?: noSignal()
        }
    }

    /** Stops whatever is playing and puts the tape effect up. Late answers for an older [generation] are ignored. */
    private fun static(detail: String, title: String): Int {
        stopPlayback()
        tuning = true
        vhs.channel = "CH %02d %s".format(channel!!.number, channel!!.name.uppercase())
        vhs.title = title
        vhs.detail = detail
        vhs.note = ""
        vhs.prompt = ""
        vhs.waiting = true
        if (title.isEmpty()) vhs.picture = null
        vhs.start()
        effects.visibility = View.GONE
        view.hideController()
        return ++generation
    }

    private fun air(p: Programme) {
        picker?.dismiss()
        streams = emptyList()
        searched = false
        before = null
        on = p
        item = p.item
        videoId = p.videoId
        loading.title(p.title)
        val gen = static("Finding a stream", p.title)
        vhs.picture = null
        load({
            Addons.all(this).first { it.supports("meta", p.item.type, p.item.id) }.preview(p.item.type, p.item.id, p.videoId).still(dp(168))
        }) { r -> if (on === p && tuning) vhs.picture = r.getOrNull() }
        load({ bestStreams() }) { r ->
            if (gen != generation) return@load
            if (r.isSuccess && r.getOrNull() == null) { static("No addon provides streams. Add one in Settings.", p.title); vhs.waiting = false; return@load }
            offer(r.getOrNull().orEmpty())
            tryNext()
        }
    }

    /** The next best stream, or the next programme once they have all failed. [why] says what was wrong with the last one. */
    private fun tryNext(why: String? = null) {
        if (isFinishing) return // the failure was still queued when the player was left
        if (auto) {
            if (!tuning) save() // it broke part-way, so carry on from there
            stopPlayback()
            val s = candidates.removeFirstOrNull() ?: return leave(ALL_FAILED)
            attempt(s, if (why == null) "Up to a minute is normal" else "The last stream $why\nTrying ${offered - candidates.size} of $offered")
            return
        }
        val p = on ?: return
        val s = candidates.removeFirstOrNull()
        if (s == null) { if (++misses < 3) { rollOn(join = false); vhs.note = "Nothing would play for ${p.title}, so here's what's next" } else noSignal(); return }
        static("Tuning in", p.title)
        attempt(s, if (why == null) "" else "Switched to stream ${offered - candidates.size} of $offered: the last one $why")
    }

    /** Loads a stream with the wait screen up, in simple mode or on a channel. */
    private fun attempt(s: Stream, why: String, at: Long? = null) {
        tuning = true
        picked = false
        percents.clear()
        note = why
        vhs.note = why
        vhs.prompt = "[OK] Pick a stream yourself"
        val late = System.currentTimeMillis() - (on?.start ?: 0)
        start(s, at ?: if (auto) History.position(this, videoId) else if (joining || late > 10 * MINUTE) late.coerceAtLeast(0) else 0)
        searchSubtitles()
    }

    /** What follows, or whatever is on by now if that has been and gone (after Start over or a long pause). */
    private fun rollOn(join: Boolean) {
        val now = System.currentTimeMillis()
        val next = programmes.firstOrNull { it.start >= on!!.end && it.end > now }
        joining = join
        if (next != null) air(next) else tune(channel!!) // past the end of the day's schedule
    }

    private fun noSignal() { static("No signal. Press Back for the guide.", ""); vhs.waiting = false }

    private fun stopPlayback() {
        main.removeCallbacks(tick)
        player?.release()
        player = null
        torrent?.close(keep = !tuning)
        torrent = null
    }

    private fun startOver() {
        val p = player ?: return
        p.seekTo(0)
        if (channel == null) History.save(this, item, videoId, 0, p.duration) // or leaving in the first 10s would keep the old position
    }

    private fun findSubtitles() = bestSubtitles(
        Addons.all(this).filter { it.supports("subtitles", item.type, videoId) }
            .flatMap { a -> runCatching { a.subtitles(item.type, videoId) }.getOrDefault(emptyList()) },
        release)

    /** Off, tracks inside the video, then every language the addons offer. */
    private fun subtitleMenu() {
        autoPending = false // the user is choosing
        val p = player ?: return
        val entries = ArrayList<Pair<String, () -> Unit>>()
        entries += "Off" to { p.trackSelectionParameters = p.trackSelectionParameters.buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true).build() }
        entries += "Size and style" to { subtitleLook(settings) { view.subtitleView?.look(settings) } }
        p.currentTracks.groups.filter { it.type == C.TRACK_TYPE_TEXT && !isAddon(it) }.forEach { g ->
            val f = g.getTrackFormat(0)
            entries += "In video: ${listOfNotNull(f.language?.let(::languageName), f.label).joinToString(" ").ifEmpty { "unnamed" }}" to { select(g) }
        }
        val last = settings.subtitleLanguage
        subtitles.orEmpty().groupBy { it.lang }.toList()
            .sortedWith(compareBy({ it.first != last }, { languageName(it.first) }))
            .forEach { (lang, subs) ->
                entries += "${languageName(lang)} (${subs.size})" to {
                    menu(languageName(lang), subs.mapIndexed { i, s ->
                        s.name.ifEmpty { "Subtitle ${i + 1}" } to { settings.subtitleLanguage = lang; attach(s) }
                    })
                }
            }
        menu(if (subtitles == null) "Subtitles (still searching…)" else "Subtitles", entries)
    }

    private fun iso3(code: String?) = runCatching { Locale.forLanguageTag(code!!).isO3Language }.getOrNull()?.takeIf { it.isNotEmpty() && it != "und" }

    /** The languages inside this video, then those other streams of it seem to have. The pick carries over to the next video. */
    private fun audioMenu() {
        val p = player ?: return
        val now = stream ?: return
        val tracks = p.currentTracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO && it.isSupported }
        val inside = tracks.mapIndexed { i, g ->
            val f = g.getTrackFormat(0)
            val sound = when (f.channelCount) { 1 -> "mono"; 2 -> "stereo"; 6 -> "5.1"; 8 -> "7.1"; else -> null }
            (if (g.isSelected) "■ " else "□ ") + listOfNotNull(iso3(f.language)?.let(::languageName) ?: "Track ${i + 1}", f.label, sound).joinToString("  ·  ") to {
                iso3(f.language)?.let { settings.audioLanguage = it }
                p.trackSelectionParameters = p.trackSelectionParameters.buildUpon().setOverrideForType(TrackSelectionOverride(g.mediaTrackGroup, 0)).build()
            }
        }
        val others = otherLanguages(streams, now, tracks.mapNotNull { iso3(it.getTrackFormat(0).language) }.toSet())
            .sortedBy { (l, _) -> if (l == SEVERAL || l == UNSTATED) "~$l" else languageName(l) }
            .map { (l, s) ->
                val name = when (l) { SEVERAL -> "Several languages, not named"; UNSTATED -> "Ordinary release"; else -> languageName(l) }
                "→ " + listOfNotNull(name, "other stream", if (s.seeds >= 0) "${s.seeds} seeds" else null, if (s.size > 0) "%.1f GB".format(s.size / 1e9) else null).joinToString("  ·  ") to { switchTo(s, l) }
            }
        val back = before?.let { s -> listOf("← The stream before this one" to { switchTo(s, "") }) }.orEmpty()
        val searching = streams.isEmpty() && !searched
        val dialog = menu(if (searching) "Audio (looking for other languages…)" else if (others.isEmpty()) "Audio: no other languages found" else "Audio", inside + others + back)
        picker = dialog
        if (!searching) return
        searched = true
        val id = videoId
        load({ bestStreams() }) { r ->
            if (id != videoId) return@load
            streams = r.getOrNull().orEmpty()
            if (dialog.isShowing) { dialog.dismiss(); audioMenu() }
        }
    }

    /** The same point of the same video from another stream, for its language. */
    private fun switchTo(s: Stream, language: String) {
        val at = player?.currentPosition ?: 0
        before = stream
        wanted = language.takeIf { it in Settings.LANGUAGES || it == "hin" }
        settings.audioLanguage = wanted ?: ""
        if (channel == null && !auto) { save(); stopPlayback(); start(s, at); searchSubtitles(); return }
        if (auto) { if (!tuning) save(); stopPlayback() } else static("Changing language", on!!.title)
        attempt(s, "Changing language", at)
        picked = true
    }

    private fun speedMenu() {
        val p = player ?: return
        menu("Speed", listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f).map { s -> (if (p.playbackParameters.speed == s) "■ " else "□ ") + "${s}x" to { p.setPlaybackSpeed(s) } })
    }

    /** The player only takes subtitle files along with the video, so reload in place. The video data is already on disk. */
    private fun attach(s: Subtitle) {
        val p = player ?: return
        selectAddonTrack = true
        val sub = MediaItem.SubtitleConfiguration.Builder(Uri.parse(s.url)).setMimeType(MimeTypes.APPLICATION_SUBRIP).setId(ADDON_SUB).build()
        p.setMediaItem(p.currentMediaItem!!.buildUpon().setSubtitleConfigurations(listOf(sub)).build(), p.currentPosition)
        p.prepare()
    }

    /** Once both the video's own tracks and the addon list are known: prefer a track inside the video. */
    private fun autoSubtitle() {
        val p = player ?: return
        if (!autoPending || p.currentTracks.isEmpty || subtitles == null) return
        autoPending = false
        val lang = settings.subtitleLanguage
        val inside = p.currentTracks.groups.firstOrNull { it.type == C.TRACK_TYPE_TEXT && it.isSupported && iso3(it.getTrackFormat(0).language) == lang }
        if (inside != null) select(inside) else subtitles!!.firstOrNull { it.lang == lang }?.let(::attach)
    }

    private fun isAddon(g: Tracks.Group) = g.getTrackFormat(0).id?.endsWith(ADDON_SUB) == true

    private fun select(g: Tracks.Group) {
        val p = player ?: return
        p.trackSelectionParameters = p.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .setOverrideForType(TrackSelectionOverride(g.mediaTrackGroup, 0)).build()
    }

    private fun start(s: Stream, position: Long) {
        release = s.label
        stream = s
        error = null
        val http = DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(true)
        val hash = s.infoHash
        val url = s.url
        val video: DataSource.Factory
        if (url == null) {
            val t = Torrent(hash!!, s.fileIdx, s.trackers, File(filesDir, "torrent"), position > 0)
            torrent = t
            video = TorrentDataSource.Factory(t)
        } else {
            http.setDefaultRequestProperties(s.headers)
            video = http
        }
        // Subtitle files are always http, even when the video is a torrent.
        val source = DataSource.Factory { SchemeDataSource(video.createDataSource(), DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(true).createDataSource()) }
        val media = MediaItem.fromUri(url ?: "torrent://$hash")
        val buffers = DefaultLoadControl.Builder()
            .setBufferDurationsMs(15_000, 50_000, BUFFER_MS, BUFFER_MS)
            .setTargetBufferBytes(32 * 1024 * 1024)
            .setPrioritizeTimeOverSizeThresholds(false)
            .build()
        val p = ExoPlayer.Builder(this)
            // ON = hardware first; ffmpeg only for audio the chip can't decode.
            .setRenderersFactory(DefaultRenderersFactory(this).setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON))
            .setMediaSourceFactory(DefaultMediaSourceFactory(source))
            .setLoadControl(buffers)
            .setSeekForwardIncrementMs(30_000)
            .setSeekBackIncrementMs(10_000)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(), true)
            .build()
        if (settings.audioLanguage.isNotEmpty()) p.trackSelectionParameters = p.trackSelectionParameters.buildUpon().setPreferredAudioLanguage(settings.audioLanguage).build()
        player = p
        view.player = p
        p.addListener(object : Player.Listener {
            override fun onPlayerError(e: PlaybackException) {
                if (channel != null || auto) { Log.w(TAG, "stream failed", e); main.post { tryNext("wouldn't play") }; return }
                error = "Can't play: ${e.cause?.message ?: e.message}"
                Log.e(TAG, "playback failed", e)
            }
            override fun onTracksChanged(tracks: Tracks) {
                val g = tracks.groups.firstOrNull(::isAddon)
                if (selectAddonTrack && g != null) { selectAddonTrack = false; select(g) }
                autoSubtitle()
                val spoken = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }.map { iso3(it.getTrackFormat(0).language) }
                wanted?.takeIf { spoken.isNotEmpty() }?.let { l ->
                    wanted = null
                    if (l !in spoken && null !in spoken) settings.audioLanguage = ""
                    if (l !in spoken) Toast.makeText(this@PlayerActivity, if (null in spoken) "This stream doesn't say which languages it has" else "No ${languageName(l)} in this stream after all", Toast.LENGTH_LONG).show()
                }
            }
            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_BUFFERING) { waitStarted = System.currentTimeMillis(); waitBytes = torrent?.downloaded() ?: 0; percent = 0 }
                if (state == Player.STATE_READY) Log.i(TAG, "ready after ${System.currentTimeMillis() - waitStarted}ms")
                if (state == Player.STATE_READY && tuning) { tuning = false; misses = 0; vhs.clear(); if (channel != null) effects.start() }
                if (state == Player.STATE_ENDED) { if (channel == null) finish() else main.post { rollOn(join = false) } }
            }
        })
        p.setMediaItem(media, position)
        p.playWhenReady = true
        p.prepare()
        main.removeCallbacks(tick)
        tick.run()
    }

    private var waitStarted = 0L
    private var waitBytes = 0L
    private var percent = 0
    private val tick = object : Runnable {
        override fun run() {
            val p = player ?: return
            val net = torrent?.status() ?: ""
            val buffering = p.playbackState == Player.STATE_BUFFERING
            // Playback starts once BUFFER_MS is loaded.
            val now = torrent?.percent(waitBytes, p.totalBufferedDuration, BUFFER_MS) ?: (p.totalBufferedDuration * 100 / BUFFER_MS).coerceAtMost(99).toInt()
            if (buffering) percent = maxOf(percent, now) // never runs backwards
            percents.addLast(percent)
            if (percents.size > 16) percents.removeFirst()
            val t = torrent
            val ready = t == null || t.hasInfo
            val left = if (ready) secondsLeft(percents) else null
            val eta = if (left == null || left > 180) "" else ", about ${left.coerceAtLeast(1)}s left"
            if (tuning && buffering && !picked) giveUp(((System.currentTimeMillis() - waitStarted) / 1000).toInt(), ready, t?.peers() ?: 0, left, t?.rate() ?: Long.MAX_VALUE, candidates.isEmpty())
                ?.let { Log.i(TAG, "giving up at $percent%, $left s left: $it"); tryNext(it); return }
            if (tuning) vhs.detail = "[%s] %d%%%s  %s  %s".format("#".repeat(percent / 5).padEnd(20, '.'), percent, eta, t?.step() ?: "Buffering", net)
            val failed = error
            if (failed != null) loading.show(null, "Stopped", failed, failed = true)
            else if (buffering && (!tuning || auto)) loading.show(percent, (t?.step() ?: "Buffering") + eta,
                if (auto && tuning) "$note\n\n[OK] Pick a stream yourself" else net)
            else loading.hide()
            if (ticks++ % 10 == 0) {
                val v = p.videoDecoderCounters
                Log.i(TAG, "pos=${p.currentPosition / 1000}s buffered=${p.totalBufferedDuration / 1000}s buffering=$buffering " +
                    "rendered=${v?.renderedOutputBufferCount} dropped=${v?.droppedBufferCount} " +
                    "video=${p.videoFormat?.let { "${it.sampleMimeType} ${it.width}x${it.height}" }} audio=${p.audioFormat?.sampleMimeType} $net")
            }
            if (ticks % 30 == 0) save()
            fillBanner()
            main.postDelayed(this, 1000)
        }
    }

    private fun save() {
        val p = player ?: return
        if (channel == null && !tuning && p.currentPosition > 10_000) History.save(this, item, videoId, p.currentPosition, p.duration)
    }

    private var scrubKey = 0
    private var scrubTime = 0L
    private var scrubSteps = 0

    /** Any remote key brings up the controls; the rest is PlayerView's own D-pad handling. */
    override fun dispatchKeyEvent(e: KeyEvent): Boolean {
        if (e.keyCode == KeyEvent.KEYCODE_BACK && view.isControllerFullyVisible) {
            if (e.action == KeyEvent.ACTION_UP) view.hideController()
            return true
        }
        if (tuning && streams.isNotEmpty() && (e.keyCode == KeyEvent.KEYCODE_DPAD_CENTER || e.keyCode == KeyEvent.KEYCODE_ENTER)) {
            if (e.action == KeyEvent.ACTION_UP) pickStream()
            return true
        }
        if (tuning && !auto && e.keyCode != KeyEvent.KEYCODE_BACK) return super.dispatchKeyEvent(e) // nothing to control yet
        if (e.keyCode == KeyEvent.KEYCODE_DPAD_LEFT || e.keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
            val bar = view.findViewById<DefaultTimeBar>(UiR.id.exo_progress)
            if (bar.isFocused && e.action == KeyEvent.ACTION_DOWN) {
                if (e.repeatCount > 0 && e.eventTime - scrubTime < 140) return true // slow down key repeat
                if (e.keyCode != scrubKey || e.eventTime - scrubTime > 800) scrubSteps = 0
                scrubKey = e.keyCode
                scrubTime = e.eventTime
                bar.setKeyTimeIncrement(scrubStep(scrubSteps++))
            }
        }
        return view.dispatchKeyEvent(e) || super.dispatchKeyEvent(e)
    }

    // Before the page underneath comes back, so it can show the new resume point.
    override fun onPause() { super.onPause(); save() }

    // Leaving the player for any reason ends it: nothing may keep running in the background.
    override fun onStop() {
        super.onStop()
        save()
        generation++
        picker?.dismiss()
        stopPlayback()
        finish()
    }

    companion object {
        /** Results in simple mode: nothing to try, with a "why", or everything tried failed. */
        const val NOTHING = RESULT_FIRST_USER
        const val ALL_FAILED = RESULT_FIRST_USER + 1
        private const val TAG = "Kino"
        private const val BUFFER_MS = 4_000
        private const val ADDON_SUB = "addon-subtitle"
    }
}

/** Fine at first, coarser the longer a run of presses (or a hold) in one direction goes on. */
fun scrubStep(presses: Int) = when {
    presses < 4 -> 5_000L
    presses < 10 -> 15_000L
    presses < 20 -> 30_000L
    presses < 35 -> 60_000L
    else -> 120_000L
}
