# Privacy & Security Policy — Voice Magic AI

## 1. Local-First Processing
All core voice effects, live microphone monitoring, audio recording, and multi-track editing run **locally on your device**. No audio is uploaded to any server unless you explicitly trigger an Online AI feature and have configured a backend connection.

## 2. Explicit Microphone & Cloud Consent
- **Microphone (`RECORD_AUDIO`):** Requested only when you start recording or enter Live Mode, with a clear explanation before the system prompt.
- **Foreground Service (`FOREGROUND_SERVICE_MICROPHONE`):** Used strictly during user-initiated active recording/live sessions with a persistent Android notification. Never records silently or in the background without user action.
- **Cloud Upload Disclosure:** Before any audio leaves your device for AI processing, Voice Magic AI displays a clear disclosure dialog and requires explicit confirmation.

## 3. Responsible AI Voice Lab Policy
- Voice cloning and profile creation require **explicit user consent and ownership attestation**.
- Voice Magic AI does **not** permit unauthorized impersonation of real people or deceptive voice cloning.
- AI-converted audio is clearly labeled as AI-generated/processed.

## 4. Data Control & Deletion
- You can delete individual recordings, voice samples, AI profiles, or **all local and cloud data** at any time from **Settings → Privacy & Data Deletion**.
- Private API keys and billing verification secrets are never embedded in the Android APK.
