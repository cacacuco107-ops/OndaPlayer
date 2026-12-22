package com.onda.player.playback

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer
import com.onda.player.data.EqBandUi
import com.onda.player.data.EqPreset
import com.onda.player.data.EqState
import com.onda.player.data.defaultEqBands
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * In-process bridge attaching real Android AudioFX Equalizer, BassBoost and Virtualizer
 * to the ExoPlayer audioSessionId owned by PlaybackService.
 */
object EqualizerBridge {
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var currentSessionId: Int = -1

    private val _state = MutableStateFlow(EqState())
    val state: StateFlow<EqState> = _state.asStateFlow()

    fun initFromPrefs(
        enabled: Boolean,
        preset: EqPreset,
        savedLevelsMb: List<Int>,
        bassStrength: Int,
        virtStrength: Int,
    ) {
        val currentBands = _state.value.bands
        val updatedBands = currentBands.mapIndexed { i, band ->
            val level = savedLevelsMb.getOrNull(i) ?: ((preset.gainsDb.getOrNull(i) ?: 0f) * 100).toInt()
            band.copy(levelMb = level.coerceIn(band.minMb, band.maxMb))
        }
        _state.value = _state.value.copy(
            enabled = enabled,
            preset = preset,
            bands = updatedBands,
            bassBoostStrength = bassStrength.coerceIn(0, 100),
            virtualizerStrength = virtStrength.coerceIn(0, 100),
        )
        applyToHardware()
    }

    fun attachAudioSession(sessionId: Int) {
        if (sessionId <= 0 || sessionId == currentSessionId) return
        releaseEffects()
        currentSessionId = sessionId

        try {
            val eq = Equalizer(0, sessionId)
            equalizer = eq
            val numBands = eq.numberOfBands.toInt()
            val range = eq.bandLevelRange
            val minMb = range.getOrNull(0)?.toInt() ?: -1500
            val maxMb = range.getOrNull(1)?.toInt() ?: 1500
            val prevBands = _state.value.bands

            val realBands = (0 until numBands).map { idx ->
                val bandShort = idx.toShort()
                val freqHz = (eq.getCenterFreq(bandShort) / 1000).coerceAtLeast(30)
                val targetLevel = prevBands.getOrNull(idx)?.levelMb
                    ?: ((_state.value.preset.gainsDb.getOrNull(idx) ?: 0f) * 100).toInt()
                EqBandUi(
                    index = idx,
                    centerFreqHz = freqHz,
                    levelMb = targetLevel.coerceIn(minMb, maxMb),
                    minMb = minMb,
                    maxMb = maxMb,
                )
            }

            try {
                bassBoost = BassBoost(0, sessionId)
            } catch (_: Exception) {
                bassBoost = null
            }

            try {
                virtualizer = Virtualizer(0, sessionId)
            } catch (_: Exception) {
                virtualizer = null
            }

            _state.update {
                it.copy(
                    bands = if (realBands.isNotEmpty()) realBands else defaultEqBands(),
                    hardwareAttached = true,
                )
            }
            applyToHardware()
        } catch (_: Exception) {
            _state.update { it.copy(hardwareAttached = false) }
        }
    }

    fun setEnabled(enabled: Boolean) {
        _state.update { it.copy(enabled = enabled) }
        applyToHardware()
    }

    fun applyPreset(preset: EqPreset) {
        _state.update { s ->
            val mapped = s.bands.mapIndexed { idx, band ->
                val targetDb = interpolateGainDb(preset.gainsDb, idx, s.bands.size)
                val mb = (targetDb * 100f).toInt().coerceIn(band.minMb, band.maxMb)
                band.copy(levelMb = mb)
            }
            s.copy(
                preset = preset,
                bands = mapped,
                bassBoostStrength = preset.bassBoost,
                virtualizerStrength = preset.virtualizer,
            )
        }
        applyToHardware()
    }

    fun setBandLevel(index: Int, levelMb: Int) {
        _state.update { s ->
            val updated = s.bands.map { b ->
                if (b.index == index) b.copy(levelMb = levelMb.coerceIn(b.minMb, b.maxMb)) else b
            }
            s.copy(preset = EqPreset.CUSTOM, bands = updated)
        }
        applyToHardware()
    }

    fun setBassBoost(strength: Int) {
        _state.update { it.copy(bassBoostStrength = strength.coerceIn(0, 100), preset = EqPreset.CUSTOM) }
        applyToHardware()
    }

    fun setVirtualizer(strength: Int) {
        _state.update { it.copy(virtualizerStrength = strength.coerceIn(0, 100), preset = EqPreset.CUSTOM) }
        applyToHardware()
    }

    private fun applyToHardware() {
        val s = _state.value
        try {
            equalizer?.let { eq ->
                eq.enabled = s.enabled
                s.bands.forEach { b ->
                    if (b.index < eq.numberOfBands) {
                        eq.setBandLevel(b.index.toShort(), b.levelMb.toShort())
                    }
                }
            }
        } catch (_: Exception) {}

        try {
            bassBoost?.let { bb ->
                bb.enabled = s.enabled && s.bassBoostStrength > 0
                if (bb.strengthSupported) {
                    bb.setStrength((s.bassBoostStrength * 10).toShort())
                }
            }
        } catch (_: Exception) {}

        try {
            virtualizer?.let { v ->
                v.enabled = s.enabled && s.virtualizerStrength > 0
                if (v.strengthSupported) {
                    v.setStrength((s.virtualizerStrength * 10).toShort())
                }
            }
        } catch (_: Exception) {}
    }

    private fun interpolateGainDb(gains: List<Float>, index: Int, total: Int): Float {
        if (gains.isEmpty()) return 0f
        if (total == gains.size) return gains[index]
        if (total <= 1) return gains.first()
        val pos = index.toFloat() / (total - 1) * (gains.size - 1)
        val lo = pos.toInt().coerceIn(0, gains.lastIndex)
        val hi = (lo + 1).coerceIn(0, gains.lastIndex)
        val frac = pos - lo
        return gains[lo] + (gains[hi] - gains[lo]) * frac
    }

    fun releaseEffects() {
        try { equalizer?.release() } catch (_: Exception) {}
        try { bassBoost?.release() } catch (_: Exception) {}
        try { virtualizer?.release() } catch (_: Exception) {}
        equalizer = null
        bassBoost = null
        virtualizer = null
        currentSessionId = -1
        _state.update { it.copy(hardwareAttached = false) }
    }
}
