package com.voicemagic.ai.core.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.voicemagic.ai.core.data.AppLanguage

fun tr(lang: AppLanguage, fa: String, en: String): String =
    if (lang == AppLanguage.PERSIAN) fa else en

@Composable
fun DualColorWaveform(
    bars: List<Float>,
    modifier: Modifier = Modifier,
    primaryColor: Color = MaterialTheme.colorScheme.secondary,
    accentColor: Color = MaterialTheme.colorScheme.primary
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(96.dp)
    ) {
        if (bars.isEmpty()) return@Canvas
        val barWidth = (size.width / bars.size) * 0.6f
        val gap = (size.width / bars.size) * 0.4f
        val centerY = size.height / 2f
        bars.forEachIndexed { idx, value ->
            val amp = value.coerceIn(0.05f, 1f) * size.height * 0.9f
            val x = idx * (barWidth + gap)
            val color = if (idx % 4 == 2) accentColor else primaryColor
            drawRoundRect(
                color = color,
                topLeft = Offset(x, centerY - amp / 2f),
                size = Size(barWidth, amp),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

@Composable
fun LevelMeterBar(
    label: String,
    level: Float,
    isClipping: Boolean = false,
    modifier: Modifier = Modifier
) {
    val animated by animateFloatAsState(targetValue = (level * 3f).coerceIn(0f, 1f), label = "meter")
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            if (isClipping) {
                Text("CLIP!", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelMedium)
            }
        }
        LinearProgressIndicator(
            progress = { animated },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .padding(top = 4.dp),
            color = if (isClipping) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )
    }
}

@Composable
fun StudioCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            content()
        }
    }
}
