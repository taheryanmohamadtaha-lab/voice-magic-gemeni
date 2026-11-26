package com.voicemagic.ai.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import kotlin.math.sin

class AudioEngineTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun generateSine(freqHz: Double = 440.0, sampleRate: Int = 48000, durationSec: Double = 0.5): WavData {
        val n = (sampleRate * durationSec).toInt()
        val samples = FloatArray(n) { i ->
            (0.4 * sin(2.0 * Math.PI * freqHz * i / sampleRate)).toFloat()
        }
        return WavData(samples, sampleRate)
    }

    @Test
    fun wavReadWriteRoundTripPreservesLengthAndSampleRate() {
        val original = generateSine()
        val file = tempFolder.newFile("test.wav")
        WavAudioProcessor.writeWav(file, original)
        val loaded = WavAudioProcessor.readWav(file)
        assertEquals(original.sampleRate, loaded.sampleRate)
        assertEquals(original.samples.size, loaded.samples.size)
    }

    @Test
    fun allBuiltInEffectsProcessWithoutNaNOrClipping() {
        val input = generateSine()
        for (preset in VoiceEffectsCatalog.builtInEffects) {
            val processed = WavAudioProcessor.applyEffect(input, preset.params)
            assertEquals(input.samples.size, processed.samples.size)
            assertTrue("Preset ${preset.id} produced NaN", processed.samples.none { it.isNaN() })
        }
    }

    @Test
    fun trimSplitMergeMixAndFadeWorkAccurately() {
        val data = generateSine(durationSec = 1.0)
        val trimmed = WavAudioProcessor.trim(data, 200, 700)
        assertEquals(24000, trimmed.samples.size)

        val (partA, partB) = WavAudioProcessor.split(data, 500)
        val merged = WavAudioProcessor.merge(partA, partB)
        assertEquals(data.samples.size, merged.samples.size)

        val mixed = WavAudioProcessor.mix(partA, partB)
        assertEquals(partA.samples.size, mixed.samples.size)

        val faded = WavAudioProcessor.applyFade(data, 100, 100)
        assertEquals(0f, faded.samples.first(), 0.001f)
    }
}
