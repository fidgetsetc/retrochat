# Overlay Toggler
Enable and disable runtime overlays on a rooted Android 11 device.

1. Push this folder to a new GitHub repository.
2. Open Actions > Build APK, then download the `overlay-toggler` artifact.
3. Unzip, install the APK and grant root when asked.

Tap an overlay to apply or unapply it. If SystemUI misbehaves:
`adb shell cmd overlay disable --user current <package>`
