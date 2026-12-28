# Melody

Melody is an offline music player for Android. It plays the audio files stored on the phone. It uses Kotlin, Jetpack Compose, and Media3.

## Features

- Lists all songs found on the device. Artist and album are shown as fields on each song.
- Sort songs by title, date added, or duration.
- Search songs by title, artist, or album name.
- Rescan the device when new music is added.
- Play, pause, next, previous, and seek.
- Playback mode button on Now Playing. It cycles through Repeat all (default), Repeat one, and Shuffle.
- Repeat all loops the playlist in the current sort order. Repeat one loops the current song. Shuffle loops one shuffled list kept inside the player.
- Full Now Playing screen with album art, song details, seek bar, and controls.
- Sleep timer and playback speed control.
- Mini player at the bottom of the library and search screens.
- Background playback through a foreground media service.
- Notification and lock screen controls: play, pause, next, previous, and seek.
- Headset and Bluetooth media buttons, audio focus handling, and automatic pause when headphones are unplugged.
- Album art when the device provides it. Otherwise, a gradient placeholder is shown.

Not included in this version: playlists, favorites, "Play next", a visible queue list, album pages, artist pages, and streaming.

## Requirements

- Android Studio (Ladybug Feature Drop 2024.2.2 or newer is recommended) **or** JDK 17 with the Android SDK.
- Android SDK Platform 35 and Build-Tools 35.0.0.
- Android 8.0 (API 26) or newer on the phone.

The Gradle Wrapper is included. Do not install Gradle separately.

## Build locally

Set `ANDROID_HOME` to your Android SDK folder. `local.properties` is not committed.

```bash
# Linux or macOS
chmod +x ./gradlew
./gradlew assembleDebug
```

```bat
:: Windows
gradlew.bat assembleDebug
```

The debug APK is written to:

```
app/build/outputs/apk/debug/app-debug.apk
```

Run the unit tests:

```bash
./gradlew testDebugUnitTest
```

To open the project in Android Studio, use **File > Open** and select the project folder. Android Studio uses its own JDK and SDK settings. Do not commit `local.properties`.

## GitHub Actions

The workflow at `.github/workflows/android-apk.yml`:

- Runs on every push and can be started by hand from the **Actions** tab (`workflow_dispatch`).
- Sets up JDK 17 and the Android SDK on the GitHub runner. It does not need an SDK in the workspace.
- Installs Platform 35 and Build-Tools 35.0.0.
- Runs `./gradlew assembleDebug`.
- Uploads `app-debug.apk` as the workflow artifact `melody-debug-apk`.

To download the APK: open the workflow run, scroll to **Artifacts**, and download `melody-debug-apk`.

## Permissions

- **Music and audio**: read audio files on the device. Android 13 and newer use `READ_MEDIA_AUDIO`; older versions use `READ_EXTERNAL_STORAGE`.
- **Notifications** (Android 13 and newer): show playback controls in the notification shade and on the lock screen. Playback still works if this is denied, but the notification controls are hidden by the system.
- **Foreground service and wake lock**: keep music playing in the background.

## How playback works

- `PlaybackService` is a Media3 `MediaSessionService`. It owns an ExoPlayer instance with audio focus handling, "becoming noisy" handling, and local wake mode.
- The app connects to the service with a `MediaController`.
- Media3 builds and updates the media notification and handles headset buttons and lock screen controls.
- If the app is removed from recent apps while paused, the service stops. If music is playing, the service keeps running until playback pauses.
- The sleep timer lives in the playback process, so it still pauses music after the screen is closed while playback continues.

## Project structure

```
app/src/main/java/com/melody/app/
  MainActivity.kt              Entry activity with edge-to-edge layout
  data/
    Models.kt                  Song model, sorting, search matching
    MusicRepository.kt         MediaStore audio query
  playback/
    PlaybackService.kt         MediaSessionService and ExoPlayer
    SleepTimer.kt              Process-wide sleep timer
  ui/
    MelodyApp.kt               Root navigation, permissions, mini player
    MusicViewModel.kt          Library, player connection, playback modes, and UI state
    components/                Song artwork, song row, mini player, bottom sheet
    screens/                   Permission, Library, Search, Now Playing
    theme/                     Dark Material 3 theme
  util/                        Formatters and permission helpers
app/src/test/                  Unit tests for formatting, sorting, and search
.github/workflows/             Debug APK build workflow
```

## Notes

- The app reads the media library through `MediaStore`. Direct file paths are not used.
- Only files that Android marks as music are listed. Ringtones, alarm sounds, and notification sounds are not included.
- The Shuffle button on the library makes a new shuffled list and plays its first song. The shuffled list stays inside the player.
- Album art is loaded from Android's album art provider. If the provider has no image for a song, the app shows a placeholder.
- The debug APK is signed with the debug key. It is for testing, not for store release.
