package com.voicemagic.ai.feature.ai

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.voicemagic.ai.core.data.RecordingEntity
import com.voicemagic.ai.core.data.UserPreferences
import com.voicemagic.ai.core.data.VoiceProfileEntity
import com.voicemagic.ai.core.ui.StudioCard
import com.voicemagic.ai.core.ui.tr

@Composable
fun AiVoiceLabScreen(
    prefs: UserPreferences,
    profiles: List<VoiceProfileEntity>,
    recordings: List<RecordingEntity>,
    statusMessage: String,
    isCloudConfigured: Boolean,
    onAcceptConsent: (Boolean) -> Unit,
    onCreateProfile: (name: String, desc: String, pitchBias: Float, formantBias: Float, samplePath: String?) -> Unit,
    onDeleteProfile: (VoiceProfileEntity) -> Unit,
    onPreviewProfile: (VoiceProfileEntity, RecordingEntity?) -> Unit,
    onConvertWithAi: (VoiceProfileEntity, RecordingEntity, useCloud: Boolean) -> Unit
) {
    val lang = prefs.language
    var profileName by remember { mutableStateOf("") }
    var profileDesc by remember { mutableStateOf("") }
    var pitchBias by remember { mutableFloatStateOf(0f) }
    var formantBias by remember { mutableFloatStateOf(0f) }
    var selectedRecording by remember(recordings) { mutableStateOf(recordings.firstOrNull()) }
    var consentChecked by remember(prefs.aiCloudConsentAccepted) { mutableStateOf(prefs.aiCloudConsentAccepted) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = tr(lang, "آزمایشگاه هوش مصنوعی (AI Voice Lab)", "AI Voice Lab"),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (isCloudConfigured) {
                    tr(lang, "سرویس ابری AI متصل است", "Cloud AI Backend Connected")
                } else {
                    tr(lang, "حالت نمایشی محلی (سرور ابری تنظیم نشده است)", "Local Demo Mode (No Cloud AI Server Configured)")
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary
            )
        }

        item {
            StudioCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                    Text(
                        text = tr(lang, "رضایت‌نامه و استفاده مسئولانه از AI", "Explicit Consent & Responsible AI"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = tr(
                        lang,
                        "ساخت پروفایل صوتی و کلون‌سازی فقط برای صدای متعلق به خود شما یا با اجازه صریح صاحب صدا مجاز است. تقلید فریبکارانه افراد واقعی ممنوع است و خروجی‌های هوش مصنوعی برچسب AI دارند.",
                        "Voice cloning is strictly for your own voice or voices with explicit authorization. Deceptive impersonation is prohibited. AI-converted audio is clearly labeled."
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = consentChecked,
                        onCheckedChange = {
                            consentChecked = it
                            onAcceptConsent(it)
                        }
                    )
                    Text(
                        text = tr(lang, "مالکیت/مجوز صدا و ارسال آگاهانه را تایید می‌کنم", "I confirm voice authorization & upload disclosure"),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        item {
            StudioCard {
                Text(tr(lang, "ساخت پروفایل صوتی جدید", "Create Custom Voice Profile"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = profileName,
                    onValueChange = { profileName = it },
                    label = { Text(tr(lang, "نام پروفایل", "Profile Name")) },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = profileDesc,
                    onValueChange = { profileDesc = it },
                    label = { Text(tr(lang, "توضیحات ویژگی‌های صدا", "Voice Characteristics")) },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Text("${tr(lang, "تمایل زیر و بمی", "Pitch Bias")}: ${"%.1f".format(pitchBias)} st")
                Slider(value = pitchBias, onValueChange = { pitchBias = it }, valueRange = -10f..10f)
                Text("${tr(lang, "فرمَنت", "Formant Bias")}: ${"%.2f".format(formantBias)}")
                Slider(value = formantBias, onValueChange = { formantBias = it }, valueRange = -0.8f..0.8f)

                Button(
                    onClick = {
                        if (profileName.isNotBlank() && consentChecked) {
                            onCreateProfile(profileName.trim(), profileDesc.trim(), pitchBias, formantBias, selectedRecording?.filePath)
                            profileName = ""
                            profileDesc = ""
                        }
                    },
                    enabled = consentChecked && profileName.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(tr(lang, "ذخیره پروفایل در آزمایشگاه", "Save Voice Profile"))
                }
            }
        }

        if (statusMessage.isNotBlank()) {
            item {
                StudioCard {
                    Text(statusMessage, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
                }
            }
        }

        items(profiles, key = { it.id }) { profile ->
            StudioCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(profile.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            profile.description.ifBlank { tr(lang, "پروفایل صوتی سفارشی", "Custom AI Profile") },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { onDeleteProfile(profile) }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onPreviewProfile(profile, selectedRecording) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Text(tr(lang, "پیش‌نمایش", "Preview"))
                    }
                    Button(
                        onClick = {
                            selectedRecording?.let { rec ->
                                onConvertWithAi(profile, rec, isCloudConfigured)
                            }
                        },
                        enabled = consentChecked && selectedRecording != null,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            if (isCloudConfigured) tr(lang, "تبدیل ابری AI", "Cloud AI Convert")
                            else tr(lang, "تبدیل آزمایشی (Demo)", "Local Demo Convert")
                        )
                    }
                }
            }
        }
    }
}
