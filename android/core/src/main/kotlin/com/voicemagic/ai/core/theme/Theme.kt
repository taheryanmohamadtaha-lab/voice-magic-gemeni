package com.voicemagic.ai.core.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

enum class AccentStyle(val primary: Color, val secondary: Color, val labelEn: String, val labelFa: String) {
    STUDIO_VIOLET(Color(0xFF7C4DFF), Color(0xFFFFC107), "Studio Violet & Gold", "بنفش استودیویی و طلایی"),
    CYBER_CYAN(Color(0xFF00E5FF), Color(0xFF7C4DFF), "Cyber Cyan", "فیروزه‌ای سایبری"),
    NEON_GOLD(Color(0xFFFFB300), Color(0xFFAB47BC), "Warm Studio Gold", "طلایی گرم"),
    EMERALD_PULSE(Color(0xFF00E676), Color(0xFF00B0FF), "Emerald Pulse", "سبز زمردی")
}

@Composable
fun VoiceMagicTheme(
    darkTheme: Boolean = true,
    accentStyle: AccentStyle = AccentStyle.STUDIO_VIOLET,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = accentStyle.primary,
            onPrimary = Color.White,
            secondary = accentStyle.secondary,
            onSecondary = Color(0xFF111219),
            tertiary = Color(0xFF00E5FF),
            background = Color(0xFF111219),
            onBackground = Color(0xFFF3F4F8),
            surface = Color(0xFF1B1D28),
            onSurface = Color(0xFFF3F4F8),
            surfaceVariant = Color(0xFF252838),
            onSurfaceVariant = Color(0xFFB3B8CC),
            error = Color(0xFFFF5252)
        )
    } else {
        lightColorScheme(
            primary = accentStyle.primary,
            onPrimary = Color.White,
            secondary = Color(0xFFD99B00),
            onSecondary = Color.White,
            tertiary = Color(0xFF00838F),
            background = Color(0xFFF5F6FA),
            onBackground = Color(0xFF141622),
            surface = Color.White,
            onSurface = Color(0xFF141622),
            surfaceVariant = Color(0xFFE9ECF5),
            onSurfaceVariant = Color(0xFF4F556B),
            error = Color(0xFFD32F2F)
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
