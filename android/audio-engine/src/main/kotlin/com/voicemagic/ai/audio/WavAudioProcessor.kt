package com.voicemagic.ai.audio

import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class WavData(
    val samples: FloatArray,
    val sampleRate: Int = 48000
) {
    val durationMs: Long get() = ((samples.size.toDouble() / sampleRate) * 1000.0).toLong()
}

/**
 * Pure-Kotlin WAV/PCM audio processor + Android MediaCodec M4A/AAC/MP3 import & M4A export.
 */
object WavAudioProcessor {

    fun readWav(file: File): WavData {
        FileInputStream(file).use { fis ->
            val bytes = fis.readBytes()
            require(bytes.size >= 44) { "Invalid WAV file: too small" }
            val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            val sampleRate = buf.getInt(24)
            val channels = buf.getShort(22).toInt().coerceAtLeast(1)
            val bitsPerSample = buf.getShort(34).toInt()
            require(bitsPerSample == 16) { "Only 16-bit PCM WAV is supported directly" }

            var offset = 12
            var dataStart = 44
            var dataSize = bytes.size - 44
            while (offset + 8 <= bytes.size) {
                val chunkId = String(bytes, offset, 4, Charsets.US_ASCII)
                val chunkSize = buf.getInt(offset + 4)
                if (chunkId == "data") {
                    dataStart = offset + 8
                    dataSize = min(chunkSize, bytes.size - dataStart)
                    break
                }
                offset += 8 + chunkSize
            }

            val totalSamples = dataSize / (2 * channels)
            val mono = FloatArray(totalSamples)
            buf.position(dataStart)
            for (i in 0 until totalSamples) {
                var sum = 0f
                for (c in 0 until channels) {
                    sum += buf.short / 32768f
                }
                mono[i] = (sum / channels).coerceIn(-1f, 1f)
            }
            return WavData(mono, sampleRate)
        }
    }

