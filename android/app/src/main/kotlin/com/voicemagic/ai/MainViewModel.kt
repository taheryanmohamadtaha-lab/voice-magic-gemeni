package com.voicemagic.ai

import android.app.Application
import android.content.Intent
import android.media.MediaPlayer
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.voicemagic.ai.audio.DspParameters
import com.voicemagic.ai.audio.LiveAudioEngine
import com.voicemagic.ai.audio.VoiceEffectPreset
import com.voicemagic.ai.audio.WavAudioProcessor
import com.voicemagic.ai.audio.WavData
import com.voicemagic.ai.core.billing.BillingManager
import com.voicemagic.ai.core.data.AppDatabase
import com.voicemagic.ai.core.data.AppLanguage
import com.voicemagic.ai.core.data.CreditTransactionEntity
import com.voicemagic.ai.core.data.CustomPresetEntity
import com.voicemagic.ai.core.data.FavoriteEffectEntity
import com.voicemagic.ai.core.data.PreferencesRepository
import com.voicemagic.ai.core.data.RecordingEntity
import com.voicemagic.ai.core.data.UserPreferences
import com.voicemagic.ai.core.data.VoiceProfileEntity
import com.voicemagic.ai.core.network.AiConversionResult
import com.voicemagic.ai.core.network.BackendClientFactory
import com.voicemagic.ai.core.network.BackendCloudAiProvider
import com.voicemagic.ai.core.network.LocalDemoAiProvider
import com.voicemagic.ai.core.network.PurchaseVerifyRequest
import com.voicemagic.ai.core.theme.AccentStyle
import com.voicemagic.ai.feature.editor.EditorUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import kotlin.math.sin

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val ctx = application.applicationContext
    private val db = AppDatabase.getInstance(ctx)
    private val prefsRepo = PreferencesRepository(ctx)
    val liveEngine = LiveAudioEngine(ctx)

    val prefs: StateFlow<UserPreferences> = prefsRepo.preferences
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserPreferences())

    val recordings = db.recordingDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val voiceProfiles = db.voiceProfileDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val customPresets = db.customPresetDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val favoriteIds = db.favoriteEffectDao().observeIds()
        .map { it.toSet() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    val creditHistory = db.creditHistoryDao().observeRecent()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _selectedEffectId = MutableStateFlow("natural")
    val selectedEffectId: StateFlow<String> = _selectedEffectId.asStateFlow()

    private val _aiStatusMessage = MutableStateFlow("")
    val aiStatusMessage: StateFlow<String> = _aiStatusMessage.asStateFlow()

    private val _isOnline = MutableStateFlow(false)
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    private val _editorState = MutableStateFlow(EditorUiState())
    val editorState: StateFlow<EditorUiState> = _editorState.asStateFlow()

    private var currentEditorWav: WavData? = null
    private val undoStack = ArrayDeque<WavData>()
    private val redoStack = ArrayDeque<WavData>()
    private var mediaPlayer: MediaPlayer? = null

    val billingManager = BillingManager(ctx) { productId, token ->
        viewModelScope.launch(Dispatchers.IO) {
            val api = BackendClientFactory.create(prefs.value.backendBaseUrl)
            if (api != null) {
                runCatching {
                    val res = api.verifyPurchase(PurchaseVerifyRequest(token, productId, "local_user"))
                    if (res.valid) {
                        prefsRepo.setPremium(res.is_premium)
                        prefsRepo.updateCredits(res.total_credits)
                        db.creditHistoryDao().insert(CreditTransactionEntity(actionTitle = "Play Purchase: $productId", deltaCredits = res.credits_added))
                    }
                }
            }
        }
    }

    init {
        billingManager.connect()
        checkBackendHealth()
    }

    fun checkBackendHealth() {
        viewModelScope.launch(Dispatchers.IO) {
            val url = prefsRepo.preferences.first().backendBaseUrl
            val api = BackendClientFactory.create(url)
            _isOnline.value = try {
                api?.health()?.cloud_ai_configured == true
            } catch (_: Exception) {
                false
            }
        }
    }

    fun selectEffect(preset: VoiceEffectPreset) {
        _selectedEffectId.value = preset.id
        liveEngine.updateParameters(preset.params)
        viewModelScope.launch { prefsRepo.addRecentEffect(preset.id) }
    }

    fun previewEffect(preset: VoiceEffectPreset, params: DspParameters) {
        viewModelScope.launch(Dispatchers.IO) {
            val source = recordings.value.firstOrNull()?.let { File(it.filePath) }?.takeIf { it.exists() }
            val wav = if (source != null) {
                WavAudioProcessor.readWav(source)
            } else {
                // Generate a short 1.2s harmonic vocal-like test tone when no recording exists yet
                val sr = 48000
                val n = (sr * 1.2).toInt()
                WavData(
                    FloatArray(n) { i ->
                        val t = i.toDouble() / sr
                        (0.35 * sin(2.0 * Math.PI * 185.0 * t) + 0.18 * sin(2.0 * Math.PI * 370.0 * t)).toFloat()
                    },
                    sr
                )
            }
            val processed = WavAudioProcessor.applyEffect(wav, params)
            val previewFile = File(ctx.cacheDir, "preview_${preset.id}.wav")
            WavAudioProcessor.writeWav(previewFile, processed)
            playFile(previewFile)
        }
    }

    fun toggleFavorite(effectId: String) {
        viewModelScope.launch {
            if (favoriteIds.value.contains(effectId)) {
                db.favoriteEffectDao().remove(effectId)
            } else {
                db.favoriteEffectDao().add(FavoriteEffectEntity(effectId))
            }
        }
    }

    fun saveCustomPreset(name: String, params: DspParameters) {
        viewModelScope.launch {
            db.customPresetDao().insert(
                CustomPresetEntity(
                    name = name,
                    pitchSemitones = params.pitchSemitones,
                    formantShift = params.formantShift,
                    echoMix = params.echoMix,
                    reverbMix = params.reverbMix,
                    ringModHz = params.ringModHz,
                    eqLowDb = params.eqLowDb,
                    eqMidDb = params.eqMidDb,
                    eqHighDb = params.eqHighDb
                )
            )
        }
    }

    fun startLive(params: DspParameters) {
        liveEngine.updateParameters(params)
        ContextCompat.startForegroundService(ctx, Intent(ctx, LiveRecordingService::class.java))
        liveEngine.start(viewModelScope, enableMonitoring = true)
    }

    fun stopLiveAndSave() {
        ctx.stopService(Intent(ctx, LiveRecordingService::class.java))
        val outDir = File(ctx.filesDir, "recordings").apply { mkdirs() }
        val file = File(outDir, "live_${System.currentTimeMillis()}.wav")
        val saved = liveEngine.stopAndSaveWav(file)
        if (saved != null && saved.exists()) {
            viewModelScope.launch(Dispatchers.IO) {
                val wav = WavAudioProcessor.readWav(saved)
                db.recordingDao().insert(
                    RecordingEntity(
                        title = "Recording ${recordings.value.size + 1}",
                        filePath = saved.absolutePath,
                        effectId = _selectedEffectId.value,
                        durationMs = wav.durationMs,
                        sampleRate = wav.sampleRate
                    )
                )
            }
        }
    }

    fun playFile(file: File) {
        if (!file.exists()) return
        viewModelScope.launch(Dispatchers.Main) {
            mediaPlayer?.release()
            mediaPlayer = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                prepare()
                start()
            }
        }
    }

    fun shareRecording(item: RecordingEntity) {
        val file = File(item.filePath)
        if (!file.exists()) return
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "audio/*"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        ctx.startActivity(Intent.createChooser(shareIntent, item.title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun deleteRecording(item: RecordingEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            File(item.filePath).delete()
            db.recordingDao().delete(item)
        }
    }

    fun createVoiceProfile(name: String, desc: String, pitchBias: Float, formantBias: Float, samplePath: String?) {
        viewModelScope.launch {
            db.voiceProfileDao().insert(
                VoiceProfileEntity(
                    name = name,
                    description = desc,
                    samplePath = samplePath,
                    pitchBias = pitchBias,
                    formantBias = formantBias,
                    consentAccepted = true
                )
            )
            _aiStatusMessage.value = "Profile '$name' saved."
        }
    }

    fun deleteVoiceProfile(profile: VoiceProfileEntity) {
        viewModelScope.launch { db.voiceProfileDao().delete(profile) }
    }

    fun previewVoiceProfile(profile: VoiceProfileEntity, recording: RecordingEntity?) {
        val target = recording?.let { File(it.filePath) }?.takeIf { it.exists() } ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val out = File(ctx.cacheDir, "ai_preview_${profile.id}.wav")
            val result = LocalDemoAiProvider().convert(
                inputWav = target,
                outputWav = out,
                profileName = profile.name,
                pitchBias = profile.pitchBias,
                formantBias = profile.formantBias,
                consentConfirmed = true
            )
            if (result is AiConversionResult.Success) {
                playFile(result.outputFile)
            }
        }
    }

    fun convertWithAi(profile: VoiceProfileEntity, recording: RecordingEntity, useCloud: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val inFile = File(recording.filePath)
            if (!inFile.exists()) return@launch
            val outDir = File(ctx.filesDir, "recordings").apply { mkdirs() }
            val outFile = File(outDir, "ai_${profile.name}_${System.currentTimeMillis()}.wav")
            val provider = if (useCloud) BackendCloudAiProvider(prefs.value.backendBaseUrl) else LocalDemoAiProvider()
            when (val res = provider.convert(inFile, outFile, profile.name, profile.pitchBias, profile.formantBias, prefs.value.aiCloudConsentAccepted)) {
                is AiConversionResult.Success -> {
                    val wav = WavAudioProcessor.readWav(res.outputFile)
                    db.recordingDao().insert(
                        RecordingEntity(
                            title = "AI: ${profile.name}",
                            filePath = res.outputFile.absolutePath,
                            effectId = res.providerLabel,
                            durationMs = wav.durationMs,
                            isAiGenerated = true
                        )
                    )
                    if (!res.isDemoMode) {
                        val nextCredits = (prefs.value.credits - 2).coerceAtLeast(0)
                        prefsRepo.updateCredits(nextCredits)
                        db.creditHistoryDao().insert(CreditTransactionEntity(actionTitle = "AI Convert: ${profile.name}", deltaCredits = -2))
                    }
                    _aiStatusMessage.value = res.message
                }
                is AiConversionResult.Unavailable -> {
                    _aiStatusMessage.value = if (prefs.value.language == AppLanguage.PERSIAN) res.reasonFa else res.reasonEn
                }
            }
        }
    }

    fun loadUriIntoEditor(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val temp = File(ctx.cacheDir, "imported_${System.currentTimeMillis()}.tmp")
            ctx.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(temp).use { output -> input.copyTo(output) }
            }
            runCatching {
                val wav = WavAudioProcessor.decodeCompressedToWav(temp)
                setEditorAudio(wav, "Imported Clip")
            }.onFailure {
                _editorState.value = _editorState.value.copy(statusText = "Import failed: ${it.localizedMessage}")
            }
        }
    }

    fun loadRecordingIntoEditor(rec: RecordingEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val f = File(rec.filePath)
            if (f.exists()) {
                setEditorAudio(WavAudioProcessor.readWav(f), rec.title)
            }
        }
    }

    private fun setEditorAudio(wav: WavData, title: String) {
        currentEditorWav?.let { undoStack.addLast(it) }
        redoStack.clear()
        currentEditorWav = wav
        updateEditorUi(title, "Loaded ${wav.durationMs / 1000}s")
    }

    private fun mutateEditor(actionLabel: String, transform: (WavData) -> WavData) {
        val cur = currentEditorWav ?: return
        viewModelScope.launch(Dispatchers.IO) {
            undoStack.addLast(cur)
            redoStack.clear()
            currentEditorWav = transform(cur)
            updateEditorUi(_editorState.value.projectTitle, actionLabel)
        }
    }

    private fun updateEditorUi(title: String, status: String) {
        val wav = currentEditorWav
        _editorState.value = EditorUiState(
            projectTitle = title,
            durationMs = wav?.durationMs ?: 0L,
            waveformBars = if (wav != null) WavAudioProcessor.extractWaveformPeaks(wav, 60) else List(60) { 0.1f },
            canUndo = undoStack.isNotEmpty(),
            canRedo = redoStack.isNotEmpty(),
            hasLoadedAudio = wav != null,
            statusText = status
        )
    }

    fun editorUndo() {
        val prev = undoStack.removeLastOrNull() ?: return
        currentEditorWav?.let { redoStack.addLast(it) }
        currentEditorWav = prev
        updateEditorUi(_editorState.value.projectTitle, "Undone")
    }

    fun editorRedo() {
        val next = redoStack.removeLastOrNull() ?: return
        currentEditorWav?.let { undoStack.addLast(it) }
        currentEditorWav = next
        updateEditorUi(_editorState.value.projectTitle, "Redone")
    }

    fun editorTrim(startRatio: Float, endRatio: Float) {
        mutateEditor("Trimmed") { wav ->
            val startMs = (wav.durationMs * startRatio).toLong()
            val endMs = (wav.durationMs * endRatio).toLong()
            WavAudioProcessor.trim(wav, startMs, endMs)
        }
    }

    fun editorSplitKeepFirst() {
        mutateEditor("Split (kept first half)") { wav ->
            WavAudioProcessor.split(wav, wav.durationMs / 2).first
        }
    }

    fun editorApplyFade() {
        mutateEditor("Applied Fade In/Out") { wav ->
            WavAudioProcessor.applyFade(wav, 350, 450)
        }
    }

    fun editorApplySpeed(speed: Float) {
        mutateEditor("Speed ${"%.2f".format(speed)}x") { wav ->
            WavAudioProcessor.changeSpeed(wav, speed)
        }
    }

    fun editorApplyDsp(params: DspParameters) {
        mutateEditor("Applied EQ & DSP") { wav ->
            WavAudioProcessor.applyEffect(wav, params)
        }
    }

    fun editorMixWithLatest() {
        val latest = recordings.value.firstOrNull()?.let { File(it.filePath) }?.takeIf { it.exists() } ?: return
        mutateEditor("Mixed 2 tracks") { wav ->
            WavAudioProcessor.mix(wav, WavAudioProcessor.readWav(latest))
        }
    }

    fun editorPlayPreview() {
        val wav = currentEditorWav ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val tmp = File(ctx.cacheDir, "editor_preview.wav")
            WavAudioProcessor.writeWav(tmp, wav)
            playFile(tmp)
        }
    }

    fun editorExport(asM4a: Boolean, bitRate: Int = 192_000) {
        val wav = currentEditorWav ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val outDir = File(ctx.filesDir, "exports").apply { mkdirs() }
            val ext = if (asM4a) "m4a" else "wav"
            val file = File(outDir, "export_${System.currentTimeMillis()}.$ext")
            if (asM4a) {
                WavAudioProcessor.exportToM4a(wav, file, bitRate)
            } else {
                WavAudioProcessor.writeWav(file, wav)
            }
            db.recordingDao().insert(
                RecordingEntity(
                    title = "Exported (${ext.uppercase()})",
                    filePath = file.absolutePath,
                    effectId = "editor",
                    durationMs = wav.durationMs
                )
            )
            updateEditorUi(_editorState.value.projectTitle, "Saved ${file.name}")
        }
    }

    fun setDarkTheme(dark: Boolean) = viewModelScope.launch { prefsRepo.setDarkTheme(dark) }
    fun setLanguage(lang: AppLanguage) = viewModelScope.launch { prefsRepo.setLanguage(lang) }
    fun setAccentStyle(style: AccentStyle) = viewModelScope.launch { prefsRepo.setAccentStyle(style) }
    fun setBackendUrl(url: String) = viewModelScope.launch {
        prefsRepo.setBackendUrl(url)
        checkBackendHealth()
    }
    fun setAiConsent(accepted: Boolean) = viewModelScope.launch { prefsRepo.setAiCloudConsentAccepted(accepted) }

    fun deleteAllUserData() {
        viewModelScope.launch(Dispatchers.IO) {
            File(ctx.filesDir, "recordings").deleteRecursively()
            File(ctx.filesDir, "exports").deleteRecursively()
            db.recordingDao().deleteAll()
            db.voiceProfileDao().deleteAll()
            db.creditHistoryDao().deleteAll()
            prefsRepo.resetAll()
        }
    }

    override fun onCleared() {
        super.onCleared()
        liveEngine.release()
        mediaPlayer?.release()
        billingManager.destroy()
    }
}
