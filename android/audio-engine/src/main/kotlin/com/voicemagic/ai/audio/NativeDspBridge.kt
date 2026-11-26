package com.voicemagic.ai.audio

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

data class AudioMeters(
    val inputRms: Float = 0f,
    val outputRms: Float = 0f,
    val clipping: Boolean = false
)

/**
 * Bridge to the C++ native DSP & AAudio engine (`libvoicemagic_dsp.so`).
 * Automatically falls back to pure-Kotlin DSP when running in JVM unit tests
 * or on devices where native loading fails.
 */
class NativeDspBridge(private var sampleRate: Int = 48000) {

    private var nativeHandle: Long = 0L
    private var config: DspParameters = DspParameters()
    private val kotlinFallback = KotlinFallbackDsp(sampleRate)

    val isNativeAvailable: Boolean

    init {
        isNativeAvailable = try {
            System.loadLibrary("voicemagic_dsp")
            nativeHandle = nativeCreate(sampleRate)
            nativeHandle != 0L
        } catch (_: UnsatisfiedLinkError) {
            false
        }
    }

    fun updateConfig(params: DspParameters) {
        config = params
        if (isNativeAvailable && nativeHandle != 0L) {
            nativeUpdateConfig(
                nativeHandle,
                params.pitchSemitones,
                params.formantShift,
                params.intensity,
                params.echoMix,
                params.echoDelayMs,
                params.reverbMix,
                params.ringModHz,
                params.distortion,
                params.eqLowDb,
                params.eqMidDb,
                params.eqHighDb,
                params.noiseGateThreshold,
                params.bandPassRadio,
                params.muted,
                params.outputGain
            )
        } else {
            kotlinFallback.updateConfig(params)
        }
    }

    fun processBuffer(input: FloatArray, output: FloatArray, numFrames: Int = input.size) {
        if (isNativeAvailable && nativeHandle != 0L) {
            nativeProcessFloatBuffer(nativeHandle, input, output, numFrames)
        } else {
            kotlinFallback.processBuffer(input, output, numFrames)
        }
    }

    fun getMeters(): AudioMeters {
        if (isNativeAvailable && nativeHandle != 0L) {
            val raw = nativeGetMeters(nativeHandle)
            return AudioMeters(
                inputRms = raw.getOrElse(0) { 0f },
                outputRms = raw.getOrElse(1) { 0f },
                clipping = raw.getOrElse(2) { 0f } > 0.5f
            )
        }
        return kotlinFallback.meters
    }

    fun startAAudioLive(): Long {
        if (!isNativeAvailable || nativeHandle == 0L) return 0L
        return nativeStartAAudioLive(nativeHandle, sampleRate)
    }

    fun stopAAudioLive(sessionHandle: Long) {
        if (isNativeAvailable && sessionHandle != 0L) {
            nativeStopAAudioLive(sessionHandle)
        }
    }

    fun release() {
        if (isNativeAvailable && nativeHandle != 0L) {
            nativeDestroy(nativeHandle)
            nativeHandle = 0L
        }
    }

    private external fun nativeCreate(sampleRate: Int): Long
    private external fun nativeDestroy(handle: Long)
    private external fun nativeUpdateConfig(
        handle: Long,
        pitchSemitones: Float,
        formantShift: Float,
        intensity: Float,
        echoMix: Float,
        echoDelayMs: Float,
        reverbMix: Float,
        ringModHz: Float,
        distortion: Float,
        eqLowDb: Float,
        eqMidDb: Float,
        eqHighDb: Float,
        noiseGateThreshold: Float,
        bandPassRadio: Boolean,
        muted: Boolean,
        outputGain: Float
    )
    private external fun nativeProcessFloatBuffer(
        handle: Long,
        input: FloatArray,
        output: FloatArray,
        numFrames: Int
    )
    private external fun nativeGetMeters(handle: Long): FloatArray
    private external fun nativeStartAAudioLive(dspHandle: Long, sampleRate: Int): Long
    private external fun nativeStopAAudioLive(sessionHandle: Long)
}

internal class KotlinFallbackDsp(private val sampleRate: Int) {
    private var cfg = DspParameters()
    private val pitchBuf = FloatArray(8192)
    private val echoBuf = FloatArray(sampleRate.coerceAtLeast(8000))
    private val combBufs = arrayOf(
        FloatArray(1557), FloatArray(1617), FloatArray(1491), FloatArray(1422)
    )
    private val combIdx = IntArray(4)
    private var pitchWrite = 0
    private var pitchPhase = 0f
    private var echoWrite = 0
    private var ringPhase = 0.0
    private var lpState = 0f
    private var hpPrevIn = 0f
    private var hpPrevOut = 0f
    private var noiseEnv = 0f
    var meters = AudioMeters()
        private set

