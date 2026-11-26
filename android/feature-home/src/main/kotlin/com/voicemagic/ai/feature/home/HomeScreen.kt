package com.voicemagic.ai.feature.home

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.voicemagic.ai.audio.VoiceEffectsCatalog
import com.voicemagic.ai.core.data.RecordingEntity
import com.voicemagic.ai.core.data.UserPreferences
import com.voicemagic.ai.core.ui.DualColorWaveform
import com.voicemagic.ai.core.ui.StudioCard
import com.voicemagic.ai.core.ui.tr
import kotlin.math.sin

@Composable
fun HomeScreen(
    prefs: UserPreferences,
    recordings: List<RecordingEntity>,
    isOnline: Boolean,
    heroDrawableRes: Int,
    onNavigateLive: () -> Unit,
    onNavigateStudio: (String?) -> Unit,
    onNavigateAiLab: () -> Unit,
    onPlayRecording: (RecordingEntity) -> Unit
) {
    val lang = prefs.language
    val transition = rememberInfiniteTransition(label = "home_wave")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 6.28f,
        animationSpec = infiniteRepeatable(tween(2200), RepeatMode.Restart),
        label = "phase"
    )
    val animatedBars = List(36) { idx ->
        (0.25f + 0.65f * kotlin.math.abs(sin(phase + idx * 0.35f))).coerceIn(0.1f, 1f)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Image(
                        painter = painterResource(id = heroDrawableRes),
                        contentDescription = "Voice Magic AI",
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(14.dp)),
                        contentScale = ContentScale.Crop
                    )
                    Column {
                        Text(
                            text = "Voice Magic AI",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isOnline) tr(lang, "حالت ترکیبی (آنلاین + آفلاین)", "Hybrid Mode (Online + Offline)")
                            else tr(lang, "حالت آفلاین فعال (DSP محلی)", "Offline Mode Active (Local DSP)"),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }
                AssistChip(
                    onClick = onNavigateAiLab,
                    label = {
                        Text(
                            if (prefs.isPremium) tr(lang, "پریمیوم", "PRO")
                            else "${prefs.credits} ${tr(lang, "اعتبار", "Credits")}"
                        )
                    }
                )
            }
        }

        item {
            StudioCard {
                Text(
                    text = tr(lang, "استودیوی هوشمند تغییر صدا", "AI-Powered Voice Studio"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(8.dp))
                DualColorWaveform(bars = animatedBars)
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onNavigateLive,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                    ) {
                        Icon(Icons.Rounded.Mic, contentDescription = null)
                        Spacer(Modifier.size(6.dp))
                        Text(tr(lang, "تغییر صدای زنده", "Live Mode"), color = MaterialTheme.colorScheme.onSecondary)
                    }
                    OutlinedButton(
                        onClick = { onNavigateStudio(null) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.GraphicEq, contentDescription = null)
                        Spacer(Modifier.size(6.dp))
                        Text(tr(lang, "افکت‌ها", "Studio"))
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onNavigateAiLab,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                    Spacer(Modifier.size(6.dp))
                    Text(tr(lang, "آزمایشگاه هوش مصنوعی (AI Voice Lab)", "Open AI Voice Lab"))
                }
            }
        }

        item {
            Text(
                text = tr(lang, "افکت‌های پرکاربرد", "Recently Used Effects"),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(8.dp))
            val recents = prefs.recentEffectIds.mapNotNull { id ->
                VoiceEffectsCatalog.builtInEffects.firstOrNull { it.id == id }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(recents) { effect ->
                    StudioCard(
                        modifier = Modifier
                            .size(width = 165.dp, height = 104.dp)
                            .clickable { onNavigateStudio(effect.id) }
                    ) {
                        Text(
                            text = tr(lang, effect.nameFa, effect.nameEn),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (effect.isOnlineAi) tr(lang, "آنلاین AI", "Online AI") else tr(lang, "آفلاین", "Offline"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = tr(lang, "ضبط‌های اخیر", "Recent Recordings"),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }

        if (recordings.isEmpty()) {
            item {
                StudioCard {
                    Text(
                        text = tr(lang, "هنوز صدایی ضبط نشده است. از بخش Live Mode شروع کنید.", "No recordings yet. Start in Live Mode or Audio Editor."),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(recordings.take(4)) { rec ->
                StudioCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(rec.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${rec.durationMs / 1000}s • ${rec.effectId}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(onClick = { onPlayRecording(rec) }) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                            Text(tr(lang, "پخش", "Play"))
                        }
                    }
                }
            }
        }
    }
}
