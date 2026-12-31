package app.kino

import android.app.Activity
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
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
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
import androidx.media3.ui.R as UiR
import java.io.File
import java.util.Locale

@OptIn(UnstableApi::class)
class PlayerActivity : Activity() {
    private lateinit var view: PlayerView
    private lateinit var status: TextView
    private lateinit var loading: LinearLayout
    private lateinit var spinner: ProgressBar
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
    private lateinit var heading: TextView

    // Simple mode: Kino picks the stream, using the same candidates and fallback as channels.
    private var auto = false
    private var note = ""

    // Channel mode only, apart from candidates, offered, tuning, generation and giveUp.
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
    private val giveUp = Runnable { tryNext("was too slow") }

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
            // The stock focus highlight is nearly invisible.
            findViewById<View>(UiR.id.exo_settings).setBackgroundResource(R.drawable.focus)
            // The stock CC button can't list subtitles that aren't loaded yet.
            findViewById<DefaultTimeBar>(UiR.id.exo_progress).apply {
                setPlayedColor(getColor(R.color.accent))
                setScrubberColor(getColor(R.color.fore))
                setBufferedColor(getColor(R.color.sage))
                setUnplayedColor(getColor(R.color.line_strong))
            }
            val bar = findViewById<ViewGroup>(UiR.id.exo_basic_controls)
            bar.addView(button("← Back") { finish() }, 0)
            bar.addView(button("Start over") { startOver() }, 1)
            bar.addView(button("CC") { subtitleMenu() }, 2)
            if (channel != null) {
                fun label() = if (settings.effects.isEmpty()) "Effects off" else "Effects on"
                lateinit var toggle: TextView
                toggle = button(label()) { settings.toggleEffects(); effects.on = settings.effects; toggle.text = label() }
                bar.addView(toggle, 3)
            }
        }
        status = text(13f, "Starting", dim = true).mono().apply { gravity = Gravity.CENTER }
        spinner = ProgressBar(this)
        loading = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(32), dp(16), dp(32), dp(16))
            setBackgroundResource(R.drawable.menu)
            addView(spinner, LinearLayout.LayoutParams(dp(48), dp(48)))
            heading = text(18f).caps().apply { gravity = Gravity.CENTER; setPadding(0, dp(8), 0, dp(4)) }
            addView(heading)
            addView(status)
        }
        effects = EffectsView(this, settings.effects)
        view.overlayFrameLayout!!.addView(effects) // over the picture, under the controls
        setContentView(FrameLayout(this).apply {
            addView(view)
            // Above centre, so it never covers the play button.
            addView(loading, FrameLayout.LayoutParams(dp(400), WRAP_CONTENT, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply { topMargin = dp(56) })
            vhs = VhsView(context).apply { visibility = View.GONE }
            addView(vhs)
        })
        val ch = channel
        if (ch != null) { tune(ch); return }
        auto = intent.getBooleanExtra("auto", false)
        if (auto) { heading.text = intent.getStringExtra("label"); pickBest(); return }
        heading.text = item.name
        val keys = intent.getStringArrayExtra("headerKeys")!!
        start(Stream(intent.getStringExtra("release")!!, intent.getStringExtra("url"), intent.getStringExtra("infoHash"), intent.getIntExtra("fileIdx", -1),
            intent.getStringArrayExtra("trackers")!!.toList(), keys.zip(intent.getStringArrayExtra("headerValues")!!).toMap(), 0, -1), History.position(this, videoId))
        searchSubtitles()
    }

    private fun searchSubtitles() {
        autoPending = settings.subtitlesOn
        subtitles = null
        val id = videoId
        load({ findSubtitles() }) { r -> if (id == videoId) { subtitles = r.getOrDefault(emptyList()); autoSubtitle() } }
    }

    private fun pickBest() {
        status.text = "Finding a stream"
        load({ bestStreams() }) { r ->
            val found = r.getOrNull()
            if (r.isFailure) leave(NOTHING, "couldn't reach the stream addon")
            else if (found == null) leave(NOTHING, "no addon provides streams. Add one in Settings.")
            else if (found.isEmpty()) leave(NOTHING, "no streams")
            else { candidates = ArrayDeque(found); offered = found.size; tryNext() }
        }
    }

    private fun leave(result: Int, why: String = "") { setResult(result, Intent().putExtra("why", why)); finish() }

    /** The few most likely to play well, best first, or null if no addon provides streams. Fails if none could be reached. */
    private fun bestStreams(): List<Stream>? {
        val answers = Addons.all(this).filter { it.supports("stream", item.type, videoId) }.ifEmpty { return null }.map { a -> runCatching { a.streams(item.type, videoId) } }
        if (answers.all { it.isFailure }) answers.first().getOrThrow()
        val good = playable(answers.flatMap { it.getOrDefault(emptyList()) }, filesDir.usableSpace - 500_000_000L, DetailActivity.HEVC_HW, DetailActivity.AV1_HW, hideUnseeded = true)
        return forChannel(good).take(4)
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
        vhs.waiting = true
        if (title.isEmpty()) vhs.picture = null
        vhs.start()
        effects.visibility = View.GONE
        view.hideController()
        return ++generation
    }

    private fun air(p: Programme) {
        on = p
        item = p.item
        videoId = p.videoId
        heading.text = p.title
        val gen = static("Finding a stream", p.title)
        vhs.picture = null
        load({
            Addons.all(this).first { it.supports("meta", p.item.type, p.item.id) }.preview(p.item.type, p.item.id, p.videoId).still(dp(168))
        }) { r -> if (on === p && tuning) vhs.picture = r.getOrNull() }
        load({ bestStreams() }) { r ->
            if (gen != generation) return@load
            if (r.isSuccess && r.getOrNull() == null) { static("No addon provides streams. Add one in Settings.", p.title); vhs.waiting = false; return@load }
            candidates = ArrayDeque(r.getOrNull().orEmpty())
            offered = candidates.size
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
            tuning = true
            note = if (why == null) "Up to a minute is normal" else "The last stream $why\nTrying ${offered - candidates.size} of $offered"
            start(s, History.position(this, videoId))
            main.postDelayed(giveUp, 40_000)
            searchSubtitles()
            return
        }
        val p = on ?: return
        val s = candidates.removeFirstOrNull()
        if (s == null) { if (++misses < 3) { rollOn(join = false); vhs.note = "Nothing would play for ${p.title}, so here's what's next" } else noSignal(); return }
        static("Tuning in", p.title)
        vhs.note = if (why == null) "" else "Switched to stream ${offered - candidates.size} of $offered: the last one $why"
        val late = System.currentTimeMillis() - p.start
        start(s, if (joining || late > 10 * MINUTE) late.coerceAtLeast(0) else 0)
        main.postDelayed(giveUp, 40_000)
        searchSubtitles()
    }

    /** What follows, or whatever is on by now if that has been and gone (after Start over or a long pause). */
    private fun rollOn(join: Boolean) {
        val now = System.currentTimeMillis()
        val next = programmes.firstOrNull { it.start >= on!!.end && it.end > now }
        joining = join
        if (next != null) air(next) else tune(channel!!) // past the end of the day's schedule
    }

    private fun noSignal() { static("No signal. Up or Down to change channel.", ""); vhs.waiting = false }

    private fun stopPlayback() {
        main.removeCallbacks(tick)
        main.removeCallbacks(giveUp)
        player?.release()
        player = null
        torrent?.let { t -> Thread { t.close() }.start() }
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
        fun iso3(code: String?) = runCatching { Locale.forLanguageTag(code!!).isO3Language }.getOrNull()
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
        error = null
        val http = DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(true)
        val hash = s.infoHash
        val url = s.url
        val video: DataSource.Factory
        if (url == null) {
            val t = Torrent(hash!!, s.fileIdx, s.trackers, File(filesDir, "torrent"))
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
            }
            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_BUFFERING) { waitStarted = System.currentTimeMillis(); waitBytes = torrent?.downloaded() ?: 0; percent = 0 }
                if (state == Player.STATE_READY) Log.i(TAG, "ready after ${System.currentTimeMillis() - waitStarted}ms")
                if (state == Player.STATE_READY && tuning) { tuning = false; misses = 0; main.removeCallbacks(giveUp); vhs.clear(); if (channel != null) effects.start() }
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
            loading.visibility = if (error != null || buffering && (!tuning || auto)) View.VISIBLE else View.GONE
            spinner.visibility = if (error == null) View.VISIBLE else View.GONE
            // Playback starts once BUFFER_MS is loaded.
            val now = torrent?.percent(waitBytes, p.totalBufferedDuration, BUFFER_MS) ?: (p.totalBufferedDuration * 100 / BUFFER_MS).coerceAtMost(99).toInt()
            if (buffering) percent = maxOf(percent, now) // never runs backwards
            if (tuning) vhs.detail = "[%s] %d%%  %s  %s".format("#".repeat(percent / 5).padEnd(20, '.'), percent, torrent?.step() ?: "Buffering", net)
            status.text = if (auto) "Loading $percent%" + (if (tuning) "\n$note" else "") else error ?: ((torrent?.step() ?: "Buffering") + " $percent%" + "\n" + net)
            if (ticks++ % 10 == 0) {
                val v = p.videoDecoderCounters
                Log.i(TAG, "pos=${p.currentPosition / 1000}s buffered=${p.totalBufferedDuration / 1000}s buffering=$buffering " +
                    "rendered=${v?.renderedOutputBufferCount} dropped=${v?.droppedBufferCount} " +
                    "video=${p.videoFormat?.let { "${it.sampleMimeType} ${it.width}x${it.height}" }} audio=${p.audioFormat?.sampleMimeType} $net")
            }
            if (ticks % 30 == 0) save()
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
        val step = when (e.keyCode) { KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_CHANNEL_UP -> 1; KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_CHANNEL_DOWN -> -1; else -> 0 }
        val ch = channel
        if (ch != null && step != 0 && !view.isControllerFullyVisible) {
            if (e.action == KeyEvent.ACTION_DOWN && e.repeatCount == 0) {
                val all = Channels.ALL.filter { it.type == ch.type }
                tune(all[Math.floorMod(all.indexOf(ch) + step, all.size)])
            }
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