    fun writeWav(file: File, data: WavData) {
        file.parentFile?.mkdirs()
        val numSamples = data.samples.size
        val byteRate = data.sampleRate * 2
        val dataSize = numSamples * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + dataSize)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16) // PCM chunk size
            putShort(1) // PCM format
            putShort(1) // Mono
            putInt(data.sampleRate)
            putInt(byteRate)
            putShort(2) // Block align
            putShort(16) // Bits per sample
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataSize)
        }
        FileOutputStream(file).use { fos ->
            fos.write(header.array())
            val pcm = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN)
            for (s in data.samples) {
                val clamped = (s.coerceIn(-1f, 1f) * 32767f).toInt().toShort()
                pcm.putShort(clamped)
            }
            fos.write(pcm.array())
        }
    }

    fun applyEffect(data: WavData, params: DspParameters): WavData {
        val bridge = NativeDspBridge(data.sampleRate)
        bridge.updateConfig(params)
        val out = FloatArray(data.samples.size)
        val blockSize = 1024
        val inBlock = FloatArray(blockSize)
        val outBlock = FloatArray(blockSize)
        var pos = 0
        while (pos < data.samples.size) {
            val count = min(blockSize, data.samples.size - pos)
            System.arraycopy(data.samples, pos, inBlock, 0, count)
            bridge.processBuffer(inBlock, outBlock, count)
            System.arraycopy(outBlock, 0, out, pos, count)
            pos += count
        }
        bridge.release()
        return WavData(out, data.sampleRate)
    }

    fun trim(data: WavData, startMs: Long, endMs: Long): WavData {
        val startIdx = ((startMs / 1000.0) * data.sampleRate).toInt().coerceIn(0, data.samples.size)
        val endIdx = ((endMs / 1000.0) * data.sampleRate).toInt().coerceIn(startIdx, data.samples.size)
        return WavData(data.samples.copyOfRange(startIdx, endIdx), data.sampleRate)
    }

    fun split(data: WavData, splitMs: Long): Pair<WavData, WavData> {
        val idx = ((splitMs / 1000.0) * data.sampleRate).toInt().coerceIn(0, data.samples.size)
        return WavData(data.samples.copyOfRange(0, idx), data.sampleRate) to
            WavData(data.samples.copyOfRange(idx, data.samples.size), data.sampleRate)
    }

    fun merge(first: WavData, second: WavData): WavData {
        val combined = FloatArray(first.samples.size + second.samples.size)
        System.arraycopy(first.samples, 0, combined, 0, first.samples.size)
        System.arraycopy(second.samples, 0, combined, first.samples.size, second.samples.size)
        return WavData(combined, first.sampleRate)
    }

    fun mix(primary: WavData, secondary: WavData, primaryGain: Float = 1f, secondaryGain: Float = 0.7f): WavData {
        val len = max(primary.samples.size, secondary.samples.size)
        val out = FloatArray(len)
        for (i in 0 until len) {
            val a = if (i < primary.samples.size) primary.samples[i] * primaryGain else 0f
            val b = if (i < secondary.samples.size) secondary.samples[i] * secondaryGain else 0f
            out[i] = (a + b).coerceIn(-0.99f, 0.99f)
        }
        return WavData(out, primary.sampleRate)
    }

    fun changeSpeed(data: WavData, speedFactor: Float): WavData {
        val clamped = speedFactor.coerceIn(0.5f, 2.0f)
        val newLen = (data.samples.size / clamped).toInt().coerceAtLeast(1)
        val out = FloatArray(newLen)
        for (i in 0 until newLen) {
            val srcPos = i * clamped
            val idx0 = srcPos.toInt().coerceIn(0, data.samples.size - 1)
            val idx1 = (idx0 + 1).coerceIn(0, data.samples.size - 1)
            val frac = srcPos - idx0
            out[i] = data.samples[idx0] * (1f - frac) + data.samples[idx1] * frac
        }
        return WavData(out, data.sampleRate)
    }

    fun applyFade(data: WavData, fadeInMs: Long, fadeOutMs: Long): WavData {
        val out = data.samples.copyOf()
        val fadeInSamples = ((fadeInMs / 1000.0) * data.sampleRate).toInt().coerceIn(0, out.size)
        val fadeOutSamples = ((fadeOutMs / 1000.0) * data.sampleRate).toInt().coerceIn(0, out.size)
        for (i in 0 until fadeInSamples) {
            out[i] *= i.toFloat() / fadeInSamples.coerceAtLeast(1)
        }
        for (i in 0 until fadeOutSamples) {
            val idx = out.size - 1 - i
            out[idx] *= i.toFloat() / fadeOutSamples.coerceAtLeast(1)
        }
        return WavData(out, data.sampleRate)
    }

    fun extractWaveformPeaks(data: WavData, bars: Int = 80): List<Float> {
        if (data.samples.isEmpty() || bars <= 0) return List(bars.coerceAtLeast(1)) { 0f }
        val step = max(1, data.samples.size / bars)
        return List(bars) { bar ->
            val start = bar * step
            val end = min(data.samples.size, start + step)
            var peak = 0f
            for (i in start until end) {
                val a = abs(data.samples[i])
                if (a > peak) peak = a
            }
            peak.coerceIn(0.02f, 1f)
        }
    }

    /**
     * Decodes M4A/MP3/AAC/OGG files to mono 48kHz PCM via Android MediaExtractor + MediaCodec.
     */
    fun decodeCompressedToWav(sourceFile: File, targetSampleRate: Int = 48000): WavData {
        if (sourceFile.extension.equals("wav", ignoreCase = true)) {
            return readWav(sourceFile)
        }
        val extractor = MediaExtractor()
        extractor.setDataSource(sourceFile.absolutePath)
        var trackIndex = -1
        var format: MediaFormat? = null
        for (i in 0 until extractor.trackCount) {
            val f = extractor.getTrackFormat(i)
            val mime = f.getString(MediaFormat.KEY_MIME) ?: ""
            if (mime.startsWith("audio/")) {
                trackIndex = i
                format = f
                break
            }
        }
        require(trackIndex >= 0 && format != null) { "No audio track found in ${sourceFile.name}" }
        extractor.selectTrack(trackIndex)
        val mime = format.getString(MediaFormat.KEY_MIME)!!
        val srcSampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        val channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)

        val codec = MediaCodec.createDecoderByType(mime)
        codec.configure(format, null, null, 0)
        codec.start()

        val pcmOut = ArrayList<Float>()
        val info = MediaCodec.BufferInfo()
        var isEos = false
        while (true) {
            if (!isEos) {
                val inIdx = codec.dequeueInputBuffer(10_000)
                if (inIdx >= 0) {
                    val buf = codec.getInputBuffer(inIdx)!!
                    val size = extractor.readSampleData(buf, 0)
                    if (size < 0) {
                        codec.queueInputBuffer(inIdx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        isEos = true
                    } else {
                        codec.queueInputBuffer(inIdx, 0, size, extractor.sampleTime, 0)
                        extractor.advance()
                    }
                }
            }
            val outIdx = codec.dequeueOutputBuffer(info, 10_000)
            if (outIdx >= 0) {
                val outBuf = codec.getOutputBuffer(outIdx)!!
                val shortBuf = outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                while (shortBuf.remaining() >= channels) {
                    var sum = 0f
                    for (c in 0 until channels) {
                        sum += shortBuf.get() / 32768f
                    }
                    pcmOut.add((sum / channels).coerceIn(-1f, 1f))
                }
                codec.releaseOutputBuffer(outIdx, false)
                if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
            }
        }
        codec.stop()
        codec.release()
        extractor.release()

        val raw = WavData(pcmOut.toFloatArray(), srcSampleRate)
        return if (srcSampleRate == targetSampleRate) raw else resample(raw, targetSampleRate)
    }

    fun exportToM4a(data: WavData, outputFile: File, bitRate: Int = 128_000) {
        outputFile.parentFile?.mkdirs()
        val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, data.sampleRate, 1).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, bitRate)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
        }
        val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        codec.start()

        val muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var muxerTrack = -1
        var muxerStarted = false

        val totalSamples = data.samples.size
        var samplePos = 0
        val info = MediaCodec.BufferInfo()
        var eosSent = false

        while (true) {
            if (!eosSent) {
                val inIdx = codec.dequeueInputBuffer(10_000)
                if (inIdx >= 0) {
                    val inBuf = codec.getInputBuffer(inIdx)!!
                    inBuf.clear()
                    val maxSamples = inBuf.remaining() / 2
                    val count = min(maxSamples, totalSamples - samplePos)
                    val ptsUs = (samplePos.toLong() * 1_000_000L) / data.sampleRate
                    if (count <= 0) {
                        codec.queueInputBuffer(inIdx, 0, 0, ptsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        eosSent = true
                    } else {
                        inBuf.order(ByteOrder.LITTLE_ENDIAN)
                        for (i in 0 until count) {
                            val s = (data.samples[samplePos + i].coerceIn(-1f, 1f) * 32767f).toInt().toShort()
                            inBuf.putShort(s)
                        }
                        codec.queueInputBuffer(inIdx, 0, count * 2, ptsUs, 0)
                        samplePos += count
                    }
                }
            }
            val outIdx = codec.dequeueOutputBuffer(info, 10_000)
            if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                muxerTrack = muxer.addTrack(codec.outputFormat)
                muxer.start()
                muxerStarted = true
            } else if (outIdx >= 0) {
                val outBuf = codec.getOutputBuffer(outIdx)!!
                if ((info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && info.size > 0 && muxerStarted) {
                    outBuf.position(info.offset)
                    outBuf.limit(info.offset + info.size)
                    muxer.writeSampleData(muxerTrack, outBuf, info)
                }
                codec.releaseOutputBuffer(outIdx, false)
                if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
            }
        }
        codec.stop()
        codec.release()
        if (muxerStarted) {
            muxer.stop()
        }
        muxer.release()
    }

    private fun resample(data: WavData, targetRate: Int): WavData {
        val ratio = data.sampleRate.toFloat() / targetRate.toFloat()
        val newLen = (data.samples.size / ratio).toInt().coerceAtLeast(1)
        val out = FloatArray(newLen)
        for (i in 0 until newLen) {
            val pos = i * ratio
            val idx0 = pos.toInt().coerceIn(0, data.samples.size - 1)
            val idx1 = (idx0 + 1).coerceIn(0, data.samples.size - 1)
            val frac = pos - idx0
            out[i] = data.samples[idx0] * (1f - frac) + data.samples[idx1] * frac
        }
        return WavData(out, targetRate)
    }
}
