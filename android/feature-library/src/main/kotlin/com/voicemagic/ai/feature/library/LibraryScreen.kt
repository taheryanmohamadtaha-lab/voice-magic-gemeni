package com.voicemagic.ai.feature.library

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
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.voicemagic.ai.core.data.RecordingEntity
import com.voicemagic.ai.core.data.UserPreferences
import com.voicemagic.ai.core.ui.StudioCard
import com.voicemagic.ai.core.ui.tr

@Composable
fun LibraryScreen(
    prefs: UserPreferences,
    recordings: List<RecordingEntity>,
    onPlay: (RecordingEntity) -> Unit,
    onShare: (RecordingEntity) -> Unit,
    onOpenInEditor: (RecordingEntity) -> Unit,
    onDelete: (RecordingEntity) -> Unit
) {
    val lang = prefs.language
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = tr(lang, "کتابخانه من", "My Library"),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${recordings.size} ${tr(lang, "فایل صوتی ذخیره شده", "saved audio files")}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (recordings.isEmpty()) {
            item {
                StudioCard {
                    Text(
                        text = tr(lang, "کتابخانه خالی است. اولین صدای خود را ضبط یا ویرایش کنید.", "Your library is empty. Record or export audio to see it here."),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        } else {
            items(recordings, key = { it.id }) { item ->
                StudioCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                buildString {
                                    append("${item.durationMs / 1000}s • ${item.effectId}")
                                    if (item.isAiGenerated) append(" • AI")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        Row {
                            IconButton(onClick = { onPlay(item) }) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = "Play")
                            }
                            IconButton(onClick = { onOpenInEditor(item) }) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit")
                            }
                            IconButton(onClick = { onShare(item) }) {
                                Icon(Icons.Rounded.Share, contentDescription = "Share")
                            }
                            IconButton(onClick = { onDelete(item) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
}
