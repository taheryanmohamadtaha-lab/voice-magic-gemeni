#include <jni.h>
#include <aaudio/AAudio.h>
#include <android/log.h>
#include <atomic>
#include <vector>
#include "dsp_engine.h"

#define LOG_TAG "VoiceMagicDSP"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

namespace {

struct LiveAudioSession {
    voicemagic::DspEngine* engine = nullptr;
    AAudioStream* inputStream = nullptr;
    AAudioStream* outputStream = nullptr;
    std::vector<float> inputScratch;
    std::atomic<bool> running{false};
};

aaudio_data_callback_result_t outputCallback(
    AAudioStream* /*stream*/,
    void* userData,
    void* audioData,
    int32_t numFrames
) {
    auto* session = static_cast<LiveAudioSession*>(userData);
    auto* out = static_cast<float*>(audioData);
    if (!session || !session->running.load(std::memory_order_relaxed) || !session->inputStream) {
        std::fill(out, out + numFrames, 0.0f);
        return AAUDIO_CALLBACK_RESULT_CONTINUE;
    }

    if (static_cast<int32_t>(session->inputScratch.size()) < numFrames) {
        // Fallback safety; pre-allocated to 4096 at startup.
        std::fill(out, out + numFrames, 0.0f);
        return AAUDIO_CALLBACK_RESULT_CONTINUE;
    }

    aaudio_result_t framesRead = AAudioStream_read(
        session->inputStream,
        session->inputScratch.data(),
        numFrames,
        0
    );
    if (framesRead > 0) {
        session->engine->processBuffer(session->inputScratch.data(), out, framesRead);
        if (framesRead < numFrames) {
            std::fill(out + framesRead, out + numFrames, 0.0f);
        }
    } else {
        std::fill(out, out + numFrames, 0.0f);
    }
    return AAUDIO_CALLBACK_RESULT_CONTINUE;
}

} // namespace