    fun updateConfig(params: DspParameters) {
        cfg = params
    }

    fun processBuffer(input: FloatArray, output: FloatArray, numFrames: Int) {
        if (numFrames <= 0) return
        val intensity = cfg.intensity.coerceIn(0f, 1f)
        val pitchRatio = 2.0.pow((cfg.pitchSemitones * intensity) / 12.0).toFloat()
        val echoSamples = ((cfg.echoDelayMs / 1000f) * sampleRate).toInt().coerceIn(1, echoBuf.size - 1)
        val echoMix = (cfg.echoMix * intensity).coerceIn(0f, 0.85f)
        val reverbMix = (cfg.reverbMix * intensity).coerceIn(0f, 0.85f)
        val grainLen = 2048
        val halfGrain = grainLen / 2

        var inSq = 0.0
        var outSq = 0.0
        var clipped = false

        for (i in 0 until numFrames) {
            val dry = input[i]
            inSq += dry * dry
            if (cfg.muted) {
                output[i] = 0f
                continue
            }

            var x = dry
            if (cfg.noiseGateThreshold > 0f) {
                noiseEnv = 0.995f * noiseEnv + 0.005f * abs(x)
                if (noiseEnv < cfg.noiseGateThreshold) {
                    x *= (noiseEnv / cfg.noiseGateThreshold).coerceIn(0.05f, 1f)
                }
            }

            pitchBuf[pitchWrite] = x
            var s = x
            if (abs(pitchRatio - 1f) > 0.005f) {
                pitchPhase += (1f - pitchRatio)
                while (pitchPhase >= grainLen) pitchPhase -= grainLen
                while (pitchPhase < 0f) pitchPhase += grainLen
                val phaseA = pitchPhase
                var phaseB = pitchPhase + halfGrain
                if (phaseB >= grainLen) phaseB -= grainLen

                fun readInterp(delay: Float): Float {
                    var pos = pitchWrite - delay
                    while (pos < 0f) pos += pitchBuf.size
                    val idx0 = pos.toInt() % pitchBuf.size
                    val idx1 = (idx0 + 1) % pitchBuf.size
                    val frac = pos - floor(pos)
                    return pitchBuf[idx0] * (1f - frac) + pitchBuf[idx1] * frac
                }

                val wA = 0.5f * (1f - cos((2.0 * Math.PI * (phaseA / grainLen))).toFloat())
                val wB = 1f - wA
                s = readInterp(phaseA + 64f) * wA + readInterp(phaseB + 64f) * wB
            }
            pitchWrite = (pitchWrite + 1) % pitchBuf.size

            if (cfg.bandPassRadio) {
                val hp = 0.96f * (hpPrevOut + s - hpPrevIn)
                hpPrevIn = s
                hpPrevOut = hp
                lpState += 0.28f * (hp - lpState)
                s = s * (1f - intensity) + lpState * intensity
            }

            if (cfg.ringModHz > 1f) {
                val mod = sin(ringPhase).toFloat()
                ringPhase += (2.0 * Math.PI * cfg.ringModHz) / sampleRate
                if (ringPhase > 2.0 * Math.PI) ringPhase -= 2.0 * Math.PI
                s = s * (1f - 0.75f * intensity) + (s * mod) * (0.75f * intensity)
            }

            if (cfg.distortion > 0.01f) {
                val drive = 1f + cfg.distortion * intensity * 6f
                s = (tanh((s * drive).toDouble()) / tanh(drive.toDouble())).toFloat()
            }

            var echoIdx = echoWrite - echoSamples
            if (echoIdx < 0) echoIdx += echoBuf.size
            val delayed = echoBuf[echoIdx]
            echoBuf[echoWrite] = (s + delayed * 0.42f).coerceIn(-1f, 1f)
            echoWrite = (echoWrite + 1) % echoBuf.size
            s += delayed * echoMix

            if (reverbMix > 0.005f) {
                var rev = 0f
                for (c in 0 until 4) {
                    val buf = combBufs[c]
                    val idx = combIdx[c]
                    val cOut = buf[idx]
                    buf[idx] = s + cOut * 0.78f
                    combIdx[c] = (idx + 1) % buf.size
                    rev += cOut
                }
                rev *= 0.25f
                s = s * (1f - reverbMix * 0.4f) + rev * reverbMix
            }

            s *= cfg.outputGain
            if (abs(s) > 0.98f) clipped = true
            s = s.coerceIn(-0.99f, 0.99f)
            output[i] = s
            outSq += s * s
        }

        meters = AudioMeters(
            inputRms = sqrt(inSq / numFrames).toFloat(),
            outputRms = sqrt(outSq / numFrames).toFloat(),
            clipping = clipped
        )
    }
}
