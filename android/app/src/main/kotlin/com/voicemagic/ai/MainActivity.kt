package com.voicemagic.ai

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.voicemagic.ai.core.theme.VoiceMagicTheme
import com.voicemagic.ai.core.ui.tr
import com.voicemagic.ai.feature.ai.AiVoiceLabScreen
import com.voicemagic.ai.feature.editor.AudioEditorScreen
import com.voicemagic.ai.feature.home.HomeScreen
import com.voicemagic.ai.feature.library.LibraryScreen
import com.voicemagic.ai.feature.live.LiveModeScreen
import com.voicemagic.ai.feature.settings.SettingsScreen
import com.voicemagic.ai.feature.studio.VoiceStudioScreen
import java.io.File

private enum class NavDest(val route: String, val labelFa: String, val labelEn: String) {
    HOME("home", "خانه", "Home"),
    STUDIO("studio", "افکت", "Studio"),
    LIVE("live", "زنده", "Live"),
    AI("ai", "هوش", "AI Lab"),
    EDITOR("editor", "ویرایش", "Editor"),
    LIBRARY("library", "فایل", "Library"),
    SETTINGS("settings", "تنظیم", "Settings")
}

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            VoiceMagicApp(viewModel = viewModel)
        }
    }
}

@Composable
private fun VoiceMagicApp(viewModel: MainViewModel) {
    val prefs by viewModel.prefs.collectAsState()
    val recordings by viewModel.recordings.collectAsState()
    val profiles by viewModel.voiceProfiles.collectAsState()
    val customPresets by viewModel.customPresets.collectAsState()
    val favoriteIds by viewModel.favoriteIds.collectAsState()
    val creditHistory by viewModel.creditHistory.collectAsState()
    val selectedEffectId by viewModel.selectedEffectId.collectAsState()
    val liveState by viewModel.liveEngine.state.collectAsState()
    val editorState by viewModel.editorState.collectAsState()
    val aiStatus by viewModel.aiStatusMessage.collectAsState()
    val isOnline by viewModel.isOnline.collectAsState()

    val context = androidx.compose.ui.platform.LocalContext.current
    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }
    var showMicRationale by remember { mutableStateOf(false) }

    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasMicPermission = granted
    }
    val audioPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) viewModel.loadUriIntoEditor(uri)
    }

    val layoutDir = if (prefs.language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    VoiceMagicTheme(darkTheme = prefs.darkTheme, accentStyle = prefs.accentStyle) {
        CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
            val navController = rememberNavController()
            val backStack by navController.currentBackStackEntryAsState()
            val currentRoute = backStack?.destination?.route ?: NavDest.HOME.route

            if (showMicRationale) {
                AlertDialog(
                    onDismissRequest = { showMicRationale = false },
                    title = { Text(tr(prefs.language, "دسترسی میکروفون", "Microphone Permission")) },
                    text = {
                        Text(
                            tr(
                                prefs.language,
                                "برای ضبط صدا و تغییر صدای زنده به دسترسی میکروفون نیاز است. هیچ ضبط پنهانی انجام نمی‌شود.",
                                "Microphone access is required for recording and live voice changing. No hidden recording ever occurs."
                            )
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            showMicRationale = false
                            micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }) {
                            Text(tr(prefs.language, "تایید", "Allow"))
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showMicRationale = false }) {
                            Text(tr(prefs.language, "انصراف", "Cancel"))
                        }
                    }
                )
            }

            Scaffold(
                bottomBar = {
                    NavigationBar {
                        NavDest.entries.forEach { dest ->
                            val icon = when (dest) {
                                NavDest.HOME -> Icons.Rounded.Home
                                NavDest.STUDIO -> Icons.Rounded.GraphicEq
                                NavDest.LIVE -> Icons.Rounded.Mic
                                NavDest.AI -> Icons.Rounded.AutoAwesome
                                NavDest.EDITOR -> Icons.Rounded.ContentCut
                                NavDest.LIBRARY -> Icons.Rounded.Folder
                                NavDest.SETTINGS -> Icons.Rounded.Settings
                            }
                            NavigationBarItem(
                                selected = currentRoute == dest.route,
                                onClick = {
                                    navController.navigate(dest.route) {
                                        popUpTo(NavDest.HOME.route) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Icon(icon, contentDescription = dest.labelEn) },
                                label = { Text(tr(prefs.language, dest.labelFa, dest.labelEn), fontSize = 10.sp, maxLines = 1) }
                            )
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    NavHost(navController = navController, startDestination = NavDest.HOME.route) {
                        composable(NavDest.HOME.route) {
                            HomeScreen(
                                prefs = prefs,
                                recordings = recordings,
                                isOnline = isOnline,
                                heroDrawableRes = R.drawable.hero_voice_magic,
                                onNavigateLive = { navController.navigate(NavDest.LIVE.route) },
                                onNavigateStudio = { navController.navigate(NavDest.STUDIO.route) },
                                onNavigateAiLab = { navController.navigate(NavDest.AI.route) },
                                onPlayRecording = { viewModel.playFile(File(it.filePath)) }
                            )
                        }
                        composable(NavDest.STUDIO.route) {
                            VoiceStudioScreen(
                                prefs = prefs,
                                favoriteIds = favoriteIds,
                                customPresets = customPresets,
                                selectedEffectId = selectedEffectId,
                                onSelectEffect = { viewModel.selectEffect(it) },
                                onPreviewEffect = { fx, p -> viewModel.previewEffect(fx, p) },
                                onToggleFavorite = { viewModel.toggleFavorite(it) },
                                onSaveCustomPreset = { n, p -> viewModel.saveCustomPreset(n, p) }
                            )
                        }
                        composable(NavDest.LIVE.route) {
                            LiveModeScreen(
                                prefs = prefs,
                                engineState = liveState,
                                hasMicPermission = hasMicPermission,
                                selectedEffectId = selectedEffectId,
                                onRequestMicPermission = { showMicRationale = true },
                                onStartLive = { viewModel.startLive(it) },
                                onStopAndSave = { viewModel.stopLiveAndSave() },
                                onUpdateParams = { viewModel.liveEngine.updateParameters(it) },
                                onToggleMonitoring = { viewModel.liveEngine.setMonitoring(it) },
                                onRefreshRouting = { viewModel.liveEngine.refreshAudioRouting() }
                            )
                        }
                        composable(NavDest.AI.route) {
                            AiVoiceLabScreen(
                                prefs = prefs,
                                profiles = profiles,
                                recordings = recordings,
                                statusMessage = aiStatus,
                                isCloudConfigured = isOnline,
                                onAcceptConsent = { viewModel.setAiConsent(it) },
                                onCreateProfile = { n, d, p, f, s -> viewModel.createVoiceProfile(n, d, p, f, s) },
                                onDeleteProfile = { viewModel.deleteVoiceProfile(it) },
                                onPreviewProfile = { prof, rec -> viewModel.previewVoiceProfile(prof, rec) },
                                onConvertWithAi = { prof, rec, cloud -> viewModel.convertWithAi(prof, rec, cloud) }
                            )
                        }
                        composable(NavDest.EDITOR.route) {
                            AudioEditorScreen(
                                prefs = prefs,
                                editorState = editorState,
                                bannerDrawableRes = R.drawable.banner_studio_editor,
                                onImportAudio = { audioPickerLauncher.launch("audio/*") },
                                onPlayPreview = { viewModel.editorPlayPreview() },
                                onUndo = { viewModel.editorUndo() },
                                onRedo = { viewModel.editorRedo() },
                                onTrim = { s, e -> viewModel.editorTrim(s, e) },
                                onSplitAndKeepFirst = { viewModel.editorSplitKeepFirst() },
                                onApplyFade = { viewModel.editorApplyFade() },
                                onApplySpeed = { viewModel.editorApplySpeed(it) },
                                onApplyDsp = { viewModel.editorApplyDsp(it) },
                                onMixWithLatestRecording = { viewModel.editorMixWithLatest() },
                                onExportWav = { viewModel.editorExport(asM4a = false) },
                                onExportM4a = { bitRate -> viewModel.editorExport(asM4a = true, bitRate = bitRate) }
                            )
                        }
                        composable(NavDest.LIBRARY.route) {
                            LibraryScreen(
                                prefs = prefs,
                                recordings = recordings,
                                onPlay = { viewModel.playFile(File(it.filePath)) },
                                onShare = { viewModel.shareRecording(it) },
                                onOpenInEditor = {
                                    viewModel.loadRecordingIntoEditor(it)
                                    navController.navigate(NavDest.EDITOR.route)
                                },
                                onDelete = { viewModel.deleteRecording(it) }
                            )
                        }
                        composable(NavDest.SETTINGS.route) {
                            SettingsScreen(
                                prefs = prefs,
                                creditHistory = creditHistory,
                                onToggleTheme = { viewModel.setDarkTheme(it) },
                                onSelectLanguage = { viewModel.setLanguage(it) },
                                onSelectAccent = { viewModel.setAccentStyle(it) },
                                onSaveBackendUrl = { viewModel.setBackendUrl(it) },
                                onRestorePurchases = { viewModel.billingManager.restorePurchases() },
                                onUpgradeDemoOrBilling = {
                                    val product = viewModel.billingManager.state.value.products.firstOrNull()
                                    val activity = context as? android.app.Activity
                                    if (product != null && activity != null) {
                                        viewModel.billingManager.launchPurchase(activity, product)
                                    }
                                },
                                onDeleteAllData = { viewModel.deleteAllUserData() }
                            )
                        }
                    }
                }
            }
        }
    }
}
