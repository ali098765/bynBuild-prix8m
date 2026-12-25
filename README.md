# Nabd AI

Native Android (Kotlin + Jetpack Compose), minimum Android 10 / API 29.

## Build
GitHub Actions runs on push and workflow_dispatch and uploads `app-debug.apk`.

## Important platform limitations
- Android Audio Playback Capture only receives audio from other apps that allow capture and use capturable audio usages. Apps can disable it; protected/DRM playback may not be available.
- MediaProjection approval is required each time Android requests it. It cannot be silently reused.
- Gemini API usage and quotas depend on the Google AI project and account. The API key is encrypted locally with Android Keystore-backed EncryptedSharedPreferences, but a production release should proxy API credentials through a backend rather than embedding a long-lived key in a client app.
- Gemini Live model support and protocol can evolve. The app currently targets `gemini-4-live` on the Gemini Developer API; it does not claim a 60-minute fixed session guarantee.
- The Extended Voice Library is not exposed as a public `GET /v1beta/voices?gender=female` endpoint for a plain API key. The app provides a curated prebuilt voice selector instead.

This is an initial functional implementation of system-audio capture, live websocket streaming, Arabic subtitle overlay, and live audio playback. Subtitle history export, voice-library browsing, per-speaker diarization/voice assignment, Quick Settings tile, full profile DSP tuning, automatic GoAway handoff, and SRT/TXT export are not yet implemented.
