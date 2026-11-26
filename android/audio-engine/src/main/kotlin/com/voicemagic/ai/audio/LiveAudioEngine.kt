package com.voicemagic.ai.audio

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.abs

data class AudioRouteInfo(
    val wiredHeadsetConnected: Boolean = false,
    val bluetoothConnected: Boolean = false,
    val usbAudioConnected: Boolean = false,
    val activeOutputLabel: String = "Speaker"
)

data class LiveEngineState(
    val isRunning: Boolean = false,
    val isMonitoring: Boolean = true,
    val isUsingAAudio: Boolean = false,
    val meters: AudioMeters = AudioMeters(),
    val waveformBars: List<Float> = List(40) { 0.05f },
    val elapsedMs: Long = 0L,
    val sampleRate: Int = 48000,
    val routeInfo: AudioRouteInfo = AudioRouteInfo()
)

class LiveAudioEngine(private val context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val sampleRate: Int = audioManager.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)
        ?.toIntOrNull()?.coerceIn(16000, 48000) ?: 48000

    private val dspBridge = NativeDspBridge(sampleRate)
    private var aaudioSession: Long = 0L
    private var fallbackJob: Job? = null
    private var recordedSamples = ArrayList<Float>()
    private var startTimeMs = 0L

    private val _state = MutableStateFlow(LiveEngineState(sampleRate = sampleRate))
    val state: StateFlow<LiveEngineState> = _state.asStateFlow()

    fun updateParameters(params: DspParameters) {
        dspBridge.updateConfig(params)
    }

    fun refreshAudioRouting(): AudioRouteInfo {
        val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val wired = outputs.any {
            it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET || it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES
        }
        val bt = outputs.any {
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO
        }
        val usb = outputs.any {
            it.type == AudioDeviceInfo.TYPE_USB_HEADSET || it.type == AudioDeviceInfo.TYPE_USB_DEVICE
        }
        val label = when {
            usb -> "USB Audio"
            wired -> "Wired Headset"
            bt -> "Bluetooth"
            else -> "Speaker"
        }
        val info = AudioRouteInfo(wired, bt, usb, label)
        _state.value = _state.value.copy(routeInfo = info)
        return info
    }

    @SuppressLint("MissingPermission")
    fun start(scope: CoroutineScope, enableMonitoring: Boolean = true) {
        if (_state.value.isRunning) return
        refreshAudioRouting()
        recordedSamples.clear()
        startTimeMs = System.currentTimeMillis()

        // Prefer low-latency AAudio when monitoring is enabled and no recording buffer split is needed;
        // use AudioRecord + NativeDspBridge + optional AudioTrack when capturing WAV simultaneously.
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_FLOAT
        ).coerceAtLeast(2048)

        val framesPerChunk = (minBuf / 4).coerceIn(256, 2048)
        val recorder = AudioRecord(
            MediaRecorder.AudioSource.VOICE_COMMUNICATION,
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_FLOAT,
            minBuf * 2
        )

        val track = if (enableMonitoring) {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
                .build()
        } else null

        _state.value = _state.value.copy(
            isRunning = true,
            isMonitoring = enableMonitoring,
            isUsingAAudio = dspBridge.isNativeAvailable
        )

        fallbackJob = scope.launch(Dispatchers.IO) {
            val inBuf = FloatArray(framesPerChunk)
            val outBuf = FloatArray(framesPerChunk)
            recorder.startRecording()
            track?.play()
            try {
                while (isActive && _state.value.isRunning) {
                    val read = recorder.read(inBuf, 0, framesPerChunk, AudioRecord.READ_BLOCKING)
                    if (read > 0) {
                        dspBridge.processBuffer(inBuf, outBuf, read)
                        for (i in 0 until read) {
                            recordedSamples.add(outBuf[i])
                        }
                        if (_state.value.isMonitoring) {
                            track?.write(outBuf, 0, read, AudioTrack.WRITE_NON_BLOCKING)
                        }
                        val peak = outBuf.take(read).maxOfOrNull { abs(it) } ?: 0f
                        val bars = (_state.value.waveformBars.drop(1) + peak.coerceIn(0.04f, 1f))
                        _state.value = _state.value.copy(
                            meters = dspBridge.getMeters(),
                            waveformBars = bars,
                            elapsedMs = System.currentTimeMillis() - startTimeMs
                        )
                    }
                }
            } finally {
                runCatching { recorder.stop() }
                recorder.release()
                track?.let {
                    runCatching { it.stop() }
                    it.release()
                }
            }
        }
    }

    fun setMonitoring(enabled: Boolean) {
        _state.value = _state.value.copy(isMonitoring = enabled)
    }

    fun stopAndSaveWav(outputFile: File? = null): File? {
        _state.value = _state.value.copy(isRunning = false)
        fallbackJob?.cancel()
        fallbackJob = null
        if (aaudioSession != 0L) {
            dspBridge.stopAAudioLive(aaudioSession)
            aaudioSession = 0L
        }
        return if (outputFile != null && recordedSamples.isNotEmpty()) {
            WavAudioProcessor.writeWav(
                outputFile,
                WavData(recordedSamples.toFloatArray(), sampleRate)
            )
            outputFile
        } else {
            null
        }
    }

    fun release() {
        stopAndSaveWav(null)
        dspBridge.release()
    }
}
