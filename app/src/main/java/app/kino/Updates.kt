package app.kino

import android.app.Activity
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInstaller
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import org.json.JSONObject
import java.net.URL

class Update(val version: String, val url: String)

/** Updates from this project's GitHub releases. Android only accepts an APK signed with the same key. */
object Updates {
    private const val LATEST = "https://api.github.com/repos/paperschool/kino/releases/latest"
    private const val ACTION = "app.kino.INSTALL_STATUS"

    /** The latest release if it is newer than this app. Call off the main thread. */
    fun check(): Update? {
        val release = JSONObject(httpGet(LATEST))
        val version = release.getString("tag_name").removePrefix("v")
        val apk = release.getJSONArray("assets").objects().firstOrNull { it.getString("name").endsWith(".apk") } ?: return null
        return if (isNewer(version, BuildConfig.VERSION_NAME)) Update(version, apk.getString("browser_download_url")) else null
    }

    /** Streams the APK into an install session; Android then asks the user to confirm. Call off the main thread. */
    fun install(a: Activity, u: Update, onFailure: (String) -> Unit) {
        val installer = a.packageManager.packageInstaller
        val id = installer.createSession(PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL))
        installer.openSession(id).use { session ->
            try {
                val c = URL(u.url).openConnection().apply { connectTimeout = 10_000; readTimeout = 20_000 }
                c.getInputStream().use { from -> session.openWrite("kino.apk", 0, c.contentLengthLong).use { to -> from.copyTo(to); session.fsync(to) } }
            } catch (e: Exception) {
                session.abandon()
                throw e
            }
            val app = a.applicationContext
            ContextCompat.registerReceiver(app, object : BroadcastReceiver() {
                override fun onReceive(c: Context, i: Intent) {
                    if (i.getIntExtra(PackageInstaller.EXTRA_STATUS, -1) == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                        a.startActivity(IntentCompat.getParcelableExtra(i, Intent.EXTRA_INTENT, Intent::class.java))
                    } else { // success never gets here: the app is replaced
                        app.unregisterReceiver(this)
                        onFailure(i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "cancelled")
                    }
                }
            }, IntentFilter(ACTION), ContextCompat.RECEIVER_NOT_EXPORTED)
            // Mutable: the installer adds the status to it.
            session.commit(PendingIntent.getBroadcast(app, id, Intent(ACTION).setPackage(app.packageName),
                PendingIntent.FLAG_UPDATE_CURRENT or (if (android.os.Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)).intentSender)
        }
    }
}

fun isNewer(version: String, than: String): Boolean {
    fun parts(v: String) = v.split(".").map { it.toIntOrNull() ?: 0 }
    val a = parts(version)
    val b = parts(than)
    for (i in 0 until maxOf(a.size, b.size)) {
        val d = a.getOrElse(i) { 0 } - b.getOrElse(i) { 0 }
        if (d != 0) return d > 0
    }
    return false
}
