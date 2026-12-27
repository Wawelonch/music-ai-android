# Music AI for Android

Music AI is an Android companion overlay for the official Yandex Music app. It does not modify or inject code into Yandex Music.

## Implemented in this build

- Floating, draggable overlay with responsive width, bounded height, scrolling, minimize and close controls.
- MediaSession controls for play, pause, stop, next and previous, subject to the actions published by the active Yandex Music session.
- Seek forward/back by 30 seconds, shuffle and repeat cycling when the active session advertises those capabilities.
- Current track title and artist when Yandex Music publishes metadata.
- Russian speech input through the device's installed speech-recognition service.
- Local Russian command matching, paraphrases and limited typo tolerance.
- Search/mood handoff using Android `ACTION_MEDIA_PLAY_FROM_SEARCH` to the installed Yandex Music package. Whether the app actually starts playback depends on its handling of this Android intent; this is not a guaranteed catalog API.

## Supported voice/text examples

- Playback: «играй», «пауза», «стоп», «дальше», «назад».
- Seek: «перемотай вперед на 30 секунд», «назад на 30 секунд».
- Modes: «перемешай», «повтор».
- Search handoff: «включи песни Miyagi», «найди исполнителя …».
- Mood search handoff: «грустное», «спокойное», «для тренировки», «для сна».
- Information: «что играет?», «кто поёт?».
- Help: «команды».

## Required Android permissions

- Display over other apps: floating panel.
- Notification access: access to active media sessions.
- Microphone: voice input.

Grant permissions only if you trust this app. Notification access is sensitive and can expose notification contents.

## Yandex ID account connection

- The main screen now includes an account connection panel.
- The intended sign-in flow opens the Yandex OAuth authorization page in the system browser; the app never asks for the Yandex password.
- A token pasted by the user is stored with AndroidX encrypted preferences backed by Android Keystore. The app provides a local sign-out action that deletes the stored token.
- Before browser sign-in can be enabled, set `YandexAuthConfig.CLIENT_ID` to the Client ID of an OAuth application registered specifically for Music AI in Yandex OAuth. Do not use credentials extracted from Yandex Music.
- Yandex's documented manual-token flow returns the access token in the browser URL fragment. The user must copy that token into the app. This is a bootstrap/debug-style flow, not the desired final seamless mobile sign-in.
- The app now validates a saved token against the documented Yandex ID profile endpoint (`login.yandex.ru/info`) using the `Authorization: OAuth` header and displays the returned account login. A token is considered connected only after this check succeeds. The app does not yet refresh/revoke tokens or use them for Music catalog requests.

## Catalog integration status and limitations

The app currently does **not** read the account's playlists, liked tracks, listening history or subscription data. It therefore cannot yet reliably filter a selected playlist by artist, use personal likes/history as recommendation context, or play a specific result selected from the catalog. Search and mood phrases are handed to Yandex Music through a standard Android intent, and Yandex Music may ignore that intent.

Third-party documentation describes an undocumented Yandex Music API and the Ynison playback protocol, including catalog search, library/history endpoints and queue construction. These are not a supported public Yandex Music developer API and can change without notice. The Yandex ID API terms require a properly registered application/API key for authorized access. This project does not embed extracted official-app OAuth secrets, request Yandex passwords, scrape session cookies, or silently reuse the official app's private credentials. A production account-linked implementation needs an authorized OAuth client with the correct permissions, a supported token-exchange/refresh flow, and a security review.

No cloud AI model is connected in this build. Speech is transcribed by the device's recognition service and interpreted locally. Fuzzy matching is limited to known commands to avoid accidental playback actions.

## Build

GitHub Actions builds a debug APK on pushes to main. Download the artifact from the successful workflow run's Artifacts section.
