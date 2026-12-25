package com.tubeatmos.eq

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class EqPreset(
    val id: String,
    val name: String,
    val bands: FloatArray,
    val spatialWidth: Int,
    val bassBoost: Int,
    val vocalClarity: Int,
    val volume: Int,
    val isCustom: Boolean = false
)

object PresetRepository {
    private const val PREFS_NAME = "tubeatmos_eq_prefs"
    private const val KEY_STATE = "active_state_json"
    private const val KEY_CUSTOM_PRESETS = "custom_presets_json"

    val FREQ_LABELS = listOf("32 Hz", "64 Hz", "125 Hz", "250 Hz", "500 Hz", "1 kHz", "2 kHz", "4 kHz", "8 kHz", "16 kHz")
    // Upper cutoff frequencies for Android DynamicsProcessing 10-band PreEq
    val BAND_CUTOFF_HZ = floatArrayOf(45f, 90f, 180f, 355f, 710f, 1400f, 2800f, 5600f, 11200f, 20000f)

    val BUILTIN_PRESETS: List<EqPreset> = listOf(
        EqPreset("flat", "Flat (Studio)", floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f), 0, 0, 0, 100),
        EqPreset("dolbyCinema", "Atmos Cinema", floatArrayOf(4.5f, 3.5f, 1.5f, 0f, -0.5f, -0.5f, 0.5f, 1.0f, 2.5f, 3.5f), 65, 25, 8, 100),
        EqPreset("spotifyBass", "Deep Bass", floatArrayOf(6.0f, 5.0f, 3.0f, 0.5f, -1.0f, -0.5f, 0f, 1.0f, 2.0f, 2.5f), 30, 45, 0, 100),
        EqPreset("heavyBass", "Heavy Bass", floatArrayOf(12.0f, 11.0f, 4.0f, 0f, -0.5f, -0.5f, 0.5f, 1.0f, 2.5f, 3.5f), 65, 25, 8, 100),
        EqPreset("vocalPodcast", "Vocal / Podcast", floatArrayOf(-4.0f, -2.5f, -1.0f, 0f, 1.0f, 1.5f, 2.0f, 1.5f, 0.5f, -1.0f), 5, 0, 35, 105),
        EqPreset("electronic", "Electronic / EDM", floatArrayOf(5.0f, 4.0f, 1.5f, -1.0f, -1.0f, 0f, 0.5f, 2.0f, 3.5f, 4.0f), 55, 35, 5, 100),
        EqPreset("acoustic", "Acoustic", floatArrayOf(2.0f, 1.5f, 1.0f, 0.5f, 0.5f, 0.5f, 1.0f, 1.5f, 2.5f, 2.0f), 40, 10, 10, 100),
        EqPreset("rock", "Rock", floatArrayOf(3.5f, 2.5f, 1.0f, -1.0f, -1.0f, 0.5f, 1.5f, 2.5f, 3.0f, 2.5f), 35, 20, 5, 100),
        EqPreset("lateNight", "Late Night", floatArrayOf(-3.0f, -1.5f, 0.5f, 1.0f, 1.0f, 1.5f, 1.5f, 1.0f, 0.5f, -0.5f), 15, 0, 20, 100),
        EqPreset("gaming3d", "3D Spatial Stage", floatArrayOf(2.5f, 1.5f, 0f, -1.0f, 0f, 0.5f, 1.5f, 2.5f, 3.0f, 3.0f), 80, 20, 15, 100)
    )

    fun defaultState(): Pair<Boolean, EqPreset> = true to BUILTIN_PRESETS[1] // Atmos Cinema

    private fun presetToJson(preset: EqPreset): JSONObject {
        val arr = JSONArray()
        preset.bands.forEach { arr.put(it.toDouble()) }
        return JSONObject().apply {
            put("id", preset.id)
            put("name", preset.name)
            put("bands", arr)
            put("spatialWidth", preset.spatialWidth)
            put("bassBoost", preset.bassBoost)
            put("vocalClarity", preset.vocalClarity)
            put("volume", preset.volume)
            put("isCustom", preset.isCustom)
        }
    }

    private fun jsonToPreset(obj: JSONObject, isCustomFallback: Boolean): EqPreset {
        val arr = obj.optJSONArray("bands")
        val bands = FloatArray(10) { i ->
            if (arr != null && i < arr.length()) arr.optDouble(i, 0.0).toFloat() else 0f
        }
        return EqPreset(
            id = obj.optString("id", "custom"),
            name = obj.optString("name", "Custom"),
            bands = bands,
            spatialWidth = obj.optInt("spatialWidth", 0),
            bassBoost = obj.optInt("bassBoost", 0),
            vocalClarity = obj.optInt("vocalClarity", 0),
            volume = obj.optInt("volume", 100),
            isCustom = obj.optBoolean("isCustom", isCustomFallback)
        )
    }

    fun loadCustomPresets(context: Context): MutableList<EqPreset> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_CUSTOM_PRESETS, "[]") ?: "[]"
        val list = mutableListOf<EqPreset>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                list.add(jsonToPreset(arr.getJSONObject(i), isCustomFallback = true))
            }
        } catch (_: Exception) {
        }
        return list
    }

    fun saveCustomPresets(context: Context, presets: List<EqPreset>) {
        val arr = JSONArray()
        presets.forEach { arr.put(presetToJson(it)) }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CUSTOM_PRESETS, arr.toString())
            .apply()
    }

    fun saveActiveState(context: Context, enabled: Boolean, preset: EqPreset) {
        val obj = JSONObject().apply {
            put("enabled", enabled)
            put("preset", presetToJson(preset))
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_STATE, obj.toString())
            .apply()
    }

    fun loadActiveState(context: Context): Pair<Boolean, EqPreset> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_STATE, null) ?: return defaultState()
        return try {
            val obj = JSONObject(raw)
            val enabled = obj.optBoolean("enabled", true)
            val preset = jsonToPreset(obj.getJSONObject("preset"), isCustomFallback = false)
            enabled to preset
        } catch (_: Exception) {
            defaultState()
        }
    }
}
