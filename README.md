# Recents Tweaks
LSPosed (Vector) module for Trebuchet Recents on LineageOS 24.0. Untested on a device.

1. Push to GitHub and download the APK from the Actions run (or run `gradle :app:assembleDebug` with Gradle 8.13).
2. Install Vector 2.1 or newer (needs root with Zygisk).
3. Install the APK, enable it in the manager (scope: Trebuchet), open it, change settings, force stop Trebuchet.

Debug builds from CI may be signed with a new key each run, so uninstall the old one first.

## Custom layouts
One line per control point: `position x y scale rotation alpha z`. Position and x are in card widths from screen center, y in card heights, rotation in degrees, higher z draws on top. Values between points are blended. Add `rows 0.26` to alternate cards between two rows.
