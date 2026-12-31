package app.kino

import android.app.Activity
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

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        item = intent.item()
        videoId = intent.getStringExtra("videoId")!!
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
        }
        status = text(13f, "Starting", dim = true).mono().apply { gravity = Gravity.CENTER }
        spinner = ProgressBar(this)
        loading = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(32), dp(16), dp(32), dp(16))
            setBackgroundResource(R.drawable.menu)
            addView(spinner, LinearLayout.LayoutParams(dp(48), dp(48)))
            addView(text(18f, item.name).caps().apply { gravity = Gravity.CENTER; setPadding(0, dp(8), 0, dp(4)) })
            addView(status)
        }
        setContentView(FrameLayout(this).apply {
            addView(view)
            // Above centre, so it never covers the play button.
            addView(loading, FrameLayout.LayoutParams(dp(400), WRAP_CONTENT, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply { topMargin = dp(56) })
        })
        autoPending = settings.subtitlesOn
        start()
        load({ findSubtitles() }) { r -> subtitles = r.getOrDefault(emptyList()); autoSubtitle() }
    }

    private fun startOver() {
        val p = player ?: return
        p.seekTo(0)
        History.save(this, item, videoId, 0, p.duration) // or leaving in the first 10s would keep the old position
    }

    private fun findSubtitles() = bestSubtitles(
        Addons.all(this).filter { it.supports("subtitles", item.type, videoId) }
            .flatMap { a -> runCatching { a.subtitles(item.type, videoId) }.getOrDefault(emptyList()) },
        intent.getStringExtra("release")!!)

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

    private fun start() {
        val http = DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(true)
        val hash = intent.getStringExtra("infoHash")
        val url = intent.getStringExtra("url")
        val video: DataSource.Factory
        if (url == null) {
            val t = Torrent(hash!!, intent.getIntExtra("fileIdx", -1), intent.getStringArrayExtra("trackers")!!.toList(), File(filesDir, "torrent"))
            torrent = t
            video = TorrentDataSource.Factory(t)
        } else {
            val keys = intent.getStringArrayExtra("headerKeys")!!
            http.setDefaultRequestProperties(keys.zip(intent.getStringArrayExtra("headerValues")!!).toMap())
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
                error = "Can't play: ${e.cause?.message ?: e.message}"
                Log.e(TAG, "playback failed", e)
            }
            override fun onTracksChanged(tracks: Tracks) {
                val g = tracks.groups.firstOrNull(::isAddon)
                if (selectAddonTrack && g != null) { selectAddonTrack = false; select(g) }
                autoSubtitle()
            }
            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_BUFFERING) waitStarted = System.currentTimeMillis()
                if (state == Player.STATE_READY) Log.i(TAG, "ready after ${System.currentTimeMillis() - waitStarted}ms")
                if (state == Player.STATE_ENDED) finish()
            }
        })
        p.setMediaItem(media, History.position(this, videoId))
        p.playWhenReady = true
        p.prepare()
        tick.run()
    }

    private var waitStarted = 0L
    private val tick = object : Runnable {
        override fun run() {
            val p = player ?: return
            val net = torrent?.status() ?: ""
            val buffering = p.playbackState == Player.STATE_BUFFERING
            loading.visibility = if (error != null || buffering) View.VISIBLE else View.GONE
            spinner.visibility = if (error == null) View.VISIBLE else View.GONE
            // Playback starts once BUFFER_MS is loaded.
            val percent = (p.totalBufferedDuration * 100 / BUFFER_MS).coerceAtMost(99)
            status.text = error ?: ((torrent?.step() ?: "Buffering") + (if (percent > 0) " $percent%" else "…") + "\n" + net)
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
        if (p.currentPosition > 10_000) History.save(this, item, videoId, p.currentPosition, p.duration)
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

    // Leaving the player for any reason ends it: nothing may keep running in the background.
    override fun onStop() {
        super.onStop()
        main.removeCallbacks(tick)
        save()
        player?.release()
        player = null
        torrent?.let { t -> Thread { t.close() }.start() }
        torrent = null
        finish()
    }

    private companion object { const val TAG = "Kino"; const val BUFFER_MS = 4_000; const val ADDON_SUB = "addon-subtitle" }
}

/** Fine at first, coarser the longer a run of presses (or a hold) in one direction goes on. */
fun scrubStep(presses: Int) = when {
    presses < 4 -> 5_000L
    presses < 10 -> 15_000L
    presses < 20 -> 30_000L
    presses < 35 -> 60_000L
    else -> 120_000L
}
