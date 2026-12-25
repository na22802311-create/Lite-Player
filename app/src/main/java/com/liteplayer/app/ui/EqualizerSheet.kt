package com.liteplayer.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.liteplayer.app.playback.EqualizerManager

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EqualizerSheet(onPersist: (enabled: Boolean, levels: List<Int>) -> Unit, onDismiss: () -> Unit) {
    val info by EqualizerManager.info.collectAsStateWithLifecycle()
    val enabled by EqualizerManager.enabled.collectAsStateWithLifecycle()
    val levels by EqualizerManager.levels.collectAsStateWithLifecycle()

    ModalBottomSheet(
        onDismissRequest = {
            onPersist(enabled, levels)
            onDismiss()
        },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(androidx.compose.foundation.rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
        ) {
            val eq = info
            if (eq == null) {
                Text("Equalizer", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Equalizer belum tersedia. Putar lagu terlebih dahulu, atau perangkat ini tidak mendukung equalizer.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Equalizer", style = MaterialTheme.typography.titleLarge)
                    Switch(checked = enabled, onCheckedChange = { EqualizerManager.setEnabled(it) })
                }
                // Preset: Normal selalu ada (semua band 0); lainnya dari preset bawaan perangkat.
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()).padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    androidx.compose.material3.FilterChip(
                        selected = false,
                        enabled = enabled,
                        onClick = { EqualizerManager.reset() },
                        label = { Text("Normal") },
                    )
                    eq.presets.filter { !it.second.equals("normal", ignoreCase = true) }.forEach { (idx, name) ->
                        androidx.compose.material3.FilterChip(
                            selected = false,
                            enabled = enabled,
                            onClick = { EqualizerManager.usePreset(idx) },
                            label = { Text(name) },
                        )
                    }
                }
                for (band in 0 until eq.bandCount) {
                    val level = levels.getOrNull(band) ?: 0
                    val freq = eq.centerFreqsHz.getOrNull(band) ?: 0
                    val label = if (freq >= 1000) "${freq / 1000} kHz" else "$freq Hz"
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            label,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(end = 12.dp),
                        )
                        Slider(
                            value = level.toFloat(),
                            onValueChange = { EqualizerManager.setBandLevel(band, it.toInt()) },
                            valueRange = eq.minLevel.toFloat()..eq.maxLevel.toFloat(),
                            enabled = enabled,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            "${level / 100} dB",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                }
                val bass by EqualizerManager.bass.collectAsStateWithLifecycle()
                val virt by EqualizerManager.virt.collectAsStateWithLifecycle()
                if (eq.bassSupported) EffectSlider("Bass Boost", bass) { EqualizerManager.setBass(it) }
                if (eq.virtualizerSupported) EffectSlider("Virtualizer", virt) { EqualizerManager.setVirtualizer(it) }
                if (!eq.bassSupported || !eq.virtualizerSupported) {
                    Text(
                        "Sebagian efek (Bass Boost / Virtualizer) tidak didukung perangkat ini.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                TextButton(
                    onClick = { EqualizerManager.reset() },
                    enabled = enabled,
                    modifier = Modifier.align(Alignment.End),
                ) {
                    Text("Atur ulang")
                }
            }
        }
    }
}

@Composable
private fun EffectSlider(label: String, value: Int, onChange: (Int) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = 12.dp),
        )
        Slider(value = value.toFloat(), onValueChange = { onChange(it.toInt()) }, valueRange = 0f..1000f, modifier = Modifier.weight(1f))
        Text("${value / 10}%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 8.dp))
    }
}
