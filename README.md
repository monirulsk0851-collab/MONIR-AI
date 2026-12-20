# MONIR AI

MONIR AI is an Android voice-assistant project. The current application is an early prototype with Bengali speech input and text-to-speech output.

## Current prototype

- Android application ID: `com.monir.ai`
- Main screen: `app/src/main/java/com/monir/ai/MainActivity.kt`
- Bengali speech recognition requests use `bn-BD`.
- Spoken replies use Android TextToSpeech with Bengali locale.
- Microphone permission is requested at runtime.
- GitHub Actions workflow: `.github/workflows/build.yml` (debug APK artifact).

## Important status

This repository is **not yet a complete conversational AI assistant**. The current voice reply is a fixed demo sentence; it does not send the recognized question to an AI model. A successful Android build also does not by itself provide an AI service.

## Planned implementation

1. Stabilize the Android app and its permission/error handling.
2. Build a clean Bengali chat and voice experience with conversation history.
3. Connect the app to an AI service through a small authenticated backend.
4. Keep provider API keys on the backend; never place secret keys in the Android app or commit them to Git.
5. Add loading, network failure, retry, and usage-limit handling.
6. Add automated build checks and verify a downloadable APK artifact.
7. Document setup, configuration, privacy, and release steps.

## Configuration needed for live AI

A live model connection needs an AI provider choice and a backend deployment. Credentials must be stored as backend environment secrets, not in this repository. No API key is included in this project.

## Build

The GitHub Actions workflow is configured to run `gradle assembleDebug` on pushes to `main` and manual dispatch. Check the Actions tab for the latest build result and APK artifact.

## Security and privacy

- Request microphone access only when the user starts voice input.
- Explain clearly when audio is sent to a speech or AI provider.
- Do not log private conversation content or credentials.
- Provide a way to clear local conversation history before release.
