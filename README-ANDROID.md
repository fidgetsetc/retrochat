# RetroChat Android (experimental)

Separate experimental Android implementation. It does not replace the iOS app or its releases.

## Compatibility target

- Declared minimum: Android 2.0 Eclair (API 5)
- Intended initial range: Android 2.0 through 4.4 KitKat (API 5–19)
- Native Java and platform widgets; no AndroidX dependency
- Compile SDK 35; target SDK 19

The minimum SDK is an intended compatibility baseline, not proof of runtime compatibility. Emulator and physical-device testing is still required. Old Android TLS stacks may be rejected by modern HTTPS services.

## Current features

- iOS-inspired chat screen with message bubbles and composer
- Dedicated Settings activity, separate from the conversation screen
- Theme choices: Blue, Midnight, Purple, Green, Sunset, Rose, and Slate
- Automatically saved conversations
- Saved chats screen to reopen or delete conversations
- Per-provider API key, model, and endpoint settings
- Provider presets: OpenAI, Google, OpenRouter, Groq, Mistral, and Custom
- System instructions and generation controls: temperature, top-p, max tokens, frequency penalty, and presence penalty
- Optional organization, HTTP-Referer, X-Title, and custom HTTP headers
- Connection and response timeouts

## API compatibility

The prototype sends OpenAI Chat Completions-format requests. Provider presets are endpoint shortcuts, not independent provider SDK implementations. Native Anthropic Messages API support and other provider-specific request/response formats are not included.

## Storage and privacy

Saved conversations are stored in app preferences as JSON. API credentials are also stored in ordinary app preferences and are not encrypted. Treat device backups and app data accordingly.

## Build

Open this branch in Android Studio with a compatible JDK 17 and Android SDK, or run:

```sh
gradle assembleDebug
```

GitHub Actions is configured to build a debug APK on pushes to `experimental-android`. The APK is uploaded as a workflow artifact, not published as a release.

## Known limitations

- No Android 2.0–4.4 device compatibility testing has been completed.
- No attachments, streaming responses, or Markdown rendering yet.
- Only one active conversation is shown at a time; saved chats can be reopened or deleted.
- Old Android TLS support may prevent connections to current API hosts.
