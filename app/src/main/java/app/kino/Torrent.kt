package app.kino

import android.net.Uri
import android.util.Log
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import org.libtorrent4j.Priority
import org.libtorrent4j.SessionManager
import org.libtorrent4j.SessionParams
import org.libtorrent4j.SettingsPack
import org.libtorrent4j.Sha1Hash
import org.libtorrent4j.TorrentFlags
import org.libtorrent4j.TorrentHandle
import org.libtorrent4j.TorrentInfo
import org.libtorrent4j.swig.settings_pack
import java.io.File
import java.io.IOException
import java.io.InterruptedIOException
import java.io.RandomAccessFile
import java.net.URLEncoder

/** One torrent, one file, alive only while the player is open. */
class Torrent(private val hash: String, private val fileIdx: Int, private val trackers: List<String>, private val root: File) {
    // Own folder: the previous torrent may still be shutting down and deleting its files.
    private val dir = File(root, System.nanoTime().toString())
    private val session = SessionManager(false)
    @Volatile private var handle: TorrentHandle? = null
    @Volatile private var closed = false
    private var file: File? = null
    private var index = 0
    private var fileOffset = 0L
    private var pieceLength = 0
    private var lastPiece = 0
    private var numPieces = 0
    private var cursor = 0
    var size = 0L; private set

    /** Blocks until metadata arrives. Called on the player's loader thread. */
    @Synchronized fun prepare() {
        if (closed) throw IOException("Closed")
        if (file != null) return
        if (!session.isRunning) {
            root.deleteRecursively() // leftovers from a crash
            dir.mkdirs()
            val s = SettingsPack()
                .connectionsLimit(40)
                .activeDownloads(1)
                .uploadRateLimit(100_000)
                .maxQueuedDiskBytes(4 * 1024 * 1024)
                .setInteger(settings_pack.int_types.aio_threads.swigValue(), 2)
                .setInteger(settings_pack.int_types.hashing_threads.swigValue(), 1)
                // Dead peers hold a connection slot until they time out (default 15s).
                .setInteger(settings_pack.int_types.peer_connect_timeout.swigValue(), 4)
                // One slow peer can hold up the piece being waited for: queue less on each, give up on it sooner (defaults 3s and 20s).
                .setInteger(settings_pack.int_types.request_queue_time.swigValue(), 1)
                .setInteger(settings_pack.int_types.piece_timeout.swigValue(), 3)
                .setInteger(settings_pack.int_types.torrent_connect_boost.swigValue(), 40)
                // Default is one tracker at a time, which makes startup very slow.
                .setBoolean(settings_pack.bool_types.announce_to_all_tiers.swigValue(), true)
                .setBoolean(settings_pack.bool_types.announce_to_all_trackers.swigValue(), true)
                .setBoolean(settings_pack.bool_types.enable_upnp.swigValue(), false)
                .setBoolean(settings_pack.bool_types.enable_natpmp.swigValue(), false)
                .setBoolean(settings_pack.bool_types.enable_lsd.swigValue(), false)
            session.start(SessionParams(s))
            val magnet = "magnet:?xt=urn:btih:$hash" +
                (trackers + TRACKERS).distinct().joinToString("") { "&tr=" + URLEncoder.encode(it, "UTF-8") }
            session.download(magnet, dir, TorrentFlags.SEQUENTIAL_DOWNLOAD)
        }
        val started = System.currentTimeMillis()
        val deadline = started + 90_000
        var info: TorrentInfo? = null
        while (info == null) {
            if (closed) throw IOException("Closed")
            if (System.currentTimeMillis() > deadline) throw IOException("No peers found for this torrent")
            val h = handle ?: session.find(Sha1Hash.parseHex(hash))?.also { handle = it }
            info = h?.takeIf { it.isValid }?.torrentFile()
            if (info == null) pause()
        }
        select(info)
        Log.i("Kino", "metadata after ${System.currentTimeMillis() - started}ms, piece=${pieceLength / 1024}KB size=${size / 1_000_000}MB")
    }

    private fun select(info: TorrentInfo) {
        val files = info.files()
        val count = info.numFiles()
        index = if (fileIdx in 0 until count) fileIdx else (0 until count).maxBy { files.fileSize(it) }
        size = files.fileSize(index)
        if (size > dir.usableSpace - 200_000_000L) throw IOException("Not enough storage: needs ${size / 1_000_000} MB")
        fileOffset = files.fileOffset(index)
        pieceLength = info.pieceLength()
        lastPiece = pieceAt(size - 1)
        numPieces = info.numPieces()
        seek(0)
        file = File(dir, files.filePath(index))
    }

    private fun pieceAt(pos: Long) = ((fileOffset + pos) / pieceLength).toInt()

    fun open(): RandomAccessFile {
        while (!file!!.exists()) { if (closed) throw IOException("Closed"); pause() }
        return RandomAccessFile(file, "r")
    }

    /**
     * Requests only a window of pieces from [pos], nearest first. libtorrent's own sequential mode
     * still picked random pieces, which starved playback.
     */
    fun seek(pos: Long) {
        val h = handle!!
        val first = pieceAt(pos)
        cursor = first
        h.clearPieceDeadlines()
        h.prioritizePieces(Array(numPieces) { if (it in first..lastPiece) priority(it - first) else Priority.IGNORE })
        val urgent = (NOW / pieceLength).coerceAtLeast(1)
        for (i in 0 until urgent) if (first + i <= lastPiece) h.setPieceDeadline(first + i, i * 250)
    }

