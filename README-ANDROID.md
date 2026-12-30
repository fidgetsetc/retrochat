# RetroChat Android (experimental)

This is a separate experimental Android implementation. It does not replace or modify the iOS app.

## Compatibility target

- Minimum Android version: 2.0 Eclair (API 5)
- Initial target range: Android 2.0 through 4.4 KitKat (API 5–19)
- Native Java and platform widgets; no AndroidX dependency
- Compile SDK: 35; target SDK: 19

The minimum SDK declaration is an intended compatibility baseline, not proof that every device or API provider works. Android 2.0-era TLS stacks may be rejected by modern HTTPS services, and the app has not yet been tested on physical devices.

## Current prototype

- Basic chat screen
- OpenAI Chat Completions-compatible endpoint
- Editable endpoint URL, model name, and API key
- Conversation history sent with each request
- Network requests run off the UI thread

## Build

Open this branch in Android Studio with a compatible JDK 17 and Android SDK, or run:

```sh
gradle assembleDebug
```

GitHub Actions builds a debug APK on pushes to `experimental-android`. The APK is uploaded as a workflow artifact, not published as a release.

## Known limitations

- Experimental prototype; no device compatibility testing has been completed yet.
- Only OpenAI-compatible chat-completions JSON is implemented. Provider-specific formats are not implemented.
- API keys are stored in ordinary app preferences, not encrypted storage.
- No attachments, streaming responses, markdown rendering, or persistent conversation database yet.
- Old Android TLS support may prevent connections to current API hosts.
