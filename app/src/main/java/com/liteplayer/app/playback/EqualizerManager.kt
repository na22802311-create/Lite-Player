package com.liteplayer.app.playback

import android.media.audiofx.Equalizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class EqInfo(
    val bandCount: Int,
    val minLevel: Int,
    val maxLevel: Int,
    val centerFreqsHz: List<Int>,
)

/** Pembungkus Equalizer bawaan Android. [info] bernilai null jika perangkat tidak mendukung. */
object EqualizerManager {

    private var equalizer: Equalizer? = null

    private val _info = MutableStateFlow<EqInfo?>(null)
    val info: StateFlow<EqInfo?> = _info.asStateFlow()

    private val _enabled = MutableStateFlow(false)
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    private val _levels = MutableStateFlow<List<Int>>(emptyList())
    val levels: StateFlow<List<Int>> = _levels.asStateFlow()

    fun attach(audioSessionId: Int, savedEnabled: Boolean, savedLevels: List<Int>) {
        release()
        try {
            val eq = Equalizer(0, audioSessionId)
            val bands = eq.numberOfBands.toInt()
            val range = eq.bandLevelRange
            val freqs = (0 until bands).map { eq.getCenterFreq(it.toShort()) / 1000 }
            val levels = (0 until bands).map { i ->
                (savedLevels.getOrNull(i) ?: 0).coerceIn(range[0].toInt(), range[1].toInt())
            }
            levels.forEachIndexed { i, lv -> eq.setBandLevel(i.toShort(), lv.toShort()) }
            eq.enabled = savedEnabled
            equalizer = eq
            _info.value = EqInfo(bands, range[0].toInt(), range[1].toInt(), freqs)
            _levels.value = levels
            _enabled.value = savedEnabled
        } catch (_: Exception) {
            equalizer = null
            _info.value = null
        }
    }

    fun setEnabled(value: Boolean) {
        try {
            equalizer?.enabled = value
            _enabled.value = value
        } catch (_: Exception) {
        }
    }

    fun setBandLevel(band: Int, level: Int) {
        val info = _info.value ?: return
        val clamped = level.coerceIn(info.minLevel, info.maxLevel)
        try {
            equalizer?.setBandLevel(band.toShort(), clamped.toShort())
            _levels.value = _levels.value.toMutableList().also { if (band in it.indices) it[band] = clamped }
        } catch (_: Exception) {
        }
    }

    fun reset() {
        _levels.value.indices.forEach { setBandLevel(it, 0) }
    }

    fun release() {
        try {
            equalizer?.release()
        } catch (_: Exception) {
        }
        equalizer = null
        _info.value = null
    }
}