    /** Waits for the piece holding [pos]; returns how many bytes from there are safe to read. */
    fun await(pos: Long): Long {
        val p = pieceAt(pos)
        val h = handle!!
        while (cursor < p) { // slide the window: one piece moves up at each tier edge
            cursor++
            for (edge in intArrayOf(NOW, NEAR, MID, WINDOW)) {
                val i = cursor + edge / pieceLength
                if (i <= lastPiece) h.piecePriority(i, priority(i - cursor))
            }
        }
        if (!h.havePiece(p)) {
            h.setPieceDeadline(p, 0)
            if (p < lastPiece) h.setPieceDeadline(p + 1, 250)
            val started = System.currentTimeMillis()
            while (!h.havePiece(p)) { if (closed) throw IOException("Closed"); pause() }
            val ms = System.currentTimeMillis() - started
            if (ms > 300) Log.i("Kino", "waited ${ms}ms for piece $p/$lastPiece")
        }
        return (p + 1L) * pieceLength - fileOffset - pos
    }

    private fun priority(ahead: Int) = when {
        ahead <= NOW / pieceLength -> Priority.TOP_PRIORITY
        ahead <= NEAR / pieceLength -> Priority.SIX
        ahead <= MID / pieceLength -> Priority.DEFAULT
        ahead <= WINDOW / pieceLength -> Priority.LOW
        else -> Priority.IGNORE
    }

    private fun pause() = try { Thread.sleep(50) } catch (e: InterruptedException) { throw InterruptedIOException() }

    fun status(): String {
        val s = handle?.takeIf { !closed && it.isValid }?.status() ?: return ""
        return "${s.numPeers()} peers  ·  %.1f MB/s".format(s.downloadRate() / 1e6)
    }

    fun downloaded() = handle?.takeIf { !closed && it.isValid }?.status()?.totalPayloadDownload() ?: 0L

    /** How far a wait has got; [since] is what [downloaded] said when it began. */
    fun percent(since: Long, bufferedMs: Long, neededMs: Int) =
        startPercent(file != null, handle?.takeIf { !closed && it.isValid }?.status()?.numPeers() ?: 0, downloaded() - since, bufferedMs, neededMs)

    fun step() = when {
        file != null -> "Buffering"
        (handle?.takeIf { !closed && it.isValid }?.status()?.numPeers() ?: 0) == 0 -> "Finding peers"
        else -> "Getting file info"
    }

    /** Stopping can take seconds, so call off the main thread. */
    fun close() {
        closed = true
        synchronized(this) {
            session.stop()
            dir.deleteRecursively()
        }
    }

    private companion object {
        // Small on purpose: peers split over everything in the top tier, so a big one delays the first piece.
        const val NOW = 1024 * 1024
        const val NEAR = 8 * 1024 * 1024
        const val MID = 24 * 1024 * 1024
        const val WINDOW = 64 * 1024 * 1024
        // Fallbacks for addons that send only a hash.
        val TRACKERS = listOf(
            "udp://tracker.opentrackr.org:1337/announce",
            "udp://open.demonii.com:1337/announce",
            "udp://open.stealth.si:80/announce",
            "udp://exodus.desync.com:6969/announce",
        )
    }
}

/** Finding peers is the first 10%, fetching data up to 70% (a film needs about 8MB before it can play), buffered video the rest. */
fun startPercent(hasInfo: Boolean, peers: Int, bytes: Long, bufferedMs: Long, neededMs: Int): Int = when {
    !hasInfo -> (peers * 2).coerceAtMost(10)
    bufferedMs <= 0 -> 10 + (bytes.coerceIn(0, 8_000_000) * 60 / 8_000_000).toInt()
    else -> 70 + (bufferedMs * 30 / neededMs).coerceAtMost(29).toInt()
}

/** Feeds the player straight from the partly downloaded file, with no local HTTP server. */
@UnstableApi
class TorrentDataSource(private val torrent: Torrent) : BaseDataSource(true) {
    private var file: RandomAccessFile? = null
    private var uri: Uri? = null
    private var pos = 0L
    private var left = 0L
    private var ready = 0L
    private var opened = false

    override fun open(spec: DataSpec): Long {
        uri = spec.uri
        transferInitializing(spec)
        torrent.prepare()
        pos = spec.position
        left = if (spec.length == C.LENGTH_UNSET.toLong()) torrent.size - pos else spec.length
        ready = 0
        Log.i("Kino", "open at ${pos * 100 / torrent.size}% ($pos)")
        torrent.seek(pos)
        file = torrent.open().apply { seek(pos) }
        opened = true
        transferStarted(spec)
        return left
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (left == 0L) return C.RESULT_END_OF_INPUT
        if (ready == 0L) ready = torrent.await(pos)
        val n = file!!.read(buffer, offset, minOf(length.toLong(), left, ready).toInt())
        if (n < 0) throw IOException("Torrent file is shorter than expected")
        pos += n; left -= n; ready -= n
        bytesTransferred(n)
        return n
    }

    override fun getUri() = uri

    override fun close() {
        uri = null
        file?.close()
        file = null
        if (opened) { opened = false; transferEnded() }
    }

    class Factory(private val torrent: Torrent) : DataSource.Factory {
        override fun createDataSource() = TorrentDataSource(torrent)
    }
}

/** Sends torrent:// to the torrent and everything else to http. */
@UnstableApi
class SchemeDataSource(private val video: DataSource, private val http: DataSource) : DataSource {
    private var current = video

    override fun open(spec: DataSpec): Long {
        current = if (spec.uri.scheme == "torrent" || video !is TorrentDataSource) video else http
        return current.open(spec)
    }
    override fun addTransferListener(l: androidx.media3.datasource.TransferListener) { video.addTransferListener(l); http.addTransferListener(l) }
    override fun read(b: ByteArray, o: Int, n: Int) = current.read(b, o, n)
    override fun getUri() = current.uri
    override fun close() = current.close()
}
