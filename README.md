# RetroChat
Multi-provider AI chat for iOS 7–9 (armv7, iPhone 4s).

## Build
Push this folder to a GitHub repo (include `.github`). Open Actions > Build, then download the RetroChat artifact.

## Install
- Jailbroken: install the .deb, or the .ipa with AppSync Unified.
- Not jailbroken: sign and sideload the .ipa with Sideloadly (free Apple ID signatures last 7 days).

## Use
Settings: paste keys (one per line). On any error the next key is tried, then the next provider.
Tap a bubble to copy it; swipe a chat to delete it.
Local knowledge is an SQLite database on the device (Documents/knowledge.db). Add, edit or swipe to delete notes in Settings.

## Notes
Keys are stored unencrypted in app preferences. TLS errors on iOS 9 can mean a server's root certificate is too new for the device.

## Releases
Each push to the default branch replaces the `rolling` pre-release with the new .ipa and .deb.
