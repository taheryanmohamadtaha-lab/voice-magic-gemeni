#pragma once

#include <atomic>
#include <cstdint>
#include <vector>

namespace voicemagic {

struct DspConfig {
    float pitchSemitones = 0.0f;     // -12.0 to +12.0
    float formantShift = 0.0f;       // -1.0 to +1.0
    float intensity = 1.0f;          // 0.0 to 1.0
    float echoMix = 0.0f;            // 0.0 to 0.8
    float echoDelayMs = 220.0f;      // 40 to 600 ms
    float reverbMix = 0.0f;          // 0.0 to 0.8
    float ringModHz = 0.0f;          // 0.0 = off, 20..400 Hz for Robot/Alien
    float distortion = 0.0f;         // 0.0 to 1.0
    float eqLowDb = 0.0f;            // -12 to +12 dB
    float eqMidDb = 0.0f;            // -12 to +12 dB
    float eqHighDb = 0.0f;           // -12 to +12 dB
    float noiseGateThreshold = 0.0f; // 0.0 = off, 0.005..0.08
    bool bandPassRadio = false;      // 300Hz - 3400Hz telephone/radio filter
    bool muted = false;
    float outputGain = 1.0f;
};

struct MeterSnapshot {
    float inputRms = 0.0f;
    float outputRms = 0.0f;
    bool clipping = false;
};

class DspEngine {
public:
    struct Biquad {
        float b0 = 1.0f, b1 = 0.0f, b2 = 0.0f;
        float a1 = 0.0f, a2 = 0.0f;
        float z1 = 0.0f, z2 = 0.0f;

        float process(float x) {
            float y = b0 * x + z1;
            z1 = b1 * x - a1 * y + z2;
            z2 = b2 * x - a2 * y;
            return y;
        }
    };

    explicit DspEngine(int sampleRate = 48000);

    void setSampleRate(int sampleRate);
    void updateConfig(const DspConfig& config);

    // Real-time safe: zero heap allocations, zero locks, zero I/O.
    void processBuffer(const float* input, float* output, int numFrames);

    MeterSnapshot getMeters() const;

private:

    void updateFilterCoefficients();

    int sampleRate_;
    DspConfig config_;

    // Pre-allocated buffers for real-time safety
    static constexpr int kPitchBufSize = 8192;
    static constexpr int kEchoBufSize = 48000; // 1s @ 48kHz
    std::vector<float> pitchBuffer_;
    std::vector<float> echoBuffer_;
    std::vector<float> combBuffers_[4];
    std::vector<float> allpassBuffers_[2];

    int pitchWriteIdx_ = 0;
    float pitchReadPhase_ = 0.0f;
    int echoWriteIdx_ = 0;
    int combIdx_[4] = {0, 0, 0, 0};
    int allpassIdx_[2] = {0, 0};
    double ringModPhase_ = 0.0;
    float noiseEnv_ = 0.0f;

    Biquad lowShelf_;
    Biquad midPeak_;
    Biquad highShelf_;
    Biquad radioHp_;
    Biquad radioLp_;

    std::atomic<float> inputRms_{0.0f};
    std::atomic<float> outputRms_{0.0f};
    std::atomic<bool> clipping_{false};
};

} // namespace voicemagic
