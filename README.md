# Music AI for Android

Music AI is an Android companion overlay for controlling an active Yandex Music media session.

## Implemented
- Floating overlay with minimize and close controls.
- Media-session controls: play, pause, next, previous.
- Current track title and artist when Yandex Music publishes metadata.
- Russian speech input through the device's installed speech-recognition service.
- Local Russian command matching with common paraphrases and typo tolerance.
- In-panel command guide.

## Required Android permissions
- Display over other apps: floating panel.
- Notification access: access to active media sessions.
- Microphone: voice input.

Grant permissions only if you trust this app. Notification access is sensitive and can expose notification contents.

## Important limitations
This build does not authenticate to a Yandex account and does not read playlists, likes, listening history, or subscription data. It cannot reliably search an artist inside a playlist, filter a playlist, find similar tracks, or select a specific song. The current integration uses Android's public MediaSession interface, which only exposes controls and metadata that the Yandex Music app publishes.

There is no cloud AI model in this build. Speech is transcribed by the device's available recognition service; commands are interpreted locally. Fuzzy matching is intentionally limited to the supported playback intents to reduce accidental actions.

Do not provide Yandex passwords, session cookies, OAuth tokens, or other credentials to this project. A production-grade playlist-aware assistant requires an authorized, documented integration or a separately reviewed authentication design.

## Build
GitHub Actions builds a debug APK on pushes to main. Download the artifact from the workflow run's Artifacts section.