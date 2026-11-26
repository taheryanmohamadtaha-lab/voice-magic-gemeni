package com.voicemagic.ai.feature.live

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.voicemagic.ai.audio.DspParameters
import com.voicemagic.ai.audio.LiveEngineState
import com.voicemagic.ai.audio.VoiceEffectsCatalog
import com.voicemagic.ai.core.data.UserPreferences
import com.voicemagic.ai.core.ui.DualColorWaveform
import com.voicemagic.ai.core.ui.LevelMeterBar
import com.voicemagic.ai.core.ui.StudioCard
import com.voicemagic.ai.core.ui.tr

@Composable
fun LiveModeScreen(
    prefs: UserPreferences,
    engineState: LiveEngineState,
    hasMicPermission: Boolean,
    selectedEffectId: String,
    onRequestMicPermission: () -> Unit,
    onStartLive: (DspParameters) -> Unit,
    onStopAndSave: () -> Unit,
    onUpdateParams: (DspParameters) -> Unit,
    onToggleMonitoring: (Boolean) -> Unit,
    onRefreshRouting: () -> Unit
) {
    val lang = prefs.language
    var currentEffectId by remember(selectedEffectId) { mutableStateOf(selectedEffectId) }
    val basePreset = VoiceEffectsCatalog.builtInEffects.firstOrNull { it.id == currentEffectId }
        ?: VoiceEffectsCatalog.builtInEffects.first()

    var pitch by remember(currentEffectId) { mutableFloatStateOf(basePreset.params.pitchSemitones) }
    var formant by remember(currentEffectId) { mutableFloatStateOf(basePreset.params.formantShift) }
    var echoMix by remember(currentEffectId) { mutableFloatStateOf(basePreset.params.echoMix) }
    var reverbMix by remember(currentEffectId) { mutableFloatStateOf(basePreset.params.reverbMix) }
    var noiseSuppression by remember { mutableStateOf(true) }
    var muted by remember { mutableStateOf(false) }

    fun buildParams(): DspParameters = basePreset.params.copy(
        pitchSemitones = pitch,
        formantShift = formant,
        echoMix = echoMix,
        reverbMix = reverbMix,
        noiseGateThreshold = if (noiseSuppression) 0.015f else 0f,
        muted = muted
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = tr(lang, "تغییر صدای زنده (Live Mode)", "Live Voice Changer"),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${engineState.sampleRate} Hz • ${engineState.routeInfo.activeOutputLabel} • " +
                    if (engineState.isUsingAAudio) "Native C++ DSP" else "Kotlin Fallback",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.tertiary
            )
        }

        item {
            StudioCard {
                DualColorWaveform(bars = engineState.waveformBars)
                Spacer(Modifier.height(8.dp))
                val secs = engineState.elapsedMs / 1000
                Text(
                    text = String.format("%02d:%02d", secs / 60, secs % 60),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                LevelMeterBar(
                    label = tr(lang, "سطح ورودی میکروفون", "Input Level"),
                    level = engineState.meters.inputRms
                )
                Spacer(Modifier.height(6.dp))
                LevelMeterBar(
                    label = tr(lang, "سطح خروجی پردازش‌شده", "Output Level"),
                    level = engineState.meters.outputRms,
                    isClipping = engineState.meters.clipping
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            if (!hasMicPermission) {
                                onRequestMicPermission()
                            } else if (engineState.isRunning) {
                                onStopAndSave()
                            } else {
                                onStartLive(buildParams())
                            }
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (engineState.isRunning) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
                        )
                    ) {
                        Icon(if (engineState.isRunning) Icons.Rounded.Stop else Icons.Rounded.Mic, contentDescription = null)
                        Text(
                            if (!hasMicPermission) tr(lang, "اجازه میکروفون", "Grant Mic")
                            else if (engineState.isRunning) tr(lang, "توقف و ذخیره", "Stop & Save")
                            else tr(lang, "شروع زنده", "Start Live")
                        )
                    }
                    OutlinedButton(onClick = {
                        muted = !muted
                        onUpdateParams(buildParams())
                    }) {
                        Icon(if (muted) Icons.Rounded.MicOff else Icons.Rounded.Mic, contentDescription = null)
                        Text(if (muted) tr(lang, "بی‌صدا", "Muted") else tr(lang, "قطع صدا", "Mute"))
                    }
                }
            }
        }

        item {
            Text(tr(lang, "انتخاب افکت در لحظه", "Live Effect Selector"), style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(VoiceEffectsCatalog.builtInEffects.filter { !it.isOnlineAi }) { fx ->
                    FilterChip(
                        selected = currentEffectId == fx.id,
                        onClick = {
                            currentEffectId = fx.id
                            pitch = fx.params.pitchSemitones
                            formant = fx.params.formantShift
                            echoMix = fx.params.echoMix
                            reverbMix = fx.params.reverbMix
                            onUpdateParams(fx.params.copy(muted = muted, noiseGateThreshold = if (noiseSuppression) 0.015f else 0f))
                        },
                        label = { Text(tr(lang, fx.nameFa, fx.nameEn)) }
                    )
                }
            }
        }

        item {
            StudioCard {
                Text("${tr(lang, "زیر و بمی (Pitch)", "Pitch")}: ${"%.1f".format(pitch)} st")
                Slider(value = pitch, onValueChange = { pitch = it; onUpdateParams(buildParams()) }, valueRange = -12f..12f)
                Text("${tr(lang, "فرمَنت (Formant)", "Formant")}: ${"%.2f".format(formant)}")
                Slider(value = formant, onValueChange = { formant = it; onUpdateParams(buildParams()) }, valueRange = -1f..1f)
                Text("${tr(lang, "اکو (Echo)", "Echo")}: ${(echoMix * 100).toInt()}%")
                Slider(value = echoMix, onValueChange = { echoMix = it; onUpdateParams(buildParams()) }, valueRange = 0f..0.8f)
                Text("${tr(lang, "ریورب (Reverb)", "Reverb")}: ${(reverbMix * 100).toInt()}%")
                Slider(value = reverbMix, onValueChange = { reverbMix = it; onUpdateParams(buildParams()) }, valueRange = 0f..0.8f)

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(tr(lang, "مانیتورینگ هدفون", "Headphone Monitoring"))
                    Switch(checked = engineState.isMonitoring, onCheckedChange = onToggleMonitoring)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(tr(lang, "کاهش نویز محیط", "Noise Suppression"))
                    Switch(checked = noiseSuppression, onCheckedChange = {
                        noiseSuppression = it
                        onUpdateParams(buildParams())
                    })
                }
            }
        }

        item {
            StudioCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Headphones, contentDescription = null)
                    Text(
                        text = tr(lang, "سازگاری بازی، چت و مسیر صوتی", "Gaming, Chat & Audio Routing Guide"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = tr(
                        lang,
                        "اندروید به برنامه‌های عادی اجازه جایگزینی مستقیم میکروفون سیستم در تماس‌های تلفنی یا بازی‌ها را نمی‌دهد. برای استفاده در بازی/چت می‌توانید: ۱) صدای پردازش‌شده را با هدفون سیمی/USB مانیتور کنید یا از کارت صدای اکسترنال استفاده کنید، ۲) فایل نهایی را ذخیره کرده و با دکمه Share در پیام‌رسان‌ها بفرستید.",
                        "Android does not allow standard apps to inject audio into the system microphone for arbitrary calls or games. Supported workflows: (1) Monitor via Wired/USB audio or external loopback interface, or (2) Save and share processed clips directly via Android Share."
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onRefreshRouting, modifier = Modifier.fillMaxWidth()) {
                    Text(tr(lang, "بروزرسانی وضعیت هدفون / بلوتوث / USB", "Refresh Audio Routing"))
                }
            }
        }
    }
}
