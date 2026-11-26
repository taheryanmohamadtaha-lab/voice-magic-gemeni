package com.voicemagic.ai.feature.editor

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Redo
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.voicemagic.ai.audio.DspParameters
import com.voicemagic.ai.core.data.UserPreferences
import com.voicemagic.ai.core.ui.DualColorWaveform
import com.voicemagic.ai.core.ui.StudioCard
import com.voicemagic.ai.core.ui.tr

data class EditorUiState(
    val projectTitle: String = "Untitled Project",
    val durationMs: Long = 0L,
    val waveformBars: List<Float> = List(60) { 0.1f },
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val hasLoadedAudio: Boolean = false,
    val statusText: String = ""
)

@Composable
fun AudioEditorScreen(
    prefs: UserPreferences,
    editorState: EditorUiState,
    bannerDrawableRes: Int,
    onImportAudio: () -> Unit,
    onPlayPreview: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onTrim: (startRatio: Float, endRatio: Float) -> Unit,
    onSplitAndKeepFirst: () -> Unit,
    onApplyFade: () -> Unit,
    onApplySpeed: (Float) -> Unit,
    onApplyDsp: (DspParameters) -> Unit,
    onMixWithLatestRecording: () -> Unit,
    onExportWav: () -> Unit,
    onExportM4a: (bitRate: Int) -> Unit
) {
    val lang = prefs.language
    var trimStart by remember { mutableFloatStateOf(0f) }
    var trimEnd by remember { mutableFloatStateOf(1f) }
    var volume by remember { mutableFloatStateOf(1f) }
    var speed by remember { mutableFloatStateOf(1f) }
    var pitch by remember { mutableFloatStateOf(0f) }
    var eqLow by remember { mutableFloatStateOf(0f) }
    var eqMid by remember { mutableFloatStateOf(0f) }
    var eqHigh by remember { mutableFloatStateOf(0f) }
    var reverb by remember { mutableFloatStateOf(0f) }
    var echo by remember { mutableFloatStateOf(0f) }
    var noiseReduce by remember { mutableStateOf(false) }
    var highQualityExport by remember { mutableStateOf(true) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Image(
                painter = painterResource(id = bannerDrawableRes),
                contentDescription = "Audio Studio Banner",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
                    .clip(RoundedCornerShape(18.dp)),
                contentScale = ContentScale.Crop
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(tr(lang, "ویرایشگر حرفه‌ای صدا", "Audio Studio Editor"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("${editorState.projectTitle} • ${editorState.durationMs / 1000}s", style = MaterialTheme.typography.labelMedium)
                }
                Row {
                    IconButton(onClick = onUndo, enabled = editorState.canUndo) {
                        Icon(Icons.Rounded.Undo, contentDescription = "Undo")
                    }
                    IconButton(onClick = onRedo, enabled = editorState.canRedo) {
                        Icon(Icons.Rounded.Redo, contentDescription = "Redo")
                    }
                }
            }
        }

        item {
            StudioCard {
                DualColorWaveform(bars = editorState.waveformBars)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onImportAudio, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.FileOpen, contentDescription = null)
                        Text(tr(lang, "وارد کردن صدا", "Import"))
                    }
                    Button(onClick = onPlayPreview, enabled = editorState.hasLoadedAudio, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Text(tr(lang, "پخش", "Play"))
                    }
                }
                if (editorState.statusText.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(editorState.statusText, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                }
            }
        }

        item {
            StudioCard {
                Text(tr(lang, "برش، تقسیم، میکس و محو شدن", "Trim, Split, Mix & Fade"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text("${tr(lang, "شروع برش", "Trim Start")}: ${(trimStart * 100).toInt()}%  |  ${tr(lang, "پایان برش", "Trim End")}: ${(trimEnd * 100).toInt()}%")
                Slider(value = trimStart, onValueChange = { if (it < trimEnd - 0.05f) trimStart = it }, valueRange = 0f..0.95f)
                Slider(value = trimEnd, onValueChange = { if (it > trimStart + 0.05f) trimEnd = it }, valueRange = 0.05f..1f)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { onTrim(trimStart, trimEnd) }, enabled = editorState.hasLoadedAudio, modifier = Modifier.weight(1f)) {
                        Text(tr(lang, "برش (Trim)", "Trim"))
                    }
                    OutlinedButton(onClick = onSplitAndKeepFirst, enabled = editorState.hasLoadedAudio, modifier = Modifier.weight(1f)) {
                        Text(tr(lang, "تقسیم (Split)", "Split"))
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onApplyFade, enabled = editorState.hasLoadedAudio, modifier = Modifier.weight(1f)) {
                        Text(tr(lang, "محو ابتدا/انتها", "Fade In/Out"))
                    }
                    OutlinedButton(onClick = onMixWithLatestRecording, enabled = editorState.hasLoadedAudio, modifier = Modifier.weight(1f)) {
                        Text(tr(lang, "میکس چندلایه", "Mix Track"))
                    }
                }
            }
        }

        item {
            StudioCard {
                Text(tr(lang, "اکولایزر، سرعت، زیر و بمی و افکت‌ها", "EQ, Speed, Pitch & FX"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text("${tr(lang, "حجم صدا", "Volume")}: ${(volume * 100).toInt()}%")
                Slider(value = volume, onValueChange = { volume = it }, valueRange = 0.2f..2.0f)
                Text("${tr(lang, "سرعت پخش", "Speed")}: ${"%.2f".format(speed)}x")
                Slider(value = speed, onValueChange = { speed = it }, valueRange = 0.5f..2.0f)
                Text("${tr(lang, "زیر و بمی (Pitch)", "Pitch")}: ${"%.1f".format(pitch)} st")
                Slider(value = pitch, onValueChange = { pitch = it }, valueRange = -12f..12f)
                Text("${tr(lang, "باس (Low EQ)", "EQ Low")}: ${"%.1f".format(eqLow)} dB")
                Slider(value = eqLow, onValueChange = { eqLow = it }, valueRange = -12f..12f)
                Text("${tr(lang, "میانی (Mid EQ)", "EQ Mid")}: ${"%.1f".format(eqMid)} dB")
                Slider(value = eqMid, onValueChange = { eqMid = it }, valueRange = -12f..12f)
                Text("${tr(lang, "زیر (High EQ)", "EQ High")}: ${"%.1f".format(eqHigh)} dB")
                Slider(value = eqHigh, onValueChange = { eqHigh = it }, valueRange = -12f..12f)
                Text("${tr(lang, "اکو", "Echo")}: ${(echo * 100).toInt()}%  |  ${tr(lang, "ریورب", "Reverb")}: ${(reverb * 100).toInt()}%")
                Slider(value = echo, onValueChange = { echo = it }, valueRange = 0f..0.7f)
                Slider(value = reverb, onValueChange = { reverb = it }, valueRange = 0f..0.7f)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { onApplySpeed(speed) }, enabled = editorState.hasLoadedAudio, modifier = Modifier.weight(1f)) {
                        Text(tr(lang, "اعمال سرعت", "Apply Speed"))
                    }
                    Button(
                        onClick = {
                            onApplyDsp(
                                DspParameters(
                                    pitchSemitones = pitch,
                                    eqLowDb = eqLow,
                                    eqMidDb = eqMid,
                                    eqHighDb = eqHigh,
                                    echoMix = echo,
                                    reverbMix = reverb,
                                    noiseGateThreshold = if (noiseReduce) 0.015f else 0f,
                                    outputGain = volume
                                )
                            )
                        },
                        enabled = editorState.hasLoadedAudio,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(tr(lang, "اعمال EQ و افکت", "Apply DSP"))
                    }
                }
            }
        }

        item {
            StudioCard {
                Text(tr(lang, "خروجی و ذخیره پروژه", "Export Processed Audio"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(onClick = onExportWav, enabled = editorState.hasLoadedAudio, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.Save, contentDescription = null)
                        Text(tr(lang, "خروجی WAV", "Export WAV"))
                    }
                    OutlinedButton(
                        onClick = { onExportM4a(if (highQualityExport) 192_000 else 128_000) },
                        enabled = editorState.hasLoadedAudio,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(tr(lang, "خروجی M4A", "Export M4A"))
                    }
                }
            }
        }
    }
}
