# RetroChat Android (experimental)

This is a separate experimental Android implementation. It does not replace or modify the iOS app or its releases.

## Compatibility target

- Declared minimum: Android 2.0 Eclair (API 5)
- Initial target range: Android 2.0 through 4.4 KitKat (API 5–19)
- Native Java and platform widgets; no AndroidX dependency
- Compile SDK: 35; target SDK: 19

The minimum SDK declaration is an intended compatibility baseline, not proof of runtime compatibility. The app still needs emulator and physical-device testing. Android 2.0-era TLS stacks may be rejected by modern HTTPS services, and modern Android build tools do not guarantee that every old device can connect to current providers.

## Current prototype

The Android UI is being shaped around the iOS app: a top navigation bar, conversation bubbles, a message composer, a new-chat action, and a settings screen.

The API settings currently include:

- Provider presets: OpenAI, Google (OpenAI-compatible endpoint), OpenRouter, Groq, Mistral, and Custom
- API endpoint URL
- Model identifier
- API key / bearer token
- System instructions
- Temperature and top-p sampling controls
- Maximum output token count
- Frequency and presence penalties
- Optional OpenAI organization header
- Optional OpenRouter HTTP-Referer and X-Title headers
- Additional custom HTTP headers, one per line
- Separate connection and response timeouts

The request body uses the OpenAI Chat Completions format. Provider presets are endpoint conveniences, not separate provider SDKs. Custom headers can be used for compatible services with different authentication requirements, but the app does not yet implement provider-specific request or response formats. In particular, Anthropic's native Messages API is not supported by this prototype.

## Build

Open this branch in Android Studio with a compatible JDK 17 and Android SDK, or run:

```sh
gradle assembleDebug
```

GitHub Actions is configured to build a debug APK on pushes to `experimental-android`. The APK is uploaded as a workflow artifact, not published as a release.

## Known limitations

- Experimental prototype; Android 2.0–4.4 device compatibility has not yet been verified.
- No attachments, streaming responses, Markdown rendering, chat list, or persistent conversation database yet.
- API keys are stored in ordinary app preferences, not encrypted storage. Avoid sharing the device or its app data if the key is sensitive.
- API keys, model identifiers, and endpoint URLs are saved separately for each provider. Advanced generation parameters, system instructions, and custom headers are shared across providers.
- Some providers may reject optional parameters or custom headers.
- Old Android TLS support may prevent connections to current API hosts.
