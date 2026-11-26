# Backend & AI Provider Setup Guide

## 1. Environment Variables
Copy `backend/.env.example` to `backend/.env` and configure only the providers you intend to use:

```env
APP_ENV=production
API_SECRET_KEY=replace-with-random-32-char-secret
AI_PROVIDER=mock_local   # Options: mock_local, custom_http, elevenlabs
CUSTOM_AI_ENDPOINT=
CUSTOM_AI_API_KEY=
ELEVENLABS_API_KEY=
GOOGLE_PLAY_PACKAGE_NAME=com.voicemagic.ai
```

## 2. Security Rules
- **Never** commit `.env`, API keys, or Google Play service account JSON files to GitHub.
- **Never** hardcode AI provider keys in `android/`. The Android app authenticates with your FastAPI backend, which proxies requests to the configured AI provider.

## 3. Running the Backend
```bash
cd backend
python3 -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt
uvicorn app.main:app --host 0.0.0.0 --port 8000
```

## 4. Implementing a Custom AI Provider
Implement `BaseAIProvider` in `backend/ai_providers/base.py` and register it in `backend/ai_providers/registry.py`.
