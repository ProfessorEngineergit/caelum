# Caelum for Android

A native Android version of Caelum: Kotlin, Jetpack Compose and **Material 3 Expressive**.
The same ten sources as the desktop apps, NASA APOD first.

- **The UI wears the cosmos.** The colour scheme is generated from the picture on screen
  (its most vibrant colour, as an expressive *Vibrant* scheme) and glides to each new one.
  Material You colours from the system wallpaper are an option on Android 12 and later.
- **Expressive throughout.** The theme uses `MaterialExpressiveTheme` and the spring-based
  `MotionScheme.expressive()`, with `LoadingIndicator`s, `MaterialShapes` for each source,
  a multi-browse carousel and segmented lists.
- **Set as wallpaper** on the home screen, the lock screen or both. Huge originals are
  decoded no larger than the display needs.
- **Daily wallpaper.** WorkManager checks every few hours and sets the day's picture, only
  when it changed. APOD alone gives the newest APOD; pick more collections and one picture
  a day is drawn from them all (APOD included), never one shown lately. It can wait for Wi-Fi.
- **"Another picture" widget.** One tap swaps today's wallpaper (an APOD that is mostly
  text, say) for a random picture from your collections; the next new picture takes over
  again. Visible, subtle or invisible, for the home screen, the lock screen or both.
- English and German.

## Build

Open the `android/` folder in Android Studio and run the `app` configuration, or:

```bash
cd android
./gradlew :app:installDebug
```

`./gradlew :core:test` runs the source tests. They are plain JVM tests, so no emulator
is needed.

## Layout

| Module | What's in it |
|--------|--------------|
| `core` | Plain Kotlin/JVM: the image sources (APOD, Djangoplicity feeds, curated galleries) and their parsers. Ports `desktop/src/main/sources.js`, and the tests are the same as `desktop/test/sources.test.js`. |
| `app`  | The Android app: Compose UI, theme, settings (DataStore), setting the wallpaper and the daily job. |

The curated galleries come from `desktop/src/main/galleries.json`, which is copied in at
build time, so all three apps share one list.

## Download and release builds

[`Caelum.apk`](https://github.com/ProfessorEngineergit/caelum/releases/latest/download/Caelum.apk)
is built by `.github/workflows/android-apk.yml` and attached to every release (and to the latest
release whenever the Android app changes on `main`).

To make updates install over each other, add these repository secrets so the APK is signed with
one fixed key: `ANDROID_KEYSTORE_BASE64` (`base64 -w0 your.jks`), `ANDROID_KEYSTORE_PASSWORD`,
`ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`. Without them the workflow signs with a throw-away
debug key, which changes on every build.

The release build is not minified yet (not tried on a device).
