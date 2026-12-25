package com.tubeatmos.eq

import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Virtualizer
import android.util.Log
import kotlin.math.log10

/**
 * Real-time Android Audio DSP engine using DynamicsProcessing (10-band PreEq + Limiter),
 * BassBoost, and Virtualizer on the global output mix (session 0).
 */
class TubeAtmosEngine {
    companion object {
        private const val TAG = "TubeAtmosEngine"
        private const val SESSION_GLOBAL = 0
        private const val BAND_COUNT = 10
    }

    private var dynamics: DynamicsProcessing? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null

    var isReady: Boolean = false
        private set

    fun init(): String {
        return try {
            val config = DynamicsProcessing.Config.Builder(
                DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                2,
                true, BAND_COUNT,
                false, 0,
                false, 0,
                true
            ).build()

            dynamics = DynamicsProcessing(0, SESSION_GLOBAL, config).apply {
                setPreEqByChannelIndex(0, DynamicsProcessing.Eq(true, true, BAND_COUNT).apply {
                    for (i in 0 until BAND_COUNT) {
                        getBand(i).cutoffFrequency = PresetRepository.BAND_CUTOFF_HZ[i]
                        getBand(i).isEnabled = true
                    }
                })
                setPreEqByChannelIndex(1, DynamicsProcessing.Eq(true, true, BAND_COUNT).apply {
                    for (i in 0 until BAND_COUNT) {
                        getBand(i).cutoffFrequency = PresetRepository.BAND_CUTOFF_HZ[i]
                        getBand(i).isEnabled = true
                    }
                })

                val limiter = DynamicsProcessing.Limiter(
                    true,
                    true,
                    0,
                    2f,
                    60f,
                    10f,
                    -1.0f,
                    0f
                )
                setLimiterByChannelIndex(0, limiter)
                setLimiterByChannelIndex(1, limiter)
                enabled = true
            }

            bassBoost = runCatching { BassBoost(0, SESSION_GLOBAL).apply { enabled = true } }.getOrNull()
            virtualizer = runCatching { Virtualizer(0, SESSION_GLOBAL).apply { enabled = true } }.getOrNull()

            isReady = true
            "Active • Global 10-Band DSP + Limiter"
        } catch (e: Exception) {
            Log.w(TAG, "AudioEffect init warning: ${e.message}")
            isReady = false
            "Preview mode (global audio session restricted by ROM)"
        }
    }

    fun apply(enabled: Boolean, preset: EqPreset) {
        val dp = dynamics
        if (dp != null) {
            runCatching {
                dp.enabled = enabled
                if (enabled) {
                    val vocalExtra = (preset.vocalClarity / 100f) * 3.5f
                    val eq0 = dp.getPreEqByChannelIndex(0)
                    val eq1 = dp.getPreEqByChannelIndex(1)
                    for (i in 0 until BAND_COUNT) {
                        var gain = preset.bands[i].coerceIn(-12f, 12f)
                        // Subtle, smooth vocal clarity lift on 2 kHz & 4 kHz bands
                        if (i == 6 || i == 7) {
                            gain = (gain + vocalExtra * (if (i == 6) 0.7f else 1.0f)).coerceIn(-12f, 12f)
                        }
                        eq0.getBand(i).gain = gain
                        eq1.getBand(i).gain = gain
                    }
                    dp.setPreEqByChannelIndex(0, eq0)
                    dp.setPreEqByChannelIndex(1, eq1)

                    // Convert volume % (0..150) to dB post-gain with brickwall limiter safety
                    val volFrac = (preset.volume / 100f).coerceIn(0.05f, 1.5f)
                    val postGainDb = (20.0 * log10(volFrac.toDouble())).toFloat().coerceIn(-24f, 6f)
                    val lim = DynamicsProcessing.Limiter(true, true, 0, 2f, 60f, 10f, -1.0f, postGainDb)
                    dp.setLimiterByChannelIndex(0, lim)
                    dp.setLimiterByChannelIndex(1, lim)
                }
            }.onFailure { Log.w(TAG, "EQ apply failed: ${it.message}") }
        }

        bassBoost?.let { bb ->
            runCatching {
                bb.enabled = enabled && preset.bassBoost > 0
                if (bb.strengthSupported) {
                    bb.setStrength((preset.bassBoost * 10).coerceIn(0, 1000).toShort())
                }
            }
        }

        virtualizer?.let { vz ->
            runCatching {
                vz.enabled = enabled && preset.spatialWidth > 0
                if (vz.strengthSupported) {
                    vz.setStrength((preset.spatialWidth * 10).coerceIn(0, 1000).toShort())
                }
            }
        }
    }

    fun release() {
        runCatching { dynamics?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        dynamics = null
        bassBoost = null
        virtualizer = null
        isReady = false
    }
}
