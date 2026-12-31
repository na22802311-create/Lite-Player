package com.liteplayer.app.playback

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class EqInfo(
    val bandCount: Int,
    val minLevel: Int,
    val maxLevel: Int,
    val centerFreqsHz: List<Int>,
    /** Preset bawaan perangkat (indeks, nama) yang cocok: Normal, Rock, Pop, Classical, Jazz. */
    val presets: List<Pair<Int, String>> = emptyList(),
    val bassSupported: Boolean = false,
    val virtualizerSupported: Boolean = false,
)

/** Pembungkus Equalizer bawaan Android. [info] bernilai null jika perangkat tidak mendukung. */
object EqualizerManager {

    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private val wantedPresets = listOf("normal", "rock", "pop", "classical", "jazz")

    private val _bass = MutableStateFlow(0)
    val bass: StateFlow<Int> = _bass.asStateFlow()
    private val _virt = MutableStateFlow(0)
    val virt: StateFlow<Int> = _virt.asStateFlow()

    private val _info = MutableStateFlow<EqInfo?>(null)
    val info: StateFlow<EqInfo?> = _info.asStateFlow()

    private val _enabled = MutableStateFlow(false)
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    private val _levels = MutableStateFlow<List<Int>>(emptyList())
    val levels: StateFlow<List<Int>> = _levels.asStateFlow()

    fun attach(audioSessionId: Int, savedEnabled: Boolean, savedLevels: List<Int>, savedBass: Int = 0, savedVirt: Int = 0) {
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
            // Efek tambahan dicek dulu; perangkat yang tidak mendukung tidak menampilkan kontrolnya.
            bassBoost = try {
                BassBoost(0, audioSessionId).takeIf { it.strengthSupported }?.also {
                    it.setStrength(savedBass.coerceIn(0, 1000).toShort())
                    it.enabled = savedBass > 0
                    _bass.value = savedBass.coerceIn(0, 1000)
                }
            } catch (_: Exception) {
                null
            }
            virtualizer = try {
                Virtualizer(0, audioSessionId).takeIf { it.strengthSupported }?.also {
                    it.setStrength(savedVirt.coerceIn(0, 1000).toShort())
                    it.enabled = savedVirt > 0
                    _virt.value = savedVirt.coerceIn(0, 1000)
                }
            } catch (_: Exception) {
                null
            }
            val presets = (0 until eq.numberOfPresets.toInt()).mapNotNull { i ->
                val n = eq.getPresetName(i.toShort())
                if (n.lowercase() in wantedPresets) i to n else null
            }
            _info.value = EqInfo(bands, range[0].toInt(), range[1].toInt(), freqs, presets, bassBoost != null, virtualizer != null)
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

    fun usePreset(index: Int) {
        val eq = equalizer ?: return
        try {
            eq.usePreset(index.toShort())
            _levels.value = (0 until eq.numberOfBands.toInt()).map { eq.getBandLevel(it.toShort()).toInt() }
        } catch (_: Exception) {
        }
    }

    fun setBass(strength: Int) {
        val v = strength.coerceIn(0, 1000)
        try {
            bassBoost?.setStrength(v.toShort())
            bassBoost?.enabled = v > 0
            _bass.value = v
        } catch (_: Exception) {
        }
    }

    fun setVirtualizer(strength: Int) {
        val v = strength.coerceIn(0, 1000)
        try {
            virtualizer?.setStrength(v.toShort())
            virtualizer?.enabled = v > 0
            _virt.value = v
        } catch (_: Exception) {
        }
    }

    fun reset() {
        setBass(0)
        setVirtualizer(0)
        _levels.value.indices.forEach { setBandLevel(it, 0) }
    }

    fun release() {
        try {
            equalizer?.release()
        } catch (_: Exception) {
        }
        equalizer = null
        try {
            bassBoost?.release()
            virtualizer?.release()
        } catch (_: Exception) {
        }
        bassBoost = null
        virtualizer = null
        _info.value = null
    }
}