extern "C" {

JNIEXPORT jlong JNICALL
Java_com_voicemagic_ai_audio_NativeDspBridge_nativeCreate(
    JNIEnv* /*env*/,
    jobject /*thiz*/,
    jint sampleRate
) {
    auto* engine = new voicemagic::DspEngine(sampleRate);
    return reinterpret_cast<jlong>(engine);
}

JNIEXPORT void JNICALL
Java_com_voicemagic_ai_audio_NativeDspBridge_nativeDestroy(
    JNIEnv* /*env*/,
    jobject /*thiz*/,
    jlong handle
) {
    auto* engine = reinterpret_cast<voicemagic::DspEngine*>(handle);
    delete engine;
}

JNIEXPORT void JNICALL
Java_com_voicemagic_ai_audio_NativeDspBridge_nativeUpdateConfig(
    JNIEnv* /*env*/,
    jobject /*thiz*/,
    jlong handle,
    jfloat pitchSemitones,
    jfloat formantShift,
    jfloat intensity,
    jfloat echoMix,
    jfloat echoDelayMs,
    jfloat reverbMix,
    jfloat ringModHz,
    jfloat distortion,
    jfloat eqLowDb,
    jfloat eqMidDb,
    jfloat eqHighDb,
    jfloat noiseGateThreshold,
    jboolean bandPassRadio,
    jboolean muted,
    jfloat outputGain
) {
    auto* engine = reinterpret_cast<voicemagic::DspEngine*>(handle);
    if (!engine) return;
    voicemagic::DspConfig cfg;
    cfg.pitchSemitones = pitchSemitones;
    cfg.formantShift = formantShift;
    cfg.intensity = intensity;
    cfg.echoMix = echoMix;
    cfg.echoDelayMs = echoDelayMs;
    cfg.reverbMix = reverbMix;
    cfg.ringModHz = ringModHz;
    cfg.distortion = distortion;
    cfg.eqLowDb = eqLowDb;
    cfg.eqMidDb = eqMidDb;
    cfg.eqHighDb = eqHighDb;
    cfg.noiseGateThreshold = noiseGateThreshold;
    cfg.bandPassRadio = (bandPassRadio == JNI_TRUE);
    cfg.muted = (muted == JNI_TRUE);
    cfg.outputGain = outputGain;
    engine->updateConfig(cfg);
}

JNIEXPORT void JNICALL
Java_com_voicemagic_ai_audio_NativeDspBridge_nativeProcessFloatBuffer(
    JNIEnv* env,
    jobject /*thiz*/,
    jlong handle,
    jfloatArray inputArray,
    jfloatArray outputArray,
    jint numFrames
) {
    auto* engine = reinterpret_cast<voicemagic::DspEngine*>(handle);
    if (!engine || numFrames <= 0) return;

    jfloat* inPtr = env->GetFloatArrayElements(inputArray, nullptr);
    jfloat* outPtr = env->GetFloatArrayElements(outputArray, nullptr);
    if (inPtr && outPtr) {
        engine->processBuffer(inPtr, outPtr, numFrames);
    }
    if (inPtr) env->ReleaseFloatArrayElements(inputArray, inPtr, JNI_ABORT);
    if (outPtr) env->ReleaseFloatArrayElements(outputArray, outPtr, 0);
}

JNIEXPORT jfloatArray JNICALL
Java_com_voicemagic_ai_audio_NativeDspBridge_nativeGetMeters(
    JNIEnv* env,
    jobject /*thiz*/,
    jlong handle
) {
    jfloatArray res = env->NewFloatArray(3);
    float vals[3] = {0.0f, 0.0f, 0.0f};
    auto* engine = reinterpret_cast<voicemagic::DspEngine*>(handle);
    if (engine) {
        auto m = engine->getMeters();
        vals[0] = m.inputRms;
        vals[1] = m.outputRms;
        vals[2] = m.clipping ? 1.0f : 0.0f;
    }
    env->SetFloatArrayRegion(res, 0, 3, vals);
    return res;
}

JNIEXPORT jlong JNICALL
Java_com_voicemagic_ai_audio_NativeDspBridge_nativeStartAAudioLive(
    JNIEnv* /*env*/,
    jobject /*thiz*/,
    jlong dspHandle,
    jint sampleRate
) {
    auto* engine = reinterpret_cast<voicemagic::DspEngine*>(dspHandle);
    if (!engine) return 0L;

    auto* session = new LiveAudioSession();
    session->engine = engine;
    session->inputScratch.assign(4096, 0.0f);

    AAudioStreamBuilder* inBuilder = nullptr;
    AAudioStreamBuilder* outBuilder = nullptr;
    if (AAudio_createStreamBuilder(&inBuilder) != AAUDIO_OK ||
        AAudio_createStreamBuilder(&outBuilder) != AAUDIO_OK) {
        if (inBuilder) AAudioStreamBuilder_delete(inBuilder);
        if (outBuilder) AAudioStreamBuilder_delete(outBuilder);
        delete session;
        return 0L;
    }

    AAudioStreamBuilder_setDirection(inBuilder, AAUDIO_DIRECTION_INPUT);
    AAudioStreamBuilder_setSampleRate(inBuilder, sampleRate);
    AAudioStreamBuilder_setChannelCount(inBuilder, 1);
    AAudioStreamBuilder_setFormat(inBuilder, AAUDIO_FORMAT_PCM_FLOAT);
    AAudioStreamBuilder_setPerformanceMode(inBuilder, AAUDIO_PERFORMANCE_MODE_LOW_LATENCY);
    AAudioStreamBuilder_setSharingMode(inBuilder, AAUDIO_SHARING_MODE_EXCLUSIVE);

    AAudioStreamBuilder_setDirection(outBuilder, AAUDIO_DIRECTION_OUTPUT);
    AAudioStreamBuilder_setSampleRate(outBuilder, sampleRate);
    AAudioStreamBuilder_setChannelCount(outBuilder, 1);
    AAudioStreamBuilder_setFormat(outBuilder, AAUDIO_FORMAT_PCM_FLOAT);
    AAudioStreamBuilder_setPerformanceMode(outBuilder, AAUDIO_PERFORMANCE_MODE_LOW_LATENCY);
    AAudioStreamBuilder_setDataCallback(outBuilder, outputCallback, session);

    aaudio_result_t inRes = AAudioStreamBuilder_openStream(inBuilder, &session->inputStream);
    aaudio_result_t outRes = AAudioStreamBuilder_openStream(outBuilder, &session->outputStream);
    AAudioStreamBuilder_delete(inBuilder);
    AAudioStreamBuilder_delete(outBuilder);

    if (inRes != AAUDIO_OK || outRes != AAUDIO_OK) {
        LOGE("AAudio open failed: in=%d out=%d", inRes, outRes);
        if (session->inputStream) AAudioStream_close(session->inputStream);
        if (session->outputStream) AAudioStream_close(session->outputStream);
        delete session;
        return 0L;
    }

    session->running.store(true, std::memory_order_release);
    AAudioStream_requestStart(session->inputStream);
    AAudioStream_requestStart(session->outputStream);
    LOGI("AAudio low-latency live stream started at %d Hz", sampleRate);
    return reinterpret_cast<jlong>(session);
}

JNIEXPORT void JNICALL
Java_com_voicemagic_ai_audio_NativeDspBridge_nativeStopAAudioLive(
    JNIEnv* /*env*/,
    jobject /*thiz*/,
    jlong sessionHandle
) {
    auto* session = reinterpret_cast<LiveAudioSession*>(sessionHandle);
    if (!session) return;
    session->running.store(false, std::memory_order_release);
    if (session->outputStream) {
        AAudioStream_requestStop(session->outputStream);
        AAudioStream_close(session->outputStream);
    }
    if (session->inputStream) {
        AAudioStream_requestStop(session->inputStream);
        AAudioStream_close(session->inputStream);
    }
    delete session;
}

} // extern "C"
