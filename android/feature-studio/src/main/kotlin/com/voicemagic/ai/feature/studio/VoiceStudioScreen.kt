package com.voicemagic.ai.feature.studio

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
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.voicemagic.ai.audio.DspParameters
import com.voicemagic.ai.audio.EffectCategory
import com.voicemagic.ai.audio.VoiceEffectPreset
import com.voicemagic.ai.audio.VoiceEffectsCatalog
import com.voicemagic.ai.core.data.CustomPresetEntity
import com.voicemagic.ai.core.data.UserPreferences
import com.voicemagic.ai.core.ui.StudioCard
import com.voicemagic.ai.core.ui.tr

@Composable
fun VoiceStudioScreen(
    prefs: UserPreferences,
    favoriteIds: Set<String>,
    customPresets: List<CustomPresetEntity>,
    selectedEffectId: String,
    onSelectEffect: (VoiceEffectPreset) -> Unit,
    onPreviewEffect: (VoiceEffectPreset, DspParameters) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onSaveCustomPreset: (name: String, params: DspParameters) -> Unit
) {
    val lang = prefs.language
    var selectedCategory by remember { mutableStateOf<EffectCategory?>(null) }
    var intensity by remember { mutableFloatStateOf(1.0f) }
    var pitchOffset by remember { mutableFloatStateOf(0f) }
    var reverbOffset by remember { mutableFloatStateOf(0f) }

    val allEffects = remember(customPresets) {
        VoiceEffectsCatalog.builtInEffects + customPresets.map { cp ->
            VoiceEffectPreset(
                id = "custom_${cp.id}",
                nameEn = cp.name,
                nameFa = cp.name,
                descEn = "User custom voice profile",
                descFa = "پروفایل صوتی سفارشی کاربر",
                category = EffectCategory.CUSTOM,
                params = DspParameters(
                    pitchSemitones = cp.pitchSemitones,
                    formantShift = cp.formantShift,
                    echoMix = cp.echoMix,
                    reverbMix = cp.reverbMix,
                    ringModHz = cp.ringModHz,
                    eqLowDb = cp.eqLowDb,
                    eqMidDb = cp.eqMidDb,
                    eqHighDb = cp.eqHighDb
                )
            )
        }
    }

    val filtered = allEffects.filter { selectedCategory == null || it.category == selectedCategory }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = tr(lang, "استودیوی افکت‌های صدا", "Voice Effects Studio"),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                        label = { Text(tr(lang, "همه", "All")) }
                    )
                }
                items(EffectCategory.entries) { cat ->
                    val label = when (cat) {
                        EffectCategory.HUMAN -> tr(lang, "انسانی", "Human")
                        EffectCategory.SCIFI_MONSTER -> tr(lang, "علمی‌تخیلی", "Sci-Fi")
                        EffectCategory.FUN_CARTOON -> tr(lang, "کارتونی", "Fun")
                        EffectCategory.STUDIO_SPACE -> tr(lang, "استودیو", "Studio")
                        EffectCategory.CUSTOM -> tr(lang, "سفارشی", "Custom")
                    }
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(label) }
                    )
                }
            }
        }

        item {
            StudioCard {
                Text(
                    text = tr(lang, "تنظیمات دقیق افکت", "Parameter Fine-Tuning"),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text("${tr(lang, "شدت افکت", "Intensity")}: ${(intensity * 100).toInt()}%")
                Slider(value = intensity, onValueChange = { intensity = it }, valueRange = 0f..1f)
                Text("${tr(lang, "تغییر زیر و بمی (Pitch)", "Pitch Offset")}: ${"%.1f".format(pitchOffset)} st")
                Slider(value = pitchOffset, onValueChange = { pitchOffset = it }, valueRange = -12f..12f)
                Text("${tr(lang, "پژواک (Reverb)", "Reverb Boost")}: ${(reverbOffset * 100).toInt()}%")
                Slider(value = reverbOffset, onValueChange = { reverbOffset = it }, valueRange = 0f..0.7f)
                OutlinedButton(
                    onClick = {
                        val base = allEffects.firstOrNull { it.id == selectedEffectId }?.params ?: DspParameters()
                        onSaveCustomPreset(
                            "Custom ${customPresets.size + 1}",
                            base.copy(
                                intensity = intensity,
                                pitchSemitones = (base.pitchSemitones + pitchOffset).coerceIn(-12f, 12f),
                                reverbMix = (base.reverbMix + reverbOffset).coerceIn(0f, 0.8f)
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(tr(lang, "ذخیره به عنوان پروفایل سفارشی", "Save as Custom Profile"))
                }
            }
        }

        items(filtered, key = { it.id }) { effect ->
            val isFav = favoriteIds.contains(effect.id)
            val isSelected = selectedEffectId == effect.id
            val tunedParams = effect.params.copy(
                intensity = intensity,
                pitchSemitones = (effect.params.pitchSemitones + pitchOffset).coerceIn(-12f, 12f),
                reverbMix = (effect.params.reverbMix + reverbOffset).coerceIn(0f, 0.8f)
            )
            StudioCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = tr(lang, effect.nameFa, effect.nameEn),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = tr(lang, effect.descFa, effect.descEn),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = buildString {
                                append(if (effect.isOnlineAi) tr(lang, "آنلاین AI", "Online AI") else tr(lang, "آفلاین", "Offline"))
                                if (effect.isPremium) append(" • PRO")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    IconButton(onClick = { onToggleFavorite(effect.id) }) {
                        Icon(
                            imageVector = if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "Favorite",
                            tint = if (isFav) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onPreviewEffect(effect, tunedParams) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Text(tr(lang, "پیش‌نمایش", "Preview"))
                    }
                    Button(
                        onClick = { onSelectEffect(effect.copy(params = tunedParams)) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (isSelected) tr(lang, "فعال", "Active") else tr(lang, "انتخاب", "Apply"))
                    }
                }
            }
        }
    }
}
