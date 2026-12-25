package com.tubeatmos.eq

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.android.material.materialswitch.MaterialSwitch
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var statusText: TextView
    private lateinit var powerSwitch: MaterialSwitch
    private lateinit var presetSpinner: Spinner
    private lateinit var savePresetBtn: Button
    private lateinit var deletePresetBtn: Button
    private lateinit var resetBtn: TextView
    private lateinit var eqCurveView: EqCurveView
    private lateinit var bandsContainer: LinearLayout

    private lateinit var spatialSeek: SeekBar
    private lateinit var spatialValText: TextView
    private lateinit var bassSeek: SeekBar
    private lateinit var bassValText: TextView
    private lateinit var vocalSeek: SeekBar
    private lateinit var vocalValText: TextView
    private lateinit var volumeSeek: SeekBar
    private lateinit var volumeValText: TextView

    private val bandSeekBars = mutableListOf<SeekBar>()
    private val bandValueLabels = mutableListOf<TextView>()

    private var customPresets = mutableListOf<EqPreset>()
    private var allPresets = mutableListOf<EqPreset>()
    private var isEnabled: Boolean = true
    private var activePreset: EqPreset = PresetRepository.BUILTIN_PRESETS[1]
    private var suppressSpinnerCallback = false
    private var suppressSeekCallback = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        requestNotificationPermissionIfNeeded()
        bindViews()
        buildTenBandSliders()

        customPresets = PresetRepository.loadCustomPresets(this)
        val (savedEnabled, savedPreset) = PresetRepository.loadActiveState(this)
        isEnabled = savedEnabled
        activePreset = savedPreset

        refreshPresetSpinner()
        syncUiFromState()
        bindListeners()
        dispatchToService()
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    101
                )
            }
        }
    }

    private fun bindViews() {
        statusText = findViewById(R.id.statusText)
        powerSwitch = findViewById(R.id.powerSwitch)
        presetSpinner = findViewById(R.id.presetSpinner)
        savePresetBtn = findViewById(R.id.savePresetBtn)
        deletePresetBtn = findViewById(R.id.deletePresetBtn)
        resetBtn = findViewById(R.id.resetBtn)
        eqCurveView = findViewById(R.id.eqCurveView)
        bandsContainer = findViewById(R.id.bandsContainer)

        spatialSeek = findViewById(R.id.spatialSeek)
        spatialValText = findViewById(R.id.spatialValText)
        bassSeek = findViewById(R.id.bassSeek)
        bassValText = findViewById(R.id.bassValText)
        vocalSeek = findViewById(R.id.vocalSeek)
        vocalValText = findViewById(R.id.vocalValText)
        volumeSeek = findViewById(R.id.volumeSeek)
        volumeValText = findViewById(R.id.volumeValText)
    }

    private fun buildTenBandSliders() {
        bandsContainer.removeAllViews()
        bandSeekBars.clear()
        bandValueLabels.clear()

        for (i in 0 until 10) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, 6, 0, 6)
            }

            val freqLabel = TextView(this).apply {
                text = PresetRepository.FREQ_LABELS[i]
                setTextColor(Color.parseColor("#CBD5E1"))
                textSize = 12f
                layoutParams = LinearLayout.LayoutParams(128, LinearLayout.LayoutParams.WRAP_CONTENT)
            }

            val seek = SeekBar(this).apply {
                max = 48 // -12.0 to +12.0 in 0.5 dB steps
                progress = 24
                progressTintList = ContextCompat.getColorStateList(this@MainActivity, R.color.accent_green)
                thumbTintList = ContextCompat.getColorStateList(this@MainActivity, R.color.accent_green)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }

            val valLabel = TextView(this).apply {
                text = "0.0"
                gravity = Gravity.END
                setTextColor(Color.parseColor("#00A8FF"))
                textSize = 12f
                layoutParams = LinearLayout.LayoutParams(96, LinearLayout.LayoutParams.WRAP_CONTENT)
            }

            seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                    if (suppressSeekCallback || !fromUser) return
                    val db = (progress - 24) * 0.5f
                    val updatedBands = activePreset.bands.copyOf()
                    updatedBands[i] = db
                    activePreset = activePreset.copy(
                        id = "custom_unsaved",
                        name = "Custom (Unsaved)",
                        bands = updatedBands,
                        isCustom = false
                    )
                    valLabel.text = formatDb(db)
                    eqCurveView.setBands(updatedBands)
                    selectSpinnerUnsaved()
                    persistAndApply()
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })

            row.addView(freqLabel)
            row.addView(seek)
            row.addView(valLabel)
            bandsContainer.addView(row)

            bandSeekBars.add(seek)
            bandValueLabels.add(valLabel)
        }
    }

    private fun refreshPresetSpinner() {
        allPresets.clear()
        allPresets.addAll(PresetRepository.BUILTIN_PRESETS)
        allPresets.addAll(customPresets)

        val names = allPresets.map { if (it.isCustom) "★ ${it.name}" else it.name }.toMutableList()
        names.add("Custom (Unsaved)")

        suppressSpinnerCallback = true
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, names)
        presetSpinner.adapter = adapter

        val idx = allPresets.indexOfFirst { it.id == activePreset.id }
        presetSpinner.setSelection(if (idx >= 0) idx else names.lastIndex)
        deletePresetBtn.visibility = if (activePreset.isCustom) View.VISIBLE else View.GONE
        suppressSpinnerCallback = false
    }

    private fun selectSpinnerUnsaved() {
        suppressSpinnerCallback = true
        presetSpinner.setSelection(allPresets.size)
        deletePresetBtn.visibility = View.GONE
        suppressSpinnerCallback = false
    }

    private fun syncUiFromState() {
        suppressSeekCallback = true
        powerSwitch.isChecked = isEnabled
        statusText.text = if (isEnabled) "Active • ${activePreset.name}" else "Bypassed (Original Audio)"

        for (i in 0 until 10) {
            val db = activePreset.bands[i].coerceIn(-12f, 12f)
            bandSeekBars[i].progress = ((db / 0.5f) + 24f).toInt().coerceIn(0, 48)
            bandValueLabels[i].text = formatDb(db)
        }
        eqCurveView.setBands(activePreset.bands)

        spatialSeek.progress = activePreset.spatialWidth
        spatialValText.text = "${activePreset.spatialWidth}%"

        bassSeek.progress = activePreset.bassBoost
        bassValText.text = "${activePreset.bassBoost}%"

        vocalSeek.progress = activePreset.vocalClarity
        vocalValText.text = "${activePreset.vocalClarity}%"

        volumeSeek.progress = activePreset.volume
        volumeValText.text = "${activePreset.volume}%"
        suppressSeekCallback = false
    }

    private fun bindListeners() {
        powerSwitch.setOnCheckedChangeListener { _, checked ->
            isEnabled = checked
            statusText.text = if (isEnabled) "Active • ${activePreset.name}" else "Bypassed (Original Audio)"
            persistAndApply()
        }

        presetSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (suppressSpinnerCallback) return
                if (position in allPresets.indices) {
                    activePreset = allPresets[position].copy(bands = allPresets[position].bands.copyOf())
                    deletePresetBtn.visibility = if (activePreset.isCustom) View.VISIBLE else View.GONE
                    syncUiFromState()
                    persistAndApply()
                }
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        savePresetBtn.setOnClickListener { showSavePresetDialog() }
        deletePresetBtn.setOnClickListener { deleteSelectedPreset() }

        resetBtn.setOnClickListener {
            activePreset = PresetRepository.BUILTIN_PRESETS.first()
            refreshPresetSpinner()
            syncUiFromState()
            persistAndApply()
        }

        bindMacroSeek(spatialSeek, spatialValText) { v ->
            activePreset = activePreset.copy(id = "custom_unsaved", name = "Custom (Unsaved)", spatialWidth = v, isCustom = false)
            selectSpinnerUnsaved()
        }
        bindMacroSeek(bassSeek, bassValText) { v ->
            activePreset = activePreset.copy(id = "custom_unsaved", name = "Custom (Unsaved)", bassBoost = v, isCustom = false)
            selectSpinnerUnsaved()
        }
        bindMacroSeek(vocalSeek, vocalValText) { v ->
            activePreset = activePreset.copy(id = "custom_unsaved", name = "Custom (Unsaved)", vocalClarity = v, isCustom = false)
            selectSpinnerUnsaved()
        }
        bindMacroSeek(volumeSeek, volumeValText) { v ->
            activePreset = activePreset.copy(volume = v)
        }
    }

    private fun bindMacroSeek(seek: SeekBar, label: TextView, onUpdate: (Int) -> Unit) {
        seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                if (suppressSeekCallback || !fromUser) return
                label.text = "${progress}%"
                onUpdate(progress)
                persistAndApply()
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })
    }

    private fun showSavePresetDialog() {
        val input = EditText(this).apply {
            hint = "e.g., Redmi Earbuds Bass"
            setText(if (activePreset.isCustom) activePreset.name else "")
            setPadding(48, 32, 48, 32)
        }
        AlertDialog.Builder(this)
            .setTitle("Save Custom Preset")
            .setView(input)
            .setPositiveButton("Save") { _, _ ->
                val name = input.text.toString().trim()
                if (name.isEmpty()) {
                    Toast.makeText(this, "Enter a preset name", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val existingIdx = customPresets.indexOfFirst { it.name.equals(name, ignoreCase = true) }
                val id = if (existingIdx >= 0) customPresets[existingIdx].id else "custom_${System.currentTimeMillis()}"
                val saved = activePreset.copy(
                    id = id,
                    name = name,
                    bands = activePreset.bands.copyOf(),
                    isCustom = true
                )
                if (existingIdx >= 0) customPresets[existingIdx] = saved else customPresets.add(saved)
                PresetRepository.saveCustomPresets(this, customPresets)
                activePreset = saved
                refreshPresetSpinner()
                syncUiFromState()
                persistAndApply()
                Toast.makeText(this, "Saved '$name'", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun deleteSelectedPreset() {
        if (!activePreset.isCustom) return
        val name = activePreset.name
        customPresets.removeAll { it.id == activePreset.id }
        PresetRepository.saveCustomPresets(this, customPresets)
        activePreset = activePreset.copy(id = "custom_unsaved", name = "Custom (Unsaved)", isCustom = false)
        refreshPresetSpinner()
        syncUiFromState()
        persistAndApply()
        Toast.makeText(this, "Deleted '$name'", Toast.LENGTH_SHORT).show()
    }

    private fun persistAndApply() {
        PresetRepository.saveActiveState(this, isEnabled, activePreset)
        dispatchToService()
    }

    private fun dispatchToService() {
        val intent = Intent(this, TubeAtmosService::class.java).apply {
            action = if (isEnabled) TubeAtmosService.ACTION_APPLY else TubeAtmosService.ACTION_STOP
        }
        if (isEnabled) {
            ContextCompat.startForegroundService(this, intent)
        } else {
            startService(intent)
        }
    }

    private fun formatDb(db: Float): String {
        return if (db > 0f) String.format(Locale.US, "+%.1f", db) else String.format(Locale.US, "%.1f", db)
    }
}
