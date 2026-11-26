#include "dsp_engine.h"

#include <algorithm>
#include <cmath>

namespace voicemagic {

namespace {
constexpr float kPi = 3.14159265358979323846f;

inline float clampf(float v, float lo, float hi) {
    return std::max(lo, std::min(hi, v));
}

inline DspEngine::Biquad makeLowShelf(float sr, float freq, float dbGain) {
    DspEngine::Biquad b;
    float A = std::pow(10.0f, dbGain / 40.0f);
    float w0 = 2.0f * kPi * freq / sr;
    float cosW = std::cos(w0);
    float sinW = std::sin(w0);
    float alpha = sinW / 2.0f * std::sqrt(2.0f);
    float sqA = std::sqrt(A);

    float a0 = (A + 1.0f) + (A - 1.0f) * cosW + 2.0f * sqA * alpha;
    b.b0 = (A * ((A + 1.0f) - (A - 1.0f) * cosW + 2.0f * sqA * alpha)) / a0;
    b.b1 = (2.0f * A * ((A - 1.0f) - (A + 1.0f) * cosW)) / a0;
    b.b2 = (A * ((A + 1.0f) - (A - 1.0f) * cosW - 2.0f * sqA * alpha)) / a0;
    b.a1 = (-2.0f * ((A - 1.0f) + (A + 1.0f) * cosW)) / a0;
    b.a2 = ((A + 1.0f) + (A - 1.0f) * cosW - 2.0f * sqA * alpha) / a0;
    return b;
}

inline DspEngine::Biquad makeHighShelf(float sr, float freq, float dbGain) {
    DspEngine::Biquad b;
    float A = std::pow(10.0f, dbGain / 40.0f);
    float w0 = 2.0f * kPi * freq / sr;
    float cosW = std::cos(w0);
    float sinW = std::sin(w0);
    float alpha = sinW / 2.0f * std::sqrt(2.0f);
    float sqA = std::sqrt(A);

    float a0 = (A + 1.0f) - (A - 1.0f) * cosW + 2.0f * sqA * alpha;
    b.b0 = (A * ((A + 1.0f) + (A - 1.0f) * cosW + 2.0f * sqA * alpha)) / a0;
    b.b1 = (-2.0f * A * ((A - 1.0f) + (A + 1.0f) * cosW)) / a0;
    b.b2 = (A * ((A + 1.0f) + (A - 1.0f) * cosW - 2.0f * sqA * alpha)) / a0;
    b.a1 = (2.0f * ((A - 1.0f) - (A + 1.0f) * cosW)) / a0;
    b.a2 = ((A + 1.0f) - (A - 1.0f) * cosW - 2.0f * sqA * alpha) / a0;
    return b;
}

inline DspEngine::Biquad makePeak(float sr, float freq, float q, float dbGain) {
    DspEngine::Biquad b;
    float A = std::pow(10.0f, dbGain / 40.0f);
    float w0 = 2.0f * kPi * freq / sr;
    float cosW = std::cos(w0);
    float sinW = std::sin(w0);
    float alpha = sinW / (2.0f * q);

    float a0 = 1.0f + alpha / A;
    b.b0 = (1.0f + alpha * A) / a0;
    b.b1 = (-2.0f * cosW) / a0;
    b.b2 = (1.0f - alpha * A) / a0;
    b.a1 = (-2.0f * cosW) / a0;
    b.a2 = (1.0f - alpha / A) / a0;
    return b;
}

inline DspEngine::Biquad makeHighPass(float sr, float freq, float q) {
    DspEngine::Biquad b;
    float w0 = 2.0f * kPi * freq / sr;
    float cosW = std::cos(w0);
    float alpha = std::sin(w0) / (2.0f * q);
    float a0 = 1.0f + alpha;
    b.b0 = ((1.0f + cosW) / 2.0f) / a0;
    b.b1 = (-(1.0f + cosW)) / a0;
    b.b2 = ((1.0f + cosW) / 2.0f) / a0;
    b.a1 = (-2.0f * cosW) / a0;
    b.a2 = (1.0f - alpha) / a0;
    return b;
}

inline DspEngine::Biquad makeLowPass(float sr, float freq, float q) {
    DspEngine::Biquad b;
    float w0 = 2.0f * kPi * freq / sr;
    float cosW = std::cos(w0);
    float alpha = std::sin(w0) / (2.0f * q);
    float a0 = 1.0f + alpha;
    b.b0 = ((1.0f - cosW) / 2.0f) / a0;
    b.b1 = (1.0f - cosW) / a0;
    b.b2 = ((1.0f - cosW) / 2.0f) / a0;
    b.a1 = (-2.0f * cosW) / a0;
    b.a2 = (1.0f - alpha) / a0;
    return b;
}
} // namespace

DspEngine::DspEngine(int sampleRate) : sampleRate_(sampleRate) {
    pitchBuffer_.assign(kPitchBufSize, 0.0f);
    echoBuffer_.assign(kEchoBufSize, 0.0f);
    const int combLens[4] = {1557, 1617, 1491, 1422};
    for (int i = 0; i < 4; ++i) {
        combBuffers_[i].assign(combLens[i], 0.0f);
    }
    const int apLens[2] = {225, 556};
    for (int i = 0; i < 2; ++i) {
        allpassBuffers_[i].assign(apLens[i], 0.0f);
    }
    updateFilterCoefficients();
}

void DspEngine::setSampleRate(int sampleRate) {
    if (sampleRate > 8000 && sampleRate != sampleRate_) {
        sampleRate_ = sampleRate;
        updateFilterCoefficients();
    }
}

void DspEngine::updateConfig(const DspConfig& config) {
    config_ = config;
    updateFilterCoefficients();
}

void DspEngine::updateFilterCoefficients() {
    float sr = static_cast<float>(sampleRate_);
    float formantTilt = config_.formantShift * 6.0f;
    lowShelf_ = makeLowShelf(sr, 220.0f, clampf(config_.eqLowDb - formantTilt * 0.5f, -15.0f, 15.0f));
    midPeak_ = makePeak(sr, 1200.0f, 1.0f, clampf(config_.eqMidDb, -12.0f, 12.0f));
    highShelf_ = makeHighShelf(sr, 3600.0f, clampf(config_.eqHighDb + formantTilt, -15.0f, 15.0f));
    radioHp_ = makeHighPass(sr, 340.0f, 0.707f);
    radioLp_ = makeLowPass(sr, 3100.0f, 0.707f);
}

void DspEngine::processBuffer(const float* input, float* output, int numFrames) {
    if (numFrames <= 0) return;

    const float intensity = clampf(config_.intensity, 0.0f, 1.0f);
    const float pitchRatio = std::pow(2.0f, (config_.pitchSemitones * intensity) / 12.0f);
    const int echoSamples = std::clamp(
        static_cast<int>((config_.echoDelayMs / 1000.0f) * sampleRate_),
        1,
        kEchoBufSize - 1
    );
    const float echoMix = clampf(config_.echoMix * intensity, 0.0f, 0.85f);
    const float reverbMix = clampf(config_.reverbMix * intensity, 0.0f, 0.85f);
    const float ringHz = config_.ringModHz;
    const float dist = clampf(config_.distortion * intensity, 0.0f, 1.0f);
    const float gateThresh = config_.noiseGateThreshold;

    double inSqSum = 0.0;
    double outSqSum = 0.0;
    bool clipped = false;

    const int grainLen = 2048;
    const int halfGrain = grainLen / 2;

    for (int i = 0; i < numFrames; ++i) {
        float dry = input[i];
        inSqSum += static_cast<double>(dry) * dry;

        if (config_.muted) {
            output[i] = 0.0f;
            continue;
        }

        // 1. Noise gate / suppression
        float x = dry;
        if (gateThresh > 0.0f) {
            float absX = std::fabs(x);
            noiseEnv_ = 0.995f * noiseEnv_ + 0.005f * absX;
            if (noiseEnv_ < gateThresh) {
                x *= clampf(noiseEnv_ / gateThresh, 0.05f, 1.0f);
            }
        }

        // 2. Real-time pitch shifting via dual overlapping delay taps
        pitchBuffer_[pitchWriteIdx_] = x;
        float pitched = x;
        if (std::fabs(pitchRatio - 1.0f) > 0.005f) {
            pitchReadPhase_ += (1.0f - pitchRatio);
            while (pitchReadPhase_ >= grainLen) pitchReadPhase_ -= grainLen;
            while (pitchReadPhase_ < 0.0f) pitchReadPhase_ += grainLen;

            float phaseA = pitchReadPhase_;
            float phaseB = pitchReadPhase_ + halfGrain;
            if (phaseB >= grainLen) phaseB -= grainLen;

            auto readInterp = [&](float delaySamples) -> float {
                float pos = static_cast<float>(pitchWriteIdx_) - delaySamples;
                while (pos < 0.0f) pos += kPitchBufSize;
                int idx0 = static_cast<int>(pos) % kPitchBufSize;
                int idx1 = (idx0 + 1) % kPitchBufSize;
                float frac = pos - std::floor(pos);
                return pitchBuffer_[idx0] * (1.0f - frac) + pitchBuffer_[idx1] * frac;
            };

            float wA = 0.5f * (1.0f - std::cos(2.0f * kPi * (phaseA / grainLen)));
            float wB = 1.0f - wA;
            pitched = readInterp(phaseA + 64.0f) * wA + readInterp(phaseB + 64.0f) * wB;
        }
        pitchWriteIdx_ = (pitchWriteIdx_ + 1) % kPitchBufSize;

        // 3. EQ & Formant tilt
        float s = lowShelf_.process(pitched);
        s = midPeak_.process(s);
        s = highShelf_.process(s);

        // 4. Radio / Telephone bandpass
        if (config_.bandPassRadio) {
            float bp = radioLp_.process(radioHp_.process(s));
            s = s * (1.0f - intensity) + bp * intensity;
        }

        // 5. Ring modulation (Robot / Alien)
        if (ringHz > 1.0f) {
            float mod = std::sin(static_cast<float>(ringModPhase_));
            ringModPhase_ += (2.0 * kPi * ringHz) / sampleRate_;
            if (ringModPhase_ > 2.0 * kPi) ringModPhase_ -= 2.0 * kPi;
            float robot = s * mod;
            s = s * (1.0f - 0.75f * intensity) + robot * (0.75f * intensity);
        }

        // 6. Soft-clipping distortion (Monster / Cinematic grit)
        if (dist > 0.01f) {
            float drive = 1.0f + dist * 6.0f;
            s = std::tanh(s * drive) / std::tanh(drive);
        }

        // 7. Echo delay line
        int echoReadIdx = echoWriteIdx_ - echoSamples;
        if (echoReadIdx < 0) echoReadIdx += kEchoBufSize;
        float delayed = echoBuffer_[echoReadIdx];
        echoBuffer_[echoWriteIdx_] = clampf(s + delayed * 0.42f, -1.0f, 1.0f);
        echoWriteIdx_ = (echoWriteIdx_ + 1) % kEchoBufSize;
        s = s + delayed * echoMix;

        // 8. Schroeder Reverb
        if (reverbMix > 0.005f) {
            float revSum = 0.0f;
            const float combFb = 0.78f;
            for (int c = 0; c < 4; ++c) {
                auto& buf = combBuffers_[c];
                int idx = combIdx_[c];
                float cOut = buf[idx];
                buf[idx] = s + cOut * combFb;
                combIdx_[c] = (idx + 1) % static_cast<int>(buf.size());
                revSum += cOut;
            }
            revSum *= 0.25f;
            for (int a = 0; a < 2; ++a) {
                auto& buf = allpassBuffers_[a];
                int idx = allpassIdx_[a];
                float bufOut = buf[idx];
                float apOut = -revSum + bufOut;
                buf[idx] = revSum + bufOut * 0.5f;
                allpassIdx_[a] = (idx + 1) % static_cast<int>(buf.size());
                revSum = apOut;
            }
            s = s * (1.0f - reverbMix * 0.4f) + revSum * reverbMix;
        }

        s *= config_.outputGain;
        if (std::fabs(s) > 0.98f) {
            clipped = true;
        }
        s = clampf(s, -0.99f, 0.99f);
        output[i] = s;
        outSqSum += static_cast<double>(s) * s;
    }

    inputRms_.store(static_cast<float>(std::sqrt(inSqSum / numFrames)), std::memory_order_relaxed);
    outputRms_.store(static_cast<float>(std::sqrt(outSqSum / numFrames)), std::memory_order_relaxed);
    clipping_.store(clipped, std::memory_order_relaxed);
}

MeterSnapshot DspEngine::getMeters() const {
    return MeterSnapshot{
        inputRms_.load(std::memory_order_relaxed),
        outputRms_.load(std::memory_order_relaxed),
        clipping_.load(std::memory_order_relaxed)
    };
}

} // namespace voicemagic
