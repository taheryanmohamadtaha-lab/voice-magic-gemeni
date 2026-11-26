package com.voicemagic.ai.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.voicemagic.ai.core.data.AppLanguage
import com.voicemagic.ai.core.data.CreditTransactionEntity
import com.voicemagic.ai.core.data.UserPreferences
import com.voicemagic.ai.core.theme.AccentStyle
import com.voicemagic.ai.core.ui.StudioCard
import com.voicemagic.ai.core.ui.tr

@Composable
fun SettingsScreen(
    prefs: UserPreferences,
    creditHistory: List<CreditTransactionEntity>,
    onToggleTheme: (Boolean) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectAccent: (AccentStyle) -> Unit,
    onSaveBackendUrl: (String) -> Unit,
    onRestorePurchases: () -> Unit,
    onUpgradeDemoOrBilling: () -> Unit,
    onDeleteAllData: () -> Unit
) {
    val lang = prefs.language
    var backendInput by remember(prefs.backendBaseUrl) { mutableStateOf(prefs.backendBaseUrl) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(tr(lang, "تنظیمات و اشتراک", "Settings & Subscription"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }

        item {
            StudioCard {
                Text(tr(lang, "ظاهر و زبان برنامه", "Appearance & Language"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(tr(lang, "تم تاریک (Dark Mode)", "Dark Theme"))
                    Switch(checked = prefs.darkTheme, onCheckedChange = onToggleTheme)
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = prefs.language == AppLanguage.PERSIAN,
                        onClick = { onSelectLanguage(AppLanguage.PERSIAN) },
                        label = { Text("فارسی (RTL)") }
                    )
                    FilterChip(
                        selected = prefs.language == AppLanguage.ENGLISH,
                        onClick = { onSelectLanguage(AppLanguage.ENGLISH) },
                        label = { Text("English (LTR)") }
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(tr(lang, "رنگ اصلی استودیو", "Studio Accent Palette"), style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AccentStyle.entries) { style ->
                        FilterChip(
                            selected = prefs.accentStyle == style,
                            onClick = { onSelectAccent(style) },
                            label = { Text(tr(lang, style.labelFa, style.labelEn)) }
                        )
                    }
                }
            }
        }

        item {
            StudioCard {
                Text(tr(lang, "کیف پول اعتبار و اشتراک پریمیوم", "Credits & Premium Subscription"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (prefs.isPremium) {
                        tr(lang, "وضعیت: حساب پریمیوم فعال • اعتبار: ${prefs.credits}", "Status: Premium Active • Credits: ${prefs.credits}")
                    } else {
                        tr(lang, "وضعیت: نسخه رایگان (تمام افکت‌های آفلاین باز است) • اعتبار AI: ${prefs.credits}", "Status: Free Tier (All offline effects unlocked) • AI Credits: ${prefs.credits}")
                    },
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(onClick = onUpgradeDemoOrBilling, modifier = Modifier.weight(1f)) {
                        Text(tr(lang, "ارتقا به پریمیوم", "Upgrade / Buy"))
                    }
                    OutlinedButton(onClick = onRestorePurchases, modifier = Modifier.weight(1f)) {
                        Text(tr(lang, "بازیابی خرید", "Restore"))
                    }
                }
                if (creditHistory.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(tr(lang, "تاریخچه مصرف اخیر:", "Recent Credit History:"), style = MaterialTheme.typography.labelMedium)
                    creditHistory.take(4).forEach { tx ->
                        Text("• ${tx.actionTitle}: ${if (tx.deltaCredits >= 0) "+${tx.deltaCredits}" else tx.deltaCredits}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        item {
            StudioCard {
                Text(tr(lang, "تنظیمات سرور بک‌اند (اختیاری)", "Backend Server URL (Optional)"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = backendInput,
                    onValueChange = { backendInput = it },
                    label = { Text("https://your-backend.example.com") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { onSaveBackendUrl(backendInput) }, modifier = Modifier.fillMaxWidth()) {
                    Text(tr(lang, "ذخیره آدرس سرور", "Save Server URL"))
                }
            }
        }

        item {
            StudioCard {
                Text(tr(lang, "حریم خصوصی و امنیت داده‌ها", "Privacy & Data Control"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = tr(
                        lang,
                        "تمام پردازش‌های آفلاین روی گوشی انجام می‌شوند. هیچ صدایی بدون اطلاع و تایید شما به سرور ارسال نمی‌شود و کلیدهای API هرگز داخل APK ذخیره نمی‌شوند.",
                        "All offline processing runs locally on-device. No audio is uploaded without your explicit confirmation, and private API keys are never embedded in the APK."
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = onDeleteAllData,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(tr(lang, "حذف کامل داده‌ها و فایل‌های صوتی", "Delete All User Data & Audio"))
                }
            }
        }
    }
}
