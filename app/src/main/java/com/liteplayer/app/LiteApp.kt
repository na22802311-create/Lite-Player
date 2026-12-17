package com.liteplayer.app

import android.app.Application
import com.liteplayer.app.data.MediaRepository
import com.liteplayer.app.data.SettingsStore

/** Container dependensi sederhana (tanpa framework DI agar aplikasi tetap ringan). */
class LiteApp : Application() {
    val settings: SettingsStore by lazy { SettingsStore(this) }
    val mediaRepository: MediaRepository by lazy { MediaRepository(this) }
}
