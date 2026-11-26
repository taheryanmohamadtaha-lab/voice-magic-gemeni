# Voice Magic AI

**Voice Magic AI** is a production-oriented Android AI voice changer, real-time audio DSP studio, and multi-track audio editor built with **Kotlin**, **Jetpack Compose**, **C++ / Oboe / JNI**, **Room**, and a **Python FastAPI** backend.

- **Languages:** Persian (RTL, Primary) & English (LTR, Secondary)
- **Themes:** Dark & Light Material 3 (Futuristic AI + Modern Audio Studio)
- **Minimum Android:** Android 8.1 (API 27)
- **Architecture:** Clean Architecture + MVVM + Hybrid Offline/Online AI

## Repository Structure

```text
voice-magic-ai/
├── android/                  # Multi-module Android Studio & Gradle project
│   ├── app/                  # Application entry point, navigation, DI, assets
│   ├── audio-engine/         # C++ real-time DSP (Oboe + JNI) & Kotlin PCM/WAV engine
│   ├── core/                 # Models, Room DB, DataStore, Theme, Localization, Billing
│   ├── feature-home/         # Home dashboard, waveform, quick voice changer
│   ├── feature-studio/       # 17+ categorized voice effects & custom profiles
│   ├── feature-live/         # Low-latency live voice changer & audio routing
│   ├── feature-ai/           # AI Voice Lab with explicit consent & provider abstraction
│   ├── feature-editor/       # Multi-track audio editor (trim, split, merge, EQ, FX)
│   ├── feature-library/      # Saved recordings, projects, presets, share/export
│   └── feature-settings/     # Themes, language, privacy, subscription, diagnostics
├── backend/                  # Python FastAPI backend (AI adapters, credits, billing)
├── docs/                     # Architecture, Privacy, API setup, & Persian manuals
└── .github/workflows/        # Automated Android APK build & Backend CI
```

## Quick Start

1. **Build APK via GitHub Actions (No local setup required):**
   Push this repository to GitHub and open the **Actions** tab to download `voice-magic-ai-debug-apk` from the workflow artifacts.
2. **Build locally in Android Studio:**
   Open `android/` in Android Studio (Koala or newer with NDK 26+ and CMake 3.22+), then run `./gradlew assembleDebug`.
3. **Run Backend locally:**
   ```bash
   cd backend
   pip install -r requirements.txt
   uvicorn app.main:app --reload --port 8000
   ```

See [docs/INSTALLATION_FA.md](docs/INSTALLATION_FA.md) for step-by-step Persian instructions.
