# Recents Studio
LSPosed module for Android 11 that rearranges and restyles Recents (Launcher3 / Pixel Launcher Quickstep).

## Build
Push these files (including `.github`) to a GitHub repo. Open Actions > Build APK and download the artifact.

## Install
1. Install the APK, enable it in LSPosed for your launcher.
2. Force stop the launcher or reboot.
3. Open Recents Studio and pick a preset. Changes apply the next time Recents draws.

## Limits
- Presets imitate the layouts of older Recents, not their headers, labels or close buttons.
- Scrolling stays horizontal in every layout; swipe a card up to dismiss.
- Third-party and OEM launchers (One UI, MIUI) are not supported.
- Debug builds from CI are signed with a new key each run: uninstall before updating.
