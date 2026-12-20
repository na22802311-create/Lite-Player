package com.liteplayer.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Cek rilis terbaru di GitHub Releases. APK diunduh dan dipasang pengguna lewat browser dan file manager. */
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

    private fun open(url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            instanceFollowRedirects = true
        }
}
