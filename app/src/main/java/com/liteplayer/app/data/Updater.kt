package com.liteplayer.app.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** Cek rilis terbaru di GitHub Releases, unduh APK lewat HTTPS, lalu serahkan ke Package Installer Android. */
object Updater {
    private const val REPO = "na22802311-create/Lite-Player"

    data class Release(val version: String, val apkUrl: String, val notes: String)

    /** Gagal jaringan / repo privat / tidak ada APK: lempar exception berisi pesan singkat. */
    suspend fun latest(): Release = withContext(Dispatchers.IO) {
        val c = open("https://api.github.com/repos/$REPO/releases/latest")
        c.setRequestProperty("Accept", "application/vnd.github+json")
        try {
            if (c.responseCode == 404) error("Rilis tidak ditemukan atau repositori privat.")
            if (c.responseCode != 200) error("Server GitHub membalas ${c.responseCode}.")
            val j = JSONObject(c.inputStream.bufferedReader().use { it.readText() })
            val assets = j.getJSONArray("assets")
            var apk: String? = null
            for (i in 0 until assets.length()) {
                val a = assets.getJSONObject(i)
                if (a.getString("name").endsWith(".apk")) apk = a.getString("browser_download_url")
            }
            Release(
                version = j.getString("tag_name").removePrefix("v"),
                apkUrl = apk ?: error("Rilis tidak berisi file APK."),
                notes = j.optString("body"),
            )
        } finally {
            c.disconnect()
        }
    }

    fun isNewer(latest: String, current: String): Boolean {
        fun parts(v: String) = v.substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
        val a = parts(latest)
        val b = parts(current)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    suspend fun download(context: Context, url: String, onProgress: (Float) -> Unit): File =
        withContext(Dispatchers.IO) {
            require(url.startsWith("https://")) { "Unduhan harus lewat HTTPS." }
            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
            val file = File(dir, "update.apk")
            val c = open(url)
            try {
                if (c.responseCode != 200) error("Unduhan gagal (${c.responseCode}).")
                val total = c.contentLengthLong
                var done = 0L
                c.inputStream.use { input ->
                    file.outputStream().use { out ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                            done += n
                            if (total > 0) onProgress(done.toFloat() / total)
                        }
                    }
                }
                if (total > 0 && done != total) error("Unduhan tidak lengkap.")
            } catch (e: Exception) {
                file.delete()
                throw e
            } finally {
                c.disconnect()
            }
            file
        }

    /** false = izin "pasang aplikasi tidak dikenal" belum diberikan; halaman izin dibuka. */
    fun install(context: Context, apk: File): Boolean {
        if (!context.packageManager.canRequestPackageInstalls()) {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            return false
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", apk)
        context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        return true
    }

    private fun open(url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            instanceFollowRedirects = true
        }
}
