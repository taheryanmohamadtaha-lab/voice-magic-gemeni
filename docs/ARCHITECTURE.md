# Voice Magic AI — System Architecture

## 1. Overview

Voice Magic AI uses a **modular Clean Architecture + MVVM** design on Android paired with a **native C++ real-time DSP engine** and a **provider-independent Python FastAPI backend**.

## 2. Android Module Graph

- `:app`: Single-activity Jetpack Compose host (`MainActivity`), bottom/rail navigation across 7 destinations, foreground service for user-initiated live recording, and dependency wiring.
- `:core`: Domain models (`VoiceEffect`, `AudioProject`, `VoiceProfile`, `CreditWallet`, `SubscriptionState`), Room database (`AppDatabase`), DataStore preferences (`UserPreferencesRepository`), Material 3 Dark/Light theme, Persian RTL / English LTR localization helpers, and Retrofit/OkHttp API client.
- `:audio-engine`:
  - **C++ Native Layer (`cpp/`)**: Real-time DSP pipeline (`DspEngine`) implementing biquad EQ, pitch/formant shifting, ring modulation (robot/alien), soft-clipping distortion, delay/echo, Schroeder-style reverb, and noise gate/suppression. Uses lock-free atomic parameter updates and pre-allocated ring buffers so audio callbacks perform zero heap allocations or blocking I/O.
  - **JNI Bridge (`jni_bridge.cpp`)**: Exposes `nativeCreate`, `nativeDestroy`, `nativeSetParams`, `nativeProcessBuffer`, and `nativeStartLiveStream` / `nativeStopLiveStream` (via Android `AAudio`/`Oboe` with graceful fallback to Kotlin `AudioRecord` + `AudioTrack`).
  - **Kotlin Audio Engine**: Offline WAV/PCM processor, MediaCodec/MediaExtractor decoder & M4A/WAV/MP3 exporter, waveform peak analyzer, and `AudioRouter` for Bluetooth SCO/A2DP and USB audio devices.
- `:feature-home`: Animated waveform, quick voice changer, live mode shortcut, AI lab shortcut, recent effects & recordings, online/offline indicator, and credit/subscription badge.
- `:feature-studio`: 17+ categorized voice effects (Male, Female, Child, Elderly, Robot, Alien, Monster, Cartoon, Helium, Deep, Radio, Telephone, Echo, Reverb, Chipmunk, Cinematic, Custom), preview playback, favorites, intensity & parameter sliders, and offline/online badges.
- `:feature-live`: Real-time microphone recording & monitoring, live dual-color waveform, input/output dB meters, clipping indicator, mute, live effect switching, pitch/formant sliders, noise suppression, echo/reverb, headphone routing guidance, and gaming/chat compatibility guide.
- `:feature-ai`: AI Voice Lab with explicit consent gate, voice profile creation, sample management, preview-before-save, provider-independent conversion pipeline, and clear Local Demo vs. Configured Cloud status.
- `:feature-editor`: Multi-track audio editor supporting import, record, waveform zoom, trim/crop, split, merge, multi-track mix, volume, speed, pitch, 3-band EQ, noise reduction, reverb, echo, fade in/out, undo/redo stack, project save, and configurable WAV/M4A/MP3 export.
- `:feature-library`: Saved recordings, editor projects, custom presets, Android Share Sheet export, and deletion.
- `:feature-settings`: Dark/Light theme, custom accent colors, Persian/English switcher, Privacy Policy, data deletion, Freemium wallet & subscription management, and backend URL configuration.

## 3. Hybrid Offline + Online AI Architecture

- **Offline Mode (100% Functional Without Internet):** All 17+ DSP voice effects, live microphone changer, recording, multi-track audio editor, WAV/M4A export, presets, and local project library run entirely on-device.
- **Online AI Mode (Optional Backend):** Neural voice conversion, cloud voice profile generation, credit ledger, and Google Play Billing receipt verification run through the FastAPI backend (`backend/`). Private AI provider API keys live **only** on the backend—never inside the Android APK.
